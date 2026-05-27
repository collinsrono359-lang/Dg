package com.chatworld.app.ui.calls

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.chatworld.app.R
import com.chatworld.app.data.models.CallLog
import com.chatworld.app.data.models.CallStatus
import com.chatworld.app.data.models.CallType
import com.chatworld.app.data.models.MessageChannel
import com.chatworld.app.data.repository.CallRepository
import com.chatworld.app.utils.DateTimeUtils
import com.chatworld.app.utils.PreferencesManager
import com.chatworld.app.utils.loadCircle
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@AndroidEntryPoint
class CallActivity : AppCompatActivity() {

    @Inject lateinit var callRepo: CallRepository
    @Inject lateinit var prefs: PreferencesManager

    private lateinit var ivAvatar: ImageView
    private lateinit var tvName: TextView
    private lateinit var tvStatus: TextView
    private lateinit var tvTimer: TextView
    private lateinit var btnEndCall: ImageButton
    private lateinit var btnMute: ImageButton
    private lateinit var btnSpeaker: ImageButton
    private lateinit var btnHold: ImageButton
    private lateinit var btnKeypad: ImageButton
    private lateinit var btnFlipCamera: ImageButton
    private lateinit var layoutVideo: View
    private lateinit var layoutAudio: View

    private var isMuted = false
    private var isSpeaker = false
    private var isVideo = false
    private var callSeconds = 0L
    private var callStarted = false
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            callSeconds++
            tvTimer.text = DateTimeUtils.formatDuration(callSeconds)
            handler.postDelayed(this, 1000)
        }
    }

    private lateinit var contactName: String
    private lateinit var contactPhoto: String
    private lateinit var phoneNumber: String
    private lateinit var convId: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_call)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        contactName = intent.getStringExtra("contactName") ?: "Unknown"
        contactPhoto = intent.getStringExtra("contactPhoto") ?: ""
        phoneNumber = intent.getStringExtra("phoneNumber") ?: ""
        convId = intent.getStringExtra("conversationId") ?: ""
        isVideo = intent.getBooleanExtra("isVideo", false)

        bindViews()
        setupUI()
        startCall()
    }

    private fun bindViews() {
        ivAvatar = findViewById(R.id.ivAvatar)
        tvName = findViewById(R.id.tvContactName)
        tvStatus = findViewById(R.id.tvCallStatus)
        tvTimer = findViewById(R.id.tvCallTimer)
        btnEndCall = findViewById(R.id.btnEndCall)
        btnMute = findViewById(R.id.btnMute)
        btnSpeaker = findViewById(R.id.btnSpeaker)
        btnHold = findViewById(R.id.btnHold)
        btnKeypad = findViewById(R.id.btnKeypad)
        btnFlipCamera = findViewById(R.id.btnFlipCamera)
        layoutVideo = findViewById(R.id.layoutVideo)
        layoutAudio = findViewById(R.id.layoutAudioControls)
    }

    private fun setupUI() {
        ivAvatar.loadCircle(contactPhoto)
        tvName.text = contactName
        tvStatus.text = "Calling…"
        tvTimer.visibility = View.GONE

        if (isVideo) {
            layoutVideo.visibility = View.VISIBLE
            btnFlipCamera.visibility = View.VISIBLE
        } else {
            layoutVideo.visibility = View.GONE
            btnFlipCamera.visibility = View.GONE
        }

        btnEndCall.setOnClickListener { endCall() }
        btnMute.setOnClickListener { toggleMute() }
        btnSpeaker.setOnClickListener { toggleSpeaker() }
        btnHold.setOnClickListener { toggleHold() }
        btnKeypad.setOnClickListener { showKeypad() }
        btnFlipCamera.setOnClickListener { /* Flip camera */ }
    }

    private fun startCall() {
        if (isVideo) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO), 200)
                return
            }
        }
        // Simulate call connecting
        handler.postDelayed({
            tvStatus.text = "Connected"
            tvTimer.visibility = View.VISIBLE
            callStarted = true
            handler.post(tick)
        }, 2000)
    }

    private fun toggleMute() {
        isMuted = !isMuted
        btnMute.setImageResource(if (isMuted) R.drawable.ic_mic_off else R.drawable.ic_mic)
        btnMute.alpha = if (isMuted) 0.6f else 1f
    }

    private fun toggleSpeaker() {
        isSpeaker = !isSpeaker
        btnSpeaker.setImageResource(if (isSpeaker) R.drawable.ic_volume_up else R.drawable.ic_volume_down)
        btnSpeaker.alpha = if (isSpeaker) 1f else 0.6f
        val am = getSystemService(AUDIO_SERVICE) as android.media.AudioManager
        am.isSpeakerphoneOn = isSpeaker
    }

    private fun toggleHold() {
        if (callStarted) {
            // Pause timer
            handler.removeCallbacks(tick)
            tvStatus.text = "On hold"
        }
    }

    private fun showKeypad() {
        // Show DTMF keypad
    }

    private fun endCall() {
        handler.removeCallbacks(tick)
        val log = CallLog(
            id = UUID.randomUUID().toString(),
            contactName = contactName,
            phoneNumber = phoneNumber,
            type = CallType.OUTGOING,
            channel = MessageChannel.INTERNET,
            duration = callSeconds * 1000,
            timestamp = System.currentTimeMillis(),
            status = if (callStarted) CallStatus.COMPLETED else CallStatus.MISSED
        )
        CoroutineScope(Dispatchers.IO).launch { callRepo.insert(log) }
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(tick)
    }
}
