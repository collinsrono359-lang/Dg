package com.chatworld.app.ui.splash

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.chatworld.app.ui.auth.EmailAuthActivity
import com.chatworld.app.ui.auth.GoogleAuthActivity
import com.chatworld.app.ui.main.MainActivity
import com.chatworld.app.ui.onboarding.OnboardingActivity
import com.chatworld.app.utils.PreferencesManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SplashActivity : AppCompatActivity() {

    @Inject lateinit var prefs: PreferencesManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            delay(1400)
            navigate()
        }
    }

    private fun navigate() {
        val dest: Class<*> = when {
            !prefs.onboardingDone              -> OnboardingActivity::class.java
            prefs.isGuest                      -> MainActivity::class.java
            prefs.isLoggedIn && prefs.currentUserId.isNotBlank() -> MainActivity::class.java
            // Has pending email verification — resume OTP screen
            prefs.pendingSignupEmail.isNotBlank() -> EmailAuthActivity::class.java
            else                               -> GoogleAuthActivity::class.java
        }
        startActivity(Intent(this, dest))
        finish()
    }
}
