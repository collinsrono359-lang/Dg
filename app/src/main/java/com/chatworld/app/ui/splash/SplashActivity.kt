package com.chatworld.app.ui.splash

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import com.chatworld.app.ui.main.MainActivity
import com.chatworld.app.ui.onboarding.OnboardingActivity
import com.chatworld.app.ui.auth.PhoneAuthActivity
import com.chatworld.app.utils.PreferencesManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SplashActivity : AppCompatActivity() {

    @Inject lateinit var prefs: PreferencesManager
    @Inject lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            delay(1500)
            navigate()
        }
    }

    private fun navigate() {
        val dest = when {
            !prefs.onboardingDone     -> OnboardingActivity::class.java
            auth.currentUser == null  -> PhoneAuthActivity::class.java
            !prefs.isLoggedIn         -> PhoneAuthActivity::class.java
            else                      -> MainActivity::class.java
        }
        startActivity(Intent(this, dest))
        finish()
    }
}
