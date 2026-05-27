package com.chatworld.app.ui.chats

import androidx.lifecycle.*
import com.chatworld.app.data.models.Conversation
import com.chatworld.app.data.repository.ConversationRepository
import com.chatworld.app.data.repository.MessageRepository
import com.chatworld.app.utils.PreferencesManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ChatsViewModel @Inject constructor(
    private val convRepo: ConversationRepository,
    private val msgRepo: MessageRepository,
    private val prefs: PreferencesManager
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> get() = _query

    val conversations: StateFlow<List<Conversation>> = convRepo.getActiveConversations()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val filtered: StateFlow<List<Conversation>> = _query.flatMapLatest { q ->
        if (q.isBlank()) convRepo.getActiveConversations()
        else convRepo.getActiveConversations().map { list ->
            list.filter {
                it.groupName.contains(q, ignoreCase = true) ||
                it.lastMessage.contains(q, ignoreCase = true)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> get() = _loading

    fun setQuery(q: String) { _query.value = q }

    init {
        syncRemote()
    }

    private fun syncRemote() {
        viewModelScope.launch {
            convRepo.listenRemote(prefs.currentUserId).collect { list ->
                convRepo.syncConversations(list)
            }
        }
    }

    fun pin(convId: String, pin: Boolean) = viewModelScope.launch { convRepo.setPin(convId, pin) }
    fun mute(convId: String, mute: Boolean) = viewModelScope.launch { convRepo.setMute(convId, mute) }
    fun archive(convId: String) = viewModelScope.launch { convRepo.setArchive(convId, true) }
    fun delete(convId: String) = viewModelScope.launch {
        msgRepo.deleteAllInConversation(convId)
        convRepo.delete(convId)
    }
    fun markAllRead(convId: String) = viewModelScope.launch {
        msgRepo.markAllRead(convId, prefs.currentUserId)
    }
}
