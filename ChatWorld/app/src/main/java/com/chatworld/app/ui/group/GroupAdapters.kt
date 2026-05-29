package com.chatworld.app.ui.group

import android.view.*
import android.widget.*
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.chatworld.app.R
import com.chatworld.app.data.models.Contact
import com.chatworld.app.utils.loadCircle

class GroupContactSelectAdapter(
    private val onToggle: (Contact, Boolean) -> Unit
) : ListAdapter<Contact, GroupContactSelectAdapter.VH>(DIFF) {

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<Contact>() {
            override fun areItemsTheSame(a: Contact, b: Contact) = a.id == b.id
            override fun areContentsTheSame(a: Contact, b: Contact) = a == b
        }
    }

    private val selected = mutableSetOf<String>()

    fun deselect(contact: Contact) {
        selected.remove(contact.id)
        notifyDataSetChanged()
    }

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val ivAvatar: ImageView  = v.findViewById(R.id.ivAvatar)
        val tvName: TextView     = v.findViewById(R.id.tvName)
        val tvPhone: TextView    = v.findViewById(R.id.tvPhone)
        val checkbox: CheckBox   = v.findViewById(R.id.checkbox)
    }

    override fun onCreateViewHolder(parent: ViewGroup, type: Int) = VH(
        LayoutInflater.from(parent.context).inflate(R.layout.item_contact_select, parent, false)
    )

    override fun onBindViewHolder(h: VH, pos: Int) {
        val c = getItem(pos)
        h.ivAvatar.loadCircle(c.photoUri)
        h.tvName.text = c.name
        h.tvPhone.text = c.phoneNumber
        h.checkbox.isChecked = c.id in selected
        h.itemView.setOnClickListener {
            val isSelected = c.id in selected
            if (isSelected) selected.remove(c.id) else selected.add(c.id)
            h.checkbox.isChecked = !isSelected
            onToggle(c, !isSelected)
        }
        h.checkbox.setOnClickListener {
            val now = c.id in selected
            if (now) selected.remove(c.id) else selected.add(c.id)
            onToggle(c, !now)
        }
    }
}

class GroupSelectedAdapter(
    private val onRemove: (Contact) -> Unit
) : ListAdapter<Contact, GroupSelectedAdapter.VH>(DIFF) {

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<Contact>() {
            override fun areItemsTheSame(a: Contact, b: Contact) = a.id == b.id
            override fun areContentsTheSame(a: Contact, b: Contact) = a == b
        }
    }

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val ivAvatar: ImageView = v.findViewById(R.id.ivAvatar)
        val tvName: TextView    = v.findViewById(R.id.tvName)
        val btnRemove: ImageView = v.findViewById(R.id.btnRemove)
    }

    override fun onCreateViewHolder(parent: ViewGroup, type: Int) = VH(
        LayoutInflater.from(parent.context).inflate(R.layout.item_selected_member, parent, false)
    )

    override fun onBindViewHolder(h: VH, pos: Int) {
        val c = getItem(pos)
        h.ivAvatar.loadCircle(c.photoUri)
        h.tvName.text = c.name.split(" ").first()
        h.btnRemove.setOnClickListener { onRemove(c) }
    }
}
