package com.chatworld.app.ui.chats

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.chatworld.app.R
import com.chatworld.app.data.models.Conversation
import com.chatworld.app.data.models.MessageChannel
import com.chatworld.app.data.models.MessageStatus
import com.chatworld.app.utils.DateTimeUtils
import com.chatworld.app.utils.loadCircle

class ConversationAdapter(
    private val onOpen: (Conversation) -> Unit,
    private val onLongPress: (Conversation) -> Unit
) : ListAdapter<Conversation, ConversationAdapter.VH>(DIFF) {

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<Conversation>() {
            override fun areItemsTheSame(a: Conversation, b: Conversation) = a.id == b.id
            override fun areContentsTheSame(a: Conversation, b: Conversation) = a == b
        }
    }

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val ivAvatar: ImageView   = v.findViewById(R.id.ivAvatar)
        val tvName: TextView      = v.findViewById(R.id.tvName)
        val tvLastMsg: TextView   = v.findViewById(R.id.tvLastMessage)
        val tvTime: TextView      = v.findViewById(R.id.tvTime)
        val tvBadge: TextView     = v.findViewById(R.id.tvUnreadBadge)
        val ivPin: ImageView      = v.findViewById(R.id.ivPin)
        val ivMute: ImageView     = v.findViewById(R.id.ivMute)
        val ivChannel: ImageView  = v.findViewById(R.id.ivChannelBadge)
        val ivStatus: ImageView   = v.findViewById(R.id.ivMessageStatus)
        val tvTyping: TextView    = v.findViewById(R.id.tvTyping)
    }

    override fun onCreateViewHolder(parent: ViewGroup, type: Int) = VH(
        LayoutInflater.from(parent.context).inflate(R.layout.item_conversation, parent, false)
    )

    override fun onBindViewHolder(h: VH, pos: Int) {
        val c = getItem(pos)

        // Avatar
        h.ivAvatar.loadCircle(if (c.isGroup) c.groupPhotoUrl else null)

        // Name
        h.tvName.text = if (c.isGroup) c.groupName else c.lastMessageSenderId.take(20)

        // Typing indicator
        val typing = c.typingUserIds.isNotEmpty()
        h.tvTyping.visibility = if (typing) View.VISIBLE else View.GONE
        h.tvLastMsg.visibility = if (typing) View.GONE else View.VISIBLE
        if (typing) {
            h.tvTyping.text = if (c.isGroup) "${c.typingUserIds.size} typing…" else "typing…"
        } else {
            val prefix = when (c.lastMessageType) {
                com.chatworld.app.data.models.MessageType.IMAGE -> "📷 "
                com.chatworld.app.data.models.MessageType.VIDEO -> "🎥 "
                com.chatworld.app.data.models.MessageType.VOICE,
                com.chatworld.app.data.models.MessageType.AUDIO -> "🎵 "
                com.chatworld.app.data.models.MessageType.FILE  -> "📎 "
                else -> ""
            }
            h.tvLastMsg.text = "$prefix${c.lastMessage}"
        }

        // Time
        h.tvTime.text = if (c.lastMessageTime > 0) DateTimeUtils.formatConversationTime(c.lastMessageTime) else ""

        // Unread badge
        val unread = c.unreadCount > 0
        h.tvBadge.visibility = if (unread) View.VISIBLE else View.GONE
        h.tvBadge.text = if (c.unreadCount > 99) "99+" else c.unreadCount.toString()

        // Decorators
        h.ivPin.visibility = if (c.isPinned) View.VISIBLE else View.GONE
        h.ivMute.visibility = if (c.isMuted) View.VISIBLE else View.GONE

        // Channel badge
        h.ivChannel.visibility = View.VISIBLE
        h.ivChannel.setImageResource(
            if (c.defaultChannel == MessageChannel.SMS) R.drawable.ic_sms_small else R.drawable.ic_internet_small
        )

        // Message status
        h.ivStatus.visibility = View.GONE // shown only for sent messages (would need current uid check)

        h.itemView.setOnClickListener { onOpen(c) }
        h.itemView.setOnLongClickListener { onLongPress(c); true }
    }
}
