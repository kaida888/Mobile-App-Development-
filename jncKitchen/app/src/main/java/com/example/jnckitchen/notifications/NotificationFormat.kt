package com.example.jnckitchen.notifications

import com.example.jnckitchen.data.AppNotification
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

// These are the screens a notification can open when it's tapped.
// (the UI team decides which tab or page each one goes to)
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

// This is the logic for the Notifications page. (sections, time labels, unread count)
// It doesn't connect to Firebase, so it can be tested on the computer.
object NotificationFormat {

    // This gives the screen to open for each type of notification.
    fun destinationFor(type: String): String = when (type) {
        "expiry" -> Destinations.FRIDGE
        "cleaning", "nudge" -> Destinations.CLEANING
        "expense", "settle" -> Destinations.SPLIT
        "chat" -> Destinations.CHAT
        else -> Destinations.HOME
    }

    // This counts the unread notifications. (the number on the bell)
    fun unreadCount(notifications: List<AppNotification>): Int = notifications.count { !it.read }

    // This splits the list into "Today" and "Earlier", like on the Notifications page.
    // (a notification that is still saving has no time yet, so it counts as today)
    fun sections(
        notifications: List<AppNotification>,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Pair<List<AppNotification>, List<AppNotification>> =
        notifications.partition { n ->
            val time = n.createdAt?.toDate()?.time ?: return@partition true
            daysBetween(time, nowMillis, timeZone) == 0
        }

    // This makes the time text on the right of each notification.
    // (today -> "9:00", yesterday -> "Yesterday", this week -> "Mon", older -> "28/10")
    fun timeLabel(createdAtMillis: Long?, nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        if (createdAtMillis == null) return "Now"
        val cal = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = createdAtMillis }
        return when (val days = daysBetween(createdAtMillis, nowMillis, timeZone)) {
            0 -> String.format(Locale.US, "%d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
            1 -> "Yesterday"
            in 2..6 -> WEEKDAYS[cal.get(Calendar.DAY_OF_WEEK) - 1]
            else -> if (days < 0) "Now"   // (a phone clock that is a bit off)
            else String.format(Locale.US, "%02d/%02d", cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.MONTH) + 1)
        }
    }

    // The short day names. (Calendar counts Sunday as the first day)
    private val WEEKDAYS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

    // This counts how many calendar days ago a time was. (0 = today, 1 = yesterday)
    private fun daysBetween(thenMillis: Long, nowMillis: Long, timeZone: TimeZone): Int {
        val day = 24L * 60 * 60 * 1000
        val then = Math.floorDiv(thenMillis + timeZone.getOffset(thenMillis), day)
        val now = Math.floorDiv(nowMillis + timeZone.getOffset(nowMillis), day)
        return (now - then).toInt()
    }
}