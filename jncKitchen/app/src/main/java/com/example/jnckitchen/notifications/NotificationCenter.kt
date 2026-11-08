package com.example.jnckitchen.notifications

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.jnckitchen.data.NotificationRepository

// connects the phone notifications with the notifications page
// reminders call notify(), MainActivity calls handleTap()
object NotificationCenter {

    private const val TAG = "NotificationCenter"

    // saves it for the notifications page and shows it
    // not logged in = only show it
    fun notify(context: Context, type: String, title: String, body: String, destination: String) {
        val id = try {
            NotificationRepository().save(type, title, body, destination)
        } catch (error: Exception) {
            Log.w(TAG, "Could not save the notification", error)
            null
        }
        NotificationHelper.show(context, title, body, destination, id)
    }

    // when the app is opened from a notification
    // marks it read and returns the screen to open (null = not from one)
    fun handleTap(intent: Intent?): String? {
        val destination = intent?.getStringExtra(NotificationHelper.EXTRA_DESTINATION) ?: return null
        val id = intent.getStringExtra(NotificationHelper.EXTRA_NOTIFICATION_ID)
        if (!id.isNullOrEmpty()) {
            try {
                NotificationRepository().markAsReadInBackground(id)
            } catch (error: Exception) {
                Log.w(TAG, "Could not mark the notification as read", error)
            }
        }
        // remove it so rotating the phone doesnt handle it again
        intent.removeExtra(NotificationHelper.EXTRA_DESTINATION)
        intent.removeExtra(NotificationHelper.EXTRA_NOTIFICATION_ID)
        return destination
    }
}