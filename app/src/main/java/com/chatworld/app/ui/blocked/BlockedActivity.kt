package com.chatworld.app.ui.blocked

import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chatworld.app.R
import com.chatworld.app.data.models.Contact
import com.chatworld.app.data.repository.ContactRepository
import com.chatworld.app.utils.loadCircle
import com.chatworld.app.utils.toast
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BlockedActivity : AppCompatActivity() {

    @Inject lateinit var contactRepo: ContactRepository

    private lateinit var rv: RecyclerView
    private lateinit var tvEmpty: TextView
    private lateinit var adapter: BlockedAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_blocked)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.apply { title = "Blocked Users"; setDisplayHomeAsUpEnabled(true) }
        rv = findViewById(R.id.rvBlocked)
        tvEmpty = findViewById(R.id.tvEmpty)
        rv.layoutManager = LinearLayoutManager(this)

        adapter = BlockedAdapter { contact ->
            lifecycleScope.launch {
                contactRepo.setBlocked(contact.id, false)
                toast("${contact.name} unblocked")
            }
        }
        rv.adapter = adapter

        lifecycleScope.launch {
            contactRepo.getAll().map { list -> list.filter { it.isBlocked } }.collectLatest { list ->
                tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                adapter.submitList(list)
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}

class BlockedAdapter(private val onUnblock: (Contact) -> Unit) :
    androidx.recyclerview.widget.ListAdapter<Contact, BlockedAdapter.VH>(DIFF) {

    companion object {
        val DIFF = object : androidx.recyclerview.widget.DiffUtil.ItemCallback<Contact>() {
            override fun areItemsTheSame(a: Contact, b: Contact) = a.id == b.id
            override fun areContentsTheSame(a: Contact, b: Contact) = a == b
        }
    }

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val ivAvatar: ImageView = v.findViewById(R.id.ivAvatar)
        val tvName: TextView    = v.findViewById(R.id.tvName)
        val tvPhone: TextView   = v.findViewById(R.id.tvPhone)
        val btnUnblock: Button  = v.findViewById(R.id.btnUnblock)
    }

    override fun onCreateViewHolder(parent: ViewGroup, type: Int) = VH(
        LayoutInflater.from(parent.context).inflate(R.layout.item_blocked_user, parent, false)
    )

    override fun onBindViewHolder(h: VH, pos: Int) {
        val c = getItem(pos)
        h.ivAvatar.loadCircle(c.photoUri)
        h.tvName.text = c.name
        h.tvPhone.text = c.phoneNumber
        h.btnUnblock.setOnClickListener { onUnblock(c) }
    }
}
