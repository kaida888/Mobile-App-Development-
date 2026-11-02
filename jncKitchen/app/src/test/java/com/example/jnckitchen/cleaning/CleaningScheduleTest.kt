package com.example.jnckitchen.cleaning

import com.example.jnckitchen.data.CleaningTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

// These are the tests for CleaningSchedule. (right click this file -> Run to check them)
class CleaningScheduleTest {

    // The tests use a fixed time zone, so they work on any computer.
    private val zone = TimeZone.getTimeZone("Asia/Shanghai")

    // This makes a time in our test time zone. (month is 1-12 here)
    private fun time(year: Int, month: Int, day: Int, hour: Int = 9, minute: Int = 0): Long =
        Calendar.getInstance(zone).apply {
            clear()
            set(year, month - 1, day, hour, minute)
        }.timeInMillis

    private val saturday = time(2026, 11, 7)    // (Saturday 7 Nov 2026, in week 2026-W45)
    private val friday = time(2026, 11, 6)      // (Friday 6 Nov 2026, also week 2026-W45)

    // This makes one task.
    private fun task(name: String, vararg people: String, doneWeek: String = "") =
        CleaningTask(id = name, name = name, assigneeIds = people.toList(), doneWeek = doneWeek)

    // ---------- Weeks ----------

    // This checks the week codes. (weeks start on Monday, and the year can change in the middle)
    @Test
    fun weekKeys() {
        assertEquals("2026-W44", CleaningSchedule.weekKey(time(2026, 11, 1), zone))   // (Sunday)
        assertEquals("2026-W45", CleaningSchedule.weekKey(time(2026, 11, 2), zone))   // (Monday, a new week)
        assertEquals("2026-W53", CleaningSchedule.weekKey(time(2027, 1, 1), zone))    // (1 Jan 2027 is still in the last week of 2026)
        assertEquals("2027-W01", CleaningSchedule.weekKey(time(2027, 1, 4), zone))
    }

    // This checks that a task done last week counts as not done this week. (the weekly reset)
    @Test
    fun doneResetsEveryWeek() {
        assertTrue(CleaningSchedule.isDoneThisWeek(task("Wash dishes", doneWeek = "2026-W45"), saturday, zone))
        assertFalse(CleaningSchedule.isDoneThisWeek(task("Wash dishes", doneWeek = "2026-W44"), saturday, zone))
        assertFalse(CleaningSchedule.isDoneThisWeek(task("Wash dishes"), saturday, zone))
    }

    // This checks the progress, like "2/4 tasks done".
    @Test
    fun progressCountsThisWeekOnly() {
        val tasks = listOf(
            task("Wash dishes", "N", doneWeek = "2026-W45"),
            task("Wipe the stove", "C", doneWeek = "2026-W45"),
            task("Clear the fridge", "J", doneWeek = "2026-W44"),   // (done last week, so not this week)
            task("Take out the trash", "R")
        )
        assertEquals(2 to 4, CleaningSchedule.progress(tasks, saturday, zone))
    }

    // ---------- Who does what ----------

    // This checks that several people can pick one task, and one person can pick several tasks.
    @Test
    fun openTasksForOnePerson() {
        val tasks = listOf(
            task("Wipe the stove", "C", "N"),                       // (2 people on one task)
            task("Wash dishes", "C"),
            task("Mop the floor", "C", doneWeek = "2026-W45"),      // (already done this week)
            task("Take out the trash", "R")
        )
        val mine = CleaningSchedule.openTasksFor(tasks, "C", saturday, zone).map { it.name }
        assertEquals(listOf("Wash dishes", "Wipe the stove"), mine)
        assertEquals(listOf("Wipe the stove"), CleaningSchedule.openTasksFor(tasks, "N", saturday, zone).map { it.name })
    }

    // This checks the Unassigned list.
    @Test
    fun unassignedTasks() {
        val tasks = listOf(task("Wash dishes"), task("Wipe the stove", "C"))
        assertEquals(listOf("Wash dishes"), CleaningSchedule.unassigned(tasks).map { it.name })
    }

