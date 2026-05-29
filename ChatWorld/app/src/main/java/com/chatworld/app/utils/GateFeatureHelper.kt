package com.chatworld.app.utils

import android.content.Context
import androidx.fragment.app.FragmentActivity
import com.chatworld.app.ui.auth.AuthGateBottomSheet
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Checks if a feature requires a signed-in account and shows a bottom-sheet prompt if the user
 * is a guest. Features always allowed for guests: SMS texting, viewing chats, device blocking,
 * AI auto-reply (uses locally stored keys). All online features require an account.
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
        LINKED_DEVICES,
        DELETE_ACCOUNT,
        ADD_ACCOUNT
    }

    fun isAllowed(feature: Feature): Boolean {
        if (!prefs.isGuest && prefs.isLoggedIn) return true
        return when (feature) {
            Feature.AI_AUTO_REPLY -> true
            else -> false
        }
    }

    /**
     * Shows a sign-up bottom sheet if the feature requires an account.
     * Call from any FragmentActivity; on guest devices it shows the sheet and returns false.
     * Returns true immediately if the feature is allowed.
     */
    fun checkAndPrompt(activity: FragmentActivity, feature: Feature, onAllowed: () -> Unit): Boolean {
        if (isAllowed(feature)) {
            onAllowed()
            return true
        }
        val featureName = when (feature) {
            Feature.INTERNET_MESSAGING -> "Send messages over the internet"
            Feature.AI_AUTO_REPLY      -> "AI Auto Reply"
            Feature.PROFILE_EDIT       -> "Edit your profile"
            Feature.DISCOVER_USERS     -> "Discover and search users"
            Feature.MEDIA_SEND         -> "Send photos, videos and files"
            Feature.CLOUD_SYNC         -> "Sync messages across devices"
            Feature.LINKED_DEVICES     -> "Link devices together"
            Feature.DELETE_ACCOUNT     -> "Delete your account"
            Feature.ADD_ACCOUNT        -> "Add another account"
        }
        AuthGateBottomSheet.newInstance(featureName)
            .show(activity.supportFragmentManager, "auth_gate")
        return false
    }

    /** Non-activity variant — uses a plain MaterialAlertDialog for non-FragmentActivity contexts */
    fun checkAndPrompt(context: Context, feature: Feature, onAllowed: () -> Unit) {
        if (isAllowed(feature)) { onAllowed(); return }
        val featureName = when (feature) {
            Feature.INTERNET_MESSAGING -> "Send messages over the internet"
            Feature.AI_AUTO_REPLY      -> "AI Auto Reply"
            Feature.PROFILE_EDIT       -> "Edit your profile"
            Feature.DISCOVER_USERS     -> "Discover and search users"
            Feature.MEDIA_SEND         -> "Send photos, videos and files"
            Feature.CLOUD_SYNC         -> "Sync messages across devices"
            Feature.LINKED_DEVICES     -> "Link devices together"
            Feature.DELETE_ACCOUNT     -> "Delete your account"
            Feature.ADD_ACCOUNT        -> "Add another account"
        }
        com.google.android.material.dialog.MaterialAlertDialogBuilder(context)
            .setTitle("Create a free account")
            .setMessage("$featureName requires a ChatWorld account.\n\nSign up in seconds — no phone number needed.")
            .setPositiveButton("Sign Up") { _, _ ->
                context.startActivity(
                    android.content.Intent(context, com.chatworld.app.ui.auth.EmailAuthActivity::class.java)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            .setNeutralButton("Google Sign-In") { _, _ ->
                context.startActivity(
                    android.content.Intent(context, com.chatworld.app.ui.auth.GoogleAuthActivity::class.java)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            .setNegativeButton("Not Now", null)
            .show()
    }
}
