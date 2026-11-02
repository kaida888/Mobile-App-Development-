package com.example.jnckitchen.notifications

import com.example.jnckitchen.data.AppNotification
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

// These are the tests for NotificationFormat. (right click this file -> Run to check them)
class NotificationFormatTest {

    // The tests use a fixed time zone and a fixed "now", so they work on any computer and any day.
    private val zone = TimeZone.getTimeZone("Asia/Shanghai")
    private val now = time(2026, 11, 2, 19, 41)    // (Monday 2 Nov 2026, 19:41, like the design)

    // This makes a time in our test time zone. (month is 1-12 here)
    private fun time(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance(zone).apply {
            clear()
            set(year, month - 1, day, hour, minute)
        }.timeInMillis

    // This makes one notification at the given time.
    private fun note(title: String, at: Long?, read: Boolean = false) =
        AppNotification(id = title, title = title, read = read, createdAt = at?.let { Timestamp(it / 1000, 0) })

    // This checks the time text, like on the Notifications page in the design.
    @Test
    fun timeLabels() {
        assertEquals("9:00", NotificationFormat.timeLabel(time(2026, 11, 2, 9, 0), now, zone))
        assertEquals("17:40", NotificationFormat.timeLabel(time(2026, 11, 2, 17, 40), now, zone))
        assertEquals("Yesterday", NotificationFormat.timeLabel(time(2026, 11, 1, 23, 50), now, zone))
        assertEquals("Thu", NotificationFormat.timeLabel(time(2026, 10, 29, 12, 0), now, zone))
        assertEquals("20/10", NotificationFormat.timeLabel(time(2026, 10, 20, 12, 0), now, zone))
        assertEquals("Now", NotificationFormat.timeLabel(null, now, zone))
    }

    // This checks the "Today" and "Earlier" sections.
    @Test
    fun todayAndEarlier() {
        val list = listOf(
            note("Tofu expires today", time(2026, 11, 2, 9, 0)),
            note("Milk expires in 2 days", time(2026, 11, 1, 9, 0)),
            note("Still saving", null)
        )
        val (today, earlier) = NotificationFormat.sections(list, now, zone)
        assertEquals(listOf("Tofu expires today", "Still saving"), today.map { it.title })
        assertEquals(listOf("Milk expires in 2 days"), earlier.map { it.title })
    }

    // This checks the number on the bell. (only unread ones count)
    @Test
    fun unreadCount() {
        val list = listOf(note("A", now), note("B", now, read = true), note("C", now))
        assertEquals(2, NotificationFormat.unreadCount(list))
    }

    // This checks which screen each type opens.
    @Test
    fun destinations() {
        assertEquals(Destinations.FRIDGE, NotificationFormat.destinationFor("expiry"))
        assertEquals(Destinations.CLEANING, NotificationFormat.destinationFor("cleaning"))
        assertEquals(Destinations.CLEANING, NotificationFormat.destinationFor("nudge"))
        assertEquals(Destinations.SPLIT, NotificationFormat.destinationFor("expense"))
        assertEquals(Destinations.CHAT, NotificationFormat.destinationFor("chat"))
        assertEquals(Destinations.HOME, NotificationFormat.destinationFor("something new"))
    }
}