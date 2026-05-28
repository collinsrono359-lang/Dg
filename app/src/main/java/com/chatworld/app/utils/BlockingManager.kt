package com.chatworld.app.utils

import android.content.Context
import android.os.Build
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import android.util.Log
import com.chatworld.app.data.repository.UserRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "BlockingManager"
private const val PREF_BLOCKED = "blocked_numbers"

/**
 * Manages blocking at two levels:
 * 1. App-level: blocks in Supabase (no internet messages from blocked user)
 * 2. Device-level: stores blocked phone numbers in SharedPreferences;
 *    SmsReceiver checks this list to drop incoming SMS from blocked numbers.
 *    (True device call blocking via BlockedNumbersProvider requires MANAGE_BLOCKED_NUMBERS permission
 *     which is only granted to the default dialer/SMS app.)
 */
@Singleton
class BlockingManager @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val userRepo: UserRepository,
    private val prefs: PreferencesManager
) {
    private val sharedPrefs = ctx.getSharedPreferences("chatworld_blocks", Context.MODE_PRIVATE)

    // ── App-level blocking (Supabase) ─────────────────────────────────────────

    suspend fun blockUser(targetUid: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            userRepo.blockUser(prefs.currentUserId, targetUid)
        }.onFailure { Log.e(TAG, "blockUser failed: ${it.message}") }
    }

    suspend fun unblockUser(targetUid: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            userRepo.unblockUser(prefs.currentUserId, targetUid)
        }.onFailure { Log.e(TAG, "unblockUser failed: ${it.message}") }
    }

    // ── Device-level blocking (phone numbers for SMS/calls) ───────────────────

    fun blockPhoneNumber(phone: String) {
        val current = getBlockedNumbers().toMutableSet()
        current.add(normalizePhone(phone))
        sharedPrefs.edit().putStringSet(PREF_BLOCKED, current).apply()
        Log.d(TAG, "Blocked phone: ${phone.take(4)}****")
    }

    fun unblockPhoneNumber(phone: String) {
        val current = getBlockedNumbers().toMutableSet()
        current.remove(normalizePhone(phone))
        sharedPrefs.edit().putStringSet(PREF_BLOCKED, current).apply()
    }

    fun isPhoneBlocked(phone: String): Boolean {
        return normalizePhone(phone) in getBlockedNumbers()
    }

    fun getBlockedNumbers(): Set<String> {
        return sharedPrefs.getStringSet(PREF_BLOCKED, emptySet()) ?: emptySet()
    }

    // ── System-level call blocking (default dialer only) ─────────────────────

    fun canBlockCalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val tm = ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            runCatching { tm.defaultDialerPackage == ctx.packageName }.getOrDefault(false)
        } else false
    }

    private fun normalizePhone(raw: String): String {
        val digits = raw.replace("[^0-9+]".toRegex(), "")
        return digits.takeLast(10) // normalize to last 10 digits for comparison
    }
}
