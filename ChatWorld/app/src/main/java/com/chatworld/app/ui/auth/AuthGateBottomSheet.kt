package com.chatworld.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.chatworld.app.R

class AuthGateBottomSheet : BottomSheetDialogFragment() {

    companion object {
        private const val ARG_FEATURE = "feature_name"
        fun newInstance(featureName: String) = AuthGateBottomSheet().apply {
            arguments = Bundle().apply { putString(ARG_FEATURE, featureName) }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.bottom_sheet_auth_gate, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val featureName = arguments?.getString(ARG_FEATURE) ?: "this feature"
        view.findViewById<TextView>(R.id.tvGateTitle).text = "Sign up to continue"
        view.findViewById<TextView>(R.id.tvGateMessage).text =
            "$featureName requires a free ChatWorld account.\n\nSign up in under 30 seconds — no phone number needed."

        view.findViewById<Button>(R.id.btnGateEmail).setOnClickListener {
            dismiss()
            startActivity(Intent(requireContext(), EmailAuthActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        view.findViewById<Button>(R.id.btnGateGoogle).setOnClickListener {
            dismiss()
            startActivity(Intent(requireContext(), GoogleAuthActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        view.findViewById<Button>(R.id.btnGateCancel).setOnClickListener { dismiss() }
    }
}
