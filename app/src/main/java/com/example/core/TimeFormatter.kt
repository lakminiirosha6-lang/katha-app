package com.example.core

import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object TimeFormatter {
    fun formatClock(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return ""
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
    }

    fun formatChatListTime(timestamp: Timestamp?, strings: KathaStrings): String {
        val date = timestamp?.toDate() ?: return ""
        val cal = Calendar.getInstance().apply { time = date }
        val now = Calendar.getInstance()
        return when {
            isSameDay(cal, now) -> formatClock(timestamp)
            isYesterday(cal, now) -> strings.yesterdayLabel
            else -> SimpleDateFormat("d MMM", Locale.getDefault()).format(date)
        }
    }

    fun formatDateDivider(timestamp: Timestamp?, strings: KathaStrings): String {
        val date = timestamp?.toDate() ?: return strings.todayLabel
        val cal = Calendar.getInstance().apply { time = date }
        val now = Calendar.getInstance()
        return when {
            isSameDay(cal, now) -> strings.todayLabel
            isYesterday(cal, now) -> strings.yesterdayLabel
            else -> SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(date)
        }
    }

    fun dayBucketKey(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "today"
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    private fun isYesterday(target: Calendar, now: Calendar): Boolean {
        val yesterday = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        return isSameDay(target, yesterday)
    }
}
