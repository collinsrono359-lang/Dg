package com.chatworld.app.services

import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.chatworld.app.ChatWorldApplication
import com.chatworld.app.R
import com.chatworld.app.data.repository.UserRepository
import com.chatworld.app.utils.PreferencesManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import javax.inject.Inject

@AndroidEntryPoint
class PresenceService : Service() {
    @Inject lateinit var userRepo: UserRepository
    @Inject lateinit var prefs: PreferencesManager

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onCreate() {
        super.onCreate()
        startForeground(1, buildNotification())
        setOnline(true)
    }

    override fun onDestroy() {
        super.onDestroy()
        setOnline(false)
        scope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun setOnline(online: Boolean) {
        val uid = prefs.currentUserId.ifBlank { return }
        scope.launch { userRepo.updatePresence(uid, online) }
    }

    private fun buildNotification() = NotificationCompat.Builder(this, ChatWorldApplication.CHANNEL_SERVICE)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle("ChatWorld")
        .setContentText("Connected")
        .setPriority(NotificationCompat.PRIORITY_MIN)
        .setOngoing(true)
        .build()
}
