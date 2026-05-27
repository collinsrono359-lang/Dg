package com.chatworld.app.utils

import java.text.SimpleDateFormat
import java.util.*

object DateTimeUtils {
    private val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("dd MMM", Locale.getDefault())
    private val fullDateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    private val dateTimeFormat = SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.getDefault())

    fun formatConversationTime(timestamp: Long): String {
        val now = System.currentTimeMillis()
        val diff = now - timestamp
        return when {
            diff < 60_000 -> "Just now"
            diff < 3_600_000 -> "${diff / 60_000}m"
            isToday(timestamp) -> timeFormat.format(Date(timestamp))
            isYesterday(timestamp) -> "Yesterday"
            diff < 7 * 86_400_000 -> SimpleDateFormat("EEEE", Locale.getDefault()).format(Date(timestamp))
            else -> dateFormat.format(Date(timestamp))
        }
    }

    fun formatMessageTime(timestamp: Long): String = timeFormat.format(Date(timestamp))

    fun formatDateSeparator(timestamp: Long): String {
        return when {
            isToday(timestamp) -> "Today"
            isYesterday(timestamp) -> "Yesterday"
            else -> fullDateFormat.format(Date(timestamp))
        }
    }

    fun formatDuration(seconds: Long): String {
        val m = seconds / 60
        val s = seconds % 60
        return String.format("%02d:%02d", m, s)
    }

    fun formatCallDuration(ms: Long): String {
        val totalSec = ms / 1000
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
        else String.format("%d:%02d", m, s)
    }

    fun formatScheduledTime(timestamp: Long): String = dateTimeFormat.format(Date(timestamp))

    fun formatLastSeen(timestamp: Long): String {
        return when {
            isToday(timestamp) -> "last seen today at ${timeFormat.format(Date(timestamp))}"
            isYesterday(timestamp) -> "last seen yesterday at ${timeFormat.format(Date(timestamp))}"
            else -> "last seen ${dateFormat.format(Date(timestamp))}"
        }
    }

    private fun isToday(ts: Long): Boolean {
        val cal = Calendar.getInstance()
        val today = cal.clone() as Calendar
        cal.timeInMillis = ts
        return cal.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
               cal.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
    }

    private fun isYesterday(ts: Long): Boolean {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterday = cal.clone() as Calendar
        cal.timeInMillis = ts
        return cal.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) &&
               cal.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR)
    }

    fun isSameDay(ts1: Long, ts2: Long): Boolean {
        val c1 = Calendar.getInstance().apply { timeInMillis = ts1 }
        val c2 = Calendar.getInstance().apply { timeInMillis = ts2 }
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
               c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
    }
}
