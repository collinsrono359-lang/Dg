package com.chatworld.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.auth.api.signin.*
import com.google.android.gms.common.api.ApiException
import com.chatworld.app.BuildConfig
import com.chatworld.app.R
import com.chatworld.app.data.models.User
import com.chatworld.app.data.supabase.SupabaseUserSource
import com.chatworld.app.ui.main.MainActivity
import com.chatworld.app.utils.*
import dagger.hilt.android.AndroidEntryPoint
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.IDToken
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "GoogleAuthActivity"

@AndroidEntryPoint
class GoogleAuthActivity : AppCompatActivity() {

    @Inject lateinit var prefs: PreferencesManager
    @Inject lateinit var supabaseClient: SupabaseClient
    @Inject lateinit var userSource: SupabaseUserSource
    @Inject lateinit var networkUtils: NetworkUtils

    private lateinit var btnGoogle: com.google.android.gms.common.SignInButton
    private lateinit var btnGuest: Button
    private lateinit var btnEmail: Button
    private lateinit var progressBar: ProgressBar
    private lateinit var tvStatus: TextView
    private lateinit var tvNetworkError: TextView

    private lateinit var googleSignInClient: GoogleSignInClient

    private val signInLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            handleGoogleAccount(account)
        } catch (e: ApiException) {
            showProgress(false)
            Log.e(TAG, "Google sign-in failed: ${e.statusCode}", e)
            showNetworkOrError("Sign-in failed (${e.statusCode}). Please try again.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_google_auth)

        btnGoogle       = findViewById(R.id.btnGoogleSignIn)
        btnGuest        = findViewById(R.id.btnContinueAsGuest)
        btnEmail        = findViewById(R.id.btnEmailSignIn)
        progressBar     = findViewById(R.id.progressBar)
        tvStatus        = findViewById(R.id.tvStatus)
        tvNetworkError  = findViewById(R.id.tvNetworkError)

        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .requestEmail()
            .requestProfile()
            .build()
        googleSignInClient = GoogleSignIn.getClient(this, gso)

        btnGoogle.setOnClickListener {
            if (!networkUtils.isOnline()) { showNetworkError(); return@setOnClickListener }
            startGoogleSignIn()
        }
        btnEmail.setOnClickListener {
            startActivity(Intent(this, EmailAuthActivity::class.java))
        }
        btnGuest.setOnClickListener { continueAsGuest() }

        // Show network banner if offline
        tvNetworkError.isVisible = !networkUtils.isOnline()
    }

    private fun startGoogleSignIn() {
        showProgress(true)
        tvStatus.text = "Signing in…"
        signInLauncher.launch(googleSignInClient.signInIntent)
    }

    private fun handleGoogleAccount(account: GoogleSignInAccount) {
        val idToken = account.idToken ?: run {
            showProgress(false)
            showNetworkOrError("Failed to get ID token. Please try again.")
            return
        }
        lifecycleScope.launch {
            try {
                if (!networkUtils.isOnline()) { showProgress(false); showNetworkError(); return@launch }
                tvStatus.text = "Authenticating…"
                supabaseClient.auth.signInWith(IDToken) {
                    this.idToken = idToken
                    provider = Google
                }
                val uid = supabaseClient.auth.currentSessionOrNull()?.user?.id
                    ?: throw Exception("Auth session missing")

                prefs.currentUserId = uid
                prefs.currentUserName = account.displayName ?: ""
                prefs.currentUserPhoto = account.photoUrl?.toString() ?: ""
                prefs.isLoggedIn = true
                prefs.isGuest = false

                tvStatus.text = "Setting up profile…"
                runCatching {
                    userSource.upsertUser(User(
                        uid = uid,
                        displayName = account.displayName ?: "",
                        email = account.email ?: "",
                        photoUrl = account.photoUrl?.toString() ?: "",
                        username = account.email?.substringBefore("@") ?: "",
                        isGuest = false,
                        createdAt = System.currentTimeMillis()
                    ))
                }

                showProgress(false)
                val user = runCatching { userSource.getUser(uid).getOrNull() }.getOrNull()
                if (user == null || user.displayName.isBlank()) {
                    startActivity(Intent(this@GoogleAuthActivity, ProfileSetupActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    })
                } else {
                    startActivity(Intent(this@GoogleAuthActivity, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    })
                }
                finish()
            } catch (e: Exception) {
                showProgress(false)
                Log.e(TAG, "Supabase auth failed: ${e.message}", e)
                val msg = if (!networkUtils.isOnline()) "No internet connection. Please check your network."
                          else "Authentication failed: ${e.message}"
                showNetworkOrError(msg)
            }
        }
    }

    private fun continueAsGuest() {
        prefs.currentUserId = "guest_${System.currentTimeMillis()}"
        prefs.currentUserName = "Guest"
        prefs.isGuest = true
        prefs.isLoggedIn = false
        startActivity(Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }

    private fun showProgress(show: Boolean) {
        progressBar.isVisible = show
        btnGoogle.isEnabled = !show
        btnGuest.isEnabled = !show
        btnEmail.isEnabled = !show
    }

    private fun showNetworkError() {
        tvNetworkError.isVisible = true
        tvNetworkError.text = "No internet connection. Check your network and try again."
    }

    private fun showNetworkOrError(msg: String) {
        tvNetworkError.isVisible = true
        tvNetworkError.text = msg
    }
}
