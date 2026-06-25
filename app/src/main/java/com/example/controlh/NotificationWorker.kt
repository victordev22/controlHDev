package com.example.controlh

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.work.*
import com.example.controlh.service.AuthService
import com.example.controlh.service.ControlService
import kotlinx.coroutines.suspendCancellableCoroutine
import net.openid.appauth.AuthorizationService
import java.time.LocalTime
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

class NotificationWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    private val authService: AuthService by lazy { RetrofitClient.instanceA }
    private val controlService: ControlService by lazy { RetrofitClient.instance }

    @RequiresApi(Build.VERSION_CODES.O)
    override suspend fun doWork(): Result {
        Log.d("NotificationWorker", "▶ INICIADO A LAS: ${LocalTime.now()}")

        // 0. Verificar si hay sesión
        if (TokenManager.getToken() == null) {
            Log.w("NotificationWorker", "Sin sesión — abortando.")
            return Result.success()
        }

        // 1. Renovar el token antes de hacer cualquier llamada API
        refreshTokenIfNeeded()

        // 2. Cargar fallback desde disco (datos del último login exitoso)
        var targetTime = parseTime(TokenManager.getOfControl() ?: "18:00:00")
        var myUser = TokenManager.getNickname() ?: ""
        var emailUser = TokenManager.getNovuEmail() ?: ""

        // 3. Obtener datos frescos de /auth/me
        try {
            val response = authService.getRawCurrentUserJson()
            if (response.isSuccessful) {
                val userMe = response.body()
                if (userMe != null) {
                    userMe.nickname?.let { myUser = it; TokenManager.saveNickname(it) }
                    userMe.email?.let { emailUser = it }

                    // /auth/me no devuelve of_control — si no está en disco, buscar en el endpoint completo
                    val ofControl = userMe.of_control ?: fetchOfControlFromApi(userMe.email ?: emailUser)
                    if (ofControl != null) {
                        targetTime = parseTime(ofControl)
                        TokenManager.saveOfControl(ofControl)
                        Log.d("NotificationWorker", "of_control=$ofControl guardado")
                    }
                }
            } else {
                Log.w("NotificationWorker", "/auth/me error ${response.code()} — usando datos en disco")
            }
        } catch (e: Exception) {
            Log.w("NotificationWorker", "/auth/me excepción: ${e.message} — usando datos en disco")
        }

        Log.d("NotificationWorker", "user=$myUser | target=$targetTime | ahora=${LocalTime.now()}")

        // 4. Verificar si la PC sigue encendida (solo si ya pasó la hora objetivo)
        var isPcStillOn = false
        val now = LocalTime.now()

        if (!now.isBefore(targetTime)) {
            try {
                val response = controlService.getHoras()
                if (response.isSuccessful) {
                    val horas = response.body()
                    Log.d("NotificationWorker", "Registros horas: ${horas?.size}")
                    isPcStillOn = horas?.any {
                        val match = it.user.equals(myUser, ignoreCase = true) && it.hora_apagado == null
                        if (match) Log.d("NotificationWorker", "PC encendida → $myUser")
                        match
                    } ?: false
                } else {
                    Log.e("NotificationWorker", "getHoras error ${response.code()}")
                }
            } catch (e: Exception) {
                Log.e("NotificationWorker", "getHoras excepción: ${e.message}")
            }
        } else {
            Log.d("NotificationWorker", "Hora objetivo ($targetTime) aún no llegó.")
        }

        // 5. Enviar notificación si procede
        if (isPcStillOn && emailUser.isNotBlank()) {
            Log.d("NotificationWorker", "Enviando notificación Novu a $emailUser")
            NovuManager.enviarNotificacion(emailUser)
        } else {
            Log.d("NotificationWorker", "Sin acción — isPcOn=$isPcStillOn email='$emailUser'")
        }

        // 6. SIEMPRE reprogramar la siguiente ejecución
        reprogramarSiguienteEjecucion(targetTime, isPcStillOn)

        return Result.success()
    }

    // Usa el refresh token de Keycloak (AppAuth) para renovar el access token sin interacción del usuario
    private suspend fun refreshTokenIfNeeded() {
        val authState = TokenManager.getAuthState() ?: return
        if (!authState.needsTokenRefresh) return

        return suspendCancellableCoroutine { cont ->
            val service = AuthorizationService(applicationContext)
            authState.performActionWithFreshTokens(service) { accessToken, _, ex ->
                service.dispose()
                if (accessToken != null) {
                    TokenManager.saveToken(accessToken)
                    Log.d("NotificationWorker", "✅ Token renovado automáticamente")
                } else {
                    Log.w("NotificationWorker", "No se pudo renovar token: ${ex?.message}")
                }
                cont.resume(Unit)
            }
        }
    }

    // Llama a GET /auth/admin/user/{email} para obtener of_control cuando /auth/me no lo devuelve
    private suspend fun fetchOfControlFromApi(email: String): String? {
        if (email.isBlank()) return null
        return try {
            val response = authService.getUserByEmail(email)
            if (response.isSuccessful) {
                response.body()?.of_control?.also {
                    Log.d("NotificationWorker", "of_control obtenido de API: $it")
                }
            } else null
        } catch (e: Exception) {
            Log.w("NotificationWorker", "fetchOfControl excepción: ${e.message}")
            null
        }
    }

    private fun parseTime(timeStr: String): LocalTime =
        try { LocalTime.parse(timeStr) } catch (e: Exception) { LocalTime.of(18, 0) }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun reprogramarSiguienteEjecucion(targetTime: LocalTime, insistirEn15Min: Boolean) {
        val now = LocalTime.now()
        val delayInSeconds: Long

        if (insistirEn15Min) {
            delayInSeconds = 15 * 60
            Log.d("NotificationWorker", "Reintentando en 15 min")
        } else {
            // Si la hora objetivo ya pasó hoy, programar para mañana a la misma hora
            var duration = java.time.Duration.between(now, targetTime).seconds
            if (duration <= 0) {
                duration += 24 * 3600
            }
            delayInSeconds = duration
            Log.d("NotificationWorker", "Próxima ejecución en ${delayInSeconds / 3600}h${(delayInSeconds % 3600) / 60}m ($targetTime)")
        }

        val nextWork = OneTimeWorkRequestBuilder<NotificationWorker>()
            .setInitialDelay(delayInSeconds, TimeUnit.SECONDS)
            .addTag("DailyCheck")
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        WorkManager.getInstance(applicationContext).enqueueUniqueWork(
            "DailyCheck",
            ExistingWorkPolicy.REPLACE,
            nextWork
        )
    }

    private fun isPermissionGranted(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                applicationContext,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }
}