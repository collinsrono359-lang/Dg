package com.chatworld.app.ui.discover

import androidx.lifecycle.*
import com.chatworld.app.data.models.User
import com.chatworld.app.data.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DiscoverViewModel @Inject constructor(private val userRepo: UserRepository) : ViewModel() {

    private val _results = MutableStateFlow<List<User>>(emptyList())
    val results: StateFlow<List<User>> get() = _results

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> get() = _loading

    fun search(query: String) {
        if (query.length < 2) return
        viewModelScope.launch {
            _loading.value = true
            userRepo.searchUsers(query)
                .onSuccess { _results.value = it }
                .onFailure { _results.value = emptyList() }
            _loading.value = false
        }
    }

    fun clearSearch() { _results.value = emptyList() }
}
