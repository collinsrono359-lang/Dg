package com.chatworld.app.utils

import android.app.*
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import com.chatworld.app.ChatWorldApplication
import com.chatworld.app.R
import com.chatworld.app.data.models.MessageChannel
import com.chatworld.app.services.NotificationActionReceiver
import com.chatworld.app.ui.chat.ChatActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationHelper @Inject constructor(@ApplicationContext private val ctx: Context) {

    companion object {
        const val REMOTE_INPUT_KEY = "quick_reply_input"
        const val EXTRA_CONVERSATION_ID = "conv_id"
        const val EXTRA_SENDER_NAME = "sender_name"
        const val EXTRA_CHANNEL = "channel"
        private val messageStore = mutableMapOf<String, MutableList<Pair<String, String>>>()
    }

    fun showMessageNotification(
        convId: String,
        senderName: String,
        senderAvatar: String?,
        messageText: String,
        channel: MessageChannel
    ) {
        val channelId = if (channel == MessageChannel.SMS)
            ChatWorldApplication.CHANNEL_SMS else ChatWorldApplication.CHANNEL_INTERNET
        val notifId = convId.hashCode()

        // Accumulate for messaging style
        messageStore.getOrPut(convId) { mutableListOf() }
            .add(senderName to messageText)

        val openIntent = Intent(ctx, ChatActivity::class.java).apply {
            putExtra("conversationId", convId)
            putExtra("contactName", senderName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(ctx, notifId, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val replyInput = RemoteInput.Builder(REMOTE_INPUT_KEY).setLabel("Reply…").build()
        val replyIntent = Intent(ctx, NotificationActionReceiver::class.java).apply {
            action = "com.chatworld.app.REPLY_ACTION"
            putExtra(EXTRA_CONVERSATION_ID, convId)
            putExtra(EXTRA_SENDER_NAME, senderName)
            putExtra(EXTRA_CHANNEL, channel.name)
        }
        val replyPi = PendingIntent.getBroadcast(ctx, notifId + 1, replyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
        val replyAction = NotificationCompat.Action.Builder(R.drawable.ic_send, "Reply", replyPi)
            .addRemoteInput(replyInput).setAllowGeneratedReplies(true).build()

        val markReadIntent = Intent(ctx, NotificationActionReceiver::class.java).apply {
            action = "com.chatworld.app.MARK_READ_ACTION"
            putExtra(EXTRA_CONVERSATION_ID, convId)
        }
        val markReadPi = PendingIntent.getBroadcast(ctx, notifId + 2, markReadIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val me = Person.Builder().setName("You").build()
        val sender = Person.Builder().setName(senderName).build()
        val msgStyle = NotificationCompat.MessagingStyle(me)
            .setConversationTitle(if (channel == MessageChannel.SMS) "SMS · $senderName" else senderName)
        messageStore[convId]?.forEach { (name, body) ->
            msgStyle.addMessage(body, System.currentTimeMillis(),
                if (name == "You") me else Person.Builder().setName(name).build())
        }

        val simBadge = if (channel == MessageChannel.SMS) "SIM • " else "• "
        val notif = NotificationCompat.Builder(ctx, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setStyle(msgStyle)
            .setContentIntent(openPi)
            .addAction(replyAction)
            .addAction(R.drawable.ic_check, "Mark Read", markReadPi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setSubText(simBadge + channelId)
            .build()

        try {
            NotificationManagerCompat.from(ctx).notify(notifId, notif)
        } catch (_: SecurityException) {}
    }

    fun showCallNotification(convId: String, callerName: String, isVideo: Boolean) {
        val notifId = ("call_$convId").hashCode()
        val icon = if (isVideo) R.drawable.ic_video_call else R.drawable.ic_call
        val notif = NotificationCompat.Builder(ctx, ChatWorldApplication.CHANNEL_CALLS)
            .setSmallIcon(icon)
            .setContentTitle("Incoming ${if (isVideo) "Video" else "Voice"} Call")
            .setContentText(callerName)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setAutoCancel(true)
            .setOngoing(true)
            .build()
        try { NotificationManagerCompat.from(ctx).notify(notifId, notif) } catch (_: SecurityException) {}
    }

    fun cancelNotification(convId: String) {
        messageStore.remove(convId)
        NotificationManagerCompat.from(ctx).cancel(convId.hashCode())
    }

    fun cancelAll() = NotificationManagerCompat.from(ctx).cancelAll()
}
