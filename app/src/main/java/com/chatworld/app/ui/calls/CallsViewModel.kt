package com.chatworld.app.ui.calls

import androidx.lifecycle.*
import com.chatworld.app.data.models.CallLog
import com.chatworld.app.data.repository.CallRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CallsViewModel @Inject constructor(
    private val repo: CallRepository
) : ViewModel() {

    val calls: StateFlow<List<CallLog>> = repo.getAll()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val missedCalls: StateFlow<List<CallLog>> = repo.getMissed()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    fun delete(log: CallLog) = viewModelScope.launch { repo.delete(log) }
    fun deleteAll() = viewModelScope.launch { repo.deleteAll() }
}
