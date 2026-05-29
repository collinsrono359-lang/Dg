package com.chatworld.app.data.supabase

import android.util.Log
import com.chatworld.app.utils.NetworkUtils
import com.chatworld.app.utils.NoConnectivityException
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.realtime.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "LinkedDevicesSource"

@Serializable
data class LinkedDevice(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    @SerialName("device_id") val deviceId: String = "",
    @SerialName("device_name") val deviceName: String = "",
    @SerialName("device_type") val deviceType: String = "android",
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("linked_at") val linkedAt: Long = System.currentTimeMillis(),
    @SerialName("last_seen") val lastSeen: Long = System.currentTimeMillis()
)

@Serializable
data class SignupAttempt(
    val id: String = java.util.UUID.randomUUID().toString(),
    @SerialName("device_fingerprint") val deviceFingerprint: String = "",
    @SerialName("attempt_time") val attemptTime: Long = System.currentTimeMillis()
)

@Singleton
class LinkedDevicesSource @Inject constructor(
    private val client: SupabaseClient,
    private val networkUtils: NetworkUtils
) {
    private val table get() = client.postgrest["linked_devices"]

    suspend fun linkDevice(device: LinkedDevice): Result<Unit> {
        if (!networkUtils.isOnline()) return Result.failure(NoConnectivityException())
        return runCatching {
            table.upsert(device)
        }.onFailure { Log.e(TAG, "linkDevice failed: ${it.message}") }
    }

    suspend fun getLinkedDevices(userId: String): Result<List<LinkedDevice>> {
        if (!networkUtils.isOnline()) return Result.failure(NoConnectivityException())
        return runCatching {
            table.select {
                filter { eq("user_id", userId); eq("is_active", true) }
            }.decodeList<LinkedDevice>()
        }.onFailure { Log.e(TAG, "getLinkedDevices failed: ${it.message}") }
    }

    suspend fun disconnectDevice(id: String): Result<Unit> {
        if (!networkUtils.isOnline()) return Result.failure(NoConnectivityException())
        return runCatching {
            table.update({ set("is_active", false) }) { filter { eq("id", id) } }
        }.onFailure { Log.e(TAG, "disconnectDevice failed: ${it.message}") }
    }

    suspend fun disconnectAllDevices(userId: String): Result<Unit> {
        if (!networkUtils.isOnline()) return Result.failure(NoConnectivityException())
        return runCatching {
            table.update({ set("is_active", false) }) { filter { eq("user_id", userId) } }
        }.onFailure { Log.e(TAG, "disconnectAllDevices failed: ${it.message}") }
    }

    suspend fun touchDevice(id: String): Result<Unit> = runCatching {
        if (!networkUtils.isOnline()) return@runCatching
        table.update({ set("last_seen", System.currentTimeMillis()) }) { filter { eq("id", id) } }
    }.onFailure { Log.w(TAG, "touchDevice failed: ${it.message}") }

    fun listenDevices(userId: String): Flow<List<LinkedDevice>> = callbackFlow {
        val ch = runCatching { client.realtime.createChannel("linked_devices_$userId") }.getOrElse {
            Log.w(TAG, "Realtime not available: ${it.message}")
            awaitClose {}
            return@callbackFlow
        }
        runCatching {
            ch.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "linked_devices"
                filter = "user_id=eq.$userId"
            }.collect { _ ->
                runCatching {
                    this@LinkedDevicesSource.table.select {
                        filter { eq("user_id", userId); eq("is_active", true) }
                    }.decodeList<LinkedDevice>()
                }.onSuccess { trySend(it) }
            }
        }
        runCatching { ch.subscribe() }
        runCatching {
            table.select {
                filter { eq("user_id", userId); eq("is_active", true) }
            }.decodeList<LinkedDevice>()
        }.onSuccess { trySend(it) }
        awaitClose { runCatching { client.realtime.removeChannel(ch) } }
    }

    suspend fun getDeviceCount(userId: String): Int {
        if (!networkUtils.isOnline()) return 0
        return runCatching {
            table.select {
                filter { eq("user_id", userId); eq("is_active", true) }
            }.decodeList<LinkedDevice>().size
        }.getOrDefault(0)
    }

    // ── Sign-up rate limiting ─────────────────────────────────────────────────

    suspend fun checkRateLimit(deviceFingerprint: String): Boolean {
        if (!networkUtils.isOnline()) return true
        return runCatching {
            val attempts = client.postgrest["signup_attempts"].select {
                filter { eq("device_fingerprint", deviceFingerprint) }
            }.decodeList<SignupAttempt>()
            val recent = attempts.filter {
                System.currentTimeMillis() - it.attemptTime < 24 * 3600 * 1000L
            }
            recent.size < 5
        }.getOrDefault(true)
    }

    suspend fun recordSignupAttempt(deviceFingerprint: String): Result<Unit> {
        if (!networkUtils.isOnline()) return Result.success(Unit)
        return runCatching {
            client.postgrest["signup_attempts"].insert(
                SignupAttempt(deviceFingerprint = deviceFingerprint)
            )
        }.onFailure { Log.w(TAG, "recordSignupAttempt failed: ${it.message}") }
    }
}
