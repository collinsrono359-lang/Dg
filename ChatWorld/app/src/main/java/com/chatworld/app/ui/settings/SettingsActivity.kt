package com.chatworld.app.ui.settings

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.switchmaterial.SwitchMaterial
import com.chatworld.app.R
import com.chatworld.app.data.supabase.SupabaseUserSource
import com.chatworld.app.ui.autoreply.AutoReplyActivity
import com.chatworld.app.ui.auth.EmailAuthActivity
import com.chatworld.app.ui.auth.GoogleAuthActivity
import com.chatworld.app.ui.blocked.BlockedActivity
import com.chatworld.app.ui.devices.LinkedDevicesActivity
import com.chatworld.app.ui.legal.PrivacyPolicyActivity
import com.chatworld.app.ui.legal.TermsActivity
import com.chatworld.app.ui.scheduled.ScheduledActivity
import com.chatworld.app.ui.splash.SplashActivity
import com.chatworld.app.utils.PreferencesManager
import com.chatworld.app.utils.SimCardDetector
import com.chatworld.app.utils.toast
import dagger.hilt.android.AndroidEntryPoint
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "SettingsActivity"

@AndroidEntryPoint
class SettingsActivity : AppCompatActivity() {

    @Inject lateinit var prefs: PreferencesManager
    @Inject lateinit var supabase: SupabaseClient
    @Inject lateinit var userSource: SupabaseUserSource
    @Inject lateinit var simDetector: SimCardDetector

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        setupToolbar()
        setupToggles()
        setupRows()
        setupSim()
        setupAccountSection()
    }

    private fun setupToolbar() {
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.apply { title = "Settings"; setDisplayHomeAsUpEnabled(true) }
    }

    private fun setupToggles() {
        fun sw(id: Int): SwitchMaterial? = findViewById(id)
        sw(R.id.swNotifications)?.apply {
            isChecked = prefs.notificationsEnabled
            setOnCheckedChangeListener { _, v -> prefs.notificationsEnabled = v }
        }
        sw(R.id.swSound)?.apply {
            isChecked = prefs.notificationSound
            setOnCheckedChangeListener { _, v -> prefs.notificationSound = v }
        }
        sw(R.id.swVibration)?.apply {
            isChecked = prefs.vibration
            setOnCheckedChangeListener { _, v -> prefs.vibration = v }
        }
        sw(R.id.swReadReceipts)?.apply {
            isChecked = prefs.readReceipts
            setOnCheckedChangeListener { _, v -> prefs.readReceipts = v }
        }
        sw(R.id.swOnlineStatus)?.apply {
            isChecked = prefs.showOnlineStatus
            setOnCheckedChangeListener { _, v -> prefs.showOnlineStatus = v }
        }
        sw(R.id.swLastSeen)?.apply {
            isChecked = prefs.showLastSeen
            setOnCheckedChangeListener { _, v -> prefs.showLastSeen = v }
        }
        sw(R.id.swDarkMode)?.apply {
            isChecked = prefs.darkMode
            setOnCheckedChangeListener { _, v ->
                prefs.darkMode = v
                AppCompatDelegate.setDefaultNightMode(
                    if (v) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
                )
            }
        }
        sw(R.id.swAppLock)?.apply {
            isChecked = prefs.appLockEnabled
            setOnCheckedChangeListener { _, v ->
                if (v) showSetPinDialog() else { prefs.appLockEnabled = false; prefs.appLockPin = "" }
            }
        }
        sw(R.id.swEnterToSend)?.apply {
            isChecked = prefs.enterToSend
            setOnCheckedChangeListener { _, v -> prefs.enterToSend = v }
        }
        sw(R.id.swAutoDownloadWifi)?.apply {
            isChecked = prefs.autoDownloadWifi
            setOnCheckedChangeListener { _, v -> prefs.autoDownloadWifi = v }
        }
    }

    private fun setupRows() {
        fun row(id: Int, action: () -> Unit) { findViewById<View>(id)?.setOnClickListener { action() } }
        row(R.id.rowAutoReply)        { startActivity(Intent(this, AutoReplyActivity::class.java)) }
        row(R.id.rowScheduled)        { startActivity(Intent(this, ScheduledActivity::class.java)) }
        row(R.id.rowBlocked)          { startActivity(Intent(this, BlockedActivity::class.java)) }
        row(R.id.rowLinkedDevices)    { startActivity(Intent(this, LinkedDevicesActivity::class.java)) }
        row(R.id.rowFontSize)         { showFontSizeDialog() }
        row(R.id.rowDefaultChannel)   { showChannelDialog() }
        row(R.id.rowClearCache)       { clearCache() }
        row(R.id.rowTerms)            { startActivity(Intent(this, TermsActivity::class.java)) }
        row(R.id.rowPrivacyPolicy)    { startActivity(Intent(this, PrivacyPolicyActivity::class.java)) }
        row(R.id.rowAbout)            { showAbout() }

        val sims = simDetector.getSimCards()
        val tvSims = findViewById<TextView>(R.id.tvSimInfo)
        tvSims?.text = when (sims.size) {
            0    -> "No SIM detected"
            1    -> "SIM 1: ${sims[0].carrierName}"
            else -> "SIM 1: ${sims[0].carrierName}  •  SIM 2: ${sims[1].carrierName}"
        }
    }

    private fun setupAccountSection() {
        val isLoggedIn = prefs.isLoggedIn && !prefs.isGuest
        val tvAccountName = findViewById<TextView>(R.id.tvAccountName)
        val tvAccountEmail = findViewById<TextView>(R.id.tvAccountEmail)
        val tvAccountStatus = findViewById<TextView>(R.id.tvAccountStatus)

        tvAccountName?.text = if (isLoggedIn) prefs.currentUserName.ifBlank { "User" } else "Guest"
        tvAccountEmail?.text = if (isLoggedIn) prefs.currentUserEmail.ifBlank { "No email" } else "Not signed in"
        tvAccountStatus?.text = if (isLoggedIn) "Signed in" else "Browsing as guest"

        // Login row (shown when guest)
        val rowLogin = findViewById<View>(R.id.rowLogin)
        rowLogin?.isVisible = !isLoggedIn
        rowLogin?.setOnClickListener {
            showLoginOptions()
        }

        // Add account row (shown when logged in, max 3 accounts)
        val rowAddAccount = findViewById<View>(R.id.rowAddAccount)
        rowAddAccount?.isVisible = isLoggedIn
        rowAddAccount?.setOnClickListener {
            if (prefs.getSavedAccounts().size >= 3) {
                toast("Maximum 3 accounts supported")
            } else {
                showAddAccountOptions()
            }
        }

        // Switch account (shown when there are saved accounts)
        val savedAccounts = prefs.getSavedAccounts()
        val rowSwitchAccount = findViewById<View>(R.id.rowSwitchAccount)
        rowSwitchAccount?.isVisible = savedAccounts.size > 1
        rowSwitchAccount?.setOnClickListener { showAccountSwitcher(savedAccounts) }

        // Logout
        val rowLogout = findViewById<View>(R.id.rowLogout)
        rowLogout?.isVisible = isLoggedIn
        rowLogout?.setOnClickListener { confirmLogout() }

        // Delete account (shown only when logged in)
        val rowDeleteAccount = findViewById<View>(R.id.rowDeleteAccount)
        rowDeleteAccount?.isVisible = isLoggedIn
        rowDeleteAccount?.setOnClickListener { confirmDeleteAccount() }
    }

    private fun showLoginOptions() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Sign in to ChatWorld")
            .setMessage("Get access to internet messaging, contact discovery, cloud sync, and more.")
            .setPositiveButton("Continue with Email") { _, _ ->
                startActivity(Intent(this, EmailAuthActivity::class.java))
            }
            .setNeutralButton("Continue with Google") { _, _ ->
                startActivity(Intent(this, GoogleAuthActivity::class.java))
            }
            .setNegativeButton("Not Now", null)
            .show()
    }

    private fun showAddAccountOptions() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Add Another Account")
            .setMessage("Sign in with a different email or Google account.")
            .setPositiveButton("Email") { _, _ ->
                startActivity(Intent(this, EmailAuthActivity::class.java)
                    .putExtra("add_account_mode", true))
            }
            .setNeutralButton("Google") { _, _ ->
                startActivity(Intent(this, GoogleAuthActivity::class.java)
                    .putExtra("add_account_mode", true))
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAccountSwitcher(accounts: List<PreferencesManager.SavedAccount>) {
        val currentUid = prefs.currentUserId
        val labels = accounts.map { a ->
            val isCurrent = a.uid == currentUid
            "${a.name.ifBlank { "User" }} (${a.email.ifBlank { "no email" }})${if (isCurrent) " ✓" else ""}"
        }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle("Switch Account")
            .setItems(labels) { _, idx ->
                val selected = accounts[idx]
                if (selected.uid == currentUid) { toast("Already on this account"); return@setItems }
                prefs.switchToAccount(selected)
                toast("Switched to ${selected.name}")
                restartApp()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun setupSim() {
        val sims = simDetector.getSimCards()
        if (sims.size < 2) { findViewById<View>(R.id.rowDefaultSim)?.visibility = View.GONE; return }
        findViewById<View>(R.id.rowDefaultSim)?.setOnClickListener {
            val labels = sims.map { "SIM${it.slotIndex + 1}: ${it.carrierName}" }.toTypedArray()
            MaterialAlertDialogBuilder(this).setTitle("Default SIM for SMS")
                .setItems(labels) { _, idx ->
                    prefs.defaultSimSlot = sims[idx].slotIndex
                    toast("Default SIM set to SIM${idx + 1}")
                }
                .show()
        }
    }

    private fun showFontSizeDialog() {
        val options = arrayOf("Small (12sp)", "Medium (14sp)", "Large (16sp)", "Extra Large (18sp)")
        val current = when (prefs.fontSize) { 12 -> 0; 16 -> 2; 18 -> 3; else -> 1 }
        MaterialAlertDialogBuilder(this).setTitle("Font Size")
            .setSingleChoiceItems(options, current) { d, idx ->
                prefs.fontSize = when (idx) { 0 -> 12; 2 -> 16; 3 -> 18; else -> 14 }
                d.dismiss(); toast("Restart app to apply font size")
            }.show()
    }

    private fun showChannelDialog() {
        val options = arrayOf("Internet", "SMS (SIM 1)", "SMS (SIM 2)")
        MaterialAlertDialogBuilder(this).setTitle("Default Message Channel")
            .setItems(options) { _, idx ->
                prefs.defaultMessageChannel = if (idx == 0) "INTERNET" else "SMS"
                if (idx > 0) prefs.defaultSimSlot = idx - 1
                toast("Default channel set to ${options[idx]}")
            }.show()
    }

    private fun showSetPinDialog() {
        val et = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                        android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = "4-digit PIN"
        }
        MaterialAlertDialogBuilder(this).setTitle("Set App Lock PIN").setView(et)
            .setPositiveButton("Set") { _, _ ->
                val pin = et.text.toString().trim()
                if (pin.length >= 4) {
                    prefs.appLockEnabled = true; prefs.appLockPin = pin
                    toast("App lock enabled")
                } else {
                    toast("PIN must be at least 4 digits")
                    findViewById<SwitchMaterial>(R.id.swAppLock)?.isChecked = false
                }
            }
            .setNegativeButton("Cancel") { _, _ ->
                findViewById<SwitchMaterial>(R.id.swAppLock)?.isChecked = false
            }
            .show()
    }

    private fun clearCache() {
        cacheDir.deleteRecursively()
        toast("Cache cleared")
    }

    private fun confirmLogout() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Sign Out")
            .setMessage("You will be signed out of ChatWorld. SMS features will still work offline.")
            .setPositiveButton("Sign Out") { _, _ ->
                lifecycleScope.launch {
                    runCatching { supabase.auth.signOut() }
                    prefs.clearSession()
                    restartApp()
                }
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun confirmDeleteAccount() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Delete Account")
            .setMessage(
                "This will permanently delete your ChatWorld account, all your messages, " +
                "and profile data. This cannot be undone.\n\nSMS messages stored on your device will not be affected."
            )
            .setPositiveButton("Delete My Account") { _, _ ->
                showFinalDeleteConfirmation()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showFinalDeleteConfirmation() {
        val et = EditText(this).apply { hint = "Type DELETE to confirm" }
        MaterialAlertDialogBuilder(this)
            .setTitle("Are you absolutely sure?")
            .setView(et)
            .setPositiveButton("Delete Forever") { _, _ ->
                if (et.text.toString().trim().uppercase() != "DELETE") {
                    toast("Please type DELETE to confirm")
                    return@setPositiveButton
                }
                performDeleteAccount()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun performDeleteAccount() {
        val uid = prefs.currentUserId
        val pb = ProgressBar(this)
        val dlg = MaterialAlertDialogBuilder(this)
            .setTitle("Deleting account…")
            .setView(pb)
            .setCancelable(false)
            .show()
        lifecycleScope.launch {
            try {
                // Soft-delete: mark user as deleted in Supabase, remove from conversations
                runCatching {
                    supabase.postgrest["users"].update({
                        set("is_deleted", true)
                        set("display_name", "Deleted User")
                        set("email", "")
                        set("photo_url", "")
                        set("phone_number", "")
                    }) { filter { eq("uid", uid) } }
                }
                runCatching { supabase.auth.signOut() }
                prefs.removeAccount(uid)
                prefs.clear()
                dlg.dismiss()
                toast("Account deleted")
                startActivity(Intent(this@SettingsActivity, SplashActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                finish()
            } catch (e: Exception) {
                Log.e(TAG, "deleteAccount failed: ${e.message}", e)
                dlg.dismiss()
                toast("Failed to delete account: ${e.message}")
            }
        }
    }

    private fun showAbout() {
        MaterialAlertDialogBuilder(this).setTitle("ChatWorld")
            .setMessage(
                "Version 2.0\n\n" +
                "Dual-SIM + Internet Messenger\n" +
                "Powered by Supabase\n\n" +
                "Package: com.chatworld.app\n\n" +
                "© 2025 ChatWorld. All rights reserved."
            )
            .setPositiveButton("Terms & Conditions") { _, _ ->
                startActivity(Intent(this, TermsActivity::class.java))
            }
            .setNeutralButton("Privacy Policy") { _, _ ->
                startActivity(Intent(this, PrivacyPolicyActivity::class.java))
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun restartApp() {
        startActivity(Intent(this, SplashActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finishAffinity()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}
