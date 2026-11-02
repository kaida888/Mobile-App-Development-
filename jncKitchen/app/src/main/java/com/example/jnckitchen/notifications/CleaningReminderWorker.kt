package com.example.jnckitchen.notifications

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.jnckitchen.cleaning.CleaningSchedule
import com.example.jnckitchen.data.CleaningTask
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

// This is the background job for the cleaning reminder. It runs every day around 9 AM.
// On the household's cleaning day, it reminds each person about the tasks they picked and haven't done yet.
// (only if their "Kitchen cleaning reminders" toggle is on)
// It runs on every member's phone, so no server is needed.
class CleaningReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // If nobody is logged in, there are no tasks to check.
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()

        return try {
            val db = FirebaseFirestore.getInstance()
            val now = System.currentTimeMillis()

            // This finds the user's household, and checks if they turned this reminder off.
            // (the "Kitchen cleaning reminders" toggle, it's on when it was never set)
            val user = db.collection("users").document(uid).get().await()
            val wantsReminder = user.getBoolean("notificationSettings.cleaningReminders") ?: true
            if (!wantsReminder) return Result.success()
            val householdId = user.getString("householdId")
            if (householdId.isNullOrEmpty()) return Result.success()

            // This finds the household's cleaning day.
            val household = db.collection("households").document(householdId).get().await()
            val cleaningDay = household.getString("cleaningDay") ?: CleaningSchedule.DEFAULT_DAY

            // On other days there's nothing to do. (so it doesn't load the tasks for nothing)
            if (!CleaningSchedule.isCleaningDay(cleaningDay, now)) return Result.success()

            val tasks = db.collection("households").document(householdId)
                .collection("cleaningTasks").get().await()
                .toObjects(CleaningTask::class.java)

            // (it's also saved for the Notifications page, and tapping it opens the Cleaning Schedule)
            val reminder = CleaningSchedule.buildReminder(tasks, uid, cleaningDay, now)
            if (reminder != null) {
                NotificationCenter.notify(applicationContext, "cleaning", reminder.title, reminder.message, Destinations.CLEANING)
            }
            Result.success()
        } catch (error: Exception) {
            // (like no internet, it tries again a bit later)
            Log.w(TAG, "Cleaning check failed", error)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "CleaningReminder"
        private const val WORK_NAME = "cleaning_reminder"

        // This plans the daily check. It's safe to call every time the app starts.
        // (KEEP = if it's already planned, Android keeps the old plan and doesn't make a second one)
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<CleaningReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(
                    CleaningSchedule.millisUntilReminder(System.currentTimeMillis()),
                    TimeUnit.MILLISECONDS
                )
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request
            )
        }

        // This is only for testing on the phone: it shows a cleaning reminder right now with fake tasks.
        // (today is used as the cleaning day, so the reminder always shows)
        fun showTestReminder(context: Context) {
            val now = System.currentTimeMillis()
            val fakeTasks = listOf(
                CleaningTask(id = "1", name = "Wash dishes", assigneeIds = listOf("me")),
                CleaningTask(id = "2", name = "Wipe the stove", assigneeIds = listOf("me", "someone else")),
                CleaningTask(id = "3", name = "Take out the trash", assigneeIds = listOf("someone else"))
            )
            val today = CleaningSchedule.dayName(now)
            val reminder = CleaningSchedule.buildReminder(fakeTasks, "me", today, now) ?: return
            NotificationCenter.notify(context, "cleaning", reminder.title, reminder.message, Destinations.CLEANING)
        }
    }
}