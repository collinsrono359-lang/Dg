package com.chatworld.app.ui.discover

import android.view.*
import android.widget.*
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.chatworld.app.R
import com.chatworld.app.data.models.User
import com.chatworld.app.utils.loadCircle

class DiscoverUserAdapter(private val onClick: (User) -> Unit) :
    ListAdapter<User, DiscoverUserAdapter.VH>(DIFF) {

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<User>() {
            override fun areItemsTheSame(a: User, b: User) = a.uid == b.uid
            override fun areContentsTheSame(a: User, b: User) = a == b
        }
    }

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val ivAvatar: ImageView = v.findViewById(R.id.ivAvatar)
        val tvName: TextView    = v.findViewById(R.id.tvName)
        val tvUsername: TextView = v.findViewById(R.id.tvUsername)
        val tvStatus: TextView  = v.findViewById(R.id.tvStatus)
        val ivVerified: ImageView = v.findViewById(R.id.ivVerified)
        val btnMessage: Button   = v.findViewById(R.id.btnMessage)
    }

    override fun onCreateViewHolder(parent: ViewGroup, type: Int) = VH(
        LayoutInflater.from(parent.context).inflate(R.layout.item_discover_user, parent, false)
    )

    override fun onBindViewHolder(h: VH, pos: Int) {
        val u = getItem(pos)
        h.ivAvatar.loadCircle(u.photoUrl)
        h.tvName.text = u.displayName
        h.tvUsername.text = if (u.username.isNotBlank()) "@${u.username}" else u.phoneNumber
        h.tvStatus.text = u.status
        h.ivVerified.visibility = if (u.isVerifiedBusiness) View.VISIBLE else View.GONE
        h.btnMessage.setOnClickListener { onClick(u) }
        h.itemView.setOnClickListener { onClick(u) }
    }
}
