package com.chatworld.app.ui.calls

import android.view.*
import android.widget.*
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.chatworld.app.R
import com.chatworld.app.data.models.*
import com.chatworld.app.utils.DateTimeUtils
import com.chatworld.app.utils.loadCircle

class CallLogAdapter(
    private val onCall: (CallLog) -> Unit,
    private val onDelete: (CallLog) -> Unit,
    private val onLongPress: (CallLog) -> Unit
) : ListAdapter<CallLog, CallLogAdapter.VH>(DIFF) {

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<CallLog>() {
            override fun areItemsTheSame(a: CallLog, b: CallLog) = a.id == b.id
            override fun areContentsTheSame(a: CallLog, b: CallLog) = a == b
        }
    }

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val ivAvatar: ImageView  = v.findViewById(R.id.ivAvatar)
        val tvName: TextView     = v.findViewById(R.id.tvName)
        val tvDetails: TextView  = v.findViewById(R.id.tvDetails)
        val tvTime: TextView     = v.findViewById(R.id.tvTime)
        val ivCallType: ImageView = v.findViewById(R.id.ivCallType)
        val ivCallAction: ImageView = v.findViewById(R.id.ivCallAction)
        val tvChannel: TextView  = v.findViewById(R.id.tvChannel)
    }

    override fun onCreateViewHolder(parent: ViewGroup, type: Int) = VH(
        LayoutInflater.from(parent.context).inflate(R.layout.item_call_log, parent, false)
    )

    override fun onBindViewHolder(h: VH, pos: Int) {
        val log = getItem(pos)
        h.ivAvatar.loadCircle(log.contactPhotoUrl)
        h.tvName.text = log.contactName.ifBlank { log.phoneNumber }
        h.tvTime.text = DateTimeUtils.formatConversationTime(log.timestamp)

        val typeIcon = when (log.type) {
            CallType.INCOMING -> R.drawable.ic_call_incoming
            CallType.OUTGOING -> R.drawable.ic_call_outgoing
            CallType.MISSED   -> R.drawable.ic_call_missed
        }
        h.ivCallType.setImageResource(typeIcon)
        val typeColor = when (log.type) {
            CallType.MISSED -> android.graphics.Color.RED
            else -> android.graphics.Color.parseColor("#25D366")
        }
        h.ivCallType.setColorFilter(typeColor)

        val kind = when {
            log.status == CallStatus.MISSED -> "Missed"
            log.duration > 0 -> DateTimeUtils.formatCallDuration(log.duration)
            else -> log.status.name.lowercase().replaceFirstChar { it.uppercase() }
        }
        val channel = if (log.channel == MessageChannel.SMS) "SIM${log.simSlot + 1}" else "Internet"
        h.tvDetails.text = "$kind • $channel"
        h.tvChannel.text = if (log.channel == MessageChannel.SMS) "SIM${log.simSlot + 1}" else ""
        h.tvChannel.visibility = if (log.channel == MessageChannel.SMS) View.VISIBLE else View.GONE

        h.ivCallAction.setImageResource(R.drawable.ic_call)
        h.ivCallAction.setOnClickListener { onCall(log) }
        h.itemView.setOnLongClickListener { onLongPress(log); true }
    }
}
