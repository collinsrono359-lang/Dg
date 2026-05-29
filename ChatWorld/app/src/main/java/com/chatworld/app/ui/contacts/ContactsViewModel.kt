package com.chatworld.app.ui.contacts

import android.content.ContentResolver
import android.content.Context
import android.provider.ContactsContract
import androidx.lifecycle.*
import com.chatworld.app.data.models.Contact
import com.chatworld.app.data.repository.ContactRepository
import com.chatworld.app.data.repository.UserRepository
import com.chatworld.app.utils.PreferencesManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ContactsViewModel @Inject constructor(
    private val contactRepo: ContactRepository,
    private val userRepo: UserRepository,
    private val prefs: PreferencesManager,
    @ApplicationContext private val ctx: Context
) : ViewModel() {

    private val _query = MutableStateFlow("")

    @OptIn(ExperimentalCoroutinesApi::class)
    val contacts: StateFlow<List<Contact>> = _query.flatMapLatest { q ->
        if (q.isBlank()) contactRepo.getAll() else contactRepo.search(q)
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val appContacts: StateFlow<List<Contact>> = contactRepo.getAppContacts()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _syncStatus = MutableLiveData<String>("")
    val syncStatus: LiveData<String> get() = _syncStatus

    fun setQuery(q: String) { _query.value = q }

    fun syncContacts() {
        viewModelScope.launch {
            _syncStatus.value = "Syncing…"
            val rawContacts = readDeviceContacts()
            contactRepo.sync(rawContacts)
            val phones = rawContacts.map { it.phoneNumber }.filter { it.isNotBlank() }
            val result = userRepo.getUsersByPhones(phones)
            result.onSuccess { appUsers ->
                val appPhones = appUsers.map { it.phoneNumber }.toSet()
                val updated = rawContacts.map { c ->
                    val user = appUsers.firstOrNull { it.phoneNumber == c.phoneNumber }
                    c.copy(isOnApp = c.phoneNumber in appPhones, uid = user?.uid ?: "")
                }
                contactRepo.sync(updated)
                _syncStatus.value = "Synced ${appUsers.size} on ChatWorld"
            }.onFailure { _syncStatus.value = "Sync failed" }
        }
    }

    private fun readDeviceContacts(): List<Contact> {
        val contacts = mutableListOf<Contact>()
        try {
            val cr: ContentResolver = ctx.contentResolver
            val cursor = cr.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID
                ), null, null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            ) ?: return emptyList()

            val seen = mutableSetOf<String>()
            cursor.use { c ->
                val nameIdx  = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val phoneIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val photoIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
                val idIdx    = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                while (c.moveToNext()) {
                    val phone = c.getString(phoneIdx)?.replace("[^0-9+]".toRegex(), "") ?: continue
                    if (phone.length < 7 || phone in seen) continue
                    seen.add(phone)
                    contacts.add(Contact(
                        id = c.getString(idIdx) ?: UUID.randomUUID().toString(),
                        name = c.getString(nameIdx) ?: "",
                        phoneNumber = phone,
                        photoUri = c.getString(photoIdx) ?: ""
                    ))
                }
            }
        } catch (_: Exception) {}
        return contacts
    }

    fun block(contact: Contact) = viewModelScope.launch { contactRepo.setBlocked(contact.id, true) }
    fun unblock(contact: Contact) = viewModelScope.launch { contactRepo.setBlocked(contact.id, false) }
}
