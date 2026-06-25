package com.example.controlh

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.TaskStackBuilder
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.example.controlh.data.Horas
import com.example.controlh.data.NovuCredentialsRequest
import com.example.controlh.data.NovuCredentialsWrapper
import com.example.controlh.navigation.AppNavigation
import com.example.controlh.service.AuthService
import com.example.controlh.service.ControlService
import com.example.controlh.ui.theme.ControlHTheme
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody

// --- Constantes para Notificaciones ---
private const val CHANNEL_ID = "channelId"
private const val CHANNEL_NAME = "dev"
private const val NOTIFICATION_ID = 0

class MainActivity : ComponentActivity() {

    // ✅ CORRECCIÓN 1: El launcher de permisos DEBE registrarse aquí, como variable de clase.
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            Log.d("MainActivity", "POST_NOTIFICATIONS permission granted.")
            //setupWorkManager() // Intentamos configurar el worker si el permiso es dado
        } else {
            Log.w("MainActivity", "POST_NOTIFICATIONS permission denied.")
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        //Habilita el diseño de borde a borde antes que nada
        enableEdgeToEdge()

        // 1. Configuración de canales
        // createNotificationChannel(this)

        // 2. Gestión de permisos según versión
        checkAndRequestPermissions()

        // 2. Inicialización de Firebase en segundo plano
        CoroutineScope(Dispatchers.IO).launch {
            try {
                FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        val token = task.result
                        Log.d("Novu", "Token de Firebase obtenido: $token")
                    } else {
                        Log.e("Novu", "Error obteniendo token", task.exception)
                    }
                }
            } catch (e: Exception) {
                Log.e("Novu", "Fallo al inicializar FirebaseMessaging: ${e.message}")
            }
        }

        // 3. Configuración de WorkManager
        setupWorkManager()

        setContent {
            ControlHTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation()
                }
            }
        }
    }

    /**
     * ✅ Lógica de WorkManager centralizada y robusta.
     */
    private fun setupWorkManager() {
        val workManager = WorkManager.getInstance(this)

        // Tarea Única Inicial: Se ejecuta de inmediato para leer la hora del user y auto-programarse
        val initialRequest = OneTimeWorkRequestBuilder<NotificationWorker>()
            .addTag("DailyCheck")
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        workManager.enqueueUniqueWork(
            "DailyCheck",
            ExistingWorkPolicy.REPLACE, // Usamos REPLACE para asegurar que se ejecute una vez al abrir la app
            initialRequest
        )

        Log.d("MainActivity", "WorkManager disparado (REPLACE): DailyCheck")
    }

    private fun checkAndRequestPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

// --- Funciones de utilidad para Notificaciones (Fuera de la clase) ---

//fun createNotificationChannel(context: Context) {
//    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
//        val importance = NotificationManager.IMPORTANCE_HIGH
//        val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
//            description = "Canal para recordatorios de apagado de equipos"
//        }
//        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
//        manager.createNotificationChannel(channel)
//    }
//}
//
//fun createNotification(context: Context) {
//    if (!areNotificationsEnabled(context)) return
//
//    val resultIntent = Intent(context.applicationContext, MainActivity::class.java)
//    val resultPendingIntent = TaskStackBuilder.create(context.applicationContext).run {
//        addNextIntentWithParentStack(resultIntent)
//        getPendingIntent(0, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
//    }
//
//    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
//        .setSmallIcon(R.drawable.logo)
//        .setContentTitle("ControlH: Recordatorio")
//        .setContentText("Tu equipo sigue encendido. Por favor, apágalo al terminar.")
//        .setPriority(NotificationCompat.PRIORITY_HIGH)
//        .setContentIntent(resultPendingIntent)
//        .setAutoCancel(true)
//        .build()
//
//    val notificationManager = NotificationManagerCompat.from(context)
//    try {
//        notificationManager.notify(NOTIFICATION_ID, notification)
//    } catch (e: SecurityException) {
//        Log.e("NotificationUtils", "Error al mostrar notificación", e)
//    }
//}
//
//fun areNotificationsEnabled(context: Context): Boolean {
//    return NotificationManagerCompat.from(context).areNotificationsEnabled()
//}

// --- Componibles ---

//private fun vincularTokenDirecto(fcmToken: String) {
//    val retrofit = Retrofit.Builder()
//        .baseUrl("http://144.91.120.73:3000/v1/")
//        .addConverterFactory(GsonConverterFactory.create())
//        .build()
//
//    val apiService = retrofit.create(NovuApiService::class.java)
//
//    CoroutineScope(Dispatchers.IO).launch {
//        try {
//            // Limpiamos el token por si acaso viene con el prefijo del log
//            val cleanToken = fcmToken.replace("Token de Firebase obtenido: ", "").trim()
//
//            // La estructura exacta que funcionó en tu CURL exitoso:
//            val jsonParams = org.json.JSONObject().apply {
//                put("providerId", "fcm")
//                put("integrationIdentifier", "fcm")
//                put("credentials", org.json.JSONObject().apply {
//                    put("deviceTokens", org.json.JSONArray().put(cleanToken))
//                })
//            }
//
//            val requestBody = okhttp3.RequestBody.create(
//                "application/json; charset=utf-8".toMediaTypeOrNull(),
//                jsonParams.toString()
//            )
//
//            val response = apiService.updateSubscriberCredentials(
//                apiKey = "ApiKey 268e6b6344428ad14bf9adf70ce434aa",
//                subscriberId = "victor.hernandez@bim6d.es",
//                request = requestBody
//            )
//
//            if (response.isSuccessful) {
//                Log.d("Novu", "✅ ¡CONECTADO! El token se vinculó correctamente.")
//            } else {
//                Log.e("Novu", "❌ Error: ${response.errorBody()?.string()}")
//            }
//        } catch (e: Exception) {
//            Log.e("Novu", "❌ Error de red: ${e.message}")
//        }
//    }
//}

//@Composable
//fun NotificationStatusScreen(context: Context) {
//    var isEnabled by remember { mutableStateOf(areNotificationsEnabled(context)) }
//
//    Column(
//        modifier = Modifier.fillMaxSize().padding(16.dp),
//        verticalArrangement = Arrangement.Center
//    ) {
//        if (!isEnabled) {
//            Text("Las notificaciones están desactivadas. Actívalas para recibir alertas.")
//            Button(onClick = {
//                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
//                    data = Uri.fromParts("package", context.packageName, null)
//                }
//                context.startActivity(intent)
//            }) {
//                Text("Ir a Ajustes")
//            }
//        } else {
//            Text("Alertas diarias activadas correctamente.")
//        }
//    }
//}