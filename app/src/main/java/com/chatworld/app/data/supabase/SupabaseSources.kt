package com.chatworld.app.data.supabase

import android.util.Log
import com.chatworld.app.BuildConfig
import com.chatworld.app.data.models.*
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.realtime.*
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "SupabaseSources"

// ── Serializable DTOs ─────────────────────────────────────────────────────────

@Serializable
data class SupabaseMessage(
    val id: String = "",
    @SerialName("conversation_id") val conversationId: String = "",
    @SerialName("sender_id") val senderId: String = "",
    @SerialName("receiver_id") val receiverId: String = "",
    val content: String = "",
    val type: String = "TEXT",
    val status: String = "QUEUED",
    val channel: String = "INTERNET",
    @SerialName("sim_slot") val simSlot: Int = 0,
    @SerialName("sim_carrier") val simCarrier: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    @SerialName("delivered_at") val deliveredAt: Long = 0L,
    @SerialName("read_at") val readAt: Long = 0L,
    @SerialName("media_url") val mediaUrl: String = "",
    @SerialName("file_name") val fileName: String = "",
    @SerialName("file_size") val fileSize: Long = 0L,
    val duration: Int = 0,
    @SerialName("is_starred") val isStarred: Boolean = false,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
    @SerialName("is_forwarded") val isForwarded: Boolean = false,
    @SerialName("reply_to_id") val replyToMessageId: String = ""
) {
    fun toMessage() = Message(
        id = id, conversationId = conversationId, senderId = senderId,
        receiverId = receiverId, content = content,
        type = runCatching { MessageType.valueOf(type) }.getOrDefault(MessageType.TEXT),
        status = runCatching { MessageStatus.valueOf(status) }.getOrDefault(MessageStatus.QUEUED),
        channel = runCatching { MessageChannel.valueOf(channel) }.getOrDefault(MessageChannel.INTERNET),
        simSlot = simSlot, simCarrier = simCarrier, timestamp = timestamp,
        deliveredAt = deliveredAt, readAt = readAt, mediaUrl = mediaUrl,
        fileName = fileName, fileSize = fileSize, duration = duration,
        isStarred = isStarred, isDeleted = isDeleted, isForwarded = isForwarded,
        replyToMessageId = replyToMessageId
    )
}

fun Message.toSupabase() = SupabaseMessage(
    id = id, conversationId = conversationId, senderId = senderId,
    receiverId = receiverId, content = content, type = type.name,
    status = status.name, channel = channel.name, simSlot = simSlot,
    simCarrier = simCarrier, timestamp = timestamp, deliveredAt = deliveredAt,
    readAt = readAt, mediaUrl = mediaUrl, fileName = fileName, fileSize = fileSize,
    duration = duration, isStarred = isStarred, isDeleted = isDeleted,
    isForwarded = isForwarded, replyToMessageId = replyToMessageId
)

@Serializable
data class SupabaseConversation(
    val id: String = "",
    @SerialName("participant_ids") val participantIds: List<String> = emptyList(),
    @SerialName("last_message") val lastMessage: String = "",
    @SerialName("last_message_time") val lastMessageTime: Long = 0L,
    @SerialName("last_message_sender_id") val lastMessageSenderId: String = "",
    @SerialName("last_message_type") val lastMessageType: String = "TEXT",
    @SerialName("unread_count") val unreadCount: Int = 0,
    @SerialName("is_group") val isGroup: Boolean = false,
    @SerialName("group_name") val groupName: String = "",
    @SerialName("group_photo_url") val groupPhotoUrl: String = "",
    @SerialName("group_description") val groupDescription: String = "",
    @SerialName("admin_ids") val adminIds: List<String> = emptyList(),
    @SerialName("is_pinned") val isPinned: Boolean = false,
    @SerialName("is_muted") val isMuted: Boolean = false,
    @SerialName("is_archived") val isArchived: Boolean = false,
    @SerialName("typing_user_ids") val typingUserIds: List<String> = emptyList(),
    @SerialName("updated_at") val updatedAt: Long = System.currentTimeMillis()
) {
    fun toConversation() = Conversation(
        id = id, participantIds = participantIds, lastMessage = lastMessage,
        lastMessageTime = lastMessageTime, lastMessageSenderId = lastMessageSenderId,
        lastMessageType = runCatching { MessageType.valueOf(lastMessageType) }.getOrDefault(MessageType.TEXT),
        unreadCount = unreadCount, isGroup = isGroup, groupName = groupName,
        groupPhotoUrl = groupPhotoUrl, groupDescription = groupDescription,
        adminIds = adminIds, isPinned = isPinned, isMuted = isMuted,
        isArchived = isArchived, typingUserIds = typingUserIds, updatedAt = updatedAt
    )
}

