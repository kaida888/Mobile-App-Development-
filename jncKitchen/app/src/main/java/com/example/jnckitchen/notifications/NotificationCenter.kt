package com.example.jnckitchen.notifications

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.jnckitchen.data.NotificationRepository

// This connects the phone notifications with the Notifications page.
// The reminders call notify(), and MainActivity calls handleTap() when a notification is tapped.
object NotificationCenter {

    private const val TAG = "NotificationCenter"

    // This saves a notification for the Notifications page AND shows it on the phone.
    // (if nobody is logged in, it only shows it, because there's no page to save it to)
    fun notify(context: Context, type: String, title: String, body: String, destination: String) {
        val id = try {
            NotificationRepository().save(type, title, body, destination)
        } catch (error: Exception) {
            Log.w(TAG, "Could not save the notification", error)
            null
        }
        NotificationHelper.show(context, title, body, destination, id)
    }

    // This is for MainActivity when the app is opened by tapping a notification.
    // It marks that notification as read and gives back the screen to open. (null = not from a notification)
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
        // (removed, so turning the phone doesn't handle the same tap again)
        intent.removeExtra(NotificationHelper.EXTRA_DESTINATION)
        intent.removeExtra(NotificationHelper.EXTRA_NOTIFICATION_ID)
        return destination
    }
}