package com.chatworld.app.ui.chats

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
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.chatworld.app.R
import com.chatworld.app.data.models.Conversation
import com.chatworld.app.ui.archived.ArchivedActivity
import com.chatworld.app.ui.chat.ChatActivity
import com.chatworld.app.ui.settings.SettingsActivity
import com.chatworld.app.ui.starred.StarredActivity
import com.chatworld.app.utils.toast
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ChatsFragment : Fragment() {

    private val vm: ChatsViewModel by viewModels()
    private lateinit var adapter: ConversationAdapter
    private lateinit var rvChats: RecyclerView
    private lateinit var tvEmpty: TextView
    private lateinit var shimmer: View

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_chats, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        rvChats = view.findViewById(R.id.rvChats)
        tvEmpty = view.findViewById(R.id.tvEmpty)
        shimmer = view.findViewById(R.id.shimmerLayout)

        adapter = ConversationAdapter(
            onOpen = { openChat(it) },
            onLongPress = { showConversationMenu(it) }
        )
        rvChats.layoutManager = LinearLayoutManager(requireContext())
        rvChats.adapter = adapter

        attachSwipeActions()

        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, inflater: MenuInflater) {
                inflater.inflate(R.menu.menu_chats, menu)
                val searchItem = menu.findItem(R.id.action_search)
                val sv = searchItem.actionView as? SearchView
                sv?.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
                    override fun onQueryTextSubmit(q: String?) = true
                    override fun onQueryTextChange(q: String?): Boolean {
                        vm.setQuery(q ?: ""); return true
                    }
                })
            }
            override fun onMenuItemSelected(item: MenuItem): Boolean {
                return when (item.itemId) {
                    R.id.action_archived -> { startActivity(Intent(requireContext(), ArchivedActivity::class.java)); true }
                    R.id.action_starred  -> { startActivity(Intent(requireContext(), StarredActivity::class.java)); true }
                    R.id.action_settings -> { startActivity(Intent(requireContext(), SettingsActivity::class.java)); true }
                    else -> false
                }
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)

        observeData()
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.filtered.collect { list ->
                    shimmer.visibility = View.GONE
                    tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                    adapter.submitList(list)
                }
            }
        }
    }

    private fun openChat(conv: Conversation) {
        val intent = Intent(requireContext(), ChatActivity::class.java).apply {
            putExtra("conversationId", conv.id)
            putExtra("contactName", if (conv.isGroup) conv.groupName else "")
            putExtra("isGroup", conv.isGroup)
        }
        startActivity(intent)
    }

    private fun showConversationMenu(conv: Conversation) {
        val options = buildList {
            add(if (conv.isPinned) "Unpin" else "Pin")
            add(if (conv.isMuted) "Unmute" else "Mute")
            add("Archive")
            add("Mark as Read")
            add("Delete")
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (conv.isGroup) conv.groupName else "Chat options")
            .setItems(options.toTypedArray()) { _, idx ->
                when (options[idx]) {
                    "Pin", "Unpin"     -> vm.pin(conv.id, !conv.isPinned)
                    "Mute", "Unmute"   -> vm.mute(conv.id, !conv.isMuted)
                    "Archive"          -> { vm.archive(conv.id); toast("Archived") }
                    "Mark as Read"     -> vm.markAllRead(conv.id)
                    "Delete"           -> confirmDelete(conv)
                }
            }.show()
    }

    private fun confirmDelete(conv: Conversation) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Delete Chat")
            .setMessage("This will delete all messages in this chat. This cannot be undone.")
            .setPositiveButton("Delete") { _, _ -> vm.delete(conv.id); toast("Chat deleted") }
            .setNegativeButton("Cancel", null).show()
    }

    private fun attachSwipeActions() {
        ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT) {
            override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder) = false
            override fun onSwiped(vh: RecyclerView.ViewHolder, dir: Int) {
                val conv = adapter.currentList[vh.adapterPosition]
                if (dir == ItemTouchHelper.LEFT) {
                    vm.archive(conv.id); toast("Archived")
                } else {
                    vm.markAllRead(conv.id); toast("Marked as read")
                }
                adapter.notifyItemChanged(vh.adapterPosition)
            }
        }).attachToRecyclerView(rvChats)
    }
}
