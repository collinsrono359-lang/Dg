package com.chatworld.app.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.chatworld.app.data.local.dao.*
import com.chatworld.app.data.local.entities.*

@Database(
    entities = [
        MessageEntity::class,
        ConversationEntity::class,
        ContactEntity::class,
        CallLogEntity::class,
        AutoReplyEntity::class,
        ScheduledMessageEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun messageDao(): MessageDao
    abstract fun conversationDao(): ConversationDao
    abstract fun contactDao(): ContactDao
    abstract fun callLogDao(): CallLogDao
    abstract fun autoReplyDao(): AutoReplyDao
    abstract fun scheduledMessageDao(): ScheduledMessageDao
}
