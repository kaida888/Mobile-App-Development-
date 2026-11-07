package com.example.jnckitchen.notifications

import com.example.jnckitchen.data.Item
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

// tests for ExpiryChecker (right click -> Run)
class ExpiryCheckerTest {

    // fixed time zone + fixed now so it works any day
    private val zone = TimeZone.getTimeZone("Asia/Shanghai")
    private val now = time(2026, 11, 2, 9, 0)  // 2 nov 2026 9 AM

    // makes a time in the test time zone (month 1-12)
    private fun time(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance(zone).apply {
            clear()
            set(year, month - 1, day, hour, minute)
        }.timeInMillis

    // one item that expires at that time
    private fun item(name: String, expiresAt: Long?, qty: Double = 1.0) =
        Item(name = name, quantity = qty, expiryDate = expiresAt?.let { Timestamp(it / 1000, 0) })

    // --- reminders ---

    // only today, 1, 2 or 3 days
    @Test
    fun findsReminderDaysOnly() {
        val items = listOf(
            item("Milk", time(2026, 11, 2, 23, 0)),  // today
            item("Bread", time(2026, 11, 3, 8, 0)),  // tomorrow
            item("Yogurt", time(2026, 11, 4, 8, 0)),  // 2 days
            item("Eggs", time(2026, 11, 5, 8, 0)),  // 3 days
            item("Cheese", time(2026, 11, 6, 8, 0)),  // 4 days, too early
            item("Juice", time(2026, 11, 1, 20, 0)),  // expired yesterday
            item("Rice", null)  // no date
        )
        val found = ExpiryChecker.findExpiringSoon(items, now, zone).map { it.name }
        assertEquals(listOf("Milk", "Bread", "Yogurt", "Eggs"), found)
    }

    // counts by date not hours
    // (11 PM -> 1 AM is still tomorrow)
    @Test
    fun countsByCalendarDay() {
        val lateNow = time(2026, 11, 2, 23, 0)
        val reminder = ExpiryChecker.buildReminder(listOf(item("Milk", time(2026, 11, 3, 1, 0))), lateNow, zone)
        assertEquals("Milk (tomorrow)", reminder?.message)
    }

    // empty items are skipped
    @Test
    fun emptyItemsAreSkipped() {
        val reminder = ExpiryChecker.buildReminder(listOf(item("Milk", time(2026, 11, 2, 20, 0), qty = 0.0)), now, zone)
        assertNull(reminder)
    }

    // text for 1 item
    @Test
    fun oneItemText() {
        val reminder = ExpiryChecker.buildReminder(listOf(item("Milk", time(2026, 11, 2, 20, 0))), now, zone)
        assertEquals("1 item expires soon", reminder?.title)
        assertEquals("Milk (today)", reminder?.message)
    }

    // summary for more items (most urgent first)
    @Test
    fun summaryForSeveralItems() {
        val items = listOf(
            item("Eggs", time(2026, 11, 5, 10, 0)),
            item("Milk", time(2026, 11, 2, 20, 0)),
            item("Bread", time(2026, 11, 3, 10, 0))
        )
        val reminder = ExpiryChecker.buildReminder(items, now, zone)
        assertEquals("3 items expire soon", reminder?.title)
        assertEquals("Milk (today), Bread (tomorrow), Eggs (in 3 days)", reminder?.message)
    }

    // long list gets cut (max 5, then "and X more")
    @Test
    fun longListIsShortened() {
        val items = (1..7).map { item("Food$it", time(2026, 11, 5, 10, 0)) }
        val reminder = ExpiryChecker.buildReminder(items, now, zone)
        assertEquals("7 items expire soon", reminder?.title)
        assertEquals("Food1 (in 3 days), Food2 (in 3 days), Food3 (in 3 days), Food4 (in 3 days), Food5 (in 3 days), and 2 more", reminder?.message)
    }

    // text for 2 days
    @Test
    fun twoDaysText() {
        val reminder = ExpiryChecker.buildReminder(listOf(item("Yogurt", time(2026, 11, 4, 8, 0))), now, zone)
        assertEquals("Yogurt (in 2 days)", reminder?.message)
    }

    // nothing to remind = null
    @Test
    fun noReminderWhenNothingExpires() {
        val items = listOf(item("Rice", null), item("Cheese", time(2026, 11, 6, 8, 0)))  // no date + 4 days
        assertNull(ExpiryChecker.buildReminder(items, now, zone))
    }

    // --- expired food ---

    // expired: the day after, then every 7 days
    @Test
    fun expiredIsRemindedDayAfterThenWeekly() {
        val items = listOf(
            item("A", time(2026, 11, 1, 20, 0)),  // 1 day -> yes
            item("B", time(2026, 10, 31, 20, 0)),  // 2 days -> no
            item("C", time(2026, 10, 27, 20, 0)),  // 6 days -> no
            item("D", time(2026, 10, 25, 20, 0)),  // 8 days -> yes
            item("E", time(2026, 10, 18, 20, 0))  // 15 days -> yes
        )
        val found = ExpiryChecker.findExpiredToRemind(items, now, zone).map { it.name }
        assertEquals(listOf("E", "D", "A"), found)  // oldest first
    }

    // expired + expiring soon together
    @Test
    fun summaryWithExpiredAndSoon() {
        val items = listOf(
            item("Milk", time(2026, 11, 2, 20, 0)),  // today
            item("Juice", time(2026, 11, 1, 20, 0)),  // expired yesterday
            item("Eggs", time(2026, 11, 5, 10, 0))  // 3 days
        )
        val reminder = ExpiryChecker.buildReminder(items, now, zone)
        assertEquals("2 items expire soon, 1 item already expired", reminder?.title)
        assertEquals("Juice (expired), Milk (today), Eggs (in 3 days)", reminder?.message)
    }

    // only expired food
    @Test
    fun onlyExpiredText() {
        val reminder = ExpiryChecker.buildReminder(listOf(item("Yogurt", time(2026, 10, 25, 20, 0))), now, zone)
        assertEquals("1 item already expired", reminder?.title)
        assertEquals("Yogurt (expired)", reminder?.message)  // no number of days
    }

    // used up expired food isnt reminded
    @Test
    fun usedUpExpiredFoodIsSkipped() {
        assertNull(ExpiryChecker.buildReminder(listOf(item("Juice", time(2026, 11, 1, 20, 0), qty = 0.0)), now, zone))
    }

    // --- labels ---

    // expired label
    @Test
    fun expiredLabels() {
        val yesterday = ExpiryChecker.labelFor(item("Juice", time(2026, 11, 1, 20, 0)), now, zone)
        assertEquals(ExpiryStatus.EXPIRED, yesterday.status)
        assertEquals("Expired", yesterday.text)

        val threeDaysAgo = ExpiryChecker.labelFor(item("Juice", time(2026, 10, 30, 20, 0)), now, zone)
        assertEquals("Expired", threeDaysAgo.text)  // no number of days
    }

    // expiring later today is not expired yet
    @Test
    fun laterTodayIsNotExpired() {
        val label = ExpiryChecker.labelFor(item("Milk", time(2026, 11, 2, 8, 0)), now, zone)  // 8 AM, now is 9 AM
        assertEquals(ExpiryStatus.TODAY, label.status)
        assertEquals("Expires today", label.text)
    }

    // labels for not expired food
    @Test
    fun notExpiredLabels() {
        assertEquals("Expires tomorrow", ExpiryChecker.labelFor(item("A", time(2026, 11, 3, 8, 0)), now, zone).text)
        assertEquals(ExpiryStatus.SOON, ExpiryChecker.labelFor(item("A", time(2026, 11, 4, 8, 0)), now, zone).status)
        assertEquals("Expires in 2 days", ExpiryChecker.labelFor(item("A", time(2026, 11, 4, 8, 0)), now, zone).text)
        assertEquals(ExpiryStatus.FRESH, ExpiryChecker.labelFor(item("A", time(2026, 11, 12, 8, 0)), now, zone).status)
        assertEquals("Expires in 10 days", ExpiryChecker.labelFor(item("A", time(2026, 11, 12, 8, 0)), now, zone).text)
        assertEquals(ExpiryStatus.NO_DATE, ExpiryChecker.labelFor(item("Rice", null), now, zone).status)
    }

    // isExpired
    @Test
    fun isExpiredHelper() {
        assertTrue(ExpiryChecker.isExpired(item("Juice", time(2026, 11, 1, 20, 0)), now, zone))
        assertFalse(ExpiryChecker.isExpired(item("Milk", time(2026, 11, 2, 20, 0)), now, zone))
        assertFalse(ExpiryChecker.isExpired(item("Rice", null), now, zone))
    }

    // --- timing ---

    // wait time until 9 AM
    @Test
    fun waitsUntilNext9am() {
        val hour = 60L * 60 * 1000
        assertEquals(1 * hour, ExpiryChecker.millisUntilReminder(time(2026, 11, 2, 8, 0), zone))  // 8 AM -> 1 hour
        assertEquals(23 * hour, ExpiryChecker.millisUntilReminder(time(2026, 11, 2, 10, 0), zone))  // 10 AM -> 9 AM tomorrow
        assertEquals(24 * hour, ExpiryChecker.millisUntilReminder(time(2026, 11, 2, 9, 0), zone))  // exactly 9 AM -> tomorrow
    }
}