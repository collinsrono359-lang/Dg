package com.chatworld.app.ui.calls

import android.content.Intent
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.chatworld.app.R
import com.chatworld.app.data.models.CallLog
import com.chatworld.app.data.models.CallStatus
import com.chatworld.app.data.models.CallType
import com.chatworld.app.data.models.MessageChannel
import com.chatworld.app.data.repository.CallRepository
import com.chatworld.app.utils.PreferencesManager
import com.chatworld.app.utils.loadCircle
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@AndroidEntryPoint
class IncomingCallActivity : AppCompatActivity() {

    @Inject lateinit var callRepo: CallRepository
    @Inject lateinit var prefs: PreferencesManager

    private lateinit var ivAvatar: ImageView
    private lateinit var tvCallerName: TextView
    private lateinit var tvCallerInfo: TextView
    private lateinit var tvSimInfo: TextView
    private lateinit var btnAnswer: ImageButton
    private lateinit var btnDecline: ImageButton
    private lateinit var btnMessage: ImageButton

    private var ringtone: MediaPlayer? = null
    private val timeoutHandler = Handler(Looper.getMainLooper())

    private lateinit var callerName: String
    private lateinit var callerPhoto: String
    private lateinit var callerPhone: String
    private lateinit var simName: String
    private var simSlot: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Show on lock screen, keep screen on
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        setContentView(R.layout.activity_incoming_call)

        callerName  = intent.getStringExtra("callerName") ?: "Unknown"
        callerPhoto = intent.getStringExtra("callerPhoto") ?: ""
        callerPhone = intent.getStringExtra("callerPhone") ?: ""
        simName     = intent.getStringExtra("simName") ?: "SIM 1"
        simSlot     = intent.getIntExtra("simSlot", 0)

        bindViews()
        setupUI()
        playRingtone()
        startMissedCallTimeout()
    }

    private fun bindViews() {
        ivAvatar      = findViewById(R.id.ivAvatar)
        tvCallerName  = findViewById(R.id.tvCallerName)
        tvCallerInfo  = findViewById(R.id.tvCallerInfo)
        tvSimInfo     = findViewById(R.id.tvSimInfo)
        btnAnswer     = findViewById(R.id.btnAnswer)
        btnDecline    = findViewById(R.id.btnDecline)
        btnMessage    = findViewById(R.id.btnQuickMessage)
    }

    private fun setupUI() {
        if (callerPhoto.isNotBlank()) ivAvatar.loadCircle(callerPhoto)
        tvCallerName.text = callerName
        tvCallerInfo.text = callerPhone.ifBlank { "Incoming call" }
        tvSimInfo.text = "Incoming via $simName"

        btnAnswer.setOnClickListener { answerCall() }
        btnDecline.setOnClickListener { declineCall() }
        btnMessage.setOnClickListener { sendQuickMessage() }
    }

    private fun answerCall() {
        stopRingtone()
        timeoutHandler.removeCallbacksAndMessages(null)
        startActivity(Intent(this, CallActivity::class.java).apply {
            putExtra("contactName", callerName)
            putExtra("contactPhoto", callerPhoto)
            putExtra("phoneNumber", callerPhone)
            putExtra("simName", simName)
            putExtra("simSlot", simSlot)
            putExtra("isVideo", false)
            putExtra("isIncoming", true)
        })
        finish()
    }

    private fun declineCall() {
        stopRingtone()
        timeoutHandler.removeCallbacksAndMessages(null)
        logCall(CallStatus.REJECTED)
        finish()
    }

    private fun sendQuickMessage() {
        stopRingtone()
        timeoutHandler.removeCallbacksAndMessages(null)
        logCall(CallStatus.REJECTED)
        // Could navigate to chat here
        finish()
    }

    private fun startMissedCallTimeout() {
        // Auto-decline after 30 seconds if not answered
        timeoutHandler.postDelayed({
            stopRingtone()
            logCall(CallStatus.MISSED)
            finish()
        }, 30_000L)
    }

    private fun playRingtone() {
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val am = getSystemService(AUDIO_SERVICE) as AudioManager
            if (am.ringerMode == AudioManager.RINGER_MODE_SILENT) return
            ringtone = MediaPlayer().apply {
                setAudioStreamType(AudioManager.STREAM_RING)
                setDataSource(this@IncomingCallActivity, uri)
                isLooping = true
                prepare()
                start()
            }
        }
    }

    private fun stopRingtone() {
        runCatching { ringtone?.stop(); ringtone?.release(); ringtone = null }
    }

    private fun logCall(status: CallStatus) {
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                callRepo.insert(CallLog(
                    id = UUID.randomUUID().toString(),
                    contactName = callerName,
                    phoneNumber = callerPhone,
                    simCarrier = simName,
                    simSlot = simSlot,
                    type = CallType.INCOMING,
                    channel = MessageChannel.SMS,
                    duration = 0L,
                    timestamp = System.currentTimeMillis(),
                    status = status
                ))
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopRingtone()
        timeoutHandler.removeCallbacksAndMessages(null)
    }
}
