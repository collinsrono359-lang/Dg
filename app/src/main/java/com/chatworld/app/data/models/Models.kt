package com.chatworld.app.data.models

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

// ─── User ───────────────────────────────────────────────────────────────────

@Parcelize
data class User(
    val uid: String = "",
    val displayName: String = "",
    val phoneNumber: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val username: String = "",
    val bio: String = "",
    val status: String = "Available",
    val isOnline: Boolean = false,
    val lastSeen: Long = 0L,
    val isVerifiedBusiness: Boolean = false,
    val isGuest: Boolean = false,
    val fcmToken: String = "",
    val blockedUids: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
) : Parcelable

// ─── Message ──────────────────────────────────────────────────────────────

@Parcelize
data class Message(
    val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val receiverId: String = "",
    val content: String = "",
    val type: MessageType = MessageType.TEXT,
    val status: MessageStatus = MessageStatus.QUEUED,
    val channel: MessageChannel = MessageChannel.INTERNET,
    val simSlot: Int = 0,
    val simCarrier: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val deliveredAt: Long = 0L,
    val readAt: Long = 0L,
    val mediaUrl: String = "",
    val mediaLocalPath: String = "",
    val fileName: String = "",
    val fileSize: Long = 0L,
    val duration: Int = 0,
    val thumbnailUrl: String = "",
    val linkPreviewTitle: String = "",
    val linkPreviewDescription: String = "",
    val linkPreviewImageUrl: String = "",
    val linkPreviewUrl: String = "",
    val detectedItems: List<DetectedItem> = emptyList(),
    val isStarred: Boolean = false,
    val isPinned: Boolean = false,
    val isDeleted: Boolean = false,
    val isForwarded: Boolean = false,
    val isScheduled: Boolean = false,
    val scheduledAt: Long = 0L,
    val replyToMessageId: String = "",
    val replyToContent: String = "",
    val replyToSenderName: String = "",
    val reactions: Map<String, String> = emptyMap()
) : Parcelable

enum class MessageType {
    TEXT, IMAGE, VIDEO, AUDIO, FILE, LINK, TRANSACTION, OTP, LOCATION, CONTACT, STICKER, GIF, VOICE
}
enum class MessageStatus { QUEUED, SENT, DELIVERED, READ, FAILED }
enum class MessageChannel { SMS, INTERNET }

@Parcelize
data class DetectedItem(
    val type: DetectedType = DetectedType.LINK,
    val value: String = "",
    val label: String = "",
    val isVerified: Boolean = false
) : Parcelable

enum class DetectedType { LINK, EMAIL, PHONE, TRANSACTION, OTP, CODE }

// ─── Conversation ─────────────────────────────────────────────────────────

@Parcelize
data class Conversation(
    val id: String = "",
    val participantIds: List<String> = emptyList(),
    val participants: List<User> = emptyList(),
    val lastMessage: String = "",
    val lastMessageTime: Long = 0L,
    val lastMessageSenderId: String = "",
    val lastMessageType: MessageType = MessageType.TEXT,
    val unreadCount: Int = 0,
    val isGroup: Boolean = false,
    val groupName: String = "",
    val groupPhotoUrl: String = "",
    val groupDescription: String = "",
    val adminIds: List<String> = emptyList(),
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val isArchived: Boolean = false,
    val isLocked: Boolean = false,
    val lockPin: String = "",
    val defaultChannel: MessageChannel = MessageChannel.INTERNET,
    val typingUserIds: List<String> = emptyList(),
    val pinnedMessageId: String = "",
    val pinnedMessageContent: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) : Parcelable

// ─── Contact ──────────────────────────────────────────────────────────────

@Parcelize
data class Contact(
    val id: String = "",
    val name: String = "",
    val phoneNumber: String = "",
    val email: String = "",
    val photoUri: String = "",
    val isOnApp: Boolean = false,
    val uid: String = "",
    val isOnline: Boolean = false,
    val lastSeen: Long = 0L,
    val username: String = "",
    val isBlocked: Boolean = false,
    val isSpam: Boolean = false
) : Parcelable

// ─── CallLog ──────────────────────────────────────────────────────────────

@Parcelize
data class CallLog(
    val id: String = "",
    val contactId: String = "",
    val contactName: String = "",
    val contactPhotoUrl: String = "",
    val phoneNumber: String = "",
    val type: CallType = CallType.OUTGOING,
    val channel: MessageChannel = MessageChannel.INTERNET,
    val simSlot: Int = 0,
    val simCarrier: String = "",
    val duration: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val status: CallStatus = CallStatus.COMPLETED
) : Parcelable

enum class CallType { INCOMING, OUTGOING, MISSED }
enum class CallStatus { COMPLETED, MISSED, REJECTED, FAILED }

// ─── SimCard ──────────────────────────────────────────────────────────────

@Parcelize
data class SimCard(
    val slotIndex: Int = 0,
    val subscriptionId: Int = -1,
    val carrierName: String = "",
    val phoneNumber: String = "",
    val iccId: String = "",
    val signalStrength: Int = 0,
    val isDefault: Boolean = false,
    val isActive: Boolean = true,
    val dataRoaming: Boolean = false
) : Parcelable

// ─── Group ────────────────────────────────────────────────────────────────

@Parcelize
data class Group(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val photoUrl: String = "",
    val memberCount: Int = 0,
    val adminIds: List<String> = emptyList(),
    val memberIds: List<String> = emptyList(),
    val isPublic: Boolean = true,
    val tags: List<String> = emptyList(),
    val inviteLink: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val createdBy: String = ""
) : Parcelable

// ─── AutoReply ────────────────────────────────────────────────────────────

@Parcelize
data class AutoReply(
    val id: String = "",
    val trigger: String = "",
    val response: String = "",
    val isEnabled: Boolean = true,
    val matchType: MatchType = MatchType.CONTAINS,
    val channel: MessageChannel = MessageChannel.INTERNET,
    val createdAt: Long = System.currentTimeMillis()
) : Parcelable

enum class MatchType { EXACT, CONTAINS, STARTS_WITH, REGEX }

// ─── ScheduledMessage ─────────────────────────────────────────────────────

@Parcelize
data class ScheduledMessage(
    val id: String = "",
    val conversationId: String = "",
    val recipientName: String = "",
    val content: String = "",
    val scheduledAt: Long = 0L,
    val channel: MessageChannel = MessageChannel.INTERNET,
    val simSlot: Int = 0,
    val isSent: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) : Parcelable
