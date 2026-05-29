package com.chatworld.app.ui.devices

import android.graphics.Bitmap
import android.os.Bundle
import android.util.Log
import android.view.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.chatworld.app.R
import com.chatworld.app.data.supabase.LinkedDevice
import com.chatworld.app.data.supabase.LinkedDevicesSource
import com.chatworld.app.utils.DeviceFingerprint
import com.chatworld.app.utils.NetworkUtils
import com.chatworld.app.utils.PreferencesManager
import com.chatworld.app.utils.toast
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

private const val TAG = "LinkedDevicesActivity"

@AndroidEntryPoint
class LinkedDevicesActivity : AppCompatActivity() {

    @Inject lateinit var devicesSource: LinkedDevicesSource
    @Inject lateinit var prefs: PreferencesManager
    @Inject lateinit var networkUtils: NetworkUtils
    @Inject lateinit var fingerprint: DeviceFingerprint

    private lateinit var rvDevices: RecyclerView
    private lateinit var tvEmpty: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var btnShowQr: Button
    private lateinit var tvDeviceCount: TextView
    private lateinit var tvNetworkError: TextView
    private lateinit var tvCurrentDevice: TextView
    private lateinit var tvGuidance: TextView

    private val adapter = DevicesAdapter(::onDisconnect)
    private var currentDevices = listOf<LinkedDevice>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_linked_devices)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.apply { title = "Linked Devices"; setDisplayHomeAsUpEnabled(true) }

        rvDevices       = findViewById(R.id.rvLinkedDevices)
        tvEmpty         = findViewById(R.id.tvEmpty)
        progressBar     = findViewById(R.id.progressBar)
        btnShowQr       = findViewById(R.id.btnShowQr)
        tvDeviceCount   = findViewById(R.id.tvDeviceCount)
        tvNetworkError  = findViewById(R.id.tvNetworkError)
        tvCurrentDevice = findViewById(R.id.tvCurrentDevice)
        tvGuidance      = findViewById(R.id.tvGuidance)

        rvDevices.layoutManager = LinearLayoutManager(this)
        rvDevices.adapter = adapter

        tvCurrentDevice.text = "This device: ${fingerprint.deviceName}"

        tvGuidance.text = buildString {
            appendLine("How to link a device:")
            appendLine("1. Tap \"Show QR Code\" below on this device.")
            appendLine("2. On the other device, open ChatWorld → Settings → Linked Devices → Scan QR.")
            appendLine("3. Once linked, messages and SMS notifications are shared across all your devices.")
            appendLine("\nYou can link up to 5 devices. Linked devices must be signed in to the same account.")
        }

        btnShowQr.setOnClickListener {
            if (!networkUtils.isOnline()) { toast("No internet connection"); return@setOnClickListener }
            if (!prefs.isLoggedIn || prefs.isGuest) { toast("Sign in to link devices"); return@setOnClickListener }
            if (currentDevices.size >= 5) { toast("Maximum 5 linked devices reached. Disconnect one first."); return@setOnClickListener }
            showQrDialog()
        }

        tvNetworkError.isVisible = !networkUtils.isOnline()

        if (!prefs.isLoggedIn || prefs.isGuest) {
            tvEmpty.text = "Sign in to manage linked devices."
            tvEmpty.isVisible = true
            btnShowQr.isEnabled = false
        } else {
            loadDevices()
            registerThisDevice()
        }
    }

    override fun onResume() {
        super.onResume()
        if (prefs.isLoggedIn && !prefs.isGuest) loadDevices()
    }

    private fun loadDevices() {
        progressBar.isVisible = true
        lifecycleScope.launch {
            devicesSource.getLinkedDevices(prefs.currentUserId)
                .onSuccess { devices ->
                    currentDevices = devices
                    adapter.submitList(devices, fingerprint.deviceId)
                    tvEmpty.isVisible = devices.isEmpty()
                    tvEmpty.text = "No other devices linked yet.\nTap \"Show QR Code\" to link a device."
                    tvDeviceCount.text = "${devices.size}/5 devices linked"
                    btnShowQr.isEnabled = devices.size < 5
                }
                .onFailure {
                    tvNetworkError.isVisible = true
                    tvNetworkError.text = "Could not load devices: ${it.message}"
                    Log.w(TAG, "loadDevices failed: ${it.message}")
                }
            progressBar.isVisible = false
        }
    }

    private fun registerThisDevice() {
        val uid = prefs.currentUserId
        val deviceId = fingerprint.deviceId
        if (uid.isBlank()) return
        lifecycleScope.launch {
            val recordId = if (prefs.linkedDeviceRecordId.isBlank()) {
                val id = "${uid}_${deviceId}"
                prefs.linkedDeviceRecordId = id
                id
            } else prefs.linkedDeviceRecordId

            devicesSource.linkDevice(
                LinkedDevice(
                    id = recordId,
                    userId = uid,
                    deviceId = deviceId,
                    deviceName = fingerprint.deviceName,
                    deviceType = fingerprint.deviceType,
                    isActive = true,
                    lastSeen = System.currentTimeMillis()
                )
            )
            devicesSource.touchDevice(recordId)
        }
    }

    private fun showQrDialog() {
        val uid = prefs.currentUserId
        val payload = JSONObject().apply {
            put("uid", uid)
            put("device_id", fingerprint.deviceId)
            put("name", prefs.currentUserName)
            put("ts", System.currentTimeMillis())
        }.toString()

        val qrBitmap = generateQr(payload, 512)
        val iv = ImageView(this).apply {
            setImageBitmap(qrBitmap)
            val pad = (24 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
        }

        MaterialAlertDialogBuilder(this)
            .setTitle("Scan on the other device")
            .setMessage(
                "Open ChatWorld on your other device → Settings → Linked Devices → Scan QR Code, " +
                "then scan this code. Both devices must be signed in to the same account."
            )
            .setView(iv)
            .setPositiveButton("Done", null)
            .show()
    }

    private fun generateQr(content: String, size: Int): Bitmap {
        val bits = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
        for (x in 0 until size) for (y in 0 until size)
            bmp.setPixel(x, y, if (bits[x, y]) 0xFF1A0A33.toInt() else 0xFFF3F0FF.toInt())
        return bmp
    }

    private fun onDisconnect(device: LinkedDevice) {
        val isCurrentDevice = device.deviceId == fingerprint.deviceId
        val msg = if (isCurrentDevice)
            "Disconnect this device?\n\nYou will still be signed in but this device will no longer sync with linked devices."
        else
            "Disconnect \"${device.deviceName}\"?\n\nIt will no longer sync messages with your other devices."
        MaterialAlertDialogBuilder(this)
            .setTitle("Disconnect Device")
            .setMessage(msg)
            .setPositiveButton("Disconnect") { _, _ ->
                lifecycleScope.launch {
                    progressBar.isVisible = true
                    devicesSource.disconnectDevice(device.id)
                        .onSuccess {
                            toast("Device disconnected")
                            if (isCurrentDevice) prefs.linkedDeviceRecordId = ""
                            loadDevices()
                        }
                        .onFailure { toast("Failed to disconnect: ${it.message}") }
                    progressBar.isVisible = false
                }
            }
            .setNegativeButton("Cancel", null).show()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}

// ── Adapter ───────────────────────────────────────────────────────────────────

class DevicesAdapter(
    private val onDisconnect: (LinkedDevice) -> Unit
) : RecyclerView.Adapter<DevicesAdapter.VH>() {

    private var items = listOf<LinkedDevice>()
    private var currentDeviceId = ""

    fun submitList(list: List<LinkedDevice>, myDeviceId: String) {
        items = list
        currentDeviceId = myDeviceId
        notifyDataSetChanged()
    }

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val tvName: TextView = view.findViewById(R.id.tvDeviceName)
        val tvLastSeen: TextView = view.findViewById(R.id.tvLastSeen)
        val tvType: TextView = view.findViewById(R.id.tvDeviceType)
        val tvThisDevice: TextView = view.findViewById(R.id.tvThisDevice)
        val btnDisconnect: Button = view.findViewById(R.id.btnDisconnect)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_linked_device, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val d = items[position]
        val isThis = d.deviceId == currentDeviceId
        holder.tvName.text = d.deviceName
        holder.tvType.text = d.deviceType.replaceFirstChar { it.uppercase() }
        holder.tvThisDevice.isVisible = isThis
        val now = System.currentTimeMillis()
        holder.tvLastSeen.text = when {
            isThis                           -> "Active now"
            now - d.lastSeen < 60_000        -> "Active just now"
            now - d.lastSeen < 3_600_000     -> "${(now - d.lastSeen) / 60_000}m ago"
            now - d.lastSeen < 86_400_000    -> "${(now - d.lastSeen) / 3_600_000}h ago"
            else -> "Last seen ${SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(d.lastSeen))}"
        }
        holder.btnDisconnect.setOnClickListener { onDisconnect(d) }
    }

    override fun getItemCount() = items.size
}
