package com.chatworld.app.utils

import android.annotation.SuppressLint
import android.content.Context
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import com.chatworld.app.data.models.SimCard
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SimCardDetector @Inject constructor(@ApplicationContext private val ctx: Context) {

    @SuppressLint("MissingPermission")
    fun getSimCards(): List<SimCard> {
        return try {
            val sm = ctx.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as SubscriptionManager
            val subs = sm.activeSubscriptionInfoList ?: return emptyList()
            subs.mapIndexed { i, sub ->
                SimCard(
                    slotIndex = sub.simSlotIndex,
                    subscriptionId = sub.subscriptionId,
                    carrierName = sub.carrierName?.toString() ?: "SIM ${i + 1}",
                    phoneNumber = sub.number ?: "",
                    iccId = sub.iccId ?: "",
                    isDefault = sub.subscriptionId == SubscriptionManager.getDefaultSmsSubscriptionId(),
                    isActive = true
                )
            }
        } catch (e: Exception) { emptyList() }
    }

    fun hasMultipleSims(): Boolean = getSimCards().size > 1
    fun getSimCount(): Int = getSimCards().size
    fun getDefaultSim(): SimCard? = getSimCards().find { it.isDefault } ?: getSimCards().firstOrNull()
    fun getSimBySlot(slot: Int): SimCard? = getSimCards().find { it.slotIndex == slot }

    @SuppressLint("MissingPermission")
    fun sendSms(
        phoneNumber: String,
        message: String,
        subscriptionId: Int,
        sentIntent: android.app.PendingIntent?,
        deliveredIntent: android.app.PendingIntent?
    ) {
        val smsManager = if (subscriptionId != -1 && android.os.Build.VERSION.SDK_INT >= 22) {
            SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }

        val parts = smsManager.divideMessage(message)
        if (parts.size == 1) {
            smsManager.sendTextMessage(phoneNumber, null, message, sentIntent, deliveredIntent)
        } else {
            val sentIntents = ArrayList<android.app.PendingIntent?>().apply { repeat(parts.size) { add(sentIntent) } }
            val deliveredIntents = ArrayList<android.app.PendingIntent?>().apply { repeat(parts.size) { add(deliveredIntent) } }
            smsManager.sendMultipartTextMessage(phoneNumber, null, parts, sentIntents, deliveredIntents)
        }
    }

    @SuppressLint("MissingPermission")
    fun makeCall(phoneNumber: String, subscriptionId: Int): android.content.Intent {
        return if (subscriptionId != -1 && hasMultipleSims()) {
            android.content.Intent(android.content.Intent.ACTION_CALL).apply {
                data = android.net.Uri.parse("tel:$phoneNumber")
                putExtra("android.telecom.extra.PHONE_ACCOUNT_HANDLE",
                    android.telecom.PhoneAccountHandle(
                        android.content.ComponentName(ctx, "com.android.phone.SipCallService"),
                        subscriptionId.toString()
                    ))
            }
        } else {
            android.content.Intent(android.content.Intent.ACTION_CALL).apply {
                data = android.net.Uri.parse("tel:$phoneNumber")
            }
        }
    }
}
