package com.chatworld.app.ui.profile

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.chatworld.app.R
import com.chatworld.app.ui.settings.SettingsActivity
import com.chatworld.app.utils.PreferencesManager
import com.chatworld.app.utils.toast
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ProfileFragment : Fragment() {

    private val vm: ProfileViewModel by viewModels()
    @Inject lateinit var prefs: PreferencesManager

    private lateinit var ivAvatar: ImageView
    private lateinit var tvName: TextView
    private lateinit var tvPhone: TextView
    private lateinit var tvBio: TextView
    private lateinit var tvStatus: TextView
    private lateinit var etNameEdit: EditText
    private lateinit var etBioEdit: EditText
    private lateinit var spinnerStatus: Spinner
    private lateinit var btnSave: Button
    private lateinit var btnSettings: ImageButton
    private lateinit var layoutView: View
    private lateinit var layoutEdit: View
    private lateinit var btnEdit: View
    private var photoUri: Uri? = null

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { photoUri = it; Glide.with(requireContext()).load(it).circleCrop().into(ivAvatar) }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_profile, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        ivAvatar    = view.findViewById(R.id.ivAvatar)
        tvName      = view.findViewById(R.id.tvName)
        tvPhone     = view.findViewById(R.id.tvPhone)
        tvBio       = view.findViewById(R.id.tvBio)
        tvStatus    = view.findViewById(R.id.tvStatus)
        etNameEdit  = view.findViewById(R.id.etNameEdit)
        etBioEdit   = view.findViewById(R.id.etBioEdit)
        spinnerStatus = view.findViewById(R.id.spinnerStatus)
        btnSave     = view.findViewById(R.id.btnSave)
        btnSettings = view.findViewById(R.id.btnSettings)
        layoutView  = view.findViewById(R.id.layoutView)
        layoutEdit  = view.findViewById(R.id.layoutEdit)
        btnEdit     = view.findViewById(R.id.btnEdit)

        val statuses = listOf("Available","Busy","At work","At school","In a meeting","Do not disturb")
        spinnerStatus.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, statuses)

        btnSettings.setOnClickListener { startActivity(Intent(requireContext(), SettingsActivity::class.java)) }
        btnEdit.setOnClickListener { layoutView.visibility = View.GONE; layoutEdit.visibility = View.VISIBLE }
        ivAvatar.setOnClickListener { if (layoutEdit.visibility == View.VISIBLE) pickImage.launch("image/*") }

        btnSave.setOnClickListener { saveProfile() }

        vm.user.observe(viewLifecycleOwner) { user ->
            user ?: return@observe
            Glide.with(requireContext()).load(user.photoUrl).circleCrop()
                .placeholder(R.drawable.ic_person).into(ivAvatar)
            tvName.text = user.displayName
            tvPhone.text = user.phoneNumber
            tvBio.text = user.bio
            tvStatus.text = user.status
            etNameEdit.setText(user.displayName)
            etBioEdit.setText(user.bio)
            val idx = statuses.indexOf(user.status)
            if (idx >= 0) spinnerStatus.setSelection(idx)
        }
        vm.loadUser()
    }

    private fun saveProfile() {
        val name   = etNameEdit.text?.toString()?.trim() ?: ""
        val bio    = etBioEdit.text?.toString()?.trim() ?: ""
        val status = spinnerStatus.selectedItem?.toString() ?: "Available"
        if (name.length < 2) { toast("Name too short"); return }
        lifecycleScope.launch {
            vm.save(name, bio, status, photoUri)
            layoutEdit.visibility = View.GONE
            layoutView.visibility = View.VISIBLE
            toast("Profile updated")
        }
    }
}
