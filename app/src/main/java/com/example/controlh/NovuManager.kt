package com.example.controlh

import android.util.Log
import com.example.controlh.BuildConfig
import com.example.controlh.service.NovuApiService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object NovuManager {
    private val NOVU_API_KEY = BuildConfig.NOVU_API_KEY

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl("http://4.245.229.134:3000/v1/")
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    private val apiService = retrofit.create(NovuApiService::class.java)

    fun vincularDispositivo(emailUsuario: String, fcmToken: String) {
        CoroutineScope(Dispatchers.IO).launch {
            val cleanToken = fcmToken.replace("Token de Firebase obtenido: ", "").trim()
            repeat(3) { attempt ->
                try {
                    val jsonParams = JSONObject().apply {
                        put("providerId", "fcm")
                        put("integrationIdentifier", "fcm")
                        put("credentials", JSONObject().apply {
                            put("deviceTokens", JSONArray().put(cleanToken))
                        })
                    }

                    val requestBody = jsonParams.toString()
                        .toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())

                    val response = apiService.updateSubscriberCredentials(
                        apiKey = NOVU_API_KEY,
                        subscriberId = emailUsuario,
                        request = requestBody
                    )

                    if (response.isSuccessful) {
                        Log.d("Novu", "✅ Vinculado con éxito al email: $emailUsuario")
                        TokenManager.saveNovuEmail(emailUsuario)
                        return@launch
                    } else {
                        Log.e("Novu", "❌ Error del servidor (${response.code()}): ${response.errorBody()?.string()}")
                    }
                } catch (e: Exception) {
                    Log.e("Novu", "❌ Excepción vinculando Novu (intento ${attempt + 1}/3): ${e.message}")
                }
                if (attempt < 2) delay(5_000L)
            }
        }
    }

    fun enviarNotificacion(emailUsuario: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Estructura para disparar un evento en Novu
                val jsonParams = JSONObject().apply {
                    put("name", "horas-notification") // Asegúrate de que este nombre coincida con tu Workflow ID en Novu
                    put("to", JSONObject().apply {
                        put("subscriberId", emailUsuario)
                    })
                    put("payload", JSONObject().apply {
                        put("mensaje", "Tu equipo sigue encendido. Por favor, apágalo al terminar.")
                    })
                }

                val requestBody = jsonParams.toString()
                    .toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())

                val response = apiService.triggerEvent(
                    apiKey = NOVU_API_KEY,
                    request = requestBody
                )

                if (response.isSuccessful) {
                    Log.d("Novu", "✅ Notificación de apagado enviada con éxito a: $emailUsuario")
                } else {
                    Log.e("Novu", "❌ Error al disparar notificación (${response.code()}): ${response.errorBody()?.string()}")
                }
            } catch (e: Exception) {
                Log.e("Novu", "❌ Excepción enviando notificación Novu: ${e.message}")
            }
        }
    }
}