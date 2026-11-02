package com.example.jnckitchen.notifications

import com.example.jnckitchen.data.Item
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit

// This is the text of one expiry reminder notification.
data class ExpiryReminder(
    val title: String,      // Like "2 items expire soon, 1 already expired"
    val message: String     // Like "Juice (expired), Milk (today), Eggs (in 3 days)"
)

// These are the states an item can be in. (the fridge screen can pick a color for each one)
enum class ExpiryStatus {
    EXPIRED,     // The date already passed
    TODAY,       // It expires today
    SOON,        // It expires in 1 to 3 days
    FRESH,       // It expires in more than 3 days
    NO_DATE      // There is no expiry date
}

// This is the label for one item, like "Expired" or "Expires tomorrow".
data class ExpiryLabel(
    val status: ExpiryStatus,
    val text: String
)

// This finds the food that expires soon, makes the reminder text, and makes the labels.
// It doesn't connect to Firebase, so it can be tested on the computer.
object ExpiryChecker {

    // The days to remind on: 3 days before, 2 days before, 1 day before, and on the day itself.
    private val REMIND_ON_DAYS = setOf(3, 2, 1, 0)

    // Expired food is reminded the day after it expires, then once every 7 days while it's still there.
    // (so it doesn't stay in the fridge for months, but it also doesn't come every single day)
    private const val EXPIRED_REPEAT_DAYS = 7

    // Up to this many days left counts as "SOON" for the label.
    private const val SOON_DAYS = 3

    // The time of day for the reminder. (9 = 9 AM)
    const val REMINDER_HOUR = 9

    // The max number of food names in one notification, so it doesn't get too long.
    private const val MAX_NAMES = 5

    // This gives the items that expire today, or in 1, 2 or 3 days.
    // (expired food, food without a date and empty items are not included)
    fun findExpiringSoon(
        items: List<Item>,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<Item> =
        items
            .filter { it.totalQuantity > 0 }
            .filter { item ->
                val days = daysLeft(item, nowMillis, timeZone)
                days != null && days in REMIND_ON_DAYS
            }
            .sortedWith(compareBy({ daysLeft(it, nowMillis, timeZone) }, { it.name.lowercase() }))

    // This gives the expired items that should be reminded today.
    // (the day after they expired, then every 7 days: 1 day ago, 8 days ago, 15 days ago...)
    fun findExpiredToRemind(
        items: List<Item>,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<Item> =
        items
            .filter { it.totalQuantity > 0 }
            .filter { item ->
                val days = daysLeft(item, nowMillis, timeZone)
                days != null && days <= -1 && (-days - 1) % EXPIRED_REPEAT_DAYS == 0
            }
            .sortedWith(compareBy({ daysLeft(it, nowMillis, timeZone) }, { it.name.lowercase() }))

    // This makes the notification text. It gives null if there's nothing to remind. (then no notification)
    fun buildReminder(
        items: List<Item>,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): ExpiryReminder? {
        val expired = findExpiredToRemind(items, nowMillis, timeZone)
        val expiring = findExpiringSoon(items, nowMillis, timeZone)
        if (expired.isEmpty() && expiring.isEmpty()) return null

        // The title says both parts, like "2 items expire soon, 1 already expired".
        val soonText = when (expiring.size) {
            0 -> null
            1 -> "1 item expires soon"
            else -> "${expiring.size} items expire soon"
        }
        val expiredText = when (expired.size) {
            0 -> null
            1 -> "1 item already expired"
            else -> "${expired.size} items already expired"
        }
        val title = listOfNotNull(soonText, expiredText).joinToString(", ")

        // This is the list of names with the "when" after each one.
        // (expired food comes first so it gets noticed, then the most urgent)
        val all = expired + expiring
        val names = all.take(MAX_NAMES).joinToString(", ") { item ->
            val days = daysLeft(item, nowMillis, timeZone) ?: 0
            val whenText = when {
                days < 0 -> "expired"           // (no number of days, just "expired")
                days == 0 -> "today"
                days == 1 -> "tomorrow"
                else -> "in $days days"
            }
            "${item.name.trim()} ($whenText)"
        }
        val extra = all.size - MAX_NAMES
        val message = if (extra > 0) "$names, and $extra more" else names

        return ExpiryReminder(title, message)
    }

    // This makes the label for one item. The fridge screen can show this next to each item.
    // (like "Expired", "Expires today", "Expires tomorrow", "Expires in 5 days")
    fun labelFor(
        item: Item,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): ExpiryLabel {
        val days = daysLeft(item, nowMillis, timeZone)
            ?: return ExpiryLabel(ExpiryStatus.NO_DATE, "No expiry date")

        return when {
            days < 0 -> ExpiryLabel(ExpiryStatus.EXPIRED, "Expired")   // (no number of days, just "Expired")
            days == 0 -> ExpiryLabel(ExpiryStatus.TODAY, "Expires today")
            days == 1 -> ExpiryLabel(ExpiryStatus.SOON, "Expires tomorrow")
            days <= SOON_DAYS -> ExpiryLabel(ExpiryStatus.SOON, "Expires in $days days")
            else -> ExpiryLabel(ExpiryStatus.FRESH, "Expires in $days days")
        }
    }

    // This is a short way to check if an item is already expired. (true = throw it away)
    fun isExpired(item: Item, nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Boolean =
        labelFor(item, nowMillis, timeZone).status == ExpiryStatus.EXPIRED

    // This counts how many calendar days are left until the item expires.
    // (it counts by date, not by hours, so 11 PM today -> 1 AM tomorrow is still 1 day)
    // It gives a negative number if it already expired, and null if there's no expiry date.
    internal fun daysLeft(item: Item, nowMillis: Long, timeZone: TimeZone): Int? {
        val expiry = item.expiryDate?.toDate()?.time ?: return null
        return (dayNumber(expiry, timeZone) - dayNumber(nowMillis, timeZone)).toInt()
    }

    // This gives how long to wait until the next reminder time (like 9 AM), in milliseconds.
    // (if it's already past 9 AM today, it waits until 9 AM tomorrow)
    fun millisUntilReminder(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val next = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, REMINDER_HOUR)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis) add(Calendar.DAY_OF_MONTH, 1)
        }
        return next.timeInMillis - nowMillis
    }

    // This turns a time into a day number in the local time zone, so we can compare dates.
    // (floorDiv so times before 1970 or negative offsets still round the right way)
    private fun dayNumber(millis: Long, timeZone: TimeZone): Long =
        Math.floorDiv(millis + timeZone.getOffset(millis), TimeUnit.DAYS.toMillis(1))
}