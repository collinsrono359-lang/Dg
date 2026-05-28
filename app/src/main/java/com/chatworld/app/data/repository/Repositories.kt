package com.chatworld.app.data.repository

import android.content.Context
import android.net.Uri
import com.chatworld.app.data.supabase.*
import com.chatworld.app.data.local.dao.*
import com.chatworld.app.data.local.entities.*
import com.chatworld.app.data.models.*
import com.chatworld.app.utils.NoConnectivityException
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.FileNotFoundException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MessageRepository @Inject constructor(
    private val dao: MessageDao,
    private val remote: SupabaseMessageSource,
    private val convDao: ConversationDao,
    @ApplicationContext private val ctx: Context
) {
    fun getMessages(convId: String): Flow<List<Message>> =
        dao.getMessages(convId).map { it.map { e -> e.toMessage() } }

    fun getStarredMessages(): Flow<List<Message>> =
        dao.getStarred().map { it.map { e -> e.toMessage() } }

    suspend fun sendInternetMessage(msg: Message): Result<Unit> {
        dao.insert(msg.toEntity())
        val result = remote.sendMessage(msg)
        dao.updateStatus(msg.id, if (result.isSuccess) MessageStatus.SENT else MessageStatus.FAILED)
        return result
    }

    suspend fun saveLocalMessage(msg: Message) = dao.insert(msg.toEntity())
    suspend fun updateStatus(id: String, status: MessageStatus) = dao.updateStatus(id, status)

    suspend fun setStarred(id: String, starred: Boolean) {
        dao.setStarred(id, starred)
        remote.setStarred(id, starred)
    }

    suspend fun setPinned(id: String, pinned: Boolean) = dao.setPinned(id, pinned)

    suspend fun deleteMessage(id: String) {
        dao.softDelete(id)
        remote.deleteMessage(id)
    }

    suspend fun deleteAllInConversation(convId: String) = dao.deleteAllInConversation(convId)

    suspend fun markAllRead(convId: String, uid: String) {
        dao.markAllRead(convId, uid)
        remote.markAllRead(convId, uid)
        convDao.clearUnread(convId)
    }

    fun searchMessages(convId: String, q: String): Flow<List<Message>> =
        dao.search(convId, q).map { it.map { e -> e.toMessage() } }

    /** Upload media file from URI and return public URL */
    suspend fun uploadMedia(uriString: String, convId: String, fileName: String): Result<String> {
        return runCatching {
            val uri = Uri.parse(uriString)
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw FileNotFoundException("Cannot read file: $uriString")
            val path = "$convId/${System.currentTimeMillis()}_$fileName"
            remote.uploadMedia(bytes, path).getOrThrow()
        }.onFailure {
            if (it !is NoConnectivityException) android.util.Log.e("MessageRepo", "uploadMedia error: ${it.message}")
        }
    }

    suspend fun forwardMessage(msg: Message, targetConvIds: List<String>, senderId: String): Result<Unit> =
        remote.forwardMessage(msg, targetConvIds, senderId)

    fun listenRemoteMessages(convId: String) = remote.listenMessages(convId)
    suspend fun syncMessages(msgs: List<Message>) = dao.insertAll(msgs.map { it.toEntity() })
}

@Singleton
class ConversationRepository @Inject constructor(
    private val dao: ConversationDao,
    private val remote: SupabaseConversationSource
) {
    fun getActiveConversations(): Flow<List<Conversation>> =
        dao.getActive().map { it.map { e -> e.toConversation() } }

    fun getArchivedConversations(): Flow<List<Conversation>> =
        dao.getArchived().map { it.map { e -> e.toConversation() } }

    fun listenRemote(uid: String) = remote.listenConversations(uid)
    fun listenConversation(convId: String) = remote.listenConversation(convId)

    suspend fun createOrGetConversation(uid1: String, uid2: String): String =
        remote.getOrCreate(uid1, uid2)

    suspend fun saveConversation(conv: Conversation) {
        dao.insert(conv.toEntity())
        remote.createConversation(conv)
    }

    suspend fun updateTyping(convId: String, uid: String, typing: Boolean) =
        remote.updateTyping(convId, uid, typing)

    suspend fun setPin(id: String, v: Boolean) = dao.setPin(id, v)
    suspend fun setMute(id: String, v: Boolean) = dao.setMute(id, v)
    suspend fun setArchive(id: String, v: Boolean) = dao.setArchive(id, v)
    suspend fun setLock(id: String, v: Boolean, pin: String) = dao.setLock(id, v, pin)
    suspend fun delete(id: String) = dao.delete(id)
    suspend fun syncConversations(convs: List<Conversation>) = dao.insertAll(convs.map { it.toEntity() })
    suspend fun updatePinnedMessage(id: String, msgId: String, content: String) =
        dao.updatePinnedMessage(id, msgId, content)
}

