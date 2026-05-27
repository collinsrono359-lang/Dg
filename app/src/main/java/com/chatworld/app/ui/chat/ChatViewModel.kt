package com.chatworld.app.ui.chat

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.lifecycle.*
import com.chatworld.app.data.models.*
import com.chatworld.app.data.repository.*
import com.chatworld.app.services.SmsDeliveredReceiver
import com.chatworld.app.services.SmsSentReceiver
import com.chatworld.app.utils.PreferencesManager
import com.chatworld.app.utils.SimCardDetector
import com.chatworld.app.utils.SmartContentDetector
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val msgRepo: MessageRepository,
    private val convRepo: ConversationRepository,
    private val userRepo: UserRepository,
    private val autoReplyRepo: AutoReplyRepository,
    private val detector: SmartContentDetector,
    private val simDetector: SimCardDetector,
    private val prefs: PreferencesManager,
    @ApplicationContext private val ctx: Context
) : ViewModel() {

    private val _conversationId = MutableStateFlow("")
    val conversationId: StateFlow<String> get() = _conversationId

    @OptIn(ExperimentalCoroutinesApi::class)
    val messages: StateFlow<List<Message>> = _conversationId.flatMapLatest { id ->
        if (id.isBlank()) flowOf(emptyList()) else msgRepo.getMessages(id)
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val conversation: StateFlow<Conversation?> = _conversationId.flatMapLatest { id ->
        if (id.isBlank()) flowOf(null) else convRepo.listenConversation(id)
    }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    private val _messageChannel = MutableStateFlow(MessageChannel.INTERNET)
    val messageChannel: StateFlow<MessageChannel> get() = _messageChannel

    private val _selectedSim = MutableStateFlow(simDetector.getDefaultSim())
    val selectedSim: StateFlow<SimCard?> get() = _selectedSim

    val availableSims: List<SimCard> get() = simDetector.getSimCards()

    private val _replyTo = MutableLiveData<Message?>(null)
    val replyTo: LiveData<Message?> get() = _replyTo

    private val _selectedMessages = MutableStateFlow<Set<String>>(emptySet())
    val selectedMessages: StateFlow<Set<String>> get() = _selectedMessages

    private val _isTyping = MutableStateFlow(false)

    fun init(convId: String) {
        _conversationId.value = convId
        _messageChannel.value = try {
            MessageChannel.valueOf(prefs.defaultMessageChannel)
        } catch (_: Exception) { MessageChannel.INTERNET }

        viewModelScope.launch {
            msgRepo.listenRemoteMessages(convId).collect { msgs ->
                msgRepo.syncMessages(msgs)
                msgs.filter { it.senderId != prefs.currentUserId && it.status != MessageStatus.READ }
                    .forEach { msgRepo.updateStatus(it.id, MessageStatus.DELIVERED) }
            }
        }
        markRead()
    }

    fun sendMessage(text: String) {
        val trimmed = text.trim().ifBlank { return }
        val convId = _conversationId.value.ifBlank { return }
        val senderId = prefs.currentUserId
        val detected = detector.detect(trimmed)
        val type = detector.getMessageType(trimmed)
        val reply = _replyTo.value
        val sim = _selectedSim.value

        val msg = Message(
            id = UUID.randomUUID().toString(),
            conversationId = convId,
            senderId = senderId,
            content = trimmed,
            type = type,
            status = MessageStatus.QUEUED,
            channel = _messageChannel.value,
            simSlot = sim?.slotIndex ?: 0,
            simCarrier = sim?.carrierName ?: "",
            timestamp = System.currentTimeMillis(),
            detectedItems = detected,
            replyToMessageId = reply?.id ?: "",
            replyToContent = reply?.content ?: "",
            replyToSenderName = reply?.senderId ?: ""
        )
        _replyTo.value = null

        viewModelScope.launch {
            if (_messageChannel.value == MessageChannel.INTERNET) {
                msgRepo.sendInternetMessage(msg)
            } else {
                sendSms(msg)
            }
            checkAutoReply(trimmed)
        }
    }

    private suspend fun sendSms(msg: Message) {
        msgRepo.saveLocalMessage(msg)
        val recipientPhone = getRecipientPhone()
        if (recipientPhone.isBlank()) { msgRepo.updateStatus(msg.id, MessageStatus.FAILED); return }

        val sentIntent = PendingIntent.getBroadcast(ctx, msg.id.hashCode(),
            Intent(ctx, SmsSentReceiver::class.java).apply { putExtra("msgId", msg.id) },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val deliveredIntent = PendingIntent.getBroadcast(ctx, msg.id.hashCode() + 1,
            Intent(ctx, SmsDeliveredReceiver::class.java).apply { putExtra("msgId", msg.id) },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val sim = _selectedSim.value
        try {
            simDetector.sendSms(recipientPhone, msg.content, sim?.subscriptionId ?: -1, sentIntent, deliveredIntent)
        } catch (e: Exception) {
            msgRepo.updateStatus(msg.id, MessageStatus.FAILED)
        }
    }

    private fun getRecipientPhone(): String {
        val conv = conversation.value ?: return ""
        val myUid = prefs.currentUserId
        val otherId = conv.participantIds.firstOrNull { it != myUid } ?: return ""
        // In real app, look up phone from contacts/users
        return otherId
    }

    private suspend fun checkAutoReply(incomingText: String) {
        val rules = autoReplyRepo.getEnabled()
        val match = detector.matchAutoReply(incomingText, rules) ?: return
        val convId = _conversationId.value.ifBlank { return }
        val autoMsg = Message(
            id = UUID.randomUUID().toString(),
            conversationId = convId,
            senderId = prefs.currentUserId,
            content = match.response,
            channel = match.channel,
            status = MessageStatus.QUEUED,
            timestamp = System.currentTimeMillis()
        )
        if (match.channel == MessageChannel.INTERNET) msgRepo.sendInternetMessage(autoMsg)
        else msgRepo.saveLocalMessage(autoMsg)
    }

    fun sendMediaMessage(uri: String, type: MessageType, fileName: String = "") {
        val convId = _conversationId.value.ifBlank { return }
        viewModelScope.launch {
            val msg = Message(
                id = UUID.randomUUID().toString(),
                conversationId = convId,
                senderId = prefs.currentUserId,
                type = type,
                mediaLocalPath = uri,
                fileName = fileName,
                status = MessageStatus.QUEUED,
                channel = _messageChannel.value,
                timestamp = System.currentTimeMillis()
            )
            msgRepo.saveLocalMessage(msg)
            val result = msgRepo.uploadMedia(uri, convId, fileName.ifBlank { "media_${msg.id}" })
            result.onSuccess { url ->
                val updated = msg.copy(mediaUrl = url, status = MessageStatus.SENT)
                msgRepo.sendInternetMessage(updated)
            }.onFailure {
                msgRepo.updateStatus(msg.id, MessageStatus.FAILED)
            }
        }
    }

    fun setReply(msg: Message) { _replyTo.value = msg }
    fun clearReply() { _replyTo.value = null }
    fun setChannel(ch: MessageChannel) { _messageChannel.value = ch }
    fun setSim(sim: SimCard) { _selectedSim.value = sim }
    fun selectMessage(id: String) { _selectedMessages.value = _selectedMessages.value + id }
    fun deselectMessage(id: String) { _selectedMessages.value = _selectedMessages.value - id }
    fun clearSelection() { _selectedMessages.value = emptySet() }

    fun deleteMessage(id: String) = viewModelScope.launch { msgRepo.deleteMessage(id) }
    fun starMessage(id: String, starred: Boolean) = viewModelScope.launch { msgRepo.setStarred(id, starred) }
    fun pinMessage(id: String, content: String) = viewModelScope.launch {
        msgRepo.setPinned(id, true)
        convRepo.updatePinnedMessage(_conversationId.value, id, content)
    }
    fun forwardMessages(targetConvIds: List<String>) = viewModelScope.launch {
        val msgs = messages.value.filter { it.id in _selectedMessages.value }
        msgs.forEach { msgRepo.forwardMessage(it, targetConvIds, prefs.currentUserId) }
        clearSelection()
    }
    fun markRead() = viewModelScope.launch {
        val convId = _conversationId.value.ifBlank { return@launch }
        msgRepo.markAllRead(convId, prefs.currentUserId)
    }
    fun onTypingStart() = viewModelScope.launch {
        if (!_isTyping.value) {
            _isTyping.value = true
            convRepo.updateTyping(_conversationId.value, prefs.currentUserId, true)
        }
    }
    fun onTypingStop() = viewModelScope.launch {
        _isTyping.value = false
        convRepo.updateTyping(_conversationId.value, prefs.currentUserId, false)
    }
    fun searchMessages(q: String) = msgRepo.searchMessages(_conversationId.value, q)
}
