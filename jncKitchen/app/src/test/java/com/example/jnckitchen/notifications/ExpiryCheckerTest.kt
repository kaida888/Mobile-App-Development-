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

// These are the tests for ExpiryChecker. (right click this file -> Run to check them)
class ExpiryCheckerTest {

    // The tests use a fixed time zone and a fixed "now", so they work on any computer and any day.
    private val zone = TimeZone.getTimeZone("Asia/Shanghai")
    private val now = time(2026, 11, 2, 9, 0)    // (2 Nov 2026, 9:00 AM)

    // This makes a time in our test time zone. (month is 1-12 here)
    private fun time(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance(zone).apply {
            clear()
            set(year, month - 1, day, hour, minute)
        }.timeInMillis

    // This makes one fridge item that expires at the given time.
    private fun item(name: String, expiresAt: Long?, qty: Double = 1.0) =
        Item(name = name, totalQuantity = qty, expiryDate = expiresAt?.let { Timestamp(it / 1000, 0) })

    // ---------- Reminders ----------

    // This checks that only food expiring today or in 1, 2 or 3 days is found.
    @Test
    fun findsReminderDaysOnly() {
        val items = listOf(
            item("Milk", time(2026, 11, 2, 23, 0)),      // (today)
            item("Bread", time(2026, 11, 3, 8, 0)),      // (tomorrow)
            item("Yogurt", time(2026, 11, 4, 8, 0)),     // (in 2 days)
            item("Eggs", time(2026, 11, 5, 8, 0)),       // (in 3 days)
            item("Cheese", time(2026, 11, 6, 8, 0)),     // (in 4 days, too early)
            item("Juice", time(2026, 11, 1, 20, 0)),     // (already expired yesterday)
            item("Rice", null)                           // (no expiry date)
        )
        val found = ExpiryChecker.findExpiringSoon(items, now, zone).map { it.name }
        assertEquals(listOf("Milk", "Bread", "Yogurt", "Eggs"), found)
    }

    // This checks that it counts by date, not by hours.
    // (11 PM -> 1 AM the next day is only 2 hours, but it's still "tomorrow")
    @Test
    fun countsByCalendarDay() {
        val lateNow = time(2026, 11, 2, 23, 0)
        val reminder = ExpiryChecker.buildReminder(listOf(item("Milk", time(2026, 11, 3, 1, 0))), lateNow, zone)
        assertEquals("Milk (tomorrow)", reminder?.message)
    }

    // This checks that empty items are skipped. (nothing left, so no need to remind)
    @Test
    fun emptyItemsAreSkipped() {
        val reminder = ExpiryChecker.buildReminder(listOf(item("Milk", time(2026, 11, 2, 20, 0), qty = 0.0)), now, zone)
        assertNull(reminder)
    }

    // This checks the text for one item.
    @Test
    fun oneItemText() {
        val reminder = ExpiryChecker.buildReminder(listOf(item("Milk", time(2026, 11, 2, 20, 0))), now, zone)
        assertEquals("1 item expires soon", reminder?.title)
        assertEquals("Milk (today)", reminder?.message)
    }

    // This checks the summary for several items. (the most urgent first, then by name)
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

    // This checks that a long list is cut off. (max 5 names, then "and X more")
    @Test
    fun longListIsShortened() {
        val items = (1..7).map { item("Food$it", time(2026, 11, 5, 10, 0)) }
        val reminder = ExpiryChecker.buildReminder(items, now, zone)
        assertEquals("7 items expire soon", reminder?.title)
        assertEquals("Food1 (in 3 days), Food2 (in 3 days), Food3 (in 3 days), Food4 (in 3 days), Food5 (in 3 days), and 2 more", reminder?.message)
    }

    // This checks the text for food that expires in 2 days.
    @Test
    fun twoDaysText() {
        val reminder = ExpiryChecker.buildReminder(listOf(item("Yogurt", time(2026, 11, 4, 8, 0))), now, zone)
        assertEquals("Yogurt (in 2 days)", reminder?.message)
    }

    // This checks that nothing is shown when no food is on a reminder day.
    @Test
    fun noReminderWhenNothingExpires() {
        val items = listOf(item("Rice", null), item("Cheese", time(2026, 11, 6, 8, 0)))  // (no date, and 4 days is too early)
        assertNull(ExpiryChecker.buildReminder(items, now, zone))
    }

    // ---------- Expired food ----------

    // This checks when expired food is reminded: the day after, then every 7 days.
    @Test
    fun expiredIsRemindedDayAfterThenWeekly() {
        val items = listOf(
            item("A", time(2026, 11, 1, 20, 0)),    // (1 day ago -> yes)
            item("B", time(2026, 10, 31, 20, 0)),   // (2 days ago -> no)
            item("C", time(2026, 10, 27, 20, 0)),   // (6 days ago -> no)
            item("D", time(2026, 10, 25, 20, 0)),   // (8 days ago -> yes)
            item("E", time(2026, 10, 18, 20, 0))    // (15 days ago -> yes)
        )
        val found = ExpiryChecker.findExpiredToRemind(items, now, zone).map { it.name }
        assertEquals(listOf("E", "D", "A"), found)   // (the oldest first)
    }

    // This checks the summary when there's expired food and food that expires soon.
    @Test
    fun summaryWithExpiredAndSoon() {
        val items = listOf(
            item("Milk", time(2026, 11, 2, 20, 0)),     // (today)
            item("Juice", time(2026, 11, 1, 20, 0)),    // (expired yesterday)
            item("Eggs", time(2026, 11, 5, 10, 0))      // (in 3 days)
        )
        val reminder = ExpiryChecker.buildReminder(items, now, zone)
        assertEquals("2 items expire soon, 1 item already expired", reminder?.title)
        assertEquals("Juice (expired), Milk (today), Eggs (in 3 days)", reminder?.message)
    }

    // This checks the text when only expired food is reminded.
    @Test
    fun onlyExpiredText() {
        val reminder = ExpiryChecker.buildReminder(listOf(item("Yogurt", time(2026, 10, 25, 20, 0))), now, zone)
        assertEquals("1 item already expired", reminder?.title)
        assertEquals("Yogurt (expired)", reminder?.message)   // (no number of days)
    }

    // This checks that expired food that's used up (amount 0) is not reminded.
    @Test
    fun usedUpExpiredFoodIsSkipped() {
        assertNull(ExpiryChecker.buildReminder(listOf(item("Juice", time(2026, 11, 1, 20, 0), qty = 0.0)), now, zone))
    }

    // ---------- Labels ----------

    // This checks the label for food that already expired.
    @Test
    fun expiredLabels() {
        val yesterday = ExpiryChecker.labelFor(item("Juice", time(2026, 11, 1, 20, 0)), now, zone)
        assertEquals(ExpiryStatus.EXPIRED, yesterday.status)
        assertEquals("Expired", yesterday.text)

        val threeDaysAgo = ExpiryChecker.labelFor(item("Juice", time(2026, 10, 30, 20, 0)), now, zone)
        assertEquals("Expired", threeDaysAgo.text)   // (no number of days)
    }

    // This checks that food expiring later today is NOT expired yet. (it's "today")
    @Test
    fun laterTodayIsNotExpired() {
        val label = ExpiryChecker.labelFor(item("Milk", time(2026, 11, 2, 8, 0)), now, zone)  // (8 AM, now is 9 AM)
        assertEquals(ExpiryStatus.TODAY, label.status)
        assertEquals("Expires today", label.text)
    }

    // This checks the labels for food that is not expired.
    @Test
    fun notExpiredLabels() {
        assertEquals("Expires tomorrow", ExpiryChecker.labelFor(item("A", time(2026, 11, 3, 8, 0)), now, zone).text)
        assertEquals(ExpiryStatus.SOON, ExpiryChecker.labelFor(item("A", time(2026, 11, 4, 8, 0)), now, zone).status)
        assertEquals("Expires in 2 days", ExpiryChecker.labelFor(item("A", time(2026, 11, 4, 8, 0)), now, zone).text)
        assertEquals(ExpiryStatus.FRESH, ExpiryChecker.labelFor(item("A", time(2026, 11, 12, 8, 0)), now, zone).status)
        assertEquals("Expires in 10 days", ExpiryChecker.labelFor(item("A", time(2026, 11, 12, 8, 0)), now, zone).text)
        assertEquals(ExpiryStatus.NO_DATE, ExpiryChecker.labelFor(item("Rice", null), now, zone).status)
    }

    // This checks the short isExpired helper.
    @Test
    fun isExpiredHelper() {
        assertTrue(ExpiryChecker.isExpired(item("Juice", time(2026, 11, 1, 20, 0)), now, zone))
        assertFalse(ExpiryChecker.isExpired(item("Milk", time(2026, 11, 2, 20, 0)), now, zone))
        assertFalse(ExpiryChecker.isExpired(item("Rice", null), now, zone))
    }

    // ---------- Timing ----------

    // This checks the wait time until the next 9 AM.
    @Test
    fun waitsUntilNext9am() {
        val hour = 60L * 60 * 1000
        assertEquals(1 * hour, ExpiryChecker.millisUntilReminder(time(2026, 11, 2, 8, 0), zone))    // (8 AM -> 1 hour)
        assertEquals(23 * hour, ExpiryChecker.millisUntilReminder(time(2026, 11, 2, 10, 0), zone))  // (10 AM -> 9 AM tomorrow)
        assertEquals(24 * hour, ExpiryChecker.millisUntilReminder(time(2026, 11, 2, 9, 0), zone))   // (exactly 9 AM -> tomorrow)
    }
}