package com.chatworld.app.ui.legal

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.chatworld.app.R
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class PrivacyPolicyActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_privacy_policy)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.apply { title = "Privacy Policy"; setDisplayHomeAsUpEnabled(true) }
        findViewById<TextView>(R.id.tvPrivacyContent).text = PRIVACY_TEXT
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    companion object {
        val PRIVACY_TEXT = """
CHATWORLD PRIVACY POLICY

Last updated: May 2025

This Privacy Policy explains how ChatWorld ("we," "our," or "the App") collects, uses, stores, and protects your personal information.

1. INFORMATION WE COLLECT

1.1 Information You Provide
• Account information: name, email address, phone number, profile photo
• Messages: internet messages are transmitted through our servers for delivery
• Profile data: username, bio, status

1.2 Information Collected Automatically
• Device information: device model, OS version, device fingerprint (used for rate limiting and linked-device management)
• Usage data: last seen timestamps, online/offline status (if you enable this)
• FCM token: for push notification delivery

1.3 Information We Do NOT Collect
• SMS messages sent via your SIM card — these remain entirely on your device
• Phone calls — we only route them through your SIM and do not record them
• AI API keys — these are stored encrypted on your device only
• Location data — we do not collect your location

2. HOW WE USE YOUR INFORMATION

2.1 To Provide the Service
• Delivering internet messages to recipients
• Syncing messages across your linked devices
• Showing online/last-seen status to your contacts (if enabled)
• Sending push notifications via Firebase Cloud Messaging

2.2 Account Management
• Authenticating your identity
• Allowing you to recover your account
• Rate-limiting sign-up attempts to prevent abuse

2.3 Safety and Security
• Detecting and preventing spam, abuse, and unauthorized access
• Enforcing our Terms and Conditions
• Blocking functionality for accounts that violate our policies

3. DATA STORAGE AND SECURITY

3.1 Where Data Is Stored
Your account data and internet messages are stored on Supabase, a secure cloud database platform with industry-standard security.

3.2 SMS Data
SMS messages are stored only on your device. They are never transmitted to our servers.

3.3 Encryption
• Data in transit: all communications use HTTPS/TLS encryption
• AI API keys: encrypted using Android Keystore on your device
• Passwords: hashed using bcrypt by Supabase Auth; we never see your plaintext password

3.4 Security Measures
• Row-Level Security (RLS) on all database tables
• Authentication required for all data access
• Rate limiting to prevent brute-force attacks

4. DATA RETENTION

4.1 Account Data
Your account data is retained while your account is active. You can delete your account at any time.

4.2 Messages
Internet messages are stored for delivery and sync. You can delete individual messages or clear conversations within the App.

4.3 Account Deletion
When you delete your account:
• Your profile is anonymized (name and contact info removed)
• Your messages are soft-deleted (not visible to other users)
• Your linked devices are disconnected
• Account deletion is permanent and cannot be reversed

4.4 Device Data
Uninstalling the App removes all locally stored data including SMS history, preferences, and cached media.

5. INFORMATION SHARING

5.1 We Do NOT Sell Your Data
We do not sell, rent, or trade your personal information to third parties.

5.2 Service Providers
We use the following third-party services:
• Supabase: database, authentication, file storage, and real-time messaging
• Firebase Cloud Messaging (FCM): push notifications only
• Google Sign-In: optional authentication method

5.3 Legal Requirements
We may disclose information if required by law, court order, or to protect the safety of users or the public.

6. YOUR RIGHTS AND CHOICES

6.1 Access and Correction
You can view and update your profile information within the App at any time.

6.2 Online Status
You can turn off your online status and last-seen time in Settings > Privacy.

6.3 Notifications
You can disable push notifications in Settings or your device notification settings.

6.4 Account Deletion
You can permanently delete your account from Settings > Account > Delete Account.

6.5 Data Export
Contact us through the App to request a copy of your data.

7. CHILDREN'S PRIVACY
ChatWorld is not intended for children under 13. We do not knowingly collect personal information from children under 13. If we discover that a child under 13 has provided personal information, we will delete it promptly.

8. THIRD-PARTY LINKS AND SERVICES
The App may contain links to third-party websites. We are not responsible for the privacy practices of those sites.

9. INTERNATIONAL USERS
Your information may be processed and stored in countries other than your own. By using the App, you consent to such transfer.

10. CHANGES TO THIS POLICY
We may update this Privacy Policy periodically. We will notify you of material changes through the App. Continued use after changes constitutes acceptance.

11. CONTACT US
If you have questions or concerns about this Privacy Policy, please contact us through the App's feedback feature.

By using ChatWorld, you acknowledge that you have read and understood this Privacy Policy.
        """.trimIndent()
    }
}
