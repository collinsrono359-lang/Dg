package com.chatworld.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.auth.api.signin.*
import com.google.android.gms.common.api.ApiException
import com.chatworld.app.BuildConfig
import com.chatworld.app.R
import com.chatworld.app.data.models.User
import com.chatworld.app.data.supabase.SupabaseUserSource
import com.chatworld.app.ui.main.MainActivity
import com.chatworld.app.utils.PreferencesManager
import com.chatworld.app.utils.toast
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

    private lateinit var btnGoogle: com.google.android.gms.common.SignInButton
    private lateinit var btnGuest: Button
    private lateinit var progressBar: ProgressBar
    private lateinit var tvStatus: TextView

    private lateinit var googleSignInClient: GoogleSignInClient

    private val signInLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            handleGoogleAccount(account)
        } catch (e: ApiException) {
            showProgress(false)
            Log.e(TAG, "Google sign-in failed: ${e.statusCode}", e)
            toast("Sign-in failed: ${e.message}")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_google_auth)

        btnGoogle    = findViewById(R.id.btnGoogleSignIn)
        btnGuest     = findViewById(R.id.btnContinueAsGuest)
        progressBar  = findViewById(R.id.progressBar)
        tvStatus     = findViewById(R.id.tvStatus)

        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .requestEmail()
            .requestProfile()
            .build()
        googleSignInClient = GoogleSignIn.getClient(this, gso)

        btnGoogle.setOnClickListener { startGoogleSignIn() }
        btnGuest.setOnClickListener { continueAsGuest() }
    }

    private fun startGoogleSignIn() {
        showProgress(true)
        tvStatus.text = "Signing in with Google…"
        signInLauncher.launch(googleSignInClient.signInIntent)
    }

    private fun handleGoogleAccount(account: GoogleSignInAccount) {
        val idToken = account.idToken ?: run {
            showProgress(false)
            toast("Failed to get ID token")
            return
        }
        lifecycleScope.launch {
            try {
                tvStatus.text = "Authenticating…"
                // Sign in to Supabase with Google ID token
                supabaseClient.auth.signInWith(IDToken) {
                    this.idToken = idToken
                    provider = Google
                }
                val session = supabaseClient.auth.currentSessionOrNull()
                val uid = session?.user?.id ?: throw Exception("Auth session missing")

                prefs.currentUserId = uid
                prefs.currentUserName = account.displayName ?: ""
                prefs.currentUserPhoto = account.photoUrl?.toString() ?: ""
                prefs.isLoggedIn = true

                // Upsert user in database
                tvStatus.text = "Setting up profile…"
                val user = User(
                    uid = uid,
                    displayName = account.displayName ?: "",
                    email = account.email ?: "",
                    photoUrl = account.photoUrl?.toString() ?: "",
                    username = account.email?.substringBefore("@") ?: "",
                    isGuest = false,
                    createdAt = System.currentTimeMillis()
                )
                userSource.upsertUser(user)

                showProgress(false)
                val isNew = prefs.currentUserName.isBlank() || needsProfileSetup(uid)
                if (isNew) {
                    startActivity(Intent(this@GoogleAuthActivity, ProfileSetupActivity::class.java))
                } else {
                    startActivity(Intent(this@GoogleAuthActivity, MainActivity::class.java))
                }
                finish()
            } catch (e: Exception) {
                showProgress(false)
                Log.e(TAG, "Supabase auth failed: ${e.message}", e)
                toast("Authentication failed: ${e.message}")
            }
        }
    }

    private suspend fun needsProfileSetup(uid: String): Boolean {
        val user = userSource.getUser(uid).getOrNull()
        return user == null || user.displayName.isBlank()
    }

    private fun continueAsGuest() {
        prefs.currentUserId = "guest_${System.currentTimeMillis()}"
        prefs.currentUserName = "Guest"
        prefs.isGuest = true
        prefs.isLoggedIn = false
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun showProgress(show: Boolean) {
        progressBar.visibility = if (show) View.VISIBLE else View.GONE
        btnGoogle.isEnabled = !show
        btnGuest.isEnabled = !show
    }
}