@Serializable
data class SupabaseUser(
    val uid: String = "",
    @SerialName("display_name") val displayName: String = "",
    @SerialName("phone_number") val phoneNumber: String = "",
    val email: String = "",
    @SerialName("photo_url") val photoUrl: String = "",
    val username: String = "",
    val bio: String = "",
    val status: String = "Available",
    @SerialName("is_online") val isOnline: Boolean = false,
    @SerialName("last_seen") val lastSeen: Long = 0L,
    @SerialName("is_guest") val isGuest: Boolean = false,
    @SerialName("fcm_token") val fcmToken: String = "",
    @SerialName("blocked_uids") val blockedUids: List<String> = emptyList(),
    @SerialName("created_at") val createdAt: Long = System.currentTimeMillis()
) {
    fun toUser() = User(
        uid = uid, displayName = displayName, phoneNumber = phoneNumber,
        email = email, photoUrl = photoUrl, username = username, bio = bio,
        status = status, isOnline = isOnline, lastSeen = lastSeen,
        isGuest = isGuest, fcmToken = fcmToken, blockedUids = blockedUids, createdAt = createdAt
    )
}

// ── Message Source ─────────────────────────────────────────────────────────────

@Singleton
class SupabaseMessageSource @Inject constructor(private val client: SupabaseClient) {

    private val messages get() = client.postgrest["messages"]

    fun listenMessages(conversationId: String): Flow<List<Message>> = callbackFlow {
        val channel = client.realtime.createChannel("messages_$conversationId")
        channel.postgresChangeFlow<PostgresAction>(schema = "public") {
            table = "messages"
            filter = "conversation_id=eq.$conversationId"
        }.collect { _ ->
            val result = runCatching {
                messages.select {
                    filter { eq("conversation_id", conversationId); eq("is_deleted", false) }
                    order("timestamp", Order.ASCENDING)
                }.decodeList<SupabaseMessage>().map { it.toMessage() }
            }
            if (result.isSuccess) trySend(result.getOrDefault(emptyList()))
            else Log.w(TAG, "listenMessages error: ${result.exceptionOrNull()?.message}")
        }
        channel.subscribe()
        // Emit initial data
        runCatching {
            messages.select {
                filter { eq("conversation_id", conversationId); eq("is_deleted", false) }
                order("timestamp", Order.ASCENDING)
            }.decodeList<SupabaseMessage>().map { it.toMessage() }
        }.onSuccess { trySend(it) }
            .onFailure { Log.w(TAG, "Initial message load failed: ${it.message}") }
        awaitClose { runCatching { client.realtime.removeChannel(channel) } }
    }

    suspend fun sendMessage(msg: Message): Result<Unit> = runCatching {
        messages.upsert(msg.toSupabase())
        updateConversationLastMessage(msg)
    }.onFailure { Log.e(TAG, "sendMessage failed: ${it.message}") }

