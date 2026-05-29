package com.chatworld.app.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.chatworld.app.data.models.*

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val senderId: String,
    val receiverId: String,
    val content: String,
    val type: String,
    val status: String,
    val channel: String,
    val simSlot: Int = 0,
    val simCarrier: String = "",
    val timestamp: Long,
    val deliveredAt: Long = 0L,
    val readAt: Long = 0L,
    val mediaUrl: String = "",
    val mediaLocalPath: String = "",
    val fileName: String = "",
    val fileSize: Long = 0L,
    val duration: Int = 0,
    val thumbnailUrl: String = "",
    val isStarred: Boolean = false,
    val isPinned: Boolean = false,
    val isDeleted: Boolean = false,
    val isForwarded: Boolean = false,
    val replyToMessageId: String = "",
    val replyToContent: String = "",
    val replyToSenderName: String = "",
    val detectedItemsJson: String = "[]"
) {
    fun toMessage() = Message(
        id = id, conversationId = conversationId, senderId = senderId,
        receiverId = receiverId, content = content,
        type = MessageType.valueOf(type),
        status = MessageStatus.valueOf(status),
        channel = MessageChannel.valueOf(channel),
        simSlot = simSlot, simCarrier = simCarrier, timestamp = timestamp,
        deliveredAt = deliveredAt, readAt = readAt,
        mediaUrl = mediaUrl, mediaLocalPath = mediaLocalPath,
        fileName = fileName, fileSize = fileSize, duration = duration,
        thumbnailUrl = thumbnailUrl, isStarred = isStarred, isPinned = isPinned,
        isDeleted = isDeleted, isForwarded = isForwarded,
        replyToMessageId = replyToMessageId, replyToContent = replyToContent,
        replyToSenderName = replyToSenderName
    )
}

fun Message.toEntity() = MessageEntity(
    id = id, conversationId = conversationId, senderId = senderId,
    receiverId = receiverId, content = content, type = type.name,
    status = status.name, channel = channel.name, simSlot = simSlot,
    simCarrier = simCarrier, timestamp = timestamp, deliveredAt = deliveredAt,
    readAt = readAt, mediaUrl = mediaUrl, mediaLocalPath = mediaLocalPath,
    fileName = fileName, fileSize = fileSize, duration = duration,
    thumbnailUrl = thumbnailUrl, isStarred = isStarred, isPinned = isPinned,
    isDeleted = isDeleted, isForwarded = isForwarded,
    replyToMessageId = replyToMessageId, replyToContent = replyToContent,
    replyToSenderName = replyToSenderName
)

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String,
    val participantIdsJson: String = "[]",
    val lastMessage: String = "",
    val lastMessageTime: Long = 0L,
    val lastMessageSenderId: String = "",
    val lastMessageType: String = "TEXT",
    val unreadCount: Int = 0,
    val isGroup: Boolean = false,
    val groupName: String = "",
    val groupPhotoUrl: String = "",
    val groupDescription: String = "",
    val adminIdsJson: String = "[]",
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val isArchived: Boolean = false,
    val isLocked: Boolean = false,
    val lockPin: String = "",
    val defaultChannel: String = "INTERNET",
    val pinnedMessageId: String = "",
    val pinnedMessageContent: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toConversation() = Conversation(
        id = id, lastMessage = lastMessage, lastMessageTime = lastMessageTime,
        lastMessageSenderId = lastMessageSenderId,
        lastMessageType = try { MessageType.valueOf(lastMessageType) } catch (_: Exception) { MessageType.TEXT },
        unreadCount = unreadCount, isGroup = isGroup, groupName = groupName,
        groupPhotoUrl = groupPhotoUrl, groupDescription = groupDescription,
        isPinned = isPinned, isMuted = isMuted, isArchived = isArchived,
        isLocked = isLocked, lockPin = lockPin,
        defaultChannel = try { MessageChannel.valueOf(defaultChannel) } catch (_: Exception) { MessageChannel.INTERNET },
        pinnedMessageId = pinnedMessageId, pinnedMessageContent = pinnedMessageContent,
        updatedAt = updatedAt
    )
}

fun Conversation.toEntity() = ConversationEntity(
    id = id, lastMessage = lastMessage, lastMessageTime = lastMessageTime,
    lastMessageSenderId = lastMessageSenderId, lastMessageType = lastMessageType.name,
    unreadCount = unreadCount, isGroup = isGroup, groupName = groupName,
    groupPhotoUrl = groupPhotoUrl, groupDescription = groupDescription,
    isPinned = isPinned, isMuted = isMuted, isArchived = isArchived,
    isLocked = isLocked, lockPin = lockPin, defaultChannel = defaultChannel.name,
    pinnedMessageId = pinnedMessageId, pinnedMessageContent = pinnedMessageContent,
    updatedAt = updatedAt
)

