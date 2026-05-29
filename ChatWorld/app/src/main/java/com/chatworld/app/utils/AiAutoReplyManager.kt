package com.chatworld.app.utils

import android.util.Log
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

private const val TAG = "AiAutoReplyManager"

@Singleton
class AiAutoReplyManager @Inject constructor(private val keyManager: AiKeyManager) {

    private val gson = Gson()
    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    // ── Common request/response structures ─────────────────────────────────────

    data class ChatMessage(val role: String, val content: String)

    data class OpenAiRequest(
        val model: String,
        val messages: List<ChatMessage>,
        @SerializedName("max_tokens") val maxTokens: Int = 300,
        val temperature: Double = 0.7
    )

    data class AnthropicRequest(
        val model: String,
        val messages: List<ChatMessage>,
        val system: String,
        @SerializedName("max_tokens") val maxTokens: Int = 300
    )

    data class GeminiContent(val parts: List<Map<String, String>>)
    data class GeminiRequest(val contents: List<GeminiContent>)

    // ── Key validation ─────────────────────────────────────────────────────────

    /** Validates an API key by making a minimal test request. Returns null on success, error message on failure. */
    suspend fun validateKey(provider: String, apiKey: String): String? = suspendCoroutine { cont ->
        val testPrompt = "Reply with just the word: OK"
        val scope = kotlinx.coroutines.GlobalScope
        scope.let {
            try {
                val request = buildRequest(provider, apiKey, keyManager.getModel(provider), "You are a test assistant.", testPrompt)
                http.newCall(request).enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        cont.resume("Network error: ${e.message}")
                    }
                    override fun onResponse(call: Call, response: Response) {
                        val body = response.body?.string() ?: ""
                        response.close()
                        if (response.isSuccessful) cont.resume(null)
                        else {
                            val msg = extractErrorMessage(body, response.code)
                            cont.resume(msg)
                        }
                    }
                })
            } catch (e: Exception) {
                cont.resume("Error: ${e.message}")
            }
        }
    }

    /** Generate an AI reply for the given incoming message. */
    suspend fun generateReply(incomingMessage: String): Result<String> = runCatching {
        val provider = keyManager.getSelectedProvider()
            ?: throw IllegalStateException("No AI provider configured")
        val apiKey = keyManager.getKey(provider)
            ?: throw IllegalStateException("No API key for $provider")
        val model = keyManager.getModel(provider)
        val systemPrompt = keyManager.trainingPrompt

        val reply = suspendCoroutine<String> { cont ->
            try {
                val request = buildRequest(provider, apiKey, model, systemPrompt, incomingMessage)
                http.newCall(request).enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        cont.resumeWithException(IOException("Network error: ${e.message}"))
                    }
                    override fun onResponse(call: Call, response: Response) {
                        val body = response.body?.string() ?: ""
                        response.close()
                        if (response.isSuccessful) {
                            val text = extractReplyText(provider, body)
                            cont.resume(text)
                        } else {
                            val err = extractErrorMessage(body, response.code)
                            cont.resumeWithException(RuntimeException(err))
                        }
                    }
                })
            } catch (e: Exception) {
                cont.resumeWithException(e)
            }
        }
        reply
    }.onFailure { Log.e(TAG, "generateReply error: ${it.message}") }

    private fun buildRequest(provider: String, apiKey: String, model: String, system: String, userMsg: String): Request {
        return when (provider) {
            AiKeyManager.PROVIDER_OPENAI, AiKeyManager.PROVIDER_GROQ, AiKeyManager.PROVIDER_OPENROUTER, AiKeyManager.PROVIDER_DEEPSEEK -> {
                val url = when (provider) {
                    AiKeyManager.PROVIDER_OPENAI     -> "https://api.openai.com/v1/chat/completions"
                    AiKeyManager.PROVIDER_GROQ       -> "https://api.groq.com/openai/v1/chat/completions"
                    AiKeyManager.PROVIDER_OPENROUTER -> "https://openrouter.ai/api/v1/chat/completions"
                    AiKeyManager.PROVIDER_DEEPSEEK   -> "https://api.deepseek.com/v1/chat/completions"
                    else -> throw IllegalArgumentException("Unknown provider: $provider")
                }
                val body = OpenAiRequest(
                    model = model,
                    messages = listOf(
                        ChatMessage("system", system),
                        ChatMessage("user", userMsg)
                    )
                )
                Request.Builder()
                    .url(url)
                    .addHeader("Authorization", "Bearer $apiKey")
                    .addHeader("Content-Type", "application/json")
                    .post(gson.toJson(body).toRequestBody("application/json".toMediaType()))
                    .build()
            }
            AiKeyManager.PROVIDER_ANTHROPIC -> {
                val body = AnthropicRequest(
                    model = model,
                    messages = listOf(ChatMessage("user", userMsg)),
                    system = system
                )
                Request.Builder()
                    .url("https://api.anthropic.com/v1/messages")
                    .addHeader("x-api-key", apiKey)
                    .addHeader("anthropic-version", "2023-06-01")
                    .addHeader("Content-Type", "application/json")
                    .post(gson.toJson(body).toRequestBody("application/json".toMediaType()))
                    .build()
            }
            AiKeyManager.PROVIDER_GEMINI -> {
                val body = GeminiRequest(
                    contents = listOf(
                        GeminiContent(listOf(mapOf("text" to "$system\n\nUser: $userMsg")))
                    )
                )
                val safeModel = model.replace("/", "-")
                Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent?key=$apiKey")
                    .addHeader("Content-Type", "application/json")
                    .post(gson.toJson(body).toRequestBody("application/json".toMediaType()))
                    .build()
            }
            else -> throw IllegalArgumentException("Unknown provider: $provider")
        }
    }

    private fun extractReplyText(provider: String, responseBody: String): String {
        return try {
            val json = gson.fromJson(responseBody, Map::class.java)
            when (provider) {
                AiKeyManager.PROVIDER_ANTHROPIC -> {
                    val content = json["content"] as? List<*>
                    val first = content?.firstOrNull() as? Map<*, *>
                    first?.get("text") as? String ?: "..."
                }
                AiKeyManager.PROVIDER_GEMINI -> {
                    val candidates = json["candidates"] as? List<*>
                    val first = candidates?.firstOrNull() as? Map<*, *>
                    val content = first?.get("content") as? Map<*, *>
                    val parts = content?.get("parts") as? List<*>
                    val part = parts?.firstOrNull() as? Map<*, *>
                    part?.get("text") as? String ?: "..."
                }
                else -> {
                    val choices = json["choices"] as? List<*>
                    val first = choices?.firstOrNull() as? Map<*, *>
                    val message = first?.get("message") as? Map<*, *>
                    message?.get("content") as? String ?: "..."
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse AI response: ${e.message}")
            "..."
        }
    }

    private fun extractErrorMessage(body: String, code: Int): String {
        return try {
            val json = gson.fromJson(body, Map::class.java)
            val error = json["error"] as? Map<*, *>
            val msg = error?.get("message") as? String ?: "HTTP $code"
            msg
        } catch (_: Exception) {
            "HTTP $code"
        }
    }
}
