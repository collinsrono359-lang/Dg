package com.chatworld.app.ui.scheduled

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.chatworld.app.R
import com.chatworld.app.data.models.MessageChannel
import com.chatworld.app.data.models.ScheduledMessage
import com.chatworld.app.data.repository.ScheduledRepository
import com.chatworld.app.utils.DateTimeUtils
import com.chatworld.app.utils.PreferencesManager
import com.chatworld.app.utils.SimCardDetector
import com.chatworld.app.utils.toast
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.*
import java.util.UUID
import javax.inject.Inject

@AndroidEntryPoint
class ScheduledActivity : AppCompatActivity() {

    @Inject lateinit var repo: ScheduledRepository
    @Inject lateinit var prefs: PreferencesManager
    @Inject lateinit var simDetector: SimCardDetector

    private lateinit var rv: RecyclerView
    private lateinit var tvEmpty: TextView
    private lateinit var adapter: ScheduledAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_scheduled)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.apply { title = "Scheduled Messages"; setDisplayHomeAsUpEnabled(true) }

        rv = findViewById(R.id.rvScheduled)
        tvEmpty = findViewById(R.id.tvEmpty)
        rv.layoutManager = LinearLayoutManager(this)

        adapter = ScheduledAdapter(onDelete = { msg -> lifecycleScope.launch { repo.delete(msg) } })
        rv.adapter = adapter

        findViewById<FloatingActionButton>(R.id.fabAdd).setOnClickListener { showScheduleDialog() }

        lifecycleScope.launch {
            repo.getPending().collectLatest { list ->
                tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                adapter.submitList(list)
            }
        }
    }

    private fun showScheduleDialog() {
        val v = LayoutInflater.from(this).inflate(R.layout.dialog_schedule_message, null)
        val etRecipient = v.findViewById<EditText>(R.id.etRecipient)
        val etContent   = v.findViewById<EditText>(R.id.etContent)
        val tvDateTime  = v.findViewById<TextView>(R.id.tvDateTime)
        val spChannel   = v.findViewById<Spinner>(R.id.spChannel)
        val btnPickTime = v.findViewById<Button>(R.id.btnPickTime)
        var scheduledAt = 0L

        spChannel.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            listOf("Internet") + simDetector.getSimCards().mapIndexed { i, s -> "SIM${i + 1}: ${s.carrierName}" })

        btnPickTime.setOnClickListener {
            val cal = Calendar.getInstance()
            DatePickerDialog(this, { _, y, m, d ->
                TimePickerDialog(this, { _, h, min ->
                    val target = Calendar.getInstance().apply { set(y, m, d, h, min, 0) }
                    scheduledAt = target.timeInMillis
                    tvDateTime.text = DateTimeUtils.formatScheduledTime(scheduledAt)
                }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show()
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        }

        MaterialAlertDialogBuilder(this)
            .setTitle("Schedule Message")
            .setView(v)
            .setPositiveButton("Schedule") { _, _ ->
                val recipient = etRecipient.text?.toString()?.trim() ?: ""
                val content   = etContent.text?.toString()?.trim() ?: ""
                if (recipient.isBlank() || content.isBlank()) { toast("Fill all fields"); return@setPositiveButton }
                if (scheduledAt <= System.currentTimeMillis()) { toast("Choose a future time"); return@setPositiveButton }
                val selIdx = spChannel.selectedItemPosition
                val channel = if (selIdx == 0) MessageChannel.INTERNET else MessageChannel.SMS
                val simSlot = if (selIdx > 0) simDetector.getSimCards().getOrNull(selIdx - 1)?.slotIndex ?: 0 else 0
                val msg = ScheduledMessage(
                    id = UUID.randomUUID().toString(),
                    conversationId = recipient,
                    recipientName = recipient,
                    content = content,
                    scheduledAt = scheduledAt,
                    channel = channel,
                    simSlot = simSlot
                )
                lifecycleScope.launch { repo.upsert(msg); toast("Scheduled for ${DateTimeUtils.formatScheduledTime(scheduledAt)}") }
            }
            .setNegativeButton("Cancel", null).show()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}

class ScheduledAdapter(private val onDelete: (ScheduledMessage) -> Unit) :
    androidx.recyclerview.widget.ListAdapter<ScheduledMessage, ScheduledAdapter.VH>(DIFF) {

    companion object {
        val DIFF = object : androidx.recyclerview.widget.DiffUtil.ItemCallback<ScheduledMessage>() {
            override fun areItemsTheSame(a: ScheduledMessage, b: ScheduledMessage) = a.id == b.id
            override fun areContentsTheSame(a: ScheduledMessage, b: ScheduledMessage) = a == b
        }
    }

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvRecipient: TextView = v.findViewById(R.id.tvRecipient)
        val tvContent: TextView  = v.findViewById(R.id.tvContent)
        val tvTime: TextView     = v.findViewById(R.id.tvScheduledTime)
        val tvChannel: TextView  = v.findViewById(R.id.tvChannel)
        val btnDelete: ImageButton = v.findViewById(R.id.btnDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, type: Int) = VH(
        LayoutInflater.from(parent.context).inflate(R.layout.item_scheduled_message, parent, false)
    )

    override fun onBindViewHolder(h: VH, pos: Int) {
        val m = getItem(pos)
        h.tvRecipient.text = "To: ${m.recipientName}"
        h.tvContent.text = m.content
        h.tvTime.text = DateTimeUtils.formatScheduledTime(m.scheduledAt)
        h.tvChannel.text = if (m.channel == MessageChannel.SMS) "SMS · SIM${m.simSlot + 1}" else "Internet"
        h.btnDelete.setOnClickListener { onDelete(m) }
    }
}
