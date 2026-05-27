package com.chatworld.app.ui.calls

import android.content.Intent
import android.os.Bundle
import android.view.*
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayout
import com.chatworld.app.R
import com.chatworld.app.data.models.CallLog
import com.chatworld.app.utils.toast
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class CallsFragment : Fragment() {

    private val vm: CallsViewModel by viewModels()
    private lateinit var adapter: CallLogAdapter
    private lateinit var rv: RecyclerView
    private lateinit var tvEmpty: TextView
    private lateinit var tabs: TabLayout

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_calls, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        rv = view.findViewById(R.id.rvCalls)
        tvEmpty = view.findViewById(R.id.tvEmpty)
        tabs = view.findViewById(R.id.tabsCalls)

        adapter = CallLogAdapter(
            onCall      = { log -> placeCall(log) },
            onDelete    = { log -> vm.delete(log) },
            onLongPress = { log -> showCallMenu(log) }
        )
        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = adapter

        tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                if (tab?.position == 1) observeMissed() else observeAll()
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })

        observeAll()

        view.findViewById<View>(R.id.btnDeleteAll)?.setOnClickListener { confirmDeleteAll() }
    }

    private fun observeAll() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.calls.collect { list ->
                    tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                    adapter.submitList(list)
                }
            }
        }
    }

    private fun observeMissed() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.missedCalls.collect { list ->
                    tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                    adapter.submitList(list)
                }
            }
        }
    }

    private fun placeCall(log: CallLog) {
        startActivity(Intent(requireContext(), CallActivity::class.java).apply {
            putExtra("contactName", log.contactName)
            putExtra("phoneNumber", log.phoneNumber)
            putExtra("isVideo", false)
        })
    }

    private fun showCallMenu(log: CallLog) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(log.contactName)
            .setItems(arrayOf("Call", "Video Call", "Delete")) { _, idx ->
                when (idx) {
                    0 -> placeCall(log)
                    1 -> startActivity(Intent(requireContext(), CallActivity::class.java).apply {
                        putExtra("contactName", log.contactName)
                        putExtra("isVideo", true)
                    })
                    2 -> vm.delete(log)
                }
            }.show()
    }

    private fun confirmDeleteAll() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Clear Call Log")
            .setMessage("Delete all call history?")
            .setPositiveButton("Delete All") { _, _ -> vm.deleteAll(); toast("Call log cleared") }
            .setNegativeButton("Cancel", null).show()
    }
}
