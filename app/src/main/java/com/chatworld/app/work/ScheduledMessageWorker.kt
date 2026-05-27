package com.chatworld.app.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.*
import com.chatworld.app.data.models.*
import com.chatworld.app.data.repository.MessageRepository
import com.chatworld.app.data.repository.ScheduledRepository
import com.chatworld.app.utils.PreferencesManager
import com.chatworld.app.utils.SimCardDetector
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.UUID
import java.util.concurrent.TimeUnit

@HiltWorker
class ScheduledMessageWorker @AssistedInject constructor(
    @Assisted ctx: Context,
    @Assisted params: WorkerParameters,
    private val scheduledRepo: ScheduledRepository,
    private val msgRepo: MessageRepository,
    private val simDetector: SimCardDetector,
    private val prefs: PreferencesManager
) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val due = scheduledRepo.getDue(System.currentTimeMillis())
        due.forEach { scheduled ->
            val msg = Message(
                id = UUID.randomUUID().toString(),
                conversationId = scheduled.conversationId,
                senderId = prefs.currentUserId,
                content = scheduled.content,
                channel = scheduled.channel,
                simSlot = scheduled.simSlot,
                status = MessageStatus.QUEUED,
                timestamp = System.currentTimeMillis(),
                isScheduled = true,
                scheduledAt = scheduled.scheduledAt
            )
            if (scheduled.channel == MessageChannel.INTERNET) {
                msgRepo.sendInternetMessage(msg)
            } else {
                msgRepo.saveLocalMessage(msg)
                val sim = simDetector.getSimBySlot(scheduled.simSlot)
                if (sim != null) {
                    // SMS sending handled by SIM
                }
            }
            scheduledRepo.markSent(scheduled.id)
        }
        scheduleNext()
        return Result.success()
    }

    private fun scheduleNext() {
        val req = PeriodicWorkRequestBuilder<ScheduledMessageWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(applicationContext)
            .enqueueUniquePeriodicWork("scheduled_check", ExistingPeriodicWorkPolicy.KEEP, req)
    }
}
