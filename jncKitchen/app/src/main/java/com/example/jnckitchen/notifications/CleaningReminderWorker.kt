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

// background job for the cleaning reminder, every day around 9 AM
// on cleaning day it reminds people about the tasks they havent done
// (only if their cleaning reminders switch is on)
// runs on each phone, no server needed
class CleaningReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // not logged in = nothing to check
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()

        return try {
            val db = FirebaseFirestore.getInstance()
            val now = System.currentTimeMillis()

            // find the household + check if cleaning reminders are off
            // (on if never set)
            val user = db.collection("users").document(uid).get().await()
            val wantsReminder = user.getBoolean("notificationSettings.cleaningReminders") ?: true
            if (!wantsReminder) return Result.success()
            val householdId = user.getString("householdId")
            if (householdId.isNullOrEmpty()) return Result.success()

            // get the cleaning day
            val household = db.collection("households").document(householdId).get().await()
            val cleaningDay = household.getString("cleaningDay") ?: CleaningSchedule.DEFAULT_DAY

            // not cleaning day -> stop here, no need to load tasks
            if (!CleaningSchedule.isCleaningDay(cleaningDay, now)) return Result.success()

            val tasks = db.collection("households").document(householdId)
                .collection("cleaningTasks").get().await()
                .toObjects(CleaningTask::class.java)

            // also saved for the notifications page
            val reminder = CleaningSchedule.buildReminder(tasks, uid, cleaningDay, now)
            if (reminder != null) {
                NotificationCenter.notify(applicationContext, "cleaning", reminder.title, reminder.message, Destinations.CLEANING)
            }
            Result.success()
        } catch (error: Exception) {
            // ex: no internet, try again later
            Log.w(TAG, "Cleaning check failed", error)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "CleaningReminder"
        private const val WORK_NAME = "cleaning_reminder"

        // plans the daily check, safe to call every time
        // KEEP = dont make a second one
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

        // only for testing, shows a reminder now with fake tasks
        // (uses today as cleaning day so it always shows)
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