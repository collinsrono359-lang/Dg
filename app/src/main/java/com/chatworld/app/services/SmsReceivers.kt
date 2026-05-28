package com.chatworld.app.services

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.chatworld.app.data.models.*
import com.chatworld.app.data.repository.MessageRepository
import com.chatworld.app.utils.BlockingManager
import com.chatworld.app.utils.NotificationHelper
import com.chatworld.app.utils.PreferencesManager
import com.chatworld.app.utils.SmartContentDetector
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@AndroidEntryPoint
class SmsReceiver : BroadcastReceiver() {

    @Inject lateinit var notifHelper: NotificationHelper
    @Inject lateinit var detector: SmartContentDetector
    @Inject lateinit var msgRepo: MessageRepository
    @Inject lateinit var prefs: PreferencesManager
    @Inject lateinit var blockingManager: BlockingManager

    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return

        val grouped = mutableMapOf<String, StringBuilder>()
        messages.forEach { sms ->
            grouped.getOrPut(sms.displayOriginatingAddress) { StringBuilder() }
                .append(sms.displayMessageBody)
        }

        grouped.forEach { (sender, body) ->
            // Device-level block check: drop SMS from blocked numbers
            if (blockingManager.isPhoneBlocked(sender)) return@forEach

            val text = body.toString()
            val detected = detector.detect(text)
            val msgType = detector.getMessageType(text)
            val msg = Message(
                id = UUID.randomUUID().toString(),
                conversationId = sender.normalise(),
                senderId = sender,
                receiverId = prefs.currentUserId.ifBlank { "me" },
                content = text,
                type = msgType,
                status = MessageStatus.READ,
                channel = MessageChannel.SMS,
                detectedItems = detected,
                timestamp = System.currentTimeMillis()
            )
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { msgRepo.saveLocalMessage(msg) }
                runCatching {
                    notifHelper.showMessageNotification(
                        convId = sender.normalise(),
                        senderName = sender,
                        senderAvatar = null,
                        messageText = text,
                        channel = MessageChannel.SMS
                    )
                }
            }
        }
    }

    private fun String.normalise() = replace("[^0-9+]".toRegex(), "")
}

@AndroidEntryPoint
class SmsSentReceiver : BroadcastReceiver() {
    @Inject lateinit var msgRepo: MessageRepository
    override fun onReceive(ctx: Context, intent: Intent) {
        val msgId = intent.getStringExtra("msgId") ?: return
        val status = if (resultCode == Activity.RESULT_OK) MessageStatus.SENT else MessageStatus.FAILED
        CoroutineScope(Dispatchers.IO).launch { runCatching { msgRepo.updateStatus(msgId, status) } }
    }
}

@AndroidEntryPoint
class SmsDeliveredReceiver : BroadcastReceiver() {
    @Inject lateinit var msgRepo: MessageRepository
    override fun onReceive(ctx: Context, intent: Intent) {
        val msgId = intent.getStringExtra("msgId") ?: return
        CoroutineScope(Dispatchers.IO).launch { runCatching { msgRepo.updateStatus(msgId, MessageStatus.DELIVERED) } }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            runCatching { ctx.startService(Intent(ctx, PresenceService::class.java)) }
        }
    }
}

@AndroidEntryPoint
class NotificationActionReceiver : BroadcastReceiver() {
    @Inject lateinit var msgRepo: MessageRepository
    @Inject lateinit var notifHelper: NotificationHelper
    @Inject lateinit var prefs: PreferencesManager

    override fun onReceive(ctx: Context, intent: Intent) {
        val convId = intent.getStringExtra(NotificationHelper.EXTRA_CONVERSATION_ID) ?: return
        when (intent.action) {
            "com.chatworld.app.REPLY_ACTION" -> {
                val input = androidx.core.app.RemoteInput.getResultsFromIntent(intent)
                val reply = input?.getCharSequence(NotificationHelper.REMOTE_INPUT_KEY)?.toString() ?: return
                val channel = try {
                    MessageChannel.valueOf(intent.getStringExtra(NotificationHelper.EXTRA_CHANNEL) ?: "INTERNET")
                } catch (_: Exception) { MessageChannel.INTERNET }
                val msg = Message(
                    id = UUID.randomUUID().toString(),
                    conversationId = convId,
                    senderId = prefs.currentUserId,
                    content = reply,
                    channel = channel,
                    status = MessageStatus.QUEUED,
                    timestamp = System.currentTimeMillis()
                )
                CoroutineScope(Dispatchers.IO).launch {
                    runCatching {
                        if (channel == MessageChannel.INTERNET) msgRepo.sendInternetMessage(msg)
                        else msgRepo.saveLocalMessage(msg)
                        notifHelper.cancelNotification(convId)
                    }
                }
            }
            "com.chatworld.app.MARK_READ_ACTION" -> {
                CoroutineScope(Dispatchers.IO).launch {
                    runCatching {
                        msgRepo.markAllRead(convId, prefs.currentUserId)
                        notifHelper.cancelNotification(convId)
                    }
                }
            }
        }
    }
}
