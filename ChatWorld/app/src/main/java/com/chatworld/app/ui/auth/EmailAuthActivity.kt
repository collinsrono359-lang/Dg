package com.chatworld.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayout
import com.chatworld.app.R
import com.chatworld.app.data.models.User
import com.chatworld.app.data.supabase.SupabaseUserSource
import com.chatworld.app.ui.main.MainActivity
import com.chatworld.app.utils.*
import dagger.hilt.android.AndroidEntryPoint
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.OTP
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val OTP_COOLDOWN_MS = 60_000L
private const val MAX_OTP_SENDS_PER_HOUR = 3

@AndroidEntryPoint
class EmailAuthActivity : AppCompatActivity() {

    @Inject lateinit var supabase: SupabaseClient
    @Inject lateinit var prefs: PreferencesManager
    @Inject lateinit var userSource: SupabaseUserSource
    @Inject lateinit var networkUtils: NetworkUtils

    // Tabs
    private lateinit var tabs: TabLayout

    // Step 1 — credentials
    private lateinit var layoutStep1: View
    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var etConfirmPassword: EditText
    private lateinit var btnContinue: Button
    private lateinit var tvPasswordHint: TextView
    private lateinit var tvConfirmHint: TextView

    // Step 2 — OTP
    private lateinit var layoutStep2: View
    private lateinit var tvOtpHint: TextView
    private lateinit var etOtp: EditText
    private lateinit var btnVerify: Button
    private lateinit var btnResend: Button
    private lateinit var tvResendCountdown: TextView
    private lateinit var tvEditEmail: TextView

    // Shared
    private lateinit var progressBar: ProgressBar
    private lateinit var tvNetworkError: TextView

