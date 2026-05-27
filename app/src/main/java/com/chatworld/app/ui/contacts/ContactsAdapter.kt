package com.chatworld.app.ui.contacts

import android.view.*
import android.widget.*
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.chatworld.app.R
import com.chatworld.app.data.models.Contact
import com.chatworld.app.utils.DateTimeUtils
import com.chatworld.app.utils.loadCircle

class ContactsAdapter(
    private val onOpen: (Contact) -> Unit,
    private val onLongPress: (Contact) -> Unit
) : ListAdapter<Contact, ContactsAdapter.VH>(DIFF) {

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<Contact>() {
            override fun areItemsTheSame(a: Contact, b: Contact) = a.id == b.id
            override fun areContentsTheSame(a: Contact, b: Contact) = a == b
        }
    }

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val ivAvatar: ImageView = v.findViewById(R.id.ivAvatar)
        val tvName: TextView    = v.findViewById(R.id.tvName)
        val tvStatus: TextView  = v.findViewById(R.id.tvStatus)
        val ivOnline: View      = v.findViewById(R.id.ivOnlineIndicator)
        val ivAppBadge: ImageView = v.findViewById(R.id.ivAppBadge)
    }

    override fun onCreateViewHolder(parent: ViewGroup, type: Int) = VH(
        LayoutInflater.from(parent.context).inflate(R.layout.item_contact, parent, false)
    )

    override fun onBindViewHolder(h: VH, pos: Int) {
        val c = getItem(pos)
        h.ivAvatar.loadCircle(c.photoUri)
        h.tvName.text = c.name
        h.tvStatus.text = when {
            c.isOnline -> "Online"
            c.lastSeen > 0 -> DateTimeUtils.formatLastSeen(c.lastSeen)
            else -> c.phoneNumber
        }
        h.ivOnline.visibility = if (c.isOnline) View.VISIBLE else View.GONE
        h.ivAppBadge.visibility = if (c.isOnApp) View.VISIBLE else View.GONE
        h.itemView.alpha = if (c.isBlocked) 0.5f else 1f
        h.itemView.setOnClickListener { onOpen(c) }
        h.itemView.setOnLongClickListener { onLongPress(c); true }
    }
}
