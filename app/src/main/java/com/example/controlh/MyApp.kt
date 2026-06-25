package com.example.controlh

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.controlh.data.User

import com.google.firebase.Firebase
import com.google.firebase.messaging.messaging

class   MyApp : Application() {

    //variable global para saber el estado de la pc....
    companion object{
        const val NOTIFICATION_CHANNEL_ID = "notification_fcm"
        lateinit var currentUser: User
            private set

        // Move the functions into the companion object to access the static variable
        fun updateCurrentUser(user: User){
            currentUser = user
        }

        fun getSafeCurrentUser(): User? {
            // The `this` keyword inside a companion object refers to the companion object itself
            // This allows us to correctly access and check the `lateinit var`
            return if (this::currentUser.isInitialized) currentUser else null
        }
    }
    override fun onCreate() {
        super.onCreate()
        TokenManager.init(this)
        Firebase.messaging.token.addOnCompleteListener {
            if (!it.isSuccessful){
                println("El token no sirve")
                return@addOnCompleteListener
            }
            val token = it.result
            println("el token es> $token")
        }
        createNotificationChannel()
    }

    private fun createNotificationChannel(){
        // Corrected the reference from VERSION_INT to VERSION.SDK_INT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O){
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "Notificationes de FCM",
                NotificationManager.IMPORTANCE_HIGH
            )
            channel.description = "Estas notificaciones van a ser revicividas desde FCM"
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }
}