    private suspend fun updateConversationLastMessage(msg: Message) {
        runCatching {
            val previewText = when (msg.type) {
                MessageType.IMAGE -> "Photo"
                MessageType.VIDEO -> "Video"
                MessageType.AUDIO, MessageType.VOICE -> "Audio"
                MessageType.FILE -> msg.fileName
                else -> msg.content
            }
            client.postgrest["conversations"].update({
                set("last_message", previewText)
                set("last_message_time", msg.timestamp)
                set("last_message_sender_id", msg.senderId)
                set("last_message_type", msg.type.name)
                set("updated_at", msg.timestamp)
            }) { filter { eq("id", msg.conversationId) } }
        }.onFailure { Log.w(TAG, "updateLastMessage failed: ${it.message}") }
    }

    suspend fun updateMessageStatus(msgId: String, status: MessageStatus): Result<Unit> = runCatching {
        messages.update({
            set("status", status.name)
            if (status == MessageStatus.DELIVERED) set("delivered_at", System.currentTimeMillis())
            if (status == MessageStatus.READ) set("read_at", System.currentTimeMillis())
        }) { filter { eq("id", msgId) } }
    }.onFailure { Log.e(TAG, "updateMessageStatus failed: ${it.message}") }

    suspend fun markAllRead(convId: String, userId: String): Result<Unit> = runCatching {
        messages.update({
            set("status", MessageStatus.READ.name)
            set("read_at", System.currentTimeMillis())
        }) {
            filter {
                eq("conversation_id", convId)
                neq("sender_id", userId)
                neq("status", MessageStatus.READ.name)
            }
        }
        client.postgrest["conversations"].update({ set("unread_count", 0) }) {
            filter { eq("id", convId) }
        }
    }.onFailure { Log.e(TAG, "markAllRead failed: ${it.message}") }

    suspend fun deleteMessage(msgId: String): Result<Unit> = runCatching {
        messages.update({ set("is_deleted", true) }) { filter { eq("id", msgId) } }
    }.onFailure { Log.e(TAG, "deleteMessage failed: ${it.message}") }

    suspend fun setStarred(msgId: String, starred: Boolean): Result<Unit> = runCatching {
        messages.update({ set("is_starred", starred) }) { filter { eq("id", msgId) } }
    }.onFailure { Log.e(TAG, "setStarred failed: ${it.message}") }

    suspend fun uploadMedia(file: File, convId: String): Result<String> = runCatching {
        val bucket = client.storage["media"]
        val path = "$convId/${System.currentTimeMillis()}_${file.name}"
        bucket.upload(path, file.readBytes(), upsert = true)
        val url = BuildConfig.SUPABASE_URL + "/storage/v1/object/public/media/$path"
        url
    }.onFailure { Log.e(TAG, "uploadMedia failed: ${it.message}") }

    suspend fun forwardMessage(original: Message, targetConvIds: List<String>, senderId: String): Result<Unit> = runCatching {
        targetConvIds.forEach { convId ->
            val fwd = original.copy(
                id = "${System.currentTimeMillis()}_${convId.hashCode()}",
                conversationId = convId, senderId = senderId,
                isForwarded = true, timestamp = System.currentTimeMillis(),
                status = MessageStatus.QUEUED
            )
            messages.upsert(fwd.toSupabase())
            updateConversationLastMessage(fwd)
        }
    }.onFailure { Log.e(TAG, "forwardMessage failed: ${it.message}") }
}

// ── Conversation Source ────────────────────────────────────────────────────────

@Singleton
class SupabaseConversationSource @Inject constructor(private val client: SupabaseClient) {

    private val conversations get() = client.postgrest["conversations"]

    fun listenConversations(userId: String): Flow<List<Conversation>> = callbackFlow {
        val ch = client.realtime.createChannel("conversations_$userId")
        ch.postgresChangeFlow<PostgresAction>(schema = "public") {
            table = "conversations"
        }.collect { _ ->
            fetchConversationsForUser(userId).onSuccess { trySend(it) }
        }
        ch.subscribe()
        fetchConversationsForUser(userId).onSuccess { trySend(it) }
        awaitClose { runCatching { client.realtime.removeChannel(ch) } }
    }

