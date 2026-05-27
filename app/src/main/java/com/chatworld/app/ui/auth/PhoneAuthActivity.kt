package com.chatworld.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.lifecycleScope
import com.google.firebase.FirebaseException
import com.google.firebase.auth.*
import com.chatworld.app.R
import com.chatworld.app.ui.main.MainActivity
import com.chatworld.app.utils.PreferencesManager
import com.chatworld.app.utils.toast
import com.hbb20.CountryCodePicker
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@AndroidEntryPoint
class PhoneAuthActivity : AppCompatActivity() {

    @Inject lateinit var auth: FirebaseAuth
    @Inject lateinit var prefs: PreferencesManager

    private lateinit var ccp: CountryCodePicker
    private lateinit var etPhone: EditText
    private lateinit var etOtp: EditText
    private lateinit var btnSend: Button
    private lateinit var btnVerify: Button
    private lateinit var btnResend: Button
    private lateinit var layoutPhone: View
    private lateinit var layoutOtp: View
    private lateinit var progressBar: ProgressBar

    private var verificationId: String? = null
    private var resendToken: PhoneAuthProvider.ForceResendingToken? = null
    private var phoneNumber: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_phone_auth)
        bindViews()
        setupListeners()
    }

    private fun bindViews() {
        ccp = findViewById(R.id.ccp)
        etPhone = findViewById(R.id.etPhone)
        etOtp = findViewById(R.id.etOtp)
        btnSend = findViewById(R.id.btnSend)
        btnVerify = findViewById(R.id.btnVerify)
        btnResend = findViewById(R.id.btnResend)
        layoutPhone = findViewById(R.id.layoutPhone)
        layoutOtp = findViewById(R.id.layoutOtp)
        progressBar = findViewById(R.id.progressBar)
        ccp.registerCarrierNumberEditText(etPhone)
    }

    private fun setupListeners() {
        etPhone.addTextChangedListener { btnSend.isEnabled = it?.length?.let { l -> l >= 6 } == true }
        btnSend.setOnClickListener { sendOtp() }
        btnVerify.setOnClickListener { verifyOtp() }
        btnResend.setOnClickListener { sendOtp() }
        etOtp.addTextChangedListener { btnVerify.isEnabled = it?.length == 6 }
    }

    private fun sendOtp() {
        phoneNumber = ccp.fullNumberWithPlus
        if (phoneNumber.length < 8) { toast("Enter a valid phone number"); return }
        showProgress(true)
        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                signIn(credential)
            }
            override fun onVerificationFailed(e: FirebaseException) {
                showProgress(false)
                toast("Verification failed: ${e.message}")
            }
            override fun onCodeSent(vId: String, token: PhoneAuthProvider.ForceResendingToken) {
                verificationId = vId; resendToken = token
                showProgress(false)
                layoutPhone.visibility = View.GONE
                layoutOtp.visibility = View.VISIBLE
                toast("OTP sent to $phoneNumber")
            }
        }
        val options = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(phoneNumber)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(this)
            .setCallbacks(callbacks)
        resendToken?.let { options.setForceResendingToken(it) }
        PhoneAuthProvider.verifyPhoneNumber(options.build())
    }

    private fun verifyOtp() {
        val code = etOtp.text?.toString()?.trim() ?: return
        val vId = verificationId ?: return
        if (code.length != 6) { toast("Enter 6-digit OTP"); return }
        showProgress(true)
        val credential = PhoneAuthProvider.getCredential(vId, code)
        signIn(credential)
    }

    private fun signIn(credential: PhoneAuthCredential) {
        lifecycleScope.launch {
            try {
                val result = auth.signInWithCredential(credential).await()
                val user = result.user ?: throw Exception("Auth failed")
                prefs.currentUserId = user.uid
                prefs.currentUserPhone = user.phoneNumber ?: phoneNumber
                prefs.isLoggedIn = true
                showProgress(false)
                val isNew = result.additionalUserInfo?.isNewUser == true
                if (isNew || prefs.currentUserName.isBlank()) {
                    startActivity(Intent(this@PhoneAuthActivity, ProfileSetupActivity::class.java))
                } else {
                    startActivity(Intent(this@PhoneAuthActivity, MainActivity::class.java))
                }
                finish()
            } catch (e: Exception) {
                showProgress(false)
                toast("Sign in failed: ${e.message}")
            }
        }
    }

    private fun showProgress(show: Boolean) {
        progressBar.visibility = if (show) View.VISIBLE else View.GONE
        btnSend.isEnabled = !show
        btnVerify.isEnabled = !show
    }
}
