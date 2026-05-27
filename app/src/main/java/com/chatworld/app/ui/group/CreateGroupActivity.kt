package com.chatworld.app.ui.group

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.firebase.storage.FirebaseStorage
import com.chatworld.app.R
import com.chatworld.app.data.models.Contact
import com.chatworld.app.data.models.Conversation
import com.chatworld.app.data.repository.ContactRepository
import com.chatworld.app.data.repository.ConversationRepository
import com.chatworld.app.ui.chat.ChatActivity
import com.chatworld.app.utils.PreferencesManager
import com.chatworld.app.utils.toast
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject

@AndroidEntryPoint
class CreateGroupActivity : AppCompatActivity() {

    @Inject lateinit var contactRepo: ContactRepository
    @Inject lateinit var convRepo: ConversationRepository
    @Inject lateinit var prefs: PreferencesManager
    @Inject lateinit var storage: FirebaseStorage

    private lateinit var ivGroupPhoto: ImageView
    private lateinit var etGroupName: EditText
    private lateinit var etDescription: EditText
    private lateinit var rvContacts: RecyclerView
    private lateinit var rvSelected: RecyclerView
    private lateinit var btnCreate: Button
    private lateinit var progressBar: ProgressBar
    private lateinit var tvSelectedCount: TextView

    private val selectedMembers = mutableSetOf<Contact>()
    private lateinit var contactAdapter: GroupContactSelectAdapter
    private lateinit var selectedAdapter: GroupSelectedAdapter
    private var groupPhotoUri: Uri? = null

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { groupPhotoUri = it; Glide.with(this).load(it).circleCrop().into(ivGroupPhoto) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_create_group)
        bindViews()
        loadContacts()
        setupButtons()
    }

    private fun bindViews() {
        ivGroupPhoto   = findViewById(R.id.ivGroupPhoto)
        etGroupName    = findViewById(R.id.etGroupName)
        etDescription  = findViewById(R.id.etDescription)
        rvContacts     = findViewById(R.id.rvContacts)
        rvSelected     = findViewById(R.id.rvSelected)
        btnCreate      = findViewById(R.id.btnCreate)
        progressBar    = findViewById(R.id.progressBar)
        tvSelectedCount= findViewById(R.id.tvSelectedCount)

        contactAdapter = GroupContactSelectAdapter(
            onToggle = { contact, selected ->
                if (selected) selectedMembers.add(contact) else selectedMembers.remove(contact)
                updateSelectedUI()
            }
        )
        selectedAdapter = GroupSelectedAdapter { contact ->
            selectedMembers.remove(contact)
            contactAdapter.deselect(contact)
            updateSelectedUI()
        }
        rvContacts.layoutManager = LinearLayoutManager(this)
        rvContacts.adapter = contactAdapter
        rvSelected.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        rvSelected.adapter = selectedAdapter
    }

    private fun loadContacts() {
        lifecycleScope.launch {
            val contacts = contactRepo.getAll().first()
            contactAdapter.submitList(contacts)
        }
    }

    private fun setupButtons() {
        ivGroupPhoto.setOnClickListener { pickImage.launch("image/*") }
        btnCreate.setOnClickListener { createGroup() }
        findViewById<View>(R.id.btnBack)?.setOnClickListener { finish() }
    }

    private fun updateSelectedUI() {
        val count = selectedMembers.size
        tvSelectedCount.text = if (count == 0) "Select members" else "$count selected"
        selectedAdapter.submitList(selectedMembers.toList())
        btnCreate.isEnabled = count >= 1 && etGroupName.text?.isNotBlank() == true
    }

    private fun createGroup() {
        val name = etGroupName.text?.toString()?.trim() ?: ""
        val desc = etDescription.text?.toString()?.trim() ?: ""
        if (name.length < 2) { toast("Enter group name (min 2 chars)"); return }
        if (selectedMembers.isEmpty()) { toast("Add at least 1 member"); return }

        lifecycleScope.launch {
            progressBar.visibility = View.VISIBLE
            btnCreate.isEnabled = false
            try {
                val myUid = prefs.currentUserId
                val memberIds = selectedMembers.map { it.uid }.filter { it.isNotBlank() }.toMutableList()
                memberIds.add(0, myUid)

                var photoUrl = ""
                groupPhotoUri?.let { uri ->
                    val groupId = UUID.randomUUID().toString()
                    val ref = storage.reference.child("groups/$groupId.jpg")
                    ref.putFile(uri).await()
                    photoUrl = ref.downloadUrl.await().toString()
                }

                val groupId = UUID.randomUUID().toString()
                val conv = Conversation(
                    id = groupId,
                    participantIds = memberIds,
                    isGroup = true,
                    groupName = name,
                    groupDescription = desc,
                    groupPhotoUrl = photoUrl,
                    adminIds = listOf(myUid),
                    updatedAt = System.currentTimeMillis(),
                    createdAt = System.currentTimeMillis()
                )
                convRepo.createGroupConversation(conv)

                toast("Group '$name' created!")
                val intent = android.content.Intent(this@CreateGroupActivity, ChatActivity::class.java).apply {
                    putExtra("conversationId", groupId)
                    putExtra("contactName", name)
                    putExtra("isGroup", true)
                }
                startActivity(intent)
                finish()
            } catch (e: Exception) {
                toast("Failed: ${e.message}")
            } finally {
                progressBar.visibility = View.GONE
                btnCreate.isEnabled = true
            }
        }
    }
}
