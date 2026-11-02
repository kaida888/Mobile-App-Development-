package com.example.jnckitchen.cleaning

import com.example.jnckitchen.data.CleaningTask
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

// This is the text of one cleaning reminder notification.
data class CleaningReminder(
    val title: String,      // Like "You have 2 kitchen tasks today"
    val message: String     // Like "Wash dishes, Wipe the stove"
)

// This is the logic for the kitchen Cleaning Schedule.
// It doesn't connect to Firebase, so it can be tested on the computer.
object CleaningSchedule {

    // The days a household can choose. (saved as text in households/{id}.cleaningDay)
    val DAYS = listOf("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")

    // The day used when the household hasn't picked one yet.
    const val DEFAULT_DAY = "SATURDAY"

    // The time of day for the reminder. (9 = 9 AM, the team decided this)
    const val REMINDER_HOUR = 9

    // The longest task name allowed. (so the task list stays readable)
    const val MAX_NAME_LENGTH = 60

    // The max number of task names in one notification, so it doesn't get too long.
    private const val MAX_NAMES = 5

    // This gives the week code, like "2026-W45". (weeks start on Monday)
    // A task saves the week it was done, so next week it counts as not done again by itself.
    fun weekKey(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val cal = isoCalendar(timeZone).apply { timeInMillis = millis }
        return String.format(Locale.US, "%d-W%02d", cal.weekYear, cal.get(Calendar.WEEK_OF_YEAR))
    }

    // This checks if a task is done this week.
    fun isDoneThisWeek(task: CleaningTask, nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Boolean =
        task.doneWeek.isNotEmpty() && task.doneWeek == weekKey(nowMillis, timeZone)

    // This gives the progress for the screen, like (2, 4) for "2/4 tasks done".
    fun progress(tasks: List<CleaningTask>, nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Pair<Int, Int> =
        tasks.count { isDoneThisWeek(it, nowMillis, timeZone) } to tasks.size

    // This gives the tasks this person picked that are not done yet this week. (sorted by name)
    fun openTasksFor(
        tasks: List<CleaningTask>,
        userId: String,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<CleaningTask> =
        tasks
            .filter { userId in it.assigneeIds && !isDoneThisWeek(it, nowMillis, timeZone) }
            .sortedBy { it.name.lowercase() }

    // This checks if a person is on a task. (for the ticks in "Who's doing this?")
    fun isAssigned(task: CleaningTask, userId: String): Boolean = userId in task.assigneeIds

    // This makes the "who" text under a task, like "Nicole", "Nicole & Cat" or "Nicole, Rere & Cat".
    // memberNames = user ID -> name of the people in the household.
    // (someone who left the household shows as "Former member")
    fun assigneeLabel(task: CleaningTask, memberNames: Map<String, String>): String {
        if (task.assigneeIds.isEmpty()) return "Unassigned"
        val names = task.assigneeIds.distinct().map { memberNames[it] ?: "Former member" }
        return when (names.size) {
            1 -> names[0]
            else -> names.dropLast(1).joinToString(", ") + " & " + names.last()
        }
    }

    // This gives the tasks nobody picked yet. (the screen shows "Unassigned" with a "Take it" button)
    fun unassigned(tasks: List<CleaningTask>): List<CleaningTask> =
        tasks.filter { it.assigneeIds.isEmpty() }

    // This checks if today is the household's cleaning day.
    // (an unknown or empty day counts as the default day, Saturday)
    fun isCleaningDay(cleaningDay: String, nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Boolean =
        normalizeDay(cleaningDay) == dayName(nowMillis, timeZone)

    // This gives today's day name, like "MONDAY".
    fun dayName(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val cal = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = nowMillis }
        // (Calendar counts Sunday = 1 ... Saturday = 7, so this moves Monday to the front)
        return DAYS[(cal.get(Calendar.DAY_OF_WEEK) + 5) % 7]
    }

    // This cleans a day name. ("  saturday " -> "SATURDAY", unknown -> the default day)
    fun normalizeDay(day: String): String {
        val clean = day.trim().uppercase(Locale.US)
        return if (clean in DAYS) clean else DEFAULT_DAY
    }

    // This cleans a task name typed by a user. It gives null if it's empty or too long.
    // (extra spaces are removed, like "  Wash   dishes " -> "Wash dishes")
    fun cleanName(name: String): String? {
        val clean = name.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty() || clean.length > MAX_NAME_LENGTH) return null
        return clean
    }

    // This makes the reminder for one person. It gives null when there's nothing to remind.
    // (not the cleaning day, or this person has no unfinished tasks)
    fun buildReminder(
        tasks: List<CleaningTask>,
        userId: String,
        cleaningDay: String,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): CleaningReminder? {
        if (!isCleaningDay(cleaningDay, nowMillis, timeZone)) return null
        val open = openTasksFor(tasks, userId, nowMillis, timeZone)
        if (open.isEmpty()) return null

        val title = if (open.size == 1) "You have 1 kitchen task today" else "You have ${open.size} kitchen tasks today"
        val names = open.take(MAX_NAMES).joinToString(", ") { it.name }
        val extra = open.size - MAX_NAMES
        val message = if (extra > 0) "$names, and $extra more" else names
        return CleaningReminder(title, message)
    }

    // This gives how long to wait until the next 9 AM, in milliseconds.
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

    // This makes a calendar that counts weeks the standard way. (weeks start on Monday)
    private fun isoCalendar(timeZone: TimeZone): Calendar =
        Calendar.getInstance(timeZone, Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
        }
}