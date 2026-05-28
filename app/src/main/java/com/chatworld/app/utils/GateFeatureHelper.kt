package com.chatworld.app.utils

import android.content.Context
import android.content.Intent
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.chatworld.app.ui.auth.EmailAuthActivity
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Checks if a feature requires a signed-in account and shows a prompt if the user is a guest.
 * Features allowed for guests: SMS texting, viewing chats, device-level blocking.
 * Features requiring account: internet messaging, AI auto-reply, profile editing, discovering users.
 */
@Singleton
class GateFeatureHelper @Inject constructor(private val prefs: PreferencesManager) {

    enum class Feature {
        INTERNET_MESSAGING,
        AI_AUTO_REPLY,
        PROFILE_EDIT,
        DISCOVER_USERS,
        MEDIA_SEND,
        CLOUD_SYNC,
    }

    fun isAllowed(feature: Feature): Boolean {
        if (!prefs.isGuest && prefs.isLoggedIn) return true
        return when (feature) {
            // Always allowed (works offline / guest)
            Feature.AI_AUTO_REPLY -> true  // local AI keys, no account needed
            // Requires account
            else -> false
        }
    }

    fun checkAndPrompt(context: Context, feature: Feature, onAllowed: () -> Unit) {
        if (isAllowed(feature)) {
            onAllowed()
            return
        }
        val featureName = when (feature) {
            Feature.INTERNET_MESSAGING -> "Send messages over the internet"
            Feature.AI_AUTO_REPLY      -> "AI Auto Reply"
            Feature.PROFILE_EDIT       -> "Edit your profile"
            Feature.DISCOVER_USERS     -> "Discover and search users"
            Feature.MEDIA_SEND         -> "Send photos, videos and files"
            Feature.CLOUD_SYNC         -> "Sync messages across devices"
        }
        MaterialAlertDialogBuilder(context)
            .setTitle("Create a free account")
            .setMessage("$featureName requires a ChatWorld account.\n\nSign up in seconds using your email or Google.")
            .setPositiveButton("Sign Up") { _, _ ->
                context.startActivity(Intent(context, EmailAuthActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                })
            }
            .setNegativeButton("Not Now", null)
            .show()
    }
}
