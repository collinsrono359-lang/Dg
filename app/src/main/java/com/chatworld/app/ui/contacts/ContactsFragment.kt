package com.chatworld.app.ui.contacts

import android.content.Intent
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.appcompat.widget.SearchView
import androidx.core.view.MenuProvider
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chatworld.app.R
import com.chatworld.app.data.models.Contact
import com.chatworld.app.ui.blocked.BlockedActivity
import com.chatworld.app.ui.chat.ChatActivity
import com.chatworld.app.ui.group.CreateGroupActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ContactsFragment : Fragment() {

    private val vm: ContactsViewModel by viewModels()
    private lateinit var adapter: ContactsAdapter
    private lateinit var rv: RecyclerView
    private lateinit var tvEmpty: TextView

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_contacts, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        rv = view.findViewById(R.id.rvContacts)
        tvEmpty = view.findViewById(R.id.tvEmpty)

        adapter = ContactsAdapter(
            onOpen      = { openChat(it) },
            onLongPress = { showContactMenu(it) }
        )
        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = adapter

        view.findViewById<View>(R.id.btnSync)?.setOnClickListener { vm.syncContacts() }
        view.findViewById<View>(R.id.btnNewGroup)?.setOnClickListener {
            startActivity(Intent(requireContext(), CreateGroupActivity::class.java))
        }

        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, inflater: MenuInflater) {
                inflater.inflate(R.menu.menu_contacts, menu)
                val sv = menu.findItem(R.id.action_search)?.actionView as? SearchView
                sv?.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
                    override fun onQueryTextSubmit(q: String?) = true
                    override fun onQueryTextChange(q: String?): Boolean {
                        vm.setQuery(q ?: ""); return true
                    }
                })
            }
            override fun onMenuItemSelected(item: MenuItem): Boolean {
                if (item.itemId == R.id.action_blocked) {
                    startActivity(Intent(requireContext(), BlockedActivity::class.java)); return true
                }
                return false
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)

        vm.syncStatus.observe(viewLifecycleOwner) { status ->
            if (status.isNotBlank()) requireContext().let { /* show toast */ }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.contacts.collect { list ->
                    tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                    adapter.submitList(list)
                }
            }
        }

        vm.syncContacts()
    }

    private fun openChat(contact: Contact) {
        startActivity(Intent(requireContext(), ChatActivity::class.java).apply {
            putExtra("contactName", contact.name)
            putExtra("contactPhoto", contact.photoUri)
            putExtra("contactPhone", contact.phoneNumber)
            putExtra("contactUid", contact.uid)
        })
    }

    private fun showContactMenu(contact: Contact) {
        val options = mutableListOf("Message", "Call", "Video Call")
        if (contact.isBlocked) options.add("Unblock") else options.add("Block")
        options.add("View Profile")
        com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
            .setTitle(contact.name)
            .setItems(options.toTypedArray()) { _, idx ->
                when (options[idx]) {
                    "Message"     -> openChat(contact)
                    "Call"        -> requireContext().dialNumber(contact.phoneNumber)
                    "Block"       -> vm.block(contact)
                    "Unblock"     -> vm.unblock(contact)
                }
            }.show()
    }

    private fun android.content.Context.dialNumber(phone: String) {
        startActivity(Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:$phone")))
    }
}
