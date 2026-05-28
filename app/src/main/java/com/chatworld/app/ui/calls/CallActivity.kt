package com.chatworld.app.ui.calls

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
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
import com.chatworld.app.utils.SimCardDetector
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
    @Inject lateinit var simDetector: SimCardDetector

    private lateinit var ivAvatar: ImageView
    private lateinit var tvName: TextView
    private lateinit var tvStatus: TextView
    private lateinit var tvTimer: TextView
    private lateinit var tvSimBadge: TextView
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
    private var isOnHold = false
    private var isVideo = false
    private var isIncoming = false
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
    private lateinit var simName: String
    private var simSlot: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_call)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        contactName = intent.getStringExtra("contactName") ?: "Unknown"
        contactPhoto = intent.getStringExtra("contactPhoto") ?: ""
        phoneNumber = intent.getStringExtra("phoneNumber") ?: ""
        simName = intent.getStringExtra("simName") ?: getDefaultSimName()
        simSlot = intent.getIntExtra("simSlot", 0)
        isVideo = intent.getBooleanExtra("isVideo", false)
        isIncoming = intent.getBooleanExtra("isIncoming", false)

        bindViews()
        setupUI()
        if (!isIncoming) initiateCall()
        else {
            // Already answered (came from IncomingCallActivity)
            tvStatus.text = "Connected"
            tvTimer.visibility = View.VISIBLE
            callStarted = true
            handler.post(tick)
        }
    }

    private fun bindViews() {
        ivAvatar     = findViewById(R.id.ivAvatar)
        tvName       = findViewById(R.id.tvContactName)
        tvStatus     = findViewById(R.id.tvCallStatus)
        tvTimer      = findViewById(R.id.tvCallTimer)
        tvSimBadge   = findViewById(R.id.tvSimBadge)
        btnEndCall   = findViewById(R.id.btnEndCall)
        btnMute      = findViewById(R.id.btnMute)
        btnSpeaker   = findViewById(R.id.btnSpeaker)
        btnHold      = findViewById(R.id.btnHold)
        btnKeypad    = findViewById(R.id.btnKeypad)
        btnFlipCamera = findViewById(R.id.btnFlipCamera)
        layoutVideo  = findViewById(R.id.layoutVideo)
        layoutAudio  = findViewById(R.id.layoutAudioControls)
    }

    private fun setupUI() {
        if (contactPhoto.isNotBlank()) ivAvatar.loadCircle(contactPhoto)
        tvName.text = contactName
        tvStatus.text = if (isIncoming) "Connected" else "Calling via $simName…"
        tvTimer.visibility = if (isIncoming) View.VISIBLE else View.GONE
        tvSimBadge.text = simName
        tvSimBadge.visibility = View.VISIBLE

        layoutVideo.visibility = if (isVideo) View.VISIBLE else View.GONE
        btnFlipCamera.visibility = if (isVideo) View.VISIBLE else View.GONE

        btnEndCall.setOnClickListener { endCall() }
        btnMute.setOnClickListener { toggleMute() }
        btnSpeaker.setOnClickListener { toggleSpeaker() }
        btnHold.setOnClickListener { toggleHold() }
        btnKeypad.setOnClickListener { showKeypad() }
        btnFlipCamera.setOnClickListener { /* flip camera */ }
    }

    /** For outgoing calls: use SIM via ACTION_CALL */
    @SuppressLint("MissingPermission")
    private fun initiateCall() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CALL_PHONE), 200)
            return
        }

        if (phoneNumber.isNotBlank()) {
            // Initiate real SIM call via system dialer
            val sim = simDetector.getSimBySlot(simSlot) ?: simDetector.getDefaultSim()
            val callIntent = simDetector.makeCall(phoneNumber, sim?.subscriptionId ?: -1)
            startActivity(callIntent)
        }

        // Simulate connected after 2s for the UI
        handler.postDelayed({
            tvStatus.text = "Connected via $simName"
            tvTimer.visibility = View.VISIBLE
            callStarted = true
            handler.post(tick)
        }, 2000)
    }

    private fun toggleMute() {
        isMuted = !isMuted
        btnMute.setImageResource(if (isMuted) R.drawable.ic_mic_off else R.drawable.ic_mic)
        btnMute.alpha = if (isMuted) 0.6f else 1f
        val am = getSystemService(AUDIO_SERVICE) as android.media.AudioManager
        am.isMicrophoneMute = isMuted
    }

    private fun toggleSpeaker() {
        isSpeaker = !isSpeaker
        btnSpeaker.setImageResource(if (isSpeaker) R.drawable.ic_volume_up else R.drawable.ic_volume_down)
        btnSpeaker.alpha = if (isSpeaker) 1f else 0.6f
        val am = getSystemService(AUDIO_SERVICE) as android.media.AudioManager
        am.isSpeakerphoneOn = isSpeaker
    }

    private fun toggleHold() {
        isOnHold = !isOnHold
        if (isOnHold) {
            handler.removeCallbacks(tick)
            tvStatus.text = "On hold"
        } else {
            tvStatus.text = "Connected via $simName"
            handler.post(tick)
        }
        btnHold.alpha = if (isOnHold) 0.6f else 1f
    }

    private fun showKeypad() {
        // Show DTMF keypad bottom sheet
    }

    private fun endCall() {
        handler.removeCallbacks(tick)
        val log = CallLog(
            id = UUID.randomUUID().toString(),
            contactName = contactName,
            phoneNumber = phoneNumber,
            simCarrier = simName,
            simSlot = simSlot,
            type = if (isIncoming) CallType.INCOMING else CallType.OUTGOING,
            channel = MessageChannel.SMS, // always SIM for voice calls
            duration = callSeconds * 1000,
            timestamp = System.currentTimeMillis(),
            status = if (callStarted) CallStatus.COMPLETED else CallStatus.MISSED
        )
        CoroutineScope(Dispatchers.IO).launch { runCatching { callRepo.insert(log) } }
        finish()
    }

    private fun getDefaultSimName(): String {
        val sim = simDetector.getDefaultSim()
        return sim?.let { "SIM${it.slotIndex + 1} ${it.carrierName}" } ?: "SIM 1"
    }

    override fun onRequestPermissionsResult(req: Int, perms: Array<String>, results: IntArray) {
        super.onRequestPermissionsResult(req, perms, results)
        if (req == 200 && results.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            initiateCall()
        } else {
            tvStatus.text = "Call permission denied"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(tick)
    }
}
