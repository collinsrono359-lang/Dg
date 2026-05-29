package com.chatworld.app.data.local.dao

import androidx.room.*
import com.chatworld.app.data.local.entities.*
import com.chatworld.app.data.models.MessageStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE conversationId=:convId AND isDeleted=0 ORDER BY timestamp ASC")
    fun getMessages(convId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE isStarred=1 AND isDeleted=0 ORDER BY timestamp DESC")
    fun getStarred(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId=:convId AND content LIKE '%' || :q || '%' AND isDeleted=0")
    fun search(convId: String, q: String): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(e: MessageEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(list: List<MessageEntity>)

    @Query("UPDATE messages SET status=:status WHERE id=:id")
    suspend fun updateStatus(id: String, status: MessageStatus)

    @Query("UPDATE messages SET isStarred=:v WHERE id=:id")
    suspend fun setStarred(id: String, v: Boolean)

    @Query("UPDATE messages SET isPinned=:v WHERE id=:id")
    suspend fun setPinned(id: String, v: Boolean)

    @Query("UPDATE messages SET isDeleted=1 WHERE id=:id")
    suspend fun softDelete(id: String)

    @Query("UPDATE messages SET status='READ', readAt=:now WHERE conversationId=:convId AND senderId!=:uid AND status!='READ'")
    suspend fun markAllRead(convId: String, uid: String, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM messages WHERE conversationId=:convId")
    suspend fun deleteAllInConversation(convId: String)
}

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations WHERE isArchived=0 ORDER BY isPinned DESC, updatedAt DESC")
    fun getActive(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE isArchived=1 ORDER BY updatedAt DESC")
    fun getArchived(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE unreadCount > 0 ORDER BY updatedAt DESC")
    fun getUnread(): Flow<List<ConversationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(e: ConversationEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(list: List<ConversationEntity>)

    @Query("UPDATE conversations SET isPinned=:v WHERE id=:id") suspend fun setPin(id: String, v: Boolean)
    @Query("UPDATE conversations SET isMuted=:v WHERE id=:id") suspend fun setMute(id: String, v: Boolean)
    @Query("UPDATE conversations SET isArchived=:v WHERE id=:id") suspend fun setArchive(id: String, v: Boolean)
    @Query("UPDATE conversations SET isLocked=:v, lockPin=:pin WHERE id=:id") suspend fun setLock(id: String, v: Boolean, pin: String)
    @Query("UPDATE conversations SET unreadCount=0 WHERE id=:id") suspend fun clearUnread(id: String)
    @Query("UPDATE conversations SET pinnedMessageId=:msgId, pinnedMessageContent=:content WHERE id=:id")
    suspend fun updatePinnedMessage(id: String, msgId: String, content: String)
    @Query("DELETE FROM conversations WHERE id=:id") suspend fun delete(id: String)
}

@Dao
interface ContactDao {
    @Query("SELECT * FROM contacts WHERE isBlocked=0 ORDER BY name ASC")
    fun getAll(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE isOnApp=1 AND isBlocked=0 ORDER BY name ASC")
    fun getAppContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE name LIKE '%' || :q || '%' OR phoneNumber LIKE '%' || :q || '%'")
    fun search(q: String): Flow<List<ContactEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(list: List<ContactEntity>)
    @Query("UPDATE contacts SET isBlocked=:v WHERE id=:id") suspend fun setBlocked(id: String, v: Boolean)
    @Query("UPDATE contacts SET isSpam=:v WHERE id=:id") suspend fun setSpam(id: String, v: Boolean)
}

@Dao
interface CallLogDao {
    @Query("SELECT * FROM call_logs ORDER BY timestamp DESC")
    fun getAll(): Flow<List<CallLogEntity>>

    @Query("SELECT * FROM call_logs WHERE status='MISSED' ORDER BY timestamp DESC")
    fun getMissed(): Flow<List<CallLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(e: CallLogEntity)
    @Delete suspend fun delete(e: CallLogEntity)
    @Query("DELETE FROM call_logs") suspend fun deleteAll()
}

@Dao
interface AutoReplyDao {
    @Query("SELECT * FROM auto_replies ORDER BY createdAt DESC")
    fun getAll(): Flow<List<AutoReplyEntity>>

    @Query("SELECT * FROM auto_replies WHERE isEnabled=1")
    suspend fun getEnabled(): List<AutoReplyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(e: AutoReplyEntity)
    @Update suspend fun update(e: AutoReplyEntity)
    @Delete suspend fun delete(e: AutoReplyEntity)
}

@Dao
interface ScheduledMessageDao {
    @Query("SELECT * FROM scheduled_messages WHERE isSent=0 ORDER BY scheduledAt ASC")
    fun getPending(): Flow<List<ScheduledMessageEntity>>

    @Query("SELECT * FROM scheduled_messages WHERE isSent=0 AND scheduledAt<=:now")
    suspend fun getDue(now: Long): List<ScheduledMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(e: ScheduledMessageEntity)
    @Query("UPDATE scheduled_messages SET isSent=1 WHERE id=:id") suspend fun markSent(id: String)
    @Delete suspend fun delete(e: ScheduledMessageEntity)
}