    private suspend fun fetchConversationsForUser(userId: String): Result<List<Conversation>> = runCatching {
        conversations.select {
            order("updated_at", Order.DESCENDING)
        }.decodeList<SupabaseConversation>()
            .filter { userId in it.participantIds && !it.isArchived }
            .map { it.toConversation() }
    }.onFailure { Log.e(TAG, "fetchConversations failed: ${it.message}") }

    fun listenConversation(convId: String): Flow<Conversation?> = callbackFlow {
        val ch = client.realtime.createChannel("conv_$convId")
        ch.postgresChangeFlow<PostgresAction>(schema = "public") {
            table = "conversations"
            filter = "id=eq.$convId"
        }.collect { _ ->
            runCatching {
                conversations.select { filter { eq("id", convId) } }
                    .decodeSingleOrNull<SupabaseConversation>()?.toConversation()
            }.onSuccess { trySend(it) }
        }
        ch.subscribe()
        runCatching {
            conversations.select { filter { eq("id", convId) } }
                .decodeSingleOrNull<SupabaseConversation>()?.toConversation()
        }.onSuccess { trySend(it) }
        awaitClose { runCatching { client.realtime.removeChannel(ch) } }
    }

    suspend fun createConversation(conv: Conversation): Result<Unit> = runCatching {
        val sb = SupabaseConversation(
            id = conv.id, participantIds = conv.participantIds,
            lastMessage = conv.lastMessage, lastMessageTime = conv.lastMessageTime,
            lastMessageSenderId = conv.lastMessageSenderId,
            lastMessageType = conv.lastMessageType.name,
            isGroup = conv.isGroup, groupName = conv.groupName,
            groupPhotoUrl = conv.groupPhotoUrl, groupDescription = conv.groupDescription,
            adminIds = conv.adminIds, updatedAt = conv.updatedAt
        )
        conversations.upsert(sb)
    }.onFailure { Log.e(TAG, "createConversation failed: ${it.message}") }

    suspend fun updateTyping(convId: String, userId: String, typing: Boolean): Result<Unit> = runCatching {
        val current = conversations.select { filter { eq("id", convId) } }
            .decodeSingleOrNull<SupabaseConversation>() ?: return@runCatching
        val updated = if (typing)
            current.typingUserIds + userId
        else
            current.typingUserIds - userId
        conversations.update({ set("typing_user_ids", updated.distinct()) }) {
            filter { eq("id", convId) }
        }
    }.onFailure { Log.w(TAG, "updateTyping failed: ${it.message}") }

    suspend fun getOrCreate(uid1: String, uid2: String): String {
        val id = if (uid1 < uid2) "${uid1}_${uid2}" else "${uid2}_${uid1}"
        val existing = runCatching {
            conversations.select { filter { eq("id", id) } }.decodeSingleOrNull<SupabaseConversation>()
        }.getOrNull()
        if (existing == null) {
            runCatching {
                conversations.upsert(SupabaseConversation(
                    id = id, participantIds = listOf(uid1, uid2),
                    updatedAt = System.currentTimeMillis()
                ))
            }.onFailure { Log.e(TAG, "getOrCreate failed: ${it.message}") }
        }
        return id
    }
}

// ── User Source ────────────────────────────────────────────────────────────────

@Singleton
class SupabaseUserSource @Inject constructor(private val client: SupabaseClient) {

    private val users get() = client.postgrest["users"]

    fun listenUser(uid: String): Flow<User?> = callbackFlow {
        val ch = client.realtime.createChannel("user_$uid")
        ch.postgresChangeFlow<PostgresAction>(schema = "public") {
            table = "users"
            filter = "uid=eq.$uid"
        }.collect { _ ->
            runCatching { users.select { filter { eq("uid", uid) } }.decodeSingleOrNull<SupabaseUser>()?.toUser() }
                .onSuccess { trySend(it) }
        }
        ch.subscribe()
        runCatching { users.select { filter { eq("uid", uid) } }.decodeSingleOrNull<SupabaseUser>()?.toUser() }
            .onSuccess { trySend(it) }
        awaitClose { runCatching { client.realtime.removeChannel(ch) } }
    }