@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phoneNumber: String,
    val email: String = "",
    val photoUri: String = "",
    val isOnApp: Boolean = false,
    val uid: String = "",
    val isOnline: Boolean = false,
    val lastSeen: Long = 0L,
    val username: String = "",
    val isBlocked: Boolean = false,
    val isSpam: Boolean = false
) {
    fun toContact() = Contact(
        id=id, name=name, phoneNumber=phoneNumber, email=email, photoUri=photoUri,
        isOnApp=isOnApp, uid=uid, isOnline=isOnline, lastSeen=lastSeen,
        username=username, isBlocked=isBlocked, isSpam=isSpam
    )
}

fun Contact.toEntity() = ContactEntity(
    id=id, name=name, phoneNumber=phoneNumber, email=email, photoUri=photoUri,
    isOnApp=isOnApp, uid=uid, isOnline=isOnline, lastSeen=lastSeen,
    username=username, isBlocked=isBlocked, isSpam=isSpam
)

@Entity(tableName = "call_logs")
data class CallLogEntity(
    @PrimaryKey val id: String,
    val contactId: String = "",
    val contactName: String,
    val contactPhotoUrl: String = "",
    val phoneNumber: String,
    val type: String,
    val channel: String = "INTERNET",
    val simSlot: Int = 0,
    val simCarrier: String = "",
    val duration: Long = 0L,
    val timestamp: Long,
    val status: String
) {
    fun toCallLog() = CallLog(
        id=id, contactId=contactId, contactName=contactName,
        contactPhotoUrl=contactPhotoUrl, phoneNumber=phoneNumber,
        type= try { CallType.valueOf(type) } catch (_: Exception) { CallType.OUTGOING },
        channel= try { MessageChannel.valueOf(channel) } catch (_: Exception) { MessageChannel.INTERNET },
        simSlot=simSlot, simCarrier=simCarrier, duration=duration, timestamp=timestamp,
        status= try { CallStatus.valueOf(status) } catch (_: Exception) { CallStatus.COMPLETED }
    )
}

fun CallLog.toEntity() = CallLogEntity(
    id=id, contactId=contactId, contactName=contactName, contactPhotoUrl=contactPhotoUrl,
    phoneNumber=phoneNumber, type=type.name, channel=channel.name,
    simSlot=simSlot, simCarrier=simCarrier, duration=duration, timestamp=timestamp, status=status.name
)

@Entity(tableName = "auto_replies")
data class AutoReplyEntity(
    @PrimaryKey val id: String,
    val trigger: String,
    val response: String,
    val isEnabled: Boolean = true,
    val matchType: String = "CONTAINS",
    val channel: String = "INTERNET",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toAutoReply() = AutoReply(
        id=id, trigger=trigger, response=response, isEnabled=isEnabled,
        matchType= try { MatchType.valueOf(matchType) } catch (_: Exception) { MatchType.CONTAINS },
        channel= try { MessageChannel.valueOf(channel) } catch (_: Exception) { MessageChannel.INTERNET },
        createdAt=createdAt
    )
}

fun AutoReply.toEntity() = AutoReplyEntity(
    id=id, trigger=trigger, response=response, isEnabled=isEnabled,
    matchType=matchType.name, channel=channel.name, createdAt=createdAt
)

@Entity(tableName = "scheduled_messages")
data class ScheduledMessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val recipientName: String,
    val content: String,
    val scheduledAt: Long,
    val channel: String = "INTERNET",
    val simSlot: Int = 0,
    val isSent: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toScheduledMessage() = ScheduledMessage(
        id=id, conversationId=conversationId, recipientName=recipientName,
        content=content, scheduledAt=scheduledAt,
        channel= try { MessageChannel.valueOf(channel) } catch (_: Exception) { MessageChannel.INTERNET },
        simSlot=simSlot, isSent=isSent, createdAt=createdAt
    )
}

fun ScheduledMessage.toEntity() = ScheduledMessageEntity(
    id=id, conversationId=conversationId, recipientName=recipientName,
    content=content, scheduledAt=scheduledAt, channel=channel.name,
    simSlot=simSlot, isSent=isSent, createdAt=createdAt
)
