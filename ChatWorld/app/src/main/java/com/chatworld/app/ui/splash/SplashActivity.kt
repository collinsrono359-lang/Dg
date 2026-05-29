package com.chatworld.app.ui.splash

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.chatworld.app.ui.auth.EmailAuthActivity
import com.chatworld.app.ui.main.MainActivity
import com.chatworld.app.ui.onboarding.OnboardingActivity
import com.chatworld.app.utils.PreferencesManager
import dagger.hilt.android.AndroidEntryPoint
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * SplashActivity — entry point.
 *
 * Policy:
 * - App always opens without requiring sign-in.
 * - If the user has a valid saved session → restore it silently and go to MainActivity.
 * - If there is a pending email OTP → resume EmailAuthActivity.
 * - Otherwise → open MainActivity as guest (SMS features still work).
 * - Only the first ever launch shows OnboardingActivity (then saves onboardingDone = true).
 */
@AndroidEntryPoint
class SplashActivity : AppCompatActivity() {

    @Inject lateinit var prefs: PreferencesManager
    @Inject lateinit var supabase: SupabaseClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            delay(1200)
            navigate()
        }
    }

    private suspend fun navigate() {
        // First-ever launch — show onboarding, then MainActivity as guest
        if (!prefs.onboardingDone) {
            startActivity(Intent(this, OnboardingActivity::class.java))
            finish()
            return
        }

        // User had previously signed in — try to restore the Supabase session silently
        if (prefs.isLoggedIn && prefs.currentUserId.isNotBlank() && !prefs.isGuest) {
            runCatching { supabase.auth.awaitInitialization() }
            val session = runCatching { supabase.auth.currentSessionOrNull() }.getOrNull()
            if (session != null) {
                // Session restored — stay logged in, sync saved account entry
                prefs.saveAccount(
                    PreferencesManager.SavedAccount(
                        uid = prefs.currentUserId,
                        name = prefs.currentUserName,
                        email = prefs.currentUserEmail,
                        photoUrl = prefs.currentUserPhoto
                    )
                )
                goToMain()
                return
            }
            // Session expired — clear login flag but keep saved accounts
            prefs.clearSession()
        }

        // Has pending email OTP verification — resume it
        if (prefs.pendingSignupEmail.isNotBlank()) {
            startActivity(Intent(this, EmailAuthActivity::class.java))
            finish()
            return
        }

        // No session — open app as guest (no forced login)
        if (!prefs.isGuest) {
            prefs.isGuest = true
        }
        goToMain()
    }

    private fun goToMain() {
        startActivity(Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }
}
