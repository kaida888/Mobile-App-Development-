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
import com.example.jnckitchen.data.Item
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

// background job, checks the fridge every day around 9 AM
// one notification for food expiring in 3/2/1 days, today or already expired
// runs on each phone, only my shelf + Shared
// (no server needed)
class ExpiryReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // not logged in = nothing to check
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()

        return try {
            val db = FirebaseFirestore.getInstance()

            // find the household + check if expiry alerts are off
            // (on if never set)
            val user = db.collection("users").document(uid).get().await()
            val wantsReminder = user.getBoolean("notificationSettings.expiryAlerts") ?: true
            if (!wantsReminder) return Result.success()
            val householdId = user.getString("householdId")
            if (householdId.isNullOrEmpty()) return Result.success()

            // load the fridge, keep only my shelf + Shared
            val items = db.collection("households").document(householdId)
                .collection("items").get().await()
                .toObjects(Item::class.java)
                .filter { it.ownerId == "" || it.ownerId == uid }

            // only shows if something expires soon
            // also saved for the notifications page
            val reminder = ExpiryChecker.buildReminder(items, System.currentTimeMillis())
            if (reminder != null) {
                NotificationCenter.notify(applicationContext, "expiry", reminder.title, reminder.message, Destinations.FRIDGE)
            }
            Result.success()
        } catch (error: Exception) {
            // ex: no internet, try again later
            Log.w(TAG, "Expiry check failed", error)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "ExpiryReminder"
        private const val WORK_NAME = "expiry_reminder"

        // plans the daily check, safe to call every time
        // KEEP = dont make a second one
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ExpiryReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(
                    ExpiryChecker.millisUntilReminder(System.currentTimeMillis()),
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

        // only for testing, shows a reminder now with fake food
        fun showTestReminder(context: Context) {
            val now = System.currentTimeMillis()
            val day = TimeUnit.DAYS.toMillis(1)
            val fakeItems = listOf(
                Item(name = "Juice", quantity = 1.0, expiryDate = Timestamp((now - day) / 1000, 0)),
                Item(name = "Milk", quantity = 1.0, expiryDate = Timestamp(now / 1000, 0)),
                Item(name = "Bread", quantity = 1.0, expiryDate = Timestamp((now + day) / 1000, 0)),
                Item(name = "Yogurt", quantity = 1.0, expiryDate = Timestamp((now + 2 * day) / 1000, 0)),
                Item(name = "Eggs", quantity = 6.0, expiryDate = Timestamp((now + 3 * day) / 1000, 0))
            )
            val reminder = ExpiryChecker.buildReminder(fakeItems, now) ?: return
            NotificationCenter.notify(context, "expiry", reminder.title, reminder.message, Destinations.FRIDGE)
        }
    }
}