    private var isSignUp = true
    private var pendingEmail = ""
    private var pendingPassword = ""
    private var countdown: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_email_auth)
        bindViews()
        setupTabs()
        setupStep1()
        setupStep2()
        observeNetwork()
    }

    private fun bindViews() {
        tabs              = findViewById(R.id.tabs)
        layoutStep1       = findViewById(R.id.layoutStep1)
        etEmail           = findViewById(R.id.etEmail)
        etPassword        = findViewById(R.id.etPassword)
        etConfirmPassword = findViewById(R.id.etConfirmPassword)
        btnContinue       = findViewById(R.id.btnContinue)
        tvPasswordHint    = findViewById(R.id.tvPasswordHint)
        tvConfirmHint     = findViewById(R.id.tvConfirmHint)
        layoutStep2       = findViewById(R.id.layoutStep2)
        tvOtpHint         = findViewById(R.id.tvOtpHint)
        etOtp             = findViewById(R.id.etOtp)
        btnVerify         = findViewById(R.id.btnVerify)
        btnResend         = findViewById(R.id.btnResend)
        tvResendCountdown = findViewById(R.id.tvResendCountdown)
        tvEditEmail       = findViewById(R.id.tvEditEmail)
        progressBar       = findViewById(R.id.progressBar)
        tvNetworkError    = findViewById(R.id.tvNetworkError)

        layoutStep2.isVisible = false
    }

    private fun setupTabs() {
        tabs.addTab(tabs.newTab().setText("Sign Up"))
        tabs.addTab(tabs.newTab().setText("Log In"))
        tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                isSignUp = tab?.position == 0
                etConfirmPassword.isVisible = isSignUp
                tvConfirmHint.isVisible = isSignUp
                btnContinue.text = if (isSignUp) "Create Account" else "Log In"
                tvPasswordHint.isVisible = isSignUp
                tvNetworkError.isVisible = false
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })
    }

    private fun setupStep1() {
        val validate: () -> Unit = {
            val emailOk = android.util.Patterns.EMAIL_ADDRESS.matcher(etEmail.text ?: "").matches()
            val passOk  = (etPassword.text?.length ?: 0) >= 6
            val confirmOk = !isSignUp || etConfirmPassword.text?.toString() == etPassword.text?.toString()
            btnContinue.isEnabled = emailOk && passOk && confirmOk
        }
        etEmail.addTextChangedListener { validate() }
        etPassword.addTextChangedListener { validate() }
        etConfirmPassword.addTextChangedListener { validate() }

        btnContinue.setOnClickListener {
            val email = etEmail.text?.toString()?.trim() ?: return@setOnClickListener
            val pass  = etPassword.text?.toString() ?: return@setOnClickListener
            if (isSignUp) {
                val confirm = etConfirmPassword.text?.toString() ?: return@setOnClickListener
                if (pass != confirm) { showError("Passwords do not match"); return@setOnClickListener }
                if (pass.length < 6) { showError("Password must be at least 6 characters"); return@setOnClickListener }
            }
            if (!networkUtils.isOnline()) { showNetworkError(); return@setOnClickListener }
            pendingEmail = email
            pendingPassword = pass
            if (isSignUp) signUp(email, pass) else logIn(email, pass)
        }
    }

    private fun setupStep2() {
        etOtp.addTextChangedListener {
            btnVerify.isEnabled = (it?.length ?: 0) == 6
        }
        btnVerify.setOnClickListener {
            val otp = etOtp.text?.toString()?.trim() ?: return@setOnClickListener
            if (!networkUtils.isOnline()) { showNetworkError(); return@setOnClickListener }
            verifyOtp(pendingEmail, otp)
        }
        btnResend.setOnClickListener {
            if (!networkUtils.isOnline()) { showNetworkError(); return@setOnClickListener }
            if (!checkRateLimit()) { showError("Too many requests. Wait before requesting another code."); return@setOnClickListener }
            resendOtp(pendingEmail)
        }
        tvEditEmail.setOnClickListener {
            countdown?.cancel()
            layoutStep2.isVisible = false
            layoutStep1.isVisible = true
        }
    }

    private fun signUp(email: String, password: String) {
        if (!checkRateLimit()) { showError("Too many requests. Please wait."); return }
        setLoading(true)
        lifecycleScope.launch {
            runCatching {
                supabase.auth.signUpWith(Email) {
                    this.email = email
                    this.password = password
                }
            }.onSuccess {
                recordOtpSend()
                setLoading(false)
                // Save locally in case user closes app before verifying
                prefs.pendingSignupEmail = email
                prefs.pendingSignupPassword = password
                showOtpScreen(email, "Check your email for a 6-digit verification code.")
            }.onFailure { e ->
                setLoading(false)
                showError(friendlyError(e))
            }
        }
    }

    private fun logIn(email: String, password: String) {
        setLoading(true)
        lifecycleScope.launch {
            runCatching {
                supabase.auth.signInWith(Email) {
                    this.email = email
                    this.password = password
                }
            }.onSuccess {
                val uid = supabase.auth.currentUserOrNull()?.id ?: throw Exception("Auth failed")
                prefs.currentUserId = uid
                prefs.currentUserName = supabase.auth.currentUserOrNull()?.email ?: ""
                prefs.isLoggedIn = true
                prefs.isGuest = false
                setLoading(false)
                goToMain()
            }.onFailure { e ->
                setLoading(false)
                showError(friendlyError(e))
            }
        }
    }

    private fun verifyOtp(email: String, token: String) {
        setLoading(true)
        lifecycleScope.launch {
            runCatching {
                supabase.auth.verifyEmailOtp(
                    type = io.github.jan.supabase.auth.providers.builtin.OtpType.Email.EMAIL,
                    email = email,
                    token = token
                )
            }.onSuccess {
                val uid = supabase.auth.currentUserOrNull()?.id ?: throw Exception("Auth failed")
                prefs.currentUserId = uid
                prefs.currentUserName = ""
                prefs.isLoggedIn = true
                prefs.isGuest = false
                prefs.pendingSignupEmail = ""
                prefs.pendingSignupPassword = ""
                // Upsert user record in Supabase
                runCatching {
                    userSource.upsertUser(
                        User(uid = uid, email = email,
                            username = email.substringBefore("@"),
                            createdAt = System.currentTimeMillis())
                    )
                }
                setLoading(false)
                startActivity(Intent(this@EmailAuthActivity, ProfileSetupActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                })
                finish()
            }.onFailure { e ->
                setLoading(false)
                showError(friendlyError(e))
            }
        }
    }

    private fun resendOtp(email: String) {
        setLoading(true)
        lifecycleScope.launch {
            runCatching {
                supabase.auth.resendEmail(
                    type = io.github.jan.supabase.auth.providers.builtin.ResendEmailType.SIGNUP,
                    email = email
                )
            }.onSuccess {
                recordOtpSend()
                setLoading(false)
                startResendCountdown()
                toast("Code resent to $email")
            }.onFailure { e ->
                setLoading(false)
                showError(friendlyError(e))
            }
        }
    }

    private fun showOtpScreen(email: String, hint: String) {
        layoutStep1.isVisible = false
        layoutStep2.isVisible = true
        tvOtpHint.text = hint
        tvEditEmail.text = "Change email (${email})"
        etOtp.requestFocus()
        startResendCountdown()
    }

    private fun startResendCountdown() {
        btnResend.isEnabled = false
        countdown?.cancel()
        countdown = object : CountDownTimer(OTP_COOLDOWN_MS, 1000) {
            override fun onTick(ms: Long) {
                val secs = ms / 1000
                tvResendCountdown.text = "Resend in ${secs}s"
                tvResendCountdown.isVisible = true
            }
            override fun onFinish() {
                btnResend.isEnabled = true
                tvResendCountdown.isVisible = false
            }
        }.start()
    }

    // ── Rate limiting ─────────────────────────────────────────────────────────

    private fun checkRateLimit(): Boolean {
        val now = System.currentTimeMillis()
        val windowStart = prefs.otpWindowStart
        val count = prefs.otpSendCount
        return if (now - windowStart > 3_600_000L) {
            // New hour window
            true
        } else {
            count < MAX_OTP_SENDS_PER_HOUR
        }
    }

    private fun recordOtpSend() {
        val now = System.currentTimeMillis()
        if (now - prefs.otpWindowStart > 3_600_000L) {
            prefs.otpWindowStart = now
            prefs.otpSendCount = 1
        } else {
            prefs.otpSendCount = prefs.otpSendCount + 1
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun observeNetwork() {
        tvNetworkError.isVisible = !networkUtils.isOnline()
    }

    private fun showNetworkError() {
        tvNetworkError.text = "No internet connection. Check your network."
        tvNetworkError.isVisible = true
    }

    private fun showError(msg: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Error")
            .setMessage(msg)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun setLoading(loading: Boolean) {
        progressBar.isVisible = loading
        btnContinue.isEnabled = !loading
        btnVerify.isEnabled = !loading
        tvNetworkError.isVisible = false
    }

    private fun goToMain() {
        startActivity(Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }

    private fun friendlyError(e: Throwable): String = when {
        e is NoConnectivityException -> e.message ?: "No internet"
        e.message?.contains("invalid", ignoreCase = true) == true -> "Invalid email or password."
        e.message?.contains("already registered", ignoreCase = true) == true ->
            "This email is already registered. Try logging in instead."
        e.message?.contains("rate", ignoreCase = true) == true ->
            "Too many requests. Please wait a minute."
        e.message?.contains("otp", ignoreCase = true) == true ||
        e.message?.contains("token", ignoreCase = true) == true ->
            "Incorrect or expired code. Please try again."
        e.message?.contains("network", ignoreCase = true) == true ->
            "Network error. Please check your connection."
        else -> e.message ?: "Something went wrong. Please try again."
    }

    override fun onDestroy() {
        super.onDestroy()
        countdown?.cancel()
    }
}
