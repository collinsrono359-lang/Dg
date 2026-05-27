package com.chatworld.app.ui.starred

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chatworld.app.R
import com.chatworld.app.data.models.Message
import com.chatworld.app.data.repository.MessageRepository
import com.chatworld.app.utils.PreferencesManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class StarredActivity : AppCompatActivity() {

    @Inject lateinit var msgRepo: MessageRepository
    @Inject lateinit var prefs: PreferencesManager

    private lateinit var rv: RecyclerView
    private lateinit var tvEmpty: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_starred)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.apply { title = "Starred Messages"; setDisplayHomeAsUpEnabled(true) }
        rv = findViewById(R.id.rvStarred)
        tvEmpty = findViewById(R.id.tvEmpty)
        rv.layoutManager = LinearLayoutManager(this)

        val adapter = StarredAdapter(
            onUnstar = { msg -> lifecycleScope.launch { msgRepo.setStarred(msg.id, false) } },
            onCopy   = { msg -> copyToClipboard(msg.content) }
        )
        rv.adapter = adapter

        lifecycleScope.launch {
            msgRepo.getStarredMessages().collectLatest { list ->
                tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                adapter.submitList(list)
            }
        }
    }

    private fun copyToClipboard(text: String) {
        val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("message", text))
        android.widget.Toast.makeText(this, "Copied", android.widget.Toast.LENGTH_SHORT).show()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}

import android.view.*
import android.widget.*
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.chatworld.app.R
import com.chatworld.app.data.models.Message
import com.chatworld.app.utils.DateTimeUtils

class StarredAdapter(
    private val onUnstar: (Message) -> Unit,
    private val onCopy: (Message) -> Unit
) : ListAdapter<Message, StarredAdapter.VH>(DIFF) {

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<Message>() {
            override fun areItemsTheSame(a: Message, b: Message) = a.id == b.id
            override fun areContentsTheSame(a: Message, b: Message) = a == b
        }
    }

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvContent: TextView = v.findViewById(R.id.tvContent)
        val tvTime: TextView    = v.findViewById(R.id.tvTime)
        val tvChannel: TextView = v.findViewById(R.id.tvChannel)
        val btnUnstar: ImageButton = v.findViewById(R.id.btnUnstar)
        val btnCopy: ImageButton   = v.findViewById(R.id.btnCopy)
    }

    override fun onCreateViewHolder(parent: ViewGroup, type: Int) = VH(
        LayoutInflater.from(parent.context).inflate(R.layout.item_starred_message, parent, false)
    )

    override fun onBindViewHolder(h: VH, pos: Int) {
        val msg = getItem(pos)
        h.tvContent.text = msg.content
        h.tvTime.text = DateTimeUtils.formatMessageTime(msg.timestamp)
        h.tvChannel.text = msg.channel.name
        h.btnUnstar.setOnClickListener { onUnstar(msg) }
        h.btnCopy.setOnClickListener { onCopy(msg) }
    }
}
