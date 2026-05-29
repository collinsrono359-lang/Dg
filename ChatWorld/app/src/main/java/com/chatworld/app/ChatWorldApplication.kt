package com.chatworld.app

import android.app.*
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.FirebaseApp
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class ChatWorldApplication : Application() {

    companion object {
        const val CHANNEL_INTERNET = "channel_internet"
        const val CHANNEL_SMS      = "channel_sms"
        const val CHANNEL_CALLS    = "channel_calls"
        const val CHANNEL_SERVICE  = "channel_service"
    }

    override fun onCreate() {
        super.onCreate()
        // Firebase kept only for FCM push notifications
        runCatching { FirebaseApp.initializeApp(this) }
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channels = listOf(
            NotificationChannel(CHANNEL_INTERNET, "Internet Messages",
                NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Messages sent/received via internet"
                enableVibration(true)
                setShowBadge(true)
            },
            NotificationChannel(CHANNEL_SMS, "SMS Messages",
                NotificationManager.IMPORTANCE_HIGH).apply {
                description = "SMS messages from SIM cards"
                enableVibration(true)
                setShowBadge(true)
            },
            NotificationChannel(CHANNEL_CALLS, "Calls",
                NotificationManager.IMPORTANCE_MAX).apply {
                description = "Incoming voice/video calls"
            },
            NotificationChannel(CHANNEL_SERVICE, "Background Service",
                NotificationManager.IMPORTANCE_MIN).apply {
                description = "Keep-alive service for presence"
                setShowBadge(false)
            }
        )
        NotificationManagerCompat.from(this).createNotificationChannels(channels)
    }
}
