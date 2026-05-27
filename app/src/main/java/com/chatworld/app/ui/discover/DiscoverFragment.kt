package com.chatworld.app.ui.discover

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
import com.chatworld.app.data.models.User
import com.chatworld.app.ui.chat.ChatActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class DiscoverFragment : Fragment() {

    private val vm: DiscoverViewModel by viewModels()
    private lateinit var adapter: DiscoverUserAdapter
    private lateinit var rv: RecyclerView
    private lateinit var tvEmpty: TextView
    private lateinit var progressBar: ProgressBar

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_discover, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        rv = view.findViewById(R.id.rvDiscover)
        tvEmpty = view.findViewById(R.id.tvEmpty)
        progressBar = view.findViewById(R.id.progressBar)

        adapter = DiscoverUserAdapter { user -> openChat(user) }
        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = adapter

        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, inflater: MenuInflater) {
                inflater.inflate(R.menu.menu_discover, menu)
                val sv = menu.findItem(R.id.action_search)?.actionView as? SearchView
                sv?.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
                    override fun onQueryTextSubmit(q: String?): Boolean {
                        vm.search(q ?: ""); return true
                    }
                    override fun onQueryTextChange(q: String?): Boolean {
                        if (q.isNullOrBlank()) vm.clearSearch(); return true
                    }
                })
            }
            override fun onMenuItemSelected(item: MenuItem) = false
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)

        vm.loading.observe(viewLifecycleOwner) { progressBar.visibility = if (it) View.VISIBLE else View.GONE }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.results.collect { list ->
                    tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                    adapter.submitList(list)
                }
            }
        }
    }

    private fun openChat(user: User) {
        startActivity(Intent(requireContext(), ChatActivity::class.java).apply {
            putExtra("contactName", user.displayName)
            putExtra("contactPhoto", user.photoUrl)
            putExtra("contactUid", user.uid)
        })
    }
}
