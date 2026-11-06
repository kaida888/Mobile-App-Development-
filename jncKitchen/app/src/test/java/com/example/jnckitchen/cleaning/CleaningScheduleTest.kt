package com.example.jnckitchen.cleaning

import com.example.jnckitchen.data.CleaningTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

// tests for CleaningSchedule (right click -> Run)
class CleaningScheduleTest {

    // fixed time zone so it works on any computer
    private val zone = TimeZone.getTimeZone("Asia/Shanghai")

    // makes a time in the test time zone (month 1-12)
    private fun time(year: Int, month: Int, day: Int, hour: Int = 9, minute: Int = 0): Long =
        Calendar.getInstance(zone).apply {
            clear()
            set(year, month - 1, day, hour, minute)
        }.timeInMillis

    private val saturday = time(2026, 11, 7)  // sat 7 nov 2026, week 2026-W45
    private val friday = time(2026, 11, 6)  // fri 6 nov 2026, same week

    // makes one task
    private fun task(name: String, vararg people: String, doneWeek: String = "") =
        CleaningTask(id = name, name = name, assigneeIds = people.toList(), doneWeek = doneWeek)

    // --- weeks ---

    // week codes (monday start, year can change mid week)
    @Test
    fun weekKeys() {
        assertEquals("2026-W44", CleaningSchedule.weekKey(time(2026, 11, 1), zone))  // sunday
        assertEquals("2026-W45", CleaningSchedule.weekKey(time(2026, 11, 2), zone))  // monday = new week
        assertEquals("2026-W53", CleaningSchedule.weekKey(time(2027, 1, 1), zone))  // 1 jan 2027 is still the last week of 2026
        assertEquals("2027-W01", CleaningSchedule.weekKey(time(2027, 1, 4), zone))
    }

    // done last week = not done this week
    @Test
    fun doneResetsEveryWeek() {
        assertTrue(CleaningSchedule.isDoneThisWeek(task("Wash dishes", doneWeek = "2026-W45"), saturday, zone))
        assertFalse(CleaningSchedule.isDoneThisWeek(task("Wash dishes", doneWeek = "2026-W44"), saturday, zone))
        assertFalse(CleaningSchedule.isDoneThisWeek(task("Wash dishes"), saturday, zone))
    }

    // progress like 2/4
    @Test
    fun progressCountsThisWeekOnly() {
        val tasks = listOf(
            task("Wash dishes", "N", doneWeek = "2026-W45"),
            task("Wipe the stove", "C", doneWeek = "2026-W45"),
            task("Clear the fridge", "J", doneWeek = "2026-W44"),  // done last week
            task("Take out the trash", "R")
        )
        assertEquals(2 to 4, CleaningSchedule.progress(tasks, saturday, zone))
    }

    // --- who does what ---

    // more people per task, more tasks per person
    @Test
    fun openTasksForOnePerson() {
        val tasks = listOf(
            task("Wipe the stove", "C", "N"),  // 2 people
            task("Wash dishes", "C"),
            task("Mop the floor", "C", doneWeek = "2026-W45"),  // already done
            task("Take out the trash", "R")
        )
        val mine = CleaningSchedule.openTasksFor(tasks, "C", saturday, zone).map { it.name }
        assertEquals(listOf("Wash dishes", "Wipe the stove"), mine)
        assertEquals(listOf("Wipe the stove"), CleaningSchedule.openTasksFor(tasks, "N", saturday, zone).map { it.name })
    }

    // unassigned list
    @Test
    fun unassignedTasks() {
        val tasks = listOf(task("Wash dishes"), task("Wipe the stove", "C"))
        assertEquals(listOf("Wash dishes"), CleaningSchedule.unassigned(tasks).map { it.name })
    }

