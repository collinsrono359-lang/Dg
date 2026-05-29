package com.chatworld.app.ui.chat

import android.view.*
import android.widget.*
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.chatworld.app.R
import com.chatworld.app.data.models.*
import com.chatworld.app.utils.DateTimeUtils
import com.chatworld.app.utils.loadCircle
import com.chatworld.app.utils.loadRounded

class MessageAdapter(
    private val currentUserId: String,
    private val onLongClick: (Message) -> Unit,
    private val onMediaClick: (Message) -> Unit,
    private val onLinkClick: (String) -> Unit,
    private val onPhoneClick: (String) -> Unit,
    private val onEmailClick: (String) -> Unit,
    private val onCopyClick: (String, String) -> Unit,
    private val onReplyClick: (Message) -> Unit,
    private val onReactionClick: (Message) -> Unit,
    private val onStarClick: (Message) -> Unit
) : ListAdapter<ChatItem, RecyclerView.ViewHolder>(DIFF) {

    companion object {
        const val TYPE_OUT_TEXT  = 0
        const val TYPE_IN_TEXT   = 1
        const val TYPE_DATE_SEP  = 2
        const val TYPE_OUT_MEDIA = 3
        const val TYPE_IN_MEDIA  = 4

        val DIFF = object : DiffUtil.ItemCallback<ChatItem>() {
            override fun areItemsTheSame(a: ChatItem, b: ChatItem): Boolean = when {
                a is ChatItem.MessageItem && b is ChatItem.MessageItem -> a.message.id == b.message.id
                a is ChatItem.DateSeparator && b is ChatItem.DateSeparator -> a.label == b.label
                else -> false
            }
            override fun areContentsTheSame(a: ChatItem, b: ChatItem) = a == b
        }
    }

    private val selectedIds = mutableSetOf<String>()

    fun setSelected(ids: Set<String>) {
        selectedIds.clear()
        selectedIds.addAll(ids)
        notifyDataSetChanged()
    }

    override fun getItemViewType(pos: Int): Int {
        val item = getItem(pos)
        if (item is ChatItem.DateSeparator) return TYPE_DATE_SEP
        val msg = (item as ChatItem.MessageItem).message
        val isOut = msg.senderId == currentUserId
        val isMedia = msg.type in listOf(MessageType.IMAGE, MessageType.VIDEO, MessageType.VOICE, MessageType.AUDIO, MessageType.FILE)
        return when {
            isOut && isMedia  -> TYPE_OUT_MEDIA
            !isOut && isMedia -> TYPE_IN_MEDIA
            isOut             -> TYPE_OUT_TEXT
            else              -> TYPE_IN_TEXT
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, type: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (type) {
            TYPE_OUT_TEXT  -> OutTextVH(inflater.inflate(R.layout.item_message_outgoing, parent, false))
            TYPE_IN_TEXT   -> InTextVH(inflater.inflate(R.layout.item_message_incoming, parent, false))
            TYPE_DATE_SEP  -> DateVH(inflater.inflate(R.layout.item_date_separator, parent, false))
            TYPE_OUT_MEDIA -> OutTextVH(inflater.inflate(R.layout.item_message_outgoing, parent, false))
            TYPE_IN_MEDIA  -> InTextVH(inflater.inflate(R.layout.item_message_incoming, parent, false))
            else -> OutTextVH(inflater.inflate(R.layout.item_message_outgoing, parent, false))
        }
    }

    override fun onBindViewHolder(h: RecyclerView.ViewHolder, pos: Int) {
        val item = getItem(pos)
        when {
            h is DateVH && item is ChatItem.DateSeparator -> h.tvDate.text = item.label
            h is OutTextVH && item is ChatItem.MessageItem -> bindOutText(h, item.message)
            h is InTextVH  && item is ChatItem.MessageItem -> bindInText(h, item.message)
        }
    }

    private fun bindOutText(h: OutTextVH, msg: Message) {
        if (msg.isDeleted) {
            h.tvContent.text = "🚫 You deleted this message"
            h.tvContent.alpha = 0.6f
        } else {
            h.tvContent.text = buildDisplayText(msg)
            h.tvContent.alpha = 1f
        }
        h.tvTime.text = DateTimeUtils.formatMessageTime(msg.timestamp)
        h.ivStatus.setImageResource(statusIcon(msg.status))
        h.ivStar.visibility = if (msg.isStarred) View.VISIBLE else View.GONE
        h.ivForwarded.visibility = if (msg.isForwarded) View.VISIBLE else View.GONE
        h.tvSimBadge.text = if (msg.channel == MessageChannel.SMS) "SIM${msg.simSlot + 1}" else ""
        h.tvSimBadge.visibility = if (msg.channel == MessageChannel.SMS) View.VISIBLE else View.GONE

        // Reply preview
        if (msg.replyToMessageId.isNotBlank()) {
            h.layoutReply?.visibility = View.VISIBLE
            h.tvReplyContent?.text = msg.replyToContent
            h.layoutReply?.setOnClickListener { onReplyClick(msg) }
        } else { h.layoutReply?.visibility = View.GONE }

        // Detected items actions
        bindDetectedActions(h.layoutActions, msg)

        val selected = msg.id in selectedIds
        h.itemView.setBackgroundResource(if (selected) R.color.colorMessageSelected else android.R.color.transparent)
        h.itemView.setOnLongClickListener { onLongClick(msg); true }
        h.itemView.setOnClickListener { if (selectedIds.isNotEmpty()) onLongClick(msg) }
    }

    private fun bindInText(h: InTextVH, msg: Message) {
        if (msg.isDeleted) {
            h.tvContent.text = "🚫 This message was deleted"
            h.tvContent.alpha = 0.6f
        } else {
            h.tvContent.text = buildDisplayText(msg)
            h.tvContent.alpha = 1f
        }
        h.tvTime.text = DateTimeUtils.formatMessageTime(msg.timestamp)
        h.ivStar.visibility = if (msg.isStarred) View.VISIBLE else View.GONE
        h.ivForwarded.visibility = if (msg.isForwarded) View.VISIBLE else View.GONE

        if (msg.replyToMessageId.isNotBlank()) {
            h.layoutReply?.visibility = View.VISIBLE
            h.tvReplyContent?.text = msg.replyToContent
            h.layoutReply?.setOnClickListener { onReplyClick(msg) }
        } else { h.layoutReply?.visibility = View.GONE }

        bindDetectedActions(h.layoutActions, msg)

        val selected = msg.id in selectedIds
        h.itemView.setBackgroundResource(if (selected) R.color.colorMessageSelected else android.R.color.transparent)
        h.itemView.setOnLongClickListener { onLongClick(msg); true }
        h.itemView.setOnClickListener { if (selectedIds.isNotEmpty()) onLongClick(msg) }
    }

    private fun buildDisplayText(msg: Message): String = when (msg.type) {
        MessageType.OTP         -> "🔐 OTP: ${msg.content}"
        MessageType.TRANSACTION -> "💳 ${msg.content}"
        MessageType.LINK        -> msg.content
        else                    -> msg.content
    }

    private fun bindDetectedActions(container: LinearLayout?, msg: Message) {
        container ?: return
        container.removeAllViews()
        if (msg.isDeleted) return
        msg.detectedItems.forEach { item ->
            val chip = LayoutInflater.from(container.context)
                .inflate(R.layout.chip_detected_action, container, false) as TextView
            chip.text = item.label
            chip.setOnClickListener {
                when (item.type) {
                    DetectedType.LINK        -> onLinkClick(item.value)
                    DetectedType.PHONE       -> onPhoneClick(item.value)
                    DetectedType.EMAIL       -> onEmailClick(item.value)
                    DetectedType.OTP,
                    DetectedType.CODE,
                    DetectedType.TRANSACTION -> onCopyClick(item.label, item.value)
                }
            }
            container.addView(chip)
        }
        container.visibility = if (msg.detectedItems.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun statusIcon(status: MessageStatus) = when (status) {
        MessageStatus.QUEUED    -> R.drawable.ic_status_queued
        MessageStatus.SENT      -> R.drawable.ic_status_sent
        MessageStatus.DELIVERED -> R.drawable.ic_status_delivered
        MessageStatus.READ      -> R.drawable.ic_status_read
        MessageStatus.FAILED    -> R.drawable.ic_status_failed
    }

    // View Holders
    inner class OutTextVH(v: View) : RecyclerView.ViewHolder(v) {
        val tvContent: TextView     = v.findViewById(R.id.tvContent)
        val tvTime: TextView        = v.findViewById(R.id.tvTime)
        val ivStatus: ImageView     = v.findViewById(R.id.ivStatus)
        val ivStar: ImageView       = v.findViewById(R.id.ivStar)
        val ivForwarded: ImageView  = v.findViewById(R.id.ivForwarded)
        val tvSimBadge: TextView    = v.findViewById(R.id.tvSimBadge)
        val layoutReply: View?      = v.findViewById(R.id.layoutReply)
        val tvReplyContent: TextView? = v.findViewById(R.id.tvReplyContent)
        val layoutActions: LinearLayout? = v.findViewById(R.id.layoutDetectedActions)
    }

    inner class InTextVH(v: View) : RecyclerView.ViewHolder(v) {
        val tvContent: TextView     = v.findViewById(R.id.tvContent)
        val tvTime: TextView        = v.findViewById(R.id.tvTime)
        val ivStar: ImageView       = v.findViewById(R.id.ivStar)
        val ivForwarded: ImageView  = v.findViewById(R.id.ivForwarded)
        val layoutReply: View?      = v.findViewById(R.id.layoutReply)
        val tvReplyContent: TextView? = v.findViewById(R.id.tvReplyContent)
        val layoutActions: LinearLayout? = v.findViewById(R.id.layoutDetectedActions)
    }

    inner class DateVH(v: View) : RecyclerView.ViewHolder(v) {
        val tvDate: TextView = v.findViewById(R.id.tvDate)
    }
}

sealed class ChatItem {
    data class MessageItem(val message: Message) : ChatItem()
    data class DateSeparator(val label: String) : ChatItem()
}
