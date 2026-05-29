package com.chatworld.app.utils

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.provider.ContactsContract
import android.util.Log
import com.chatworld.app.data.models.Contact
import com.chatworld.app.data.repository.ContactRepository
import com.chatworld.app.data.repository.UserRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "ContactSyncManager"

@Singleton
class ContactSyncManager @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val contactRepo: ContactRepository,
    private val userRepo: UserRepository,
    private val prefs: PreferencesManager,
    private val networkUtils: NetworkUtils
) {
    /** Read all device contacts (name + phone numbers) */
    fun readDeviceContacts(): List<Pair<String, String>> {
        val results = mutableListOf<Pair<String, String>>()
        val resolver: ContentResolver = ctx.contentResolver
        val cursor: Cursor? = resolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            null, null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
        )
        cursor?.use {
            val nameIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx  = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (it.moveToNext()) {
                val name  = it.getString(nameIdx) ?: continue
                val phone = it.getString(numIdx)?.replace("\\s+".toRegex(), "")?.trim() ?: continue
                if (phone.isNotBlank()) results.add(name to phone)
            }
        }
        return results.distinctBy { it.second }
    }

    /** Full sync: read device contacts, find who's on ChatWorld, save to local DB */
    suspend fun syncContacts(): Result<Int> = runCatching {
        withContext(Dispatchers.IO) {
            val deviceContacts = readDeviceContacts()
            Log.d(TAG, "Read ${deviceContacts.size} device contacts")

            // Normalize phone numbers for lookup
            val normalized = deviceContacts.map { (name, phone) ->
                name to normalizePhone(phone)
            }

            // Find which phones are on ChatWorld (only if online)
            val appUsers = if (networkUtils.isOnline()) {
                val phones = normalized.map { it.second }
                userRepo.getUsersByPhones(phones).getOrDefault(emptyList())
            } else emptyList()

            val appUserMap = appUsers.associateBy { normalizePhone(it.phoneNumber) }

            val contacts = normalized.map { (name, phone) ->
                val appUser = appUserMap[phone]
                Contact(
                    id = phone.ifBlank { name },
                    name = name,
                    phoneNumber = phone,
                    isOnApp = appUser != null,
                    uid = appUser?.uid ?: "",
                    isOnline = appUser?.isOnline ?: false,
                    lastSeen = appUser?.lastSeen ?: 0L,
                    username = appUser?.username ?: "",
                    photoUri = appUser?.photoUrl ?: ""
                )
            }

            contactRepo.sync(contacts)
            prefs.lastSyncTime = System.currentTimeMillis()
            contacts.size
        }
    }.onFailure { Log.e(TAG, "syncContacts failed: ${it.message}") }

    private fun normalizePhone(raw: String): String {
        val digits = raw.replace("[^0-9+]".toRegex(), "")
        return if (digits.startsWith("+")) digits
        else if (digits.length >= 10) "+$digits"
        else digits
    }
}
