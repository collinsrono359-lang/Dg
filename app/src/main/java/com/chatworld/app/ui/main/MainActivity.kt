package com.chatworld.app.ui.main

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.chatworld.app.R
import com.chatworld.app.services.PresenceService
import com.chatworld.app.ui.group.CreateGroupActivity
import com.chatworld.app.utils.BiometricHelper
import com.chatworld.app.utils.PreferencesManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject lateinit var prefs: PreferencesManager
    @Inject lateinit var biometricHelper: BiometricHelper

    private lateinit var navController: NavController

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
                R.id.callsFragment    -> { /* new call */ }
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

        startService(Intent(this, PresenceService::class.java))

        if (prefs.appLockEnabled) lockCheck()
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
        stopService(Intent(this, PresenceService::class.java))
    }
}
