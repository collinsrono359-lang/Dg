package com.chatworld.app.ui.autoreply

import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.switchmaterial.SwitchMaterial
import com.chatworld.app.R
import com.chatworld.app.data.models.AutoReply
import com.chatworld.app.data.models.MatchType
import com.chatworld.app.data.models.MessageChannel
import com.chatworld.app.data.repository.AutoReplyRepository
import com.chatworld.app.utils.toast
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@AndroidEntryPoint
class AutoReplyActivity : AppCompatActivity() {

    @Inject lateinit var repo: AutoReplyRepository

    private lateinit var rv: RecyclerView
    private lateinit var tvEmpty: TextView
    private lateinit var adapter: AutoReplyAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_auto_reply)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.apply { title = "Auto Reply"; setDisplayHomeAsUpEnabled(true) }

        rv = findViewById(R.id.rvAutoReplies)
        tvEmpty = findViewById(R.id.tvEmpty)
        rv.layoutManager = LinearLayoutManager(this)

        adapter = AutoReplyAdapter(
            onToggle = { r -> lifecycleScope.launch { repo.update(r) } },
            onEdit   = { r -> showEditDialog(r) },
            onDelete = { r -> lifecycleScope.launch { repo.delete(r) } }
        )
        rv.adapter = adapter

        findViewById<FloatingActionButton>(R.id.fabAdd).setOnClickListener { showEditDialog(null) }

        lifecycleScope.launch {
            repo.getAll().collectLatest { list ->
                tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                adapter.submitList(list)
            }
        }
    }

    private fun showEditDialog(existing: AutoReply?) {
        val v = LayoutInflater.from(this).inflate(R.layout.dialog_auto_reply, null)
        val etTrigger  = v.findViewById<EditText>(R.id.etTrigger)
        val etResponse = v.findViewById<EditText>(R.id.etResponse)
        val spMatch    = v.findViewById<Spinner>(R.id.spMatchType)
        val spChannel  = v.findViewById<Spinner>(R.id.spChannel)

        spMatch.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            MatchType.values().map { it.name })
        spChannel.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            listOf("Internet", "SMS"))

        existing?.let {
            etTrigger.setText(it.trigger)
            etResponse.setText(it.response)
            spMatch.setSelection(MatchType.values().indexOf(it.matchType))
            spChannel.setSelection(if (it.channel == MessageChannel.SMS) 1 else 0)
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(if (existing == null) "New Auto Reply" else "Edit Auto Reply")
            .setView(v)
            .setPositiveButton("Save") { _, _ ->
                val trigger  = etTrigger.text?.toString()?.trim() ?: ""
                val response = etResponse.text?.toString()?.trim() ?: ""
                if (trigger.isBlank() || response.isBlank()) { toast("Fill both fields"); return@setPositiveButton }
                val rule = AutoReply(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    trigger = trigger,
                    response = response,
                    matchType = MatchType.values()[spMatch.selectedItemPosition],
                    channel = if (spChannel.selectedItemPosition == 1) MessageChannel.SMS else MessageChannel.INTERNET,
                    isEnabled = existing?.isEnabled ?: true
                )
                lifecycleScope.launch {
                    if (existing == null) repo.upsert(rule) else repo.update(rule)
                    toast("Saved")
                }
            }
            .setNegativeButton("Cancel", null).show()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}

class AutoReplyAdapter(
    private val onToggle: (AutoReply) -> Unit,
    private val onEdit: (AutoReply) -> Unit,
    private val onDelete: (AutoReply) -> Unit
) : androidx.recyclerview.widget.ListAdapter<AutoReply, AutoReplyAdapter.VH>(DIFF) {

    companion object {
        val DIFF = object : androidx.recyclerview.widget.DiffUtil.ItemCallback<AutoReply>() {
            override fun areItemsTheSame(a: AutoReply, b: AutoReply) = a.id == b.id
            override fun areContentsTheSame(a: AutoReply, b: AutoReply) = a == b
        }
    }

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvTrigger: TextView   = v.findViewById(R.id.tvTrigger)
        val tvResponse: TextView  = v.findViewById(R.id.tvResponse)
        val tvMatchType: TextView = v.findViewById(R.id.tvMatchType)
        val swEnabled: SwitchMaterial = v.findViewById(R.id.swEnabled)
        val btnEdit: ImageButton  = v.findViewById(R.id.btnEdit)
        val btnDelete: ImageButton = v.findViewById(R.id.btnDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, type: Int) = VH(
        LayoutInflater.from(parent.context).inflate(R.layout.item_auto_reply, parent, false)
    )

    override fun onBindViewHolder(h: VH, pos: Int) {
        val r = getItem(pos)
        h.tvTrigger.text  = "Trigger: \"${r.trigger}\""
        h.tvResponse.text = "Reply: \"${r.response}\""
        h.tvMatchType.text = "${r.matchType.name} · ${r.channel.name}"
        h.swEnabled.isChecked = r.isEnabled
        h.swEnabled.setOnCheckedChangeListener { _, v -> onToggle(r.copy(isEnabled = v)) }
        h.btnEdit.setOnClickListener { onEdit(r) }
        h.btnDelete.setOnClickListener { onDelete(r) }
    }
}