@Singleton
class UserRepository @Inject constructor(private val remote: SupabaseUserSource) {
    fun listenUser(uid: String) = remote.listenUser(uid)
    suspend fun getUser(uid: String) = remote.getUser(uid)
    suspend fun upsertUser(user: User) = remote.upsertUser(user)
    suspend fun updateProfile(uid: String, name: String, bio: String, status: String, photoUrl: String) =
        remote.updateProfile(uid, name, bio, status, photoUrl)
    suspend fun updatePresence(uid: String, online: Boolean) = remote.updatePresence(uid, online)
    suspend fun updateFcmToken(uid: String, token: String) = remote.updateFcmToken(uid, token)
    suspend fun getUsersByPhones(phones: List<String>) = remote.getUsersByPhones(phones)
    suspend fun searchUsers(q: String) = remote.searchUsers(q)
    suspend fun blockUser(myUid: String, targetUid: String) = remote.blockUser(myUid, targetUid)
    suspend fun unblockUser(myUid: String, targetUid: String) = remote.unblockUser(myUid, targetUid)
}

@Singleton
class ContactRepository @Inject constructor(private val dao: ContactDao) {
    fun getAll(): Flow<List<Contact>> = dao.getAll().map { it.map { e -> e.toContact() } }
    fun getAppContacts(): Flow<List<Contact>> = dao.getAppContacts().map { it.map { e -> e.toContact() } }
    fun search(q: String): Flow<List<Contact>> = dao.search(q).map { it.map { e -> e.toContact() } }
    suspend fun sync(contacts: List<Contact>) = dao.insertAll(contacts.map { it.toEntity() })
    suspend fun setBlocked(id: String, v: Boolean) = dao.setBlocked(id, v)
    suspend fun setSpam(id: String, v: Boolean) = dao.setSpam(id, v)
}

@Singleton
class CallRepository @Inject constructor(private val dao: CallLogDao) {
    fun getAll(): Flow<List<CallLog>> = dao.getAll().map { it.map { e -> e.toCallLog() } }
    fun getMissed(): Flow<List<CallLog>> = dao.getMissed().map { it.map { e -> e.toCallLog() } }
    suspend fun insert(log: CallLog) = dao.insert(log.toEntity())
    suspend fun delete(log: CallLog) = dao.delete(log.toEntity())
    suspend fun deleteAll() = dao.deleteAll()
}

@Singleton
class AutoReplyRepository @Inject constructor(private val dao: AutoReplyDao) {
    fun getAll(): Flow<List<AutoReply>> = dao.getAll().map { it.map { e -> e.toAutoReply() } }
    suspend fun getEnabled(): List<AutoReply> = dao.getEnabled().map { it.toAutoReply() }
    suspend fun upsert(a: AutoReply) = dao.insert(a.toEntity())
    suspend fun update(a: AutoReply) = dao.update(a.toEntity())
    suspend fun delete(a: AutoReply) = dao.delete(a.toEntity())
}

@Singleton
class ScheduledRepository @Inject constructor(private val dao: ScheduledMessageDao) {
    fun getPending(): Flow<List<ScheduledMessage>> = dao.getPending().map { it.map { e -> e.toScheduledMessage() } }
    suspend fun getDue(now: Long): List<ScheduledMessage> = dao.getDue(now).map { it.toScheduledMessage() }
    suspend fun upsert(s: ScheduledMessage) = dao.insert(s.toEntity())
    suspend fun markSent(id: String) = dao.markSent(id)
    suspend fun delete(s: ScheduledMessage) = dao.delete(s.toEntity())
}
