package com.chatworld.app.ui.settings

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.firebase.auth.FirebaseAuth
import com.chatworld.app.R
import com.chatworld.app.ui.autoreply.AutoReplyActivity
import com.chatworld.app.ui.blocked.BlockedActivity
import com.chatworld.app.ui.auth.PhoneAuthActivity
import com.chatworld.app.ui.scheduled.ScheduledActivity
import com.chatworld.app.utils.PreferencesManager
import com.chatworld.app.utils.SimCardDetector
import com.chatworld.app.utils.toast
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SettingsActivity : AppCompatActivity() {

    @Inject lateinit var prefs: PreferencesManager
    @Inject lateinit var auth: FirebaseAuth
    @Inject lateinit var simDetector: SimCardDetector

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        setupToolbar()
        setupToggles()
        setupRows()
        setupSim()
    }

    private fun setupToolbar() {
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.apply { title = "Settings"; setDisplayHomeAsUpEnabled(true) }
    }

    private fun setupToggles() {
        fun sw(id: Int): SwitchMaterial = findViewById(id)

        sw(R.id.swNotifications).apply {
            isChecked = prefs.notificationsEnabled
            setOnCheckedChangeListener { _, v -> prefs.notificationsEnabled = v }
        }
        sw(R.id.swSound).apply {
            isChecked = prefs.notificationSound
            setOnCheckedChangeListener { _, v -> prefs.notificationSound = v }
        }
        sw(R.id.swVibration).apply {
            isChecked = prefs.vibration
            setOnCheckedChangeListener { _, v -> prefs.vibration = v }
        }
        sw(R.id.swReadReceipts).apply {
            isChecked = prefs.readReceipts
            setOnCheckedChangeListener { _, v -> prefs.readReceipts = v }
        }
        sw(R.id.swOnlineStatus).apply {
            isChecked = prefs.showOnlineStatus
            setOnCheckedChangeListener { _, v -> prefs.showOnlineStatus = v }
        }
        sw(R.id.swLastSeen).apply {
            isChecked = prefs.showLastSeen
            setOnCheckedChangeListener { _, v -> prefs.showLastSeen = v }
        }
        sw(R.id.swDarkMode).apply {
            isChecked = prefs.darkMode
            setOnCheckedChangeListener { _, v ->
                prefs.darkMode = v
                AppCompatDelegate.setDefaultNightMode(
                    if (v) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
                )
            }
        }
        sw(R.id.swAppLock).apply {
            isChecked = prefs.appLockEnabled
            setOnCheckedChangeListener { _, v ->
                if (v) showSetPinDialog() else { prefs.appLockEnabled = false; prefs.appLockPin = "" }
            }
        }
        sw(R.id.swEnterToSend).apply {
            isChecked = prefs.enterToSend
            setOnCheckedChangeListener { _, v -> prefs.enterToSend = v }
        }
        sw(R.id.swAutoDownloadWifi).apply {
            isChecked = prefs.autoDownloadWifi
            setOnCheckedChangeListener { _, v -> prefs.autoDownloadWifi = v }
        }
    }

    private fun setupRows() {
        fun row(id: Int, action: () -> Unit) { findViewById<View>(id)?.setOnClickListener { action() } }
        row(R.id.rowAutoReply) { startActivity(Intent(this, AutoReplyActivity::class.java)) }
        row(R.id.rowScheduled) { startActivity(Intent(this, ScheduledActivity::class.java)) }
        row(R.id.rowBlocked)   { startActivity(Intent(this, BlockedActivity::class.java)) }
        row(R.id.rowFontSize)  { showFontSizeDialog() }
        row(R.id.rowDefaultChannel) { showChannelDialog() }
        row(R.id.rowClearCache) { clearCache() }
        row(R.id.rowLogout)    { confirmLogout() }
        row(R.id.rowAbout)     { showAbout() }

        // Show SIM info
        val sims = simDetector.getSimCards()
        val tvSims = findViewById<TextView>(R.id.tvSimInfo)
        tvSims?.text = when (sims.size) {
            0 -> "No SIM detected"
            1 -> "SIM 1: ${sims[0].carrierName}"
            else -> "SIM 1: ${sims[0].carrierName}  •  SIM 2: ${sims[1].carrierName}"
        }
    }

    private fun setupSim() {
        val sims = simDetector.getSimCards()
        if (sims.size < 2) {
            findViewById<View>(R.id.rowDefaultSim)?.visibility = View.GONE
            return
        }
        findViewById<View>(R.id.rowDefaultSim)?.setOnClickListener {
            val labels = sims.map { "SIM${it.slotIndex + 1}: ${it.carrierName}" }.toTypedArray()
            MaterialAlertDialogBuilder(this).setTitle("Default SIM for SMS")
                .setItems(labels) { _, idx -> prefs.defaultSimSlot = sims[idx].slotIndex; toast("Default SIM set to SIM${idx + 1}") }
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
        val options = arrayOf("Internet (Firebase)", "SMS (SIM 1)", "SMS (SIM 2)")
        val values  = arrayOf("INTERNET", "SMS_0", "SMS_1")
        MaterialAlertDialogBuilder(this).setTitle("Default Message Channel")
            .setItems(options) { _, idx ->
                prefs.defaultMessageChannel = if (idx == 0) "INTERNET" else "SMS"
                if (idx > 0) prefs.defaultSimSlot = idx - 1
                toast("Default channel set to ${options[idx]}")
            }.show()
    }

    private fun showSetPinDialog() {
        val et = EditText(this).apply { inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD; hint = "4-digit PIN" }
        MaterialAlertDialogBuilder(this).setTitle("Set App Lock PIN").setView(et)
            .setPositiveButton("Set") { _, _ ->
                val pin = et.text.toString().trim()
                if (pin.length >= 4) { prefs.appLockEnabled = true; prefs.appLockPin = pin; toast("App lock enabled") }
                else { toast("PIN must be at least 4 digits"); findViewById<SwitchMaterial>(R.id.swAppLock)?.isChecked = false }
            }
            .setNegativeButton("Cancel") { _, _ -> findViewById<SwitchMaterial>(R.id.swAppLock)?.isChecked = false }
            .show()
    }

    private fun clearCache() {
        cacheDir.deleteRecursively()
        toast("Cache cleared")
    }

    private fun confirmLogout() {
        MaterialAlertDialogBuilder(this).setTitle("Logout")
            .setMessage("You will be signed out of ChatWorld.")
            .setPositiveButton("Logout") { _, _ ->
                auth.signOut()
                prefs.clear()
                startActivity(Intent(this, PhoneAuthActivity::class.java))
                finishAffinity()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun showAbout() {
        MaterialAlertDialogBuilder(this).setTitle("ChatWorld")
            .setMessage("Version 1.0.0\n\nDual-SIM Messenger with Firebase\nPackage: com.chatworld.app")
            .setPositiveButton("OK", null).show()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}
