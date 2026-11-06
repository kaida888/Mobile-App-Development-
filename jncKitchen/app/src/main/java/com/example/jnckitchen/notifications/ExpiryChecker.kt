package com.example.jnckitchen.notifications

import com.example.jnckitchen.data.Item
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit

// text for one expiry reminder
data class ExpiryReminder(
    val title: String,  // ex: 2 items expire soon, 1 already expired
    val message: String  // ex: Juice (expired), Milk (today)
)

// states for the label colours
enum class ExpiryStatus {
    EXPIRED,
    TODAY,
    SOON,  // 1 to 3 days
    FRESH,  // more than 3 days
    NO_DATE  // no date
}

// label like "Expired" or "Expires tomorrow"
data class ExpiryLabel(
    val status: ExpiryStatus,
    val text: String
)

// expiry reminders + labels
// no firebase so it can be tested
object ExpiryChecker {

    // remind 3, 2, 1 days before and on the day
    private val REMIND_ON_DAYS = setOf(3, 2, 1, 0)

    // expired food: the day after, then every 7 days
    private const val EXPIRED_REPEAT_DAYS = 7

    // up to this many days = SOON
    private const val SOON_DAYS = 3

    // 9 AM
    const val REMINDER_HOUR = 9

    // max food names in one notification
    private const val MAX_NAMES = 5

    // food expiring today or in 1-3 days
    // (no expired, no date, no empty ones)
    fun findExpiringSoon(
        items: List<Item>,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<Item> =
        items
            .filter { it.quantity > 0 }
            .filter { item ->
                val days = daysLeft(item, nowMillis, timeZone)
                days != null && days in REMIND_ON_DAYS
            }
            .sortedWith(compareBy({ daysLeft(it, nowMillis, timeZone) }, { it.name.lowercase() }))

    // expired food to remind today
    // 1 day ago, 8 days ago, 15 days ago...
    fun findExpiredToRemind(
        items: List<Item>,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<Item> =
        items
            .filter { it.quantity > 0 }
            .filter { item ->
                val days = daysLeft(item, nowMillis, timeZone)
                days != null && days <= -1 && (-days - 1) % EXPIRED_REPEAT_DAYS == 0
            }
            .sortedWith(compareBy({ daysLeft(it, nowMillis, timeZone) }, { it.name.lowercase() }))

    // notification text, null = nothing to remind
    fun buildReminder(
        items: List<Item>,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): ExpiryReminder? {
        val expired = findExpiredToRemind(items, nowMillis, timeZone)
        val expiring = findExpiringSoon(items, nowMillis, timeZone)
        if (expired.isEmpty() && expiring.isEmpty()) return null

        // title like "2 items expire soon, 1 already expired"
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

        // names with when after each one
        // expired first, then most urgent
        val all = expired + expiring
        val names = all.take(MAX_NAMES).joinToString(", ") { item ->
            val days = daysLeft(item, nowMillis, timeZone) ?: 0
            val whenText = when {
                days < 0 -> "expired"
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

    // label for one item in the fridge
    // "Expired", "Expires today", "Expires in 5 days"...
    fun labelFor(
        item: Item,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): ExpiryLabel {
        val days = daysLeft(item, nowMillis, timeZone)
            ?: return ExpiryLabel(ExpiryStatus.NO_DATE, "No expiry date")

        return when {
            days < 0 -> ExpiryLabel(ExpiryStatus.EXPIRED, "Expired")
            days == 0 -> ExpiryLabel(ExpiryStatus.TODAY, "Expires today")
            days == 1 -> ExpiryLabel(ExpiryStatus.SOON, "Expires tomorrow")
            days <= SOON_DAYS -> ExpiryLabel(ExpiryStatus.SOON, "Expires in $days days")
            else -> ExpiryLabel(ExpiryStatus.FRESH, "Expires in $days days")
        }
    }

    // already expired?
    fun isExpired(item: Item, nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Boolean =
        labelFor(item, nowMillis, timeZone).status == ExpiryStatus.EXPIRED

    // days left, counted by date not hours
    // so 11 PM -> 1 AM is still 1 day
    // negative = expired, null = no date
    internal fun daysLeft(item: Item, nowMillis: Long, timeZone: TimeZone): Int? {
        val expiry = item.expiryDate?.toDate()?.time ?: return null
        return (dayNumber(expiry, timeZone) - dayNumber(nowMillis, timeZone)).toInt()
    }

    // ms until the next 9 AM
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

    // time -> day number in the local time zone
    // floorDiv so negative numbers round right
    private fun dayNumber(millis: Long, timeZone: TimeZone): Long =
        Math.floorDiv(millis + timeZone.getOffset(millis), TimeUnit.DAYS.toMillis(1))
}