    // who text (1, 2, 3 people, nobody, someone who left)
    @Test
    fun assigneeLabels() {
        val names = mapOf("N" to "Nicole", "R" to "Rere", "C" to "Cat")
        assertEquals("Nicole", CleaningSchedule.assigneeLabel(task("Wash dishes", "N"), names))
        assertEquals("Nicole & Cat", CleaningSchedule.assigneeLabel(task("Wash dishes", "N", "C"), names))
        assertEquals("Nicole, Rere & Cat", CleaningSchedule.assigneeLabel(task("Wash dishes", "N", "R", "C"), names))
        assertEquals("Unassigned", CleaningSchedule.assigneeLabel(task("Wash dishes"), names))
        assertEquals("Former member", CleaningSchedule.assigneeLabel(task("Wash dishes", "X"), names))
    }

    // ticks in who's doing this
    @Test
    fun isAssignedTicks() {
        assertTrue(CleaningSchedule.isAssigned(task("Wash dishes", "N", "C"), "C"))
        assertFalse(CleaningSchedule.isAssigned(task("Wash dishes", "N"), "C"))
    }

    // --- cleaning day ---

    // cleaning day, small letters + unknown day
    @Test
    fun cleaningDay() {
        assertTrue(CleaningSchedule.isCleaningDay("SATURDAY", saturday, zone))
        assertTrue(CleaningSchedule.isCleaningDay(" saturday ", saturday, zone))
        assertFalse(CleaningSchedule.isCleaningDay("SATURDAY", friday, zone))
        assertTrue(CleaningSchedule.isCleaningDay("FUNDAY", saturday, zone))  // unknown -> saturday
        assertEquals("FRIDAY", CleaningSchedule.dayName(friday, zone))
        assertEquals("SUNDAY", CleaningSchedule.dayName(time(2026, 11, 8), zone))
    }

    // --- reminder ---

    // reminder text on cleaning day
    @Test
    fun reminderOnCleaningDay() {
        val tasks = listOf(task("Wipe the stove", "C"), task("Wash dishes", "C"), task("Take out the trash", "R"))
        val reminder = CleaningSchedule.buildReminder(tasks, "C", "SATURDAY", saturday, zone)
        assertEquals("You have 2 kitchen tasks today", reminder?.title)
        assertEquals("Wash dishes, Wipe the stove", reminder?.message)
    }

    // text for 1 task
    @Test
    fun reminderForOneTask() {
        val reminder = CleaningSchedule.buildReminder(listOf(task("Wash dishes", "C")), "C", "SATURDAY", saturday, zone)
        assertEquals("You have 1 kitchen task today", reminder?.title)
    }

    // no reminder on other days or when all done
    @Test
    fun noReminderWhenNotNeeded() {
        val tasks = listOf(task("Wash dishes", "C"))
        assertNull(CleaningSchedule.buildReminder(tasks, "C", "SATURDAY", friday, zone))  // not cleaning day
        assertNull(CleaningSchedule.buildReminder(tasks, "R", "SATURDAY", saturday, zone))  // Rere has no tasks
        val done = listOf(task("Wash dishes", "C", doneWeek = "2026-W45"))
        assertNull(CleaningSchedule.buildReminder(done, "C", "SATURDAY", saturday, zone))  // already done
    }

    // --- task names ---

    // typed task names
    @Test
    fun taskNames() {
        assertEquals("Wash dishes", CleaningSchedule.cleanName("  Wash   dishes "))
        assertNull(CleaningSchedule.cleanName("   "))
        assertNull(CleaningSchedule.cleanName("a".repeat(61)))
        assertEquals(60, CleaningSchedule.cleanName("a".repeat(60))?.length)
    }

    // wait time until 9 AM
    @Test
    fun waitsUntilNext9am() {
        val hour = 60L * 60 * 1000
        assertEquals(1 * hour, CleaningSchedule.millisUntilReminder(time(2026, 11, 7, 8, 0), zone))
        assertEquals(23 * hour, CleaningSchedule.millisUntilReminder(time(2026, 11, 7, 10, 0), zone))
    }
}