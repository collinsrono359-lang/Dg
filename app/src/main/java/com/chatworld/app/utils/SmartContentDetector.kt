package com.chatworld.app.utils

import com.chatworld.app.data.models.DetectedItem
import com.chatworld.app.data.models.DetectedType
import com.chatworld.app.data.models.MessageType
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SmartContentDetector @Inject constructor() {

    private val URL_REGEX   = Regex("""https?://[\w\-._~:/?#\[\]@!${'$'}&'()*+,;=%]+""")
    private val EMAIL_REGEX = Regex("""[a-zA-Z0-9._%+\-]+@[a-zA-Z0-9.\-]+\.[a-zA-Z]{2,}""")
    private val PHONE_REGEX = Regex("""(?:\+?[0-9]{1,3}[\s\-]?)?(?:\(?[0-9]{2,4}\)?[\s\-]?){2,4}[0-9]{3,4}""")
    private val OTP_REGEX   = Regex("""\b([0-9]{4,8})\b""")
    private val CODE_REGEX  = Regex("""```[\s\S]*?```|`[^`]+`""")
    private val TRANS_REGEX = Regex("""(?i)(₦|\${'$'}|€|£|NGN|USD)\s*[\d,]+\.?\d*""")
    private val HASH_REGEX  = Regex("""(?i)(?:Ref|Txn|Transaction|Receipt|Batch)[:\s#]*([A-Z0-9]{8,20})""")
    private val OTP_HINT    = Regex("""(?i)(otp|code|verification|pin|password|one.?time|token)""")
    private val CODE_HINT   = Regex("""(?i)(```|def |fun |class |function|import |var |const |let )""")

    fun detect(text: String): List<DetectedItem> {
        val items = mutableListOf<DetectedItem>()

        // URLs
        URL_REGEX.findAll(text).forEach {
            items.add(DetectedItem(DetectedType.LINK, it.value, "Open Link"))
        }
        // Emails
        EMAIL_REGEX.findAll(text).forEach {
            items.add(DetectedItem(DetectedType.EMAIL, it.value, "Send Email"))
        }
        // Phone numbers (skip if already URL)
        PHONE_REGEX.findAll(text).take(3).forEach { m ->
            val v = m.value.trim()
            if (v.length >= 7 && !items.any { it.type == DetectedType.LINK && it.value.contains(v) })
                items.add(DetectedItem(DetectedType.PHONE, v, "Call"))
        }
        // Transactions
        if (TRANS_REGEX.containsMatchIn(text)) {
            val ref = HASH_REGEX.find(text)?.groupValues?.getOrNull(1) ?: ""
            items.add(DetectedItem(DetectedType.TRANSACTION, ref.ifBlank { text }, "Transaction", false))
        }
        // OTP
        if (OTP_HINT.containsMatchIn(text)) {
            OTP_REGEX.find(text)?.let {
                items.add(DetectedItem(DetectedType.OTP, it.groupValues[1], "Copy OTP"))
            }
        }
        // Code blocks
        if (CODE_HINT.containsMatchIn(text) || CODE_REGEX.containsMatchIn(text)) {
            val code = CODE_REGEX.find(text)?.value ?: text
            items.add(DetectedItem(DetectedType.CODE, code, "Copy Code"))
        }
        return items
    }

    fun getMessageType(text: String): MessageType {
        val items = detect(text)
        return when {
            items.any { it.type == DetectedType.TRANSACTION } -> MessageType.TRANSACTION
            items.any { it.type == DetectedType.OTP }         -> MessageType.OTP
            items.any { it.type == DetectedType.LINK }        -> MessageType.LINK
            else                                               -> MessageType.TEXT
        }
    }

    /** Find auto-reply match from list of rules */
    fun matchAutoReply(
        text: String,
        rules: List<com.chatworld.app.data.models.AutoReply>
    ): com.chatworld.app.data.models.AutoReply? {
        return rules.firstOrNull { rule ->
            when (rule.matchType) {
                com.chatworld.app.data.models.MatchType.EXACT       -> text.equals(rule.trigger, ignoreCase = true)
                com.chatworld.app.data.models.MatchType.CONTAINS    -> text.contains(rule.trigger, ignoreCase = true)
                com.chatworld.app.data.models.MatchType.STARTS_WITH -> text.startsWith(rule.trigger, ignoreCase = true)
                com.chatworld.app.data.models.MatchType.REGEX       -> Regex(rule.trigger).containsMatchIn(text)
            }
        }
    }
}
