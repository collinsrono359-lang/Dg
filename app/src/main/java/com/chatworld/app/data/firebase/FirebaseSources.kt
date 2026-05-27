package com.chatworld.app.data.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.*
import com.google.firebase.storage.FirebaseStorage
import com.chatworld.app.data.models.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseMessageSource @Inject constructor(
    private val db: FirebaseFirestore,
    private val storage: FirebaseStorage
) {
    private val messages get() = db.collection("messages")
    private val conversations get() = db.collection("conversations")

    fun listenMessages(conversationId: String): Flow<List<Message>> = callbackFlow {
        val reg = messages
            .whereEqualTo("conversationId", conversationId)
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) { close(err); return@addSnapshotListener }
                trySend(snap?.documents?.mapNotNull { it.toObject(Message::class.java) } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    suspend fun sendMessage(msg: Message): Result<Unit> = runCatching {
        messages.document(msg.id).set(msg).await()
        val previewText = when (msg.type) {
            MessageType.TEXT -> msg.content
            MessageType.IMAGE -> "📷 Photo"
            MessageType.VIDEO -> "🎥 Video"
            MessageType.AUDIO, MessageType.VOICE -> "🎵 Audio"
            MessageType.FILE -> "📎 ${msg.fileName}"
            else -> msg.type.name.lowercase().replaceFirstChar { it.uppercase() }
        }
        conversations.document(msg.conversationId).set(
            mapOf(
                "lastMessage" to previewText,
                "lastMessageTime" to msg.timestamp,
                "lastMessageSenderId" to msg.senderId,
                "lastMessageType" to msg.type.name,
                "updatedAt" to msg.timestamp
            ), SetOptions.merge()
        ).await()
    }

    suspend fun updateMessageStatus(msgId: String, status: MessageStatus): Result<Unit> = runCatching {
        val update = mutableMapOf<String, Any>("status" to status.name)
        if (status == MessageStatus.DELIVERED) update["deliveredAt"] = System.currentTimeMillis()
        if (status == MessageStatus.READ) update["readAt"] = System.currentTimeMillis()
        messages.document(msgId).update(update).await()
    }

    suspend fun markAllRead(convId: String, userId: String): Result<Unit> = runCatching {
        val unread = messages
            .whereEqualTo("conversationId", convId)
            .whereNotEqualTo("senderId", userId)
            .get().await()
        if (unread.isEmpty) return@runCatching
        val batch = db.batch()
        unread.documents.forEach {
            batch.update(it.reference, mapOf(
                "status" to MessageStatus.READ.name,
                "readAt" to System.currentTimeMillis()
            ))
        }
        batch.commit().await()
        conversations.document(convId).update("unreadCount", 0).await()
    }

    suspend fun deleteMessage(msgId: String): Result<Unit> = runCatching {
        messages.document(msgId).update("isDeleted", true).await()
    }

    suspend fun setStarred(msgId: String, starred: Boolean): Result<Unit> = runCatching {
        messages.document(msgId).update("isStarred", starred).await()
    }

    suspend fun uploadMedia(localPath: String, convId: String, fileName: String): Result<String> = runCatching {
        val ref = storage.reference.child("media/$convId/${System.currentTimeMillis()}_$fileName")
        ref.putFile(android.net.Uri.parse(localPath)).await()
        ref.downloadUrl.await().toString()
    }

    suspend fun forwardMessage(originalMsg: Message, targetConvIds: List<String>, senderId: String): Result<Unit> = runCatching {
        val batch = db.batch()
        targetConvIds.forEach { convId ->
            val id = "${System.currentTimeMillis()}_${convId.hashCode()}"
            val fwd = originalMsg.copy(id = id, conversationId = convId, senderId = senderId,
                isForwarded = true, timestamp = System.currentTimeMillis(),
                status = MessageStatus.QUEUED)
            batch.set(messages.document(id), fwd)
            batch.set(conversations.document(convId),
                mapOf("lastMessage" to originalMsg.content, "lastMessageTime" to fwd.timestamp,
                      "lastMessageSenderId" to senderId, "lastMessageType" to originalMsg.type.name,
                      "updatedAt" to fwd.timestamp), SetOptions.merge())
        }
        batch.commit().await()
    }

    suspend fun addReaction(msgId: String, userId: String, emoji: String): Result<Unit> = runCatching {
        messages.document(msgId).update("reactions.$userId", emoji).await()
    }
}

@Singleton
class FirebaseConversationSource @Inject constructor(private val db: FirebaseFirestore) {
    private val conversations get() = db.collection("conversations")

    fun listenConversations(userId: String): Flow<List<Conversation>> = callbackFlow {
        val reg = conversations
            .whereArrayContains("participantIds", userId)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) { close(err); return@addSnapshotListener }
                trySend(snap?.documents?.mapNotNull { it.toObject(Conversation::class.java) } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    fun listenConversation(convId: String): Flow<Conversation?> = callbackFlow {
        val reg = conversations.document(convId).addSnapshotListener { snap, err ->
            if (err != null) { close(err); return@addSnapshotListener }
            trySend(snap?.toObject(Conversation::class.java))
        }
        awaitClose { reg.remove() }
    }

    suspend fun createConversation(conv: Conversation): Result<Unit> = runCatching {
        conversations.document(conv.id).set(conv).await()
    }

    suspend fun updateTyping(convId: String, userId: String, typing: Boolean): Result<Unit> = runCatching {
        conversations.document(convId).update(
            "typingUserIds",
            if (typing) FieldValue.arrayUnion(userId) else FieldValue.arrayRemove(userId)
        ).await()
    }

    suspend fun getOrCreate(uid1: String, uid2: String): String {
        val id = if (uid1 < uid2) "${uid1}_${uid2}" else "${uid2}_${uid1}"
        val doc = conversations.document(id).get().await()
        if (!doc.exists()) {
            val conv = Conversation(
                id = id,
                participantIds = listOf(uid1, uid2),
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            conversations.document(id).set(conv).await()
        }
        return id
    }

    suspend fun createGroupConversation(conv: Conversation): Result<Unit> = runCatching {
        conversations.document(conv.id).set(conv).await()
    }

    suspend fun updateGroupInfo(convId: String, name: String, description: String, photoUrl: String): Result<Unit> = runCatching {
        val updates = mutableMapOf<String, Any>("groupName" to name, "groupDescription" to description)
        if (photoUrl.isNotBlank()) updates["groupPhotoUrl"] = photoUrl
        conversations.document(convId).update(updates).await()
    }

    suspend fun addGroupMember(convId: String, uid: String): Result<Unit> = runCatching {
        conversations.document(convId).update("participantIds", FieldValue.arrayUnion(uid)).await()
    }

    suspend fun removeGroupMember(convId: String, uid: String): Result<Unit> = runCatching {
        conversations.document(convId).update(
            mapOf(
                "participantIds" to FieldValue.arrayRemove(uid),
                "adminIds" to FieldValue.arrayRemove(uid)
            )
        ).await()
    }
}

@Singleton
class FirebaseUserSource @Inject constructor(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore
) {
    private val users get() = db.collection("users")

    fun listenUser(uid: String): Flow<User?> = callbackFlow {
        val reg = users.document(uid).addSnapshotListener { snap, err ->
            if (err != null) { close(err); return@addSnapshotListener }
            trySend(snap?.toObject(User::class.java))
        }
        awaitClose { reg.remove() }
    }

    suspend fun getUser(uid: String): Result<User?> = runCatching {
        users.document(uid).get().await().toObject(User::class.java)
    }

    suspend fun upsertUser(user: User): Result<Unit> = runCatching {
        users.document(user.uid).set(user).await()
    }

    suspend fun updateProfile(uid: String, name: String, bio: String, status: String, photoUrl: String): Result<Unit> = runCatching {
        val updates = mutableMapOf<String, Any>(
            "displayName" to name, "bio" to bio, "status" to status
        )
        if (photoUrl.isNotBlank()) updates["photoUrl"] = photoUrl
        users.document(uid).update(updates).await()
    }

    suspend fun updatePresence(uid: String, online: Boolean): Result<Unit> = runCatching {
        users.document(uid).update(
            mapOf("isOnline" to online, "lastSeen" to System.currentTimeMillis())
        ).await()
    }

    suspend fun updateFcmToken(uid: String, token: String): Result<Unit> = runCatching {
        users.document(uid).update("fcmToken", token).await()
    }

    suspend fun getUsersByPhones(phones: List<String>): Result<List<User>> = runCatching {
        if (phones.isEmpty()) return@runCatching emptyList()
        phones.chunked(10).flatMap { chunk ->
            users.whereIn("phoneNumber", chunk).get().await()
                .documents.mapNotNull { it.toObject(User::class.java) }
        }
    }

    suspend fun searchUsers(query: String): Result<List<User>> = runCatching {
        users.whereGreaterThanOrEqualTo("username", query)
            .whereLessThan("username", query + "\uf8ff")
            .limit(20).get().await()
            .documents.mapNotNull { it.toObject(User::class.java) }
    }

    suspend fun blockUser(myUid: String, targetUid: String): Result<Unit> = runCatching {
        users.document(myUid).update("blockedUids", FieldValue.arrayUnion(targetUid)).await()
    }

    suspend fun unblockUser(myUid: String, targetUid: String): Result<Unit> = runCatching {
        users.document(myUid).update("blockedUids", FieldValue.arrayRemove(targetUid)).await()
    }
}
