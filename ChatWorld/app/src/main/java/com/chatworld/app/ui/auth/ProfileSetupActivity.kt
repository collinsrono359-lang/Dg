package com.chatworld.app.ui.auth

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import com.chatworld.app.R
import com.chatworld.app.data.models.User
import com.chatworld.app.data.repository.UserRepository
import com.chatworld.app.ui.main.MainActivity
import com.chatworld.app.utils.PreferencesManager
import com.chatworld.app.utils.toast
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@AndroidEntryPoint
class ProfileSetupActivity : AppCompatActivity() {

    @Inject lateinit var userRepo: UserRepository
    @Inject lateinit var prefs: PreferencesManager
    @Inject lateinit var auth: FirebaseAuth
    @Inject lateinit var storage: FirebaseStorage

    private lateinit var ivAvatar: ImageView
    private lateinit var etName: EditText
    private lateinit var etUsername: EditText
    private lateinit var etBio: EditText
    private lateinit var spinnerStatus: Spinner
    private lateinit var btnSave: Button
    private lateinit var progress: ProgressBar

    private var photoUri: Uri? = null

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { photoUri = it; Glide.with(this).load(it).circleCrop().into(ivAvatar) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile_setup)
        ivAvatar = findViewById(R.id.ivAvatar)
        etName = findViewById(R.id.etName)
        etUsername = findViewById(R.id.etUsername)
        etBio = findViewById(R.id.etBio)
        spinnerStatus = findViewById(R.id.spinnerStatus)
        btnSave = findViewById(R.id.btnSave)
        progress = findViewById(R.id.progressBar)

        val statuses = listOf("Available","Busy","At work","At school","In a meeting","Do not disturb","Custom…")
        spinnerStatus.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, statuses)

        ivAvatar.setOnClickListener { pickImage.launch("image/*") }
        btnSave.setOnClickListener { saveProfile() }
    }

    private fun saveProfile() {
        val name = etName.text?.toString()?.trim() ?: ""
        val username = etUsername.text?.toString()?.trim()?.lowercase() ?: ""
        val bio = etBio.text?.toString()?.trim() ?: ""
        val status = spinnerStatus.selectedItem?.toString() ?: "Available"
        if (name.length < 2) { toast("Enter your name (min 2 chars)"); return }
        if (username.isNotBlank() && !username.matches(Regex("[a-z0-9._]{3,20}"))) {
            toast("Username: 3-20 lowercase letters, digits, _ ."); return
        }
        lifecycleScope.launch {
            progress.visibility = View.VISIBLE
            btnSave.isEnabled = false
            try {
                val uid = prefs.currentUserId
                var photoUrl = ""
                photoUri?.let { uri ->
                    val ref = storage.reference.child("avatars/$uid.jpg")
                    ref.putFile(uri).await()
                    photoUrl = ref.downloadUrl.await().toString()
                }
                val user = User(
                    uid = uid,
                    displayName = name,
                    username = username,
                    bio = bio,
                    status = status,
                    phoneNumber = prefs.currentUserPhone,
                    photoUrl = photoUrl,
                    createdAt = System.currentTimeMillis()
                )
                userRepo.upsertUser(user)
                prefs.currentUserName = name
                prefs.currentUserPhoto = photoUrl
                startActivity(Intent(this@ProfileSetupActivity, MainActivity::class.java))
                finish()
            } catch (e: Exception) {
                toast("Failed: ${e.message}")
            } finally {
                progress.visibility = View.GONE
                btnSave.isEnabled = true
            }
        }
    }
}