    suspend fun getUser(uid: String): Result<User?> = runCatching {
        users.select { filter { eq("uid", uid) } }.decodeSingleOrNull<SupabaseUser>()?.toUser()
    }.onFailure { Log.e(TAG, "getUser failed: ${it.message}") }

    suspend fun upsertUser(user: User): Result<Unit> = runCatching {
        users.upsert(SupabaseUser(
            uid = user.uid, displayName = user.displayName, phoneNumber = user.phoneNumber,
            email = user.email, photoUrl = user.photoUrl, username = user.username,
            bio = user.bio, status = user.status, isOnline = user.isOnline,
            lastSeen = user.lastSeen, isGuest = user.isGuest, fcmToken = user.fcmToken,
            blockedUids = user.blockedUids, createdAt = user.createdAt
        ))
    }.onFailure { Log.e(TAG, "upsertUser failed: ${it.message}") }

    suspend fun updateProfile(uid: String, name: String, bio: String, status: String, photoUrl: String): Result<Unit> = runCatching {
        users.update({
            set("display_name", name)
            set("bio", bio)
            set("status", status)
            if (photoUrl.isNotBlank()) set("photo_url", photoUrl)
        }) { filter { eq("uid", uid) } }
    }.onFailure { Log.e(TAG, "updateProfile failed: ${it.message}") }

    suspend fun updatePresence(uid: String, online: Boolean): Result<Unit> = runCatching {
        users.update({
            set("is_online", online)
            set("last_seen", System.currentTimeMillis())
        }) { filter { eq("uid", uid) } }
    }.onFailure { Log.w(TAG, "updatePresence failed: ${it.message}") }

    suspend fun updateFcmToken(uid: String, token: String): Result<Unit> = runCatching {
        users.update({ set("fcm_token", token) }) { filter { eq("uid", uid) } }
    }.onFailure { Log.w(TAG, "updateFcmToken failed: ${it.message}") }

    suspend fun getUsersByPhones(phones: List<String>): Result<List<User>> = runCatching {
        if (phones.isEmpty()) return@runCatching emptyList()
        phones.chunked(20).flatMap { chunk ->
            users.select { filter { isIn("phone_number", chunk) } }
                .decodeList<SupabaseUser>().map { it.toUser() }
        }
    }.onFailure { Log.e(TAG, "getUsersByPhones failed: ${it.message}") }

    suspend fun searchUsers(query: String): Result<List<User>> = runCatching {
        users.select {
            filter { ilike("username", "%$query%") }
            limit(20)
        }.decodeList<SupabaseUser>().map { it.toUser() }
    }.onFailure { Log.e(TAG, "searchUsers failed: ${it.message}") }

    suspend fun blockUser(myUid: String, targetUid: String): Result<Unit> = runCatching {
        val me = users.select { filter { eq("uid", myUid) } }.decodeSingleOrNull<SupabaseUser>() ?: return@runCatching
        val updated = (me.blockedUids + targetUid).distinct()
        users.update({ set("blocked_uids", updated) }) { filter { eq("uid", myUid) } }
    }.onFailure { Log.e(TAG, "blockUser failed: ${it.message}") }

    suspend fun unblockUser(myUid: String, targetUid: String): Result<Unit> = runCatching {
        val me = users.select { filter { eq("uid", myUid) } }.decodeSingleOrNull<SupabaseUser>() ?: return@runCatching
        val updated = me.blockedUids - targetUid
        users.update({ set("blocked_uids", updated) }) { filter { eq("uid", myUid) } }
    }.onFailure { Log.e(TAG, "unblockUser failed: ${it.message}") }
}
