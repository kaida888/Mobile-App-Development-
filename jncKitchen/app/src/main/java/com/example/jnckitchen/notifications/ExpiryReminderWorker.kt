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

// This is the background job that checks the fridge once a day (around 9 AM).
// If some food expires in 3, 2 or 1 days, today, or already expired, it shows one summary notification.
// It runs on every member's phone, and each person only hears about their own shelf and the Shared shelf.
// (so Nicole doesn't get a reminder about Rere's tofu, no server needed)
class ExpiryReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // If nobody is logged in, there's no household to check yet.
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()

        return try {
            val db = FirebaseFirestore.getInstance()

            // This finds the user's household, and checks if they turned this reminder off.
            // (the "Expiry alerts" toggle, it's on when it was never set)
            val user = db.collection("users").document(uid).get().await()
            val wantsReminder = user.getBoolean("notificationSettings.expiryAlerts") ?: true
            if (!wantsReminder) return Result.success()
            val householdId = user.getString("householdId")
            if (householdId.isNullOrEmpty()) return Result.success()

            // This loads the fridge items of the household, then keeps only my shelf and the Shared shelf.
            // (ownerId "" = Shared, so everyone gets reminded about Shared food)
            val items = db.collection("households").document(householdId)
                .collection("items").get().await()
                .toObjects(Item::class.java)
                .filter { it.ownerId == "" || it.ownerId == uid }

            // This shows the notification only if something expires soon.
            // (it's also saved for the Notifications page, and tapping it opens the Fridge)
            val reminder = ExpiryChecker.buildReminder(items, System.currentTimeMillis())
            if (reminder != null) {
                NotificationCenter.notify(applicationContext, "expiry", reminder.title, reminder.message, Destinations.FRIDGE)
            }
            Result.success()
        } catch (error: Exception) {
            // (like no internet, it tries again a bit later)
            Log.w(TAG, "Expiry check failed", error)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "ExpiryReminder"
        private const val WORK_NAME = "expiry_reminder"

        // This plans the daily check. It's safe to call every time the app starts.
        // (KEEP = if it's already planned, Android keeps the old plan and doesn't make a second one)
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

        // This is only for testing on the phone: it shows a reminder right now with fake food.
        // (login isn't ready yet, so the real check can't find a household)
        fun showTestReminder(context: Context) {
            val now = System.currentTimeMillis()
            val day = TimeUnit.DAYS.toMillis(1)
            val fakeItems = listOf(
                Item(name = "Juice", quantity = 1.0, expiryDate = Timestamp((now - day) / 1000, 0)),      // (expired yesterday)
                Item(name = "Milk", quantity = 1.0, expiryDate = Timestamp(now / 1000, 0)),               // (today)
                Item(name = "Bread", quantity = 1.0, expiryDate = Timestamp((now + day) / 1000, 0)),       // (tomorrow)
                Item(name = "Yogurt", quantity = 1.0, expiryDate = Timestamp((now + 2 * day) / 1000, 0)),  // (in 2 days)
                Item(name = "Eggs", quantity = 6.0, expiryDate = Timestamp((now + 3 * day) / 1000, 0))    // (in 3 days)
            )
            val reminder = ExpiryChecker.buildReminder(fakeItems, now) ?: return
            NotificationCenter.notify(context, "expiry", reminder.title, reminder.message, Destinations.FRIDGE)
        }
    }
}