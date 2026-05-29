package com.chatworld.app.services

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.chatworld.app.data.models.MessageChannel
import com.chatworld.app.data.repository.UserRepository
import com.chatworld.app.utils.NotificationHelper
import com.chatworld.app.utils.PreferencesManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MessengerFirebaseMessagingService : FirebaseMessagingService() {

    @Inject lateinit var notifHelper: NotificationHelper
    @Inject lateinit var prefs: PreferencesManager
    @Inject lateinit var userRepo: UserRepository

    override fun onMessageReceived(msg: RemoteMessage) {
        super.onMessageReceived(msg)
        if (!prefs.notificationsEnabled) return
        val data = msg.data
        val convId      = data["conversationId"] ?: return
        val senderName  = data["senderName"] ?: msg.notification?.title ?: "Unknown"
        val body        = data["body"] ?: msg.notification?.body ?: ""
        val avatar      = data["senderAvatar"]
        val channelStr  = data["channel"] ?: "INTERNET"
        val channel     = try { MessageChannel.valueOf(channelStr) } catch (_: Exception) { MessageChannel.INTERNET }
        notifHelper.showMessageNotification(convId, senderName, avatar, body, channel)
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = prefs.currentUserId.ifBlank { return }
        CoroutineScope(Dispatchers.IO).launch { userRepo.updateFcmToken(uid, token) }
    }
}