    // This checks the "who" text under a task. (one, two or three people, nobody, or someone who left)
    @Test
    fun assigneeLabels() {
        val names = mapOf("N" to "Nicole", "R" to "Rere", "C" to "Cat")
        assertEquals("Nicole", CleaningSchedule.assigneeLabel(task("Wash dishes", "N"), names))
        assertEquals("Nicole & Cat", CleaningSchedule.assigneeLabel(task("Wash dishes", "N", "C"), names))
        assertEquals("Nicole, Rere & Cat", CleaningSchedule.assigneeLabel(task("Wash dishes", "N", "R", "C"), names))
        assertEquals("Unassigned", CleaningSchedule.assigneeLabel(task("Wash dishes"), names))
        assertEquals("Former member", CleaningSchedule.assigneeLabel(task("Wash dishes", "X"), names))
    }

    // This checks the ticks in "Who's doing this?".
    @Test
    fun isAssignedTicks() {
        assertTrue(CleaningSchedule.isAssigned(task("Wash dishes", "N", "C"), "C"))
        assertFalse(CleaningSchedule.isAssigned(task("Wash dishes", "N"), "C"))
    }

    // ---------- Cleaning day ----------

    // This checks the cleaning day, including small letters and an unknown day.
    @Test
    fun cleaningDay() {
        assertTrue(CleaningSchedule.isCleaningDay("SATURDAY", saturday, zone))
        assertTrue(CleaningSchedule.isCleaningDay(" saturday ", saturday, zone))
        assertFalse(CleaningSchedule.isCleaningDay("SATURDAY", friday, zone))
        assertTrue(CleaningSchedule.isCleaningDay("FUNDAY", saturday, zone))     // (unknown -> Saturday)
        assertEquals("FRIDAY", CleaningSchedule.dayName(friday, zone))
        assertEquals("SUNDAY", CleaningSchedule.dayName(time(2026, 11, 8), zone))
    }

    // ---------- Reminder ----------

    // This checks the reminder text on the cleaning day.
    @Test
    fun reminderOnCleaningDay() {
        val tasks = listOf(task("Wipe the stove", "C"), task("Wash dishes", "C"), task("Take out the trash", "R"))
        val reminder = CleaningSchedule.buildReminder(tasks, "C", "SATURDAY", saturday, zone)
        assertEquals("You have 2 kitchen tasks today", reminder?.title)
        assertEquals("Wash dishes, Wipe the stove", reminder?.message)
    }

    // This checks the text for only one task.
    @Test
    fun reminderForOneTask() {
        val reminder = CleaningSchedule.buildReminder(listOf(task("Wash dishes", "C")), "C", "SATURDAY", saturday, zone)
        assertEquals("You have 1 kitchen task today", reminder?.title)
    }

    // This checks that there's no reminder on other days, or when everything is done.
    @Test
    fun noReminderWhenNotNeeded() {
        val tasks = listOf(task("Wash dishes", "C"))
        assertNull(CleaningSchedule.buildReminder(tasks, "C", "SATURDAY", friday, zone))      // (not the cleaning day)
        assertNull(CleaningSchedule.buildReminder(tasks, "R", "SATURDAY", saturday, zone))    // (Rere picked no tasks)
        val done = listOf(task("Wash dishes", "C", doneWeek = "2026-W45"))
        assertNull(CleaningSchedule.buildReminder(done, "C", "SATURDAY", saturday, zone))     // (already done)
    }

    // ---------- Task names ----------

    // This checks the task names that users type.
    @Test
    fun taskNames() {
        assertEquals("Wash dishes", CleaningSchedule.cleanName("  Wash   dishes "))
        assertNull(CleaningSchedule.cleanName("   "))
        assertNull(CleaningSchedule.cleanName("a".repeat(61)))
        assertEquals(60, CleaningSchedule.cleanName("a".repeat(60))?.length)
    }

    // This checks the wait time until the next 9 AM.
    @Test
    fun waitsUntilNext9am() {
        val hour = 60L * 60 * 1000
        assertEquals(1 * hour, CleaningSchedule.millisUntilReminder(time(2026, 11, 7, 8, 0), zone))
        assertEquals(23 * hour, CleaningSchedule.millisUntilReminder(time(2026, 11, 7, 10, 0), zone))
    }
}