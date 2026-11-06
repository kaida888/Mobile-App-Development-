package com.example.jnckitchen.cleaning

import com.example.jnckitchen.data.CleaningTask
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

// text for one cleaning reminder
data class CleaningReminder(
    val title: String,  // ex: You have 2 kitchen tasks today
    val message: String  // ex: Wash dishes, Wipe the stove
)

// cleaning schedule logic
// no firebase so it can be tested
object CleaningSchedule {

    // days the household can pick
    val DAYS = listOf("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")

    // default day
    const val DEFAULT_DAY = "SATURDAY"

    // reminder time, 9 AM
    const val REMINDER_HOUR = 9

    // max task name length
    const val MAX_NAME_LENGTH = 60

    // max task names in one notification
    private const val MAX_NAMES = 5

    // week code like "2026-W45" (weeks start monday)
    // tasks save this so they reset next week by themselves
    fun weekKey(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val cal = isoCalendar(timeZone).apply { timeInMillis = millis }
        return String.format(Locale.US, "%d-W%02d", cal.weekYear, cal.get(Calendar.WEEK_OF_YEAR))
    }

    // done this week?
    fun isDoneThisWeek(task: CleaningTask, nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Boolean =
        task.doneWeek.isNotEmpty() && task.doneWeek == weekKey(nowMillis, timeZone)

    // progress like (2, 4) = 2/4 done
    fun progress(tasks: List<CleaningTask>, nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Pair<Int, Int> =
        tasks.count { isDoneThisWeek(it, nowMillis, timeZone) } to tasks.size

    // my tasks not done yet this week
    fun openTasksFor(
        tasks: List<CleaningTask>,
        userId: String,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<CleaningTask> =
        tasks
            .filter { userId in it.assigneeIds && !isDoneThisWeek(it, nowMillis, timeZone) }
            .sortedBy { it.name.lowercase() }

    // is this person on the task?
    fun isAssigned(task: CleaningTask, userId: String): Boolean = userId in task.assigneeIds

    // who text under a task, ex: "Nicole & Cat"
    // memberNames = userId -> name
    // people who left show as Former member
    fun assigneeLabel(task: CleaningTask, memberNames: Map<String, String>): String {
        if (task.assigneeIds.isEmpty()) return "Unassigned"
        val names = task.assigneeIds.distinct().map { memberNames[it] ?: "Former member" }
        return when (names.size) {
            1 -> names[0]
            else -> names.dropLast(1).joinToString(", ") + " & " + names.last()
        }
    }

    // tasks nobody picked
    fun unassigned(tasks: List<CleaningTask>): List<CleaningTask> =
        tasks.filter { it.assigneeIds.isEmpty() }

    // is today cleaning day?
    // unknown day = saturday
    fun isCleaningDay(cleaningDay: String, nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Boolean =
        normalizeDay(cleaningDay) == dayName(nowMillis, timeZone)

    // todays day name, ex: MONDAY
    fun dayName(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val cal = Calendar.getInstance(timeZone, Locale.US).apply { timeInMillis = nowMillis }
        // calendar starts on sunday so move monday to the front
        return DAYS[(cal.get(Calendar.DAY_OF_WEEK) + 5) % 7]
    }

    // " saturday " -> "SATURDAY"
    fun normalizeDay(day: String): String {
        val clean = day.trim().uppercase(Locale.US)
        return if (clean in DAYS) clean else DEFAULT_DAY
    }

    // cleans a task name, null if empty or too long
    fun cleanName(name: String): String? {
        val clean = name.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty() || clean.length > MAX_NAME_LENGTH) return null
        return clean
    }

    // reminder for one person, null if nothing to remind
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

    // calendar with weeks starting monday
    private fun isoCalendar(timeZone: TimeZone): Calendar =
        Calendar.getInstance(timeZone, Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
        }
}