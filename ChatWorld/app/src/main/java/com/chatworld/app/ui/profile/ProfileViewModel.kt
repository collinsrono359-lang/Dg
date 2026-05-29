package com.chatworld.app.ui.profile

import android.net.Uri
import androidx.lifecycle.*
import com.google.firebase.storage.FirebaseStorage
import com.chatworld.app.data.models.User
import com.chatworld.app.data.repository.UserRepository
import com.chatworld.app.utils.PreferencesManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val userRepo: UserRepository,
    private val storage: FirebaseStorage,
    private val prefs: PreferencesManager
) : ViewModel() {

    private val _user = MutableLiveData<User?>()
    val user: LiveData<User?> get() = _user

    fun loadUser() {
        viewModelScope.launch {
            userRepo.listenUser(prefs.currentUserId).collect { _user.value = it }
        }
    }

    suspend fun save(name: String, bio: String, status: String, photoUri: Uri?) {
        var photoUrl = ""
        photoUri?.let { uri ->
            val ref = storage.reference.child("avatars/${prefs.currentUserId}.jpg")
            ref.putFile(uri).await()
            photoUrl = ref.downloadUrl.await().toString()
            prefs.currentUserPhoto = photoUrl
        }
        prefs.currentUserName = name
        userRepo.updateProfile(prefs.currentUserId, name, bio, status, photoUrl)
    }
}
