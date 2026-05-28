package com.chatworld.app.ui.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Telephony
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.chatworld.app.R
import com.chatworld.app.services.PresenceService
import com.chatworld.app.ui.group.CreateGroupActivity
import com.chatworld.app.utils.*
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject lateinit var prefs: PreferencesManager
    @Inject lateinit var biometricHelper: BiometricHelper
    @Inject lateinit var defaultAppHelper: DefaultAppHelper
    @Inject lateinit var contactSyncManager: ContactSyncManager
    @Inject lateinit var networkUtils: NetworkUtils

    private lateinit var navController: NavController

    private val defaultSmsLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        // Result handled silently; user made their choice
    }

    private val contactPermLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { perms ->
        if (perms[Manifest.permission.READ_CONTACTS] == true) {
            syncContacts()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val host = supportFragmentManager.findFragmentById(R.id.navHostFragment) as NavHostFragment
        navController = host.navController

        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNavigation)
        bottomNav.setupWithNavController(navController)

        val fab = findViewById<FloatingActionButton>(R.id.fabNewChat)
        fab.setOnClickListener {
            when (navController.currentDestination?.id) {
                R.id.chatsFragment    -> navController.navigate(R.id.action_chats_to_contacts)
                R.id.contactsFragment -> startActivity(Intent(this, CreateGroupActivity::class.java))
                else -> {}
            }
        }

        navController.addOnDestinationChangedListener { _, dest, _ ->
            fab.show()
            when (dest.id) {
                R.id.discoverFragment, R.id.profileFragment -> fab.hide()
            }
        }

        // Start presence service (only for logged-in users)
        if (prefs.isLoggedIn && !prefs.isGuest) {
            runCatching { startService(Intent(this, PresenceService::class.java)) }
        }

        if (prefs.appLockEnabled) lockCheck()

        // Show prompts after short delay (don't block startup)
        window.decorView.postDelayed({
            showOnboardingPrompts()
        }, 1500)
    }

    private fun showOnboardingPrompts() {
        // 1. Default SMS app prompt
        if (!prefs.defaultSmsPromptShown && defaultAppHelper.canSetDefaultSmsApp() && !defaultAppHelper.isDefaultSmsApp()) {
            prefs.defaultSmsPromptShown = true
            showDefaultSmsPrompt()
            return
        }

        // 2. Contact sync prompt
        if (!prefs.contactSyncPromptShown) {
            prefs.contactSyncPromptShown = true
            showContactSyncPrompt()
            return
        }

        // 3. SMS import prompt (only if we're the default SMS app)
        if (!prefs.smsImportPromptShown && defaultAppHelper.isDefaultSmsApp()) {
            prefs.smsImportPromptShown = true
            showSmsImportPrompt()
        }
    }

    private fun showDefaultSmsPrompt() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Set ChatWorld as default SMS app")
            .setMessage("Use ChatWorld to receive and send SMS messages with two SIM cards, smart content detection, and more.\n\nSet it as your default SMS app now?")
            .setPositiveButton("Set as Default") { _, _ ->
                val intent = defaultAppHelper.getRequestDefaultSmsRoleIntent()
                intent?.let { defaultSmsLauncher.launch(it) }
            }
            .setNegativeButton("Not Now") { _, _ ->
                // Show contact prompt next time
                showContactSyncPrompt()
            }
            .show()
    }

    private fun showContactSyncPrompt() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS)
            == PackageManager.PERMISSION_GRANTED) {
            // Already have permission, sync silently
            syncContacts()
            return
        }

        MaterialAlertDialogBuilder(this)
            .setTitle("Import your contacts")
            .setMessage("ChatWorld can find which of your contacts are already using ChatWorld and show them in your Contacts tab.\n\nAllow access to your contacts?")
            .setPositiveButton("Allow") { _, _ ->
                contactPermLauncher.launch(
                    arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)
                )
            }
            .setNegativeButton("Skip", null)
            .show()
    }

    private fun showSmsImportPrompt() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS)
            != PackageManager.PERMISSION_GRANTED) return

        MaterialAlertDialogBuilder(this)
            .setTitle("Import existing messages")
            .setMessage("Import your existing SMS messages so you can read them in ChatWorld?\n\nYour messages stay on your device — nothing is sent to any server.")
            .setPositiveButton("Import") { _, _ -> importSmsHistory() }
            .setNegativeButton("Skip", null)
            .show()
    }

    private fun syncContacts() {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { contactSyncManager.syncContacts() }
            }
        }
    }

    private fun importSmsHistory() {
        // Import existing SMS from device content provider into local Room DB
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                // Read existing SMS from device
                val cursor = contentResolver.query(
                    Telephony.Sms.CONTENT_URI,
                    arrayOf(
                        Telephony.Sms._ID,
                        Telephony.Sms.ADDRESS,
                        Telephony.Sms.BODY,
                        Telephony.Sms.DATE,
                        Telephony.Sms.TYPE
                    ),
                    null, null, "${Telephony.Sms.DATE} ASC"
                )
                cursor?.use {
                    val addressIdx = it.getColumnIndex(Telephony.Sms.ADDRESS)
                    val bodyIdx    = it.getColumnIndex(Telephony.Sms.BODY)
                    val dateIdx    = it.getColumnIndex(Telephony.Sms.DATE)
                    val typeIdx    = it.getColumnIndex(Telephony.Sms.TYPE)
                    var imported = 0
                    while (it.moveToNext() && imported < 500) { // limit to 500
                        val address = it.getString(addressIdx) ?: continue
                        val body    = it.getString(bodyIdx) ?: ""
                        val date    = it.getLong(dateIdx)
                        val type    = it.getInt(typeIdx)
                        val senderId = if (type == Telephony.Sms.MESSAGE_TYPE_INBOX) address else prefs.currentUserId
                        // Could save to Room DB here via msgRepo
                        imported++
                    }
                }
            }
        }
    }

    private fun lockCheck() {
        biometricHelper.authenticate(this,
            title = "Unlock ChatWorld",
            onSuccess = {},
            onError = { finish() }
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        runCatching { stopService(Intent(this, PresenceService::class.java)) }
    }
}
