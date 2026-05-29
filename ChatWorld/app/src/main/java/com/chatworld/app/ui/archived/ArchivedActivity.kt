package com.chatworld.app.ui.archived

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chatworld.app.R
import com.chatworld.app.data.models.Conversation
import com.chatworld.app.data.repository.ConversationRepository
import com.chatworld.app.ui.chats.ConversationAdapter
import com.chatworld.app.ui.chat.ChatActivity
import com.chatworld.app.utils.toast
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ArchivedActivity : AppCompatActivity() {

    @Inject lateinit var convRepo: ConversationRepository

    private lateinit var rv: RecyclerView
    private lateinit var tvEmpty: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_archived)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.apply { title = "Archived Chats"; setDisplayHomeAsUpEnabled(true) }
        rv = findViewById(R.id.rvArchived)
        tvEmpty = findViewById(R.id.tvEmpty)
        rv.layoutManager = LinearLayoutManager(this)

        val adapter = ConversationAdapter(
            onOpen = { conv -> openChat(conv) },
            onLongPress = { conv -> showOptions(conv) }
        )
        rv.adapter = adapter

        lifecycleScope.launch {
            convRepo.getArchivedConversations().collectLatest { list ->
                tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                adapter.submitList(list)
            }
        }
    }

    private fun openChat(conv: Conversation) {
        startActivity(Intent(this, ChatActivity::class.java).apply {
            putExtra("conversationId", conv.id)
            putExtra("contactName", conv.groupName)
        })
    }

    private fun showOptions(conv: Conversation) {
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle("Options")
            .setItems(arrayOf("Unarchive")) { _, _ ->
                lifecycleScope.launch { convRepo.setArchive(conv.id, false); toast("Unarchived") }
            }.show()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}
