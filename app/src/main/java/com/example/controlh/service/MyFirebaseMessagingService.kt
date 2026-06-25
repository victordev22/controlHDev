package com.example.controlh.service // Asegúrate de que el paquete sea el tuyo

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import androidx.core.app.NotificationCompat

import android.app.NotificationChannel

import android.app.NotificationManager
import android.content.Context

import android.os.Build

import com.example.controlh.R

class MyFirebaseMessagingService : FirebaseMessagingService() {

    // AQUÍ VA EL CÓDIGO
    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        // 1. Extraer el título y el cuerpo
        // Primero intentamos de la notificación visual de Firebase
        var title = remoteMessage.notification?.title
        var body = remoteMessage.notification?.body

        // Si vienen como datos (Data Payload) desde Novu, los extraemos del mapa
        if (remoteMessage.data.isNotEmpty()) {
            if (title == null) title = "Alerta de Control H"
            if (body == null) {
                // Aquí usamos la variable que configuramos en Novu
                val pcName = remoteMessage.data["computerName"] ?: "PC Desconocida"
                body = "La computadora $pcName sigue encendida fuera de horario."
            }
        }

        // 2. Mostrar la notificación en la pantalla
        if (title != null && body != null) {
            enviarNotificacionVisual(title, body)
        }
    }

    private fun enviarNotificacionVisual(title: String, messageBody: String) {
        val channelId = "control_h_alerts"
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // 3. Crear el Canal de Notificación (Solo para Android 8.0+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Alertas de Equipos",
                NotificationManager.IMPORTANCE_HIGH // Esto hace que "salte" en pantalla
            ).apply {
                description = "Canal para alertas de computadoras encendidas"
                enableLights(true)
                lightColor = android.graphics.Color.RED
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        // 4. Construir la notificación
        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.logo) // Icono del sistema por defecto
            .setContentTitle(title)
            .setContentText(messageBody)
            .setPriority(NotificationCompat.PRIORITY_HIGH) // Prioridad alta para que aparezca arriba
            .setAutoCancel(true) // Se borra al tocarla
            .setVibrate(longArrayOf(1000, 1000, 1000))

        // 5. Disparar
        notificationManager.notify(System.currentTimeMillis().toInt(), builder.build())
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("Novu", "Nuevo token generado: $token")
        val email = com.example.controlh.TokenManager.getNovuEmail()
        if (!email.isNullOrBlank()) {
            com.example.controlh.NovuManager.vincularDispositivo(email, token)
        }
    }
}