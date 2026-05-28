package com.chatworld.app.ui.ai

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.switchmaterial.SwitchMaterial
import com.chatworld.app.R
import com.chatworld.app.utils.AiKeyManager
import com.chatworld.app.utils.AiAutoReplyManager
import com.chatworld.app.utils.toast
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@AndroidEntryPoint
class AiAutoReplySettingsActivity : AppCompatActivity() {

    @Inject lateinit var keyManager: AiKeyManager
    @Inject lateinit var aiManager: AiAutoReplyManager

    private lateinit var swEnabled: SwitchMaterial
    private lateinit var spinnerProvider: Spinner
    private lateinit var etApiKey: EditText
    private lateinit var btnSaveKey: Button
    private lateinit var btnDeleteKey: Button
    private lateinit var btnTestKey: Button
    private lateinit var btnGetKey: Button
    private lateinit var etTrainingPrompt: EditText
    private lateinit var btnSavePrompt: Button
    private lateinit var tvKeyStatus: TextView
    private lateinit var tvProviderGuide: TextView
    private lateinit var etModel: EditText
    private lateinit var btnSaveModel: Button
    private lateinit var layoutKeySection: View
    private lateinit var progressBar: ProgressBar

    private var selectedProvider = AiKeyManager.PROVIDER_OPENAI

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ai_autoreply)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.apply { title = "AI Auto Reply"; setDisplayHomeAsUpEnabled(true) }

        bindViews()
        setupProviderSpinner()
        loadCurrentSettings()
        setupListeners()
    }

    private fun bindViews() {
        swEnabled      = findViewById(R.id.swAiEnabled)
        spinnerProvider = findViewById(R.id.spinnerProvider)
        etApiKey       = findViewById(R.id.etApiKey)
        btnSaveKey     = findViewById(R.id.btnSaveKey)
        btnDeleteKey   = findViewById(R.id.btnDeleteKey)
        btnTestKey     = findViewById(R.id.btnTestKey)
        btnGetKey      = findViewById(R.id.btnGetKey)
        etTrainingPrompt = findViewById(R.id.etTrainingPrompt)
        btnSavePrompt  = findViewById(R.id.btnSavePrompt)
        tvKeyStatus    = findViewById(R.id.tvKeyStatus)
        tvProviderGuide = findViewById(R.id.tvProviderGuide)
        etModel        = findViewById(R.id.etModel)
        btnSaveModel   = findViewById(R.id.btnSaveModel)
        layoutKeySection = findViewById(R.id.layoutKeySection)
        progressBar    = findViewById(R.id.progressBar)

        // Mask key input
        etApiKey.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
    }

    private fun setupProviderSpinner() {
        val providers = AiKeyManager.ALL_PROVIDERS.map {
            AiKeyManager.PROVIDER_DISPLAY_NAMES[it] ?: it
        }
        spinnerProvider.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, providers)
        spinnerProvider.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                selectedProvider = AiKeyManager.ALL_PROVIDERS[pos]
                refreshProviderUI()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        // Select saved provider
        val savedProvider = keyManager.getSelectedProvider() ?: AiKeyManager.PROVIDER_OPENAI
        val idx = AiKeyManager.ALL_PROVIDERS.indexOf(savedProvider).coerceAtLeast(0)
        spinnerProvider.setSelection(idx)
    }

    private fun refreshProviderUI() {
        val hasKey = keyManager.hasKey(selectedProvider)
        tvKeyStatus.text = if (hasKey) "Key saved" else "No key saved"
        tvKeyStatus.setTextColor(getColor(if (hasKey) android.R.color.holo_green_light else android.R.color.holo_red_light))
        etApiKey.setText("") // Never show the actual key
        etModel.setText(keyManager.getModel(selectedProvider))
        val guideUrl = AiKeyManager.KEY_GUIDES[selectedProvider] ?: ""
        tvProviderGuide.text = "Get your key: $guideUrl"
        btnDeleteKey.isVisible = hasKey
    }

    private fun loadCurrentSettings() {
        swEnabled.isChecked = keyManager.autoReplyEnabled
        etTrainingPrompt.setText(keyManager.trainingPrompt)
    }

    private fun setupListeners() {
        swEnabled.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked && keyManager.getActiveProvider() == null) {
                swEnabled.isChecked = false
                toast("Please add an API key first")
                return@setOnCheckedChangeListener
            }
            keyManager.autoReplyEnabled = isChecked
            toast(if (isChecked) "AI auto-reply ON" else "AI auto-reply OFF")
        }

        btnSaveKey.setOnClickListener {
            val key = etApiKey.text?.toString()?.trim() ?: ""
            if (key.isBlank()) { toast("Enter your API key"); return@setOnClickListener }
            keyManager.saveKey(selectedProvider, key)
            keyManager.setSelectedProvider(selectedProvider)
            etApiKey.setText("")
            refreshProviderUI()
            toast("Key saved securely")
        }

        btnDeleteKey.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle("Delete API Key")
                .setMessage("Remove the ${AiKeyManager.PROVIDER_DISPLAY_NAMES[selectedProvider]} key?")
                .setPositiveButton("Delete") { _, _ ->
                    keyManager.deleteKey(selectedProvider)
                    if (keyManager.getActiveProvider() == null) keyManager.autoReplyEnabled = false
                    refreshProviderUI()
                    toast("Key deleted")
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        btnTestKey.setOnClickListener {
            val keyToTest = keyManager.getKey(selectedProvider)
            if (keyToTest == null) {
                val typed = etApiKey.text?.toString()?.trim() ?: ""
                if (typed.isBlank()) { toast("Save or type a key to test"); return@setOnClickListener }
                testKey(selectedProvider, typed)
            } else {
                testKey(selectedProvider, keyToTest)
            }
        }

        btnGetKey.setOnClickListener {
            val url = AiKeyManager.KEY_GUIDES[selectedProvider] ?: return@setOnClickListener
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }

        btnSavePrompt.setOnClickListener {
            val prompt = etTrainingPrompt.text?.toString()?.trim() ?: ""
            if (prompt.isBlank()) { toast("Prompt cannot be empty"); return@setOnClickListener }
            keyManager.trainingPrompt = prompt
            toast("Training prompt saved")
        }

        btnSaveModel.setOnClickListener {
            val model = etModel.text?.toString()?.trim() ?: ""
            if (model.isBlank()) { toast("Enter a model name"); return@setOnClickListener }
            keyManager.saveModel(selectedProvider, model)
            toast("Model saved: $model")
        }
    }

    private fun testKey(provider: String, apiKey: String) {
        progressBar.isVisible = true
        btnTestKey.isEnabled = false
        lifecycleScope.launch {
            val error = withContext(Dispatchers.IO) {
                aiManager.validateKey(provider, apiKey)
            }
            progressBar.isVisible = false
            btnTestKey.isEnabled = true
            if (error == null) {
                toast("Key is valid! AI auto-reply will work.")
            } else {
                MaterialAlertDialogBuilder(this@AiAutoReplySettingsActivity)
                    .setTitle("Key Test Failed")
                    .setMessage(error)
                    .setPositiveButton("OK", null)
                    .show()
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}
