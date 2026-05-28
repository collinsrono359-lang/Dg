package com.chatworld.app.utils

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreferencesManager @Inject constructor(@ApplicationContext ctx: Context) {

    private val prefs: SharedPreferences = ctx.getSharedPreferences("chatworld_prefs", Context.MODE_PRIVATE)

    // ── Auth / Session ────────────────────────────────────────────────────────
    var currentUserId: String
        get() = prefs.getString("current_user_id", "") ?: ""
        set(v) = prefs.edit().putString("current_user_id", v).apply()

    var currentUserPhone: String
        get() = prefs.getString("current_user_phone", "") ?: ""
        set(v) = prefs.edit().putString("current_user_phone", v).apply()

    var currentUserName: String
        get() = prefs.getString("current_user_name", "") ?: ""
        set(v) = prefs.edit().putString("current_user_name", v).apply()

    var currentUserPhoto: String
        get() = prefs.getString("current_user_photo", "") ?: ""
        set(v) = prefs.edit().putString("current_user_photo", v).apply()

    var isLoggedIn: Boolean
        get() = prefs.getBoolean("is_logged_in", false)
        set(v) = prefs.edit().putBoolean("is_logged_in", v).apply()

    var isGuest: Boolean
        get() = prefs.getBoolean("is_guest", false)
        set(v) = prefs.edit().putBoolean("is_guest", v).apply()

    var onboardingDone: Boolean
        get() = prefs.getBoolean("onboarding_done", false)
        set(v) = prefs.edit().putBoolean("onboarding_done", v).apply()

    // ── Pending sign-up (local storage before email verification) ─────────────
    var pendingSignupEmail: String
        get() = prefs.getString("pending_signup_email", "") ?: ""
        set(v) = prefs.edit().putString("pending_signup_email", v).apply()

    var pendingSignupPassword: String
        get() = prefs.getString("pending_signup_pass", "") ?: ""
        set(v) = prefs.edit().putString("pending_signup_pass", v).apply()

    // ── OTP rate limiting ─────────────────────────────────────────────────────
    var otpWindowStart: Long
        get() = prefs.getLong("otp_window_start", 0L)
        set(v) = prefs.edit().putLong("otp_window_start", v).apply()

    var otpSendCount: Int
        get() = prefs.getInt("otp_send_count", 0)
        set(v) = prefs.edit().putInt("otp_send_count", v).apply()

    // ── Messaging ─────────────────────────────────────────────────────────────
    var defaultMessageChannel: String
        get() = prefs.getString("default_channel", "INTERNET") ?: "INTERNET"
        set(v) = prefs.edit().putString("default_channel", v).apply()

    var defaultSimSlot: Int
        get() = prefs.getInt("default_sim_slot", 0)
        set(v) = prefs.edit().putInt("default_sim_slot", v).apply()

    var enterToSend: Boolean
        get() = prefs.getBoolean("enter_to_send", false)
        set(v) = prefs.edit().putBoolean("enter_to_send", v).apply()

    // ── Notifications ─────────────────────────────────────────────────────────
    var notificationsEnabled: Boolean
        get() = prefs.getBoolean("notifications_enabled", true)
        set(v) = prefs.edit().putBoolean("notifications_enabled", v).apply()

    var notificationSound: Boolean
        get() = prefs.getBoolean("notif_sound", true)
        set(v) = prefs.edit().putBoolean("notif_sound", v).apply()

    var vibration: Boolean
        get() = prefs.getBoolean("vibration", true)
        set(v) = prefs.edit().putBoolean("vibration", v).apply()

    // ── Privacy ───────────────────────────────────────────────────────────────
    var readReceipts: Boolean
        get() = prefs.getBoolean("read_receipts", true)
        set(v) = prefs.edit().putBoolean("read_receipts", v).apply()

    var showOnlineStatus: Boolean
        get() = prefs.getBoolean("show_online", true)
        set(v) = prefs.edit().putBoolean("show_online", v).apply()

    var showLastSeen: Boolean
        get() = prefs.getBoolean("show_last_seen", true)
        set(v) = prefs.edit().putBoolean("show_last_seen", v).apply()

    var appLockEnabled: Boolean
        get() = prefs.getBoolean("app_lock", false)
        set(v) = prefs.edit().putBoolean("app_lock", v).apply()

    var appLockPin: String
        get() = prefs.getString("app_lock_pin", "") ?: ""
        set(v) = prefs.edit().putString("app_lock_pin", v).apply()

    // ── Appearance ────────────────────────────────────────────────────────────
    var darkMode: Boolean
        get() = prefs.getBoolean("dark_mode", true)
        set(v) = prefs.edit().putBoolean("dark_mode", v).apply()

    var fontSize: Int
        get() = prefs.getInt("font_size", 14)
        set(v) = prefs.edit().putInt("font_size", v).apply()

    var wallpaper: String
        get() = prefs.getString("wallpaper", "") ?: ""
        set(v) = prefs.edit().putString("wallpaper", v).apply()

    // ── Storage / Data ────────────────────────────────────────────────────────
    var autoDownloadWifi: Boolean
        get() = prefs.getBoolean("auto_download_wifi", true)
        set(v) = prefs.edit().putBoolean("auto_download_wifi", v).apply()

    var autoDownloadMobile: Boolean
        get() = prefs.getBoolean("auto_download_mobile", false)
        set(v) = prefs.edit().putBoolean("auto_download_mobile", v).apply()

    var lastSyncTime: Long
        get() = prefs.getLong("last_sync", 0L)
        set(v) = prefs.edit().putLong("last_sync", v).apply()

    // ── Prompts shown ─────────────────────────────────────────────────────────
    var defaultSmsPromptShown: Boolean
        get() = prefs.getBoolean("default_sms_prompt_shown", false)
        set(v) = prefs.edit().putBoolean("default_sms_prompt_shown", v).apply()

    var contactSyncPromptShown: Boolean
        get() = prefs.getBoolean("contact_sync_prompt_shown", false)
        set(v) = prefs.edit().putBoolean("contact_sync_prompt_shown", v).apply()

    var smsImportPromptShown: Boolean
        get() = prefs.getBoolean("sms_import_prompt_shown", false)
        set(v) = prefs.edit().putBoolean("sms_import_prompt_shown", v).apply()

    fun clear() = prefs.edit().clear().apply()
}
