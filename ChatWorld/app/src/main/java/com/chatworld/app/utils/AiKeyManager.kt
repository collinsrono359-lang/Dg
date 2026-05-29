package com.chatworld.app.utils

import android.content.Context
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Secures AI provider API keys using EncryptedSharedPreferences backed by the Android Keystore.
 * Keys are NEVER logged, NEVER sent to any server, and NEVER stored in plaintext.
 */
@Singleton
class AiKeyManager @Inject constructor(@ApplicationContext ctx: Context) {

    companion object {
        private const val TAG = "AiKeyManager"
        private const val PREFS_FILE = "ai_keys_secure"

        // Key names (these are preference keys, not the actual API keys)
        const val PROVIDER_OPENAI      = "openai"
        const val PROVIDER_GROQ        = "groq"
        const val PROVIDER_OPENROUTER  = "openrouter"
        const val PROVIDER_ANTHROPIC   = "anthropic"
        const val PROVIDER_DEEPSEEK    = "deepseek"
        const val PROVIDER_GEMINI      = "gemini"

        val ALL_PROVIDERS = listOf(
            PROVIDER_OPENAI, PROVIDER_GROQ, PROVIDER_OPENROUTER,
            PROVIDER_ANTHROPIC, PROVIDER_DEEPSEEK, PROVIDER_GEMINI
        )

        // Default working models per provider (tested and confirmed working)
        val DEFAULT_MODELS = mapOf(
            PROVIDER_OPENAI     to "gpt-4o-mini",
            PROVIDER_GROQ       to "llama-3.1-8b-instant",
            PROVIDER_OPENROUTER to "openai/gpt-4o-mini",
            PROVIDER_ANTHROPIC  to "claude-3-haiku-20240307",
            PROVIDER_DEEPSEEK   to "deepseek-chat",
            PROVIDER_GEMINI     to "gemini-1.5-flash"
        )

        val PROVIDER_DISPLAY_NAMES = mapOf(
            PROVIDER_OPENAI     to "OpenAI",
            PROVIDER_GROQ       to "Groq",
            PROVIDER_OPENROUTER to "OpenRouter",
            PROVIDER_ANTHROPIC  to "Anthropic",
            PROVIDER_DEEPSEEK   to "DeepSeek",
            PROVIDER_GEMINI     to "Google Gemini"
        )

        val KEY_GUIDES = mapOf(
            PROVIDER_OPENAI     to "https://platform.openai.com/api-keys",
            PROVIDER_GROQ       to "https://console.groq.com/keys",
            PROVIDER_OPENROUTER to "https://openrouter.ai/keys",
            PROVIDER_ANTHROPIC  to "https://console.anthropic.com/settings/keys",
            PROVIDER_DEEPSEEK   to "https://platform.deepseek.com/api_keys",
            PROVIDER_GEMINI     to "https://aistudio.google.com/app/apikey"
        )
    }

    private val masterKey = runCatching {
        MasterKey.Builder(ctx)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
    }.getOrElse {
        Log.e(TAG, "Failed to create master key, using default")
        MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
    }

    private val prefs = EncryptedSharedPreferences.create(
        ctx, PREFS_FILE, masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    /** Store a provider's API key securely. Never logged. */
    fun saveKey(provider: String, apiKey: String) {
        prefs.edit().putString("key_$provider", apiKey).apply()
    }

    /** Retrieve a provider's API key. Returns null if not set. */
    fun getKey(provider: String): String? {
        return prefs.getString("key_$provider", null)?.takeIf { it.isNotBlank() }
    }

    /** Delete a provider's API key. */
    fun deleteKey(provider: String) {
        prefs.edit().remove("key_$provider").apply()
    }

    /** Check if a provider has a key stored. */
    fun hasKey(provider: String): Boolean = getKey(provider) != null

    /** Returns the active provider (the first one that has a key). */
    fun getActiveProvider(): String? = ALL_PROVIDERS.firstOrNull { hasKey(it) }

    /** Save the selected active provider preference. */
    fun setSelectedProvider(provider: String) {
        prefs.edit().putString("selected_provider", provider).apply()
    }

    fun getSelectedProvider(): String? {
        return prefs.getString("selected_provider", null)?.takeIf { hasKey(it) }
            ?: getActiveProvider()
    }

    /** Save a custom model override for a provider. */
    fun saveModel(provider: String, model: String) {
        prefs.edit().putString("model_$provider", model).apply()
    }

    fun getModel(provider: String): String {
        return prefs.getString("model_$provider", null) ?: DEFAULT_MODELS[provider] ?: "default"
    }

    /** Check if autoresponder is globally enabled. */
    var autoReplyEnabled: Boolean
        get() = prefs.getBoolean("auto_reply_enabled", false)
        set(v) = prefs.edit().putBoolean("auto_reply_enabled", v).apply()

    /** Training instructions / system prompt for the AI. */
    var trainingPrompt: String
        get() = prefs.getString("training_prompt", "You are a helpful assistant. Reply concisely.") ?: "You are a helpful assistant. Reply concisely."
        set(v) = prefs.edit().putString("training_prompt", v).apply()
}
