package com.chatworld.app.ui.permissions

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chatworld.app.R
import com.chatworld.app.ui.main.MainActivity
import com.chatworld.app.utils.toast

class PermissionsActivity : AppCompatActivity() {

    data class PermItem(val name: String, val desc: String, val permission: String, var granted: Boolean)

    private val permissions = mutableListOf(
        PermItem("Contacts", "Sync contacts to find friends on ChatWorld", Manifest.permission.READ_CONTACTS, false),
        PermItem("Phone", "Make calls and detect SIM cards", Manifest.permission.READ_PHONE_STATE, false),
        PermItem("SMS", "Send and receive SMS messages", Manifest.permission.RECEIVE_SMS, false),
        PermItem("Camera", "Take photos to share in chats", Manifest.permission.CAMERA, false),
        PermItem("Microphone", "Send voice messages and make calls", Manifest.permission.RECORD_AUDIO, false),
        PermItem("Storage", "Access photos and files to share", Manifest.permission.READ_EXTERNAL_STORAGE, false)
    ).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            removeIf { it.permission == Manifest.permission.READ_EXTERNAL_STORAGE }
            add(PermItem("Media", "Access photos and videos", Manifest.permission.READ_MEDIA_IMAGES, false))
            add(PermItem("Notifications", "Receive message notifications", Manifest.permission.POST_NOTIFICATIONS, false))
        }
    }

    private lateinit var adapter: PermissionsAdapter
    private val RC_PERM = 200

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_permissions)
        checkGranted()
        adapter = PermissionsAdapter(permissions) { grantAll() }
        val rv = findViewById<RecyclerView>(R.id.rvPermissions)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter
        findViewById<Button>(R.id.btnGrantAll).setOnClickListener { grantAll() }
        findViewById<Button>(R.id.btnSkip).setOnClickListener { proceed() }
    }

    private fun checkGranted() {
        permissions.forEach { p ->
            p.granted = ContextCompat.checkSelfPermission(this, p.permission) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun grantAll() {
        val needed = permissions.filter { !it.granted }.map { it.permission }.toTypedArray()
        if (needed.isEmpty()) { proceed(); return }
        ActivityCompat.requestPermissions(this, needed, RC_PERM)
    }

    override fun onRequestPermissionsResult(rc: Int, perms: Array<String>, results: IntArray) {
        super.onRequestPermissionsResult(rc, perms, results)
        if (rc == RC_PERM) {
            checkGranted(); adapter.notifyDataSetChanged()
            if (permissions.all { it.granted }) proceed()
        }
    }

    private fun proceed() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}

class PermissionsAdapter(
    private val items: List<PermissionsActivity.PermItem>,
    private val onGrant: () -> Unit
) : RecyclerView.Adapter<PermissionsAdapter.VH>() {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val name: TextView = v.findViewById(R.id.tvPermName)
        val desc: TextView = v.findViewById(R.id.tvPermDesc)
        val status: ImageView = v.findViewById(R.id.ivPermStatus)
    }

    override fun onCreateViewHolder(parent: ViewGroup, type: Int) = VH(
        LayoutInflater.from(parent.context).inflate(R.layout.item_permission, parent, false)
    )

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, pos: Int) {
        val item = items[pos]
        h.name.text = item.name
        h.desc.text = item.desc
        h.status.setImageResource(
            if (item.granted) R.drawable.ic_check_circle else R.drawable.ic_close
        )
    }
}
