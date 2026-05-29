package com.chatworld.app.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import com.chatworld.app.ui.calls.IncomingCallActivity
import com.chatworld.app.utils.PreferencesManager
import com.chatworld.app.utils.BlockingManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Intercepts incoming phone calls and shows IncomingCallActivity UI overlay.
 * Also blocks calls from numbers on the block list (if we are the default dialer).
 */
@AndroidEntryPoint
class PhoneStateReceiver : BroadcastReceiver() {

    @Inject lateinit var blockingManager: BlockingManager
    @Inject lateinit var prefs: PreferencesManager

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        if (state != TelephonyManager.EXTRA_STATE_RINGING) return

        val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER) ?: ""

        // Check block list
        if (incomingNumber.isNotBlank() && blockingManager.isPhoneBlocked(incomingNumber)) {
            // Number is blocked - do not show incoming call UI
            return
        }

        // Show incoming call UI
        context.startActivity(Intent(context, IncomingCallActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("callerName", incomingNumber.ifBlank { "Unknown" })
            putExtra("callerPhone", incomingNumber)
            putExtra("simName", "SIM 1")
            putExtra("simSlot", 0)
        })
    }
}
