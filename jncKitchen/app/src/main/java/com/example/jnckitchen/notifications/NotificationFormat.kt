package com.example.jnckitchen.notifications

import com.example.jnckitchen.data.AppNotification
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

// screens a notification can open
object Destinations {
    const val HOME = "home"
    const val FRIDGE = "fridge"
    const val COOK = "cook"
    const val SHOP = "shop"
    const val SPLIT = "split"
    const val CLEANING = "cleaning"
    const val CHAT = "chat"
    const val NOTIFICATIONS = "notifications"
}

// notifications page logic (sections, time, unread count)
// no firebase so it can be tested
object NotificationFormat {

    // screen for each notification type
    fun destinationFor(type: String): String = when (type) {
        "expiry" -> Destinations.FRIDGE
        "cleaning", "nudge" -> Destinations.CLEANING
        "expense", "settle" -> Destinations.SPLIT
        "chat" -> Destinations.CHAT
        else -> Destinations.HOME
    }

    // unread count for the bell
    fun unreadCount(notifications: List<AppNotification>): Int = notifications.count { !it.read }

    // splits into Today and Earlier
    // still saving = no time yet, so it counts as today
    fun sections(
        notifications: List<AppNotification>,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Pair<List<AppNotification>, List<AppNotification>> =
        notifications.partition { n ->
            val time = n.createdAt?.toDate()?.time ?: return@partition true
            daysBetween(time, nowMillis, timeZone) == 0
        }

    // time text on the right
    // today 9:00, Yesterday, Mon, or 28/10
    fun timeLabel(createdAtMillis: Long?, nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        if (createdAtMillis == null) return "Now"
        val cal = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = createdAtMillis }
        return when (val days = daysBetween(createdAtMillis, nowMillis, timeZone)) {
            0 -> String.format(Locale.US, "%d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
            1 -> "Yesterday"
            in 2..6 -> WEEKDAYS[cal.get(Calendar.DAY_OF_WEEK) - 1]
            else -> if (days < 0) "Now"  // phone clock a bit off
            else String.format(Locale.US, "%02d/%02d", cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.MONTH) + 1)
        }
    }

    // calendar starts on sunday
    private val WEEKDAYS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

    // days ago (0 = today, 1 = yesterday)
    private fun daysBetween(thenMillis: Long, nowMillis: Long, timeZone: TimeZone): Int {
        val day = 24L * 60 * 60 * 1000
        val then = Math.floorDiv(thenMillis + timeZone.getOffset(thenMillis), day)
        val now = Math.floorDiv(nowMillis + timeZone.getOffset(nowMillis), day)
        return (now - then).toInt()
    }
}