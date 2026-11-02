package com.example.jnckitchen.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.jnckitchen.MainActivity

// This is the helper for showing notifications on the phone.
// The push notifications and the reminders (expiry, cleaning) all use this.
object NotificationHelper {

    // The ID of our notification channel. (Android 8+ needs every notification to be in a channel)
    const val CHANNEL_ID = "household_reminders"

    // The names of the extra info inside a notification, so the app knows what to open when it's tapped.
    // ("destination" is also the name to use in the data of a push message from the Firebase console)
    const val EXTRA_DESTINATION = "destination"
    const val EXTRA_NOTIFICATION_ID = "notificationId"

    // This creates the channel. It's safe to call every time the app starts.
    // (if the channel already exists, Android just ignores it)
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Household reminders",                       // The name the user sees in the phone settings
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Reminders about food, cleaning and the household"
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    // This checks if we are allowed to show notifications.
    // (only Android 13+ asks the user, older phones always allow it)
    fun hasPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    // This shows one notification. Tapping it opens the app on the [destination] screen.
    // notificationId is the saved notification on the Notifications page, so it can be marked as read.
    // (the permission is checked first, so the warning is turned off on purpose)
    @SuppressLint("MissingPermission")
    fun show(
        context: Context,
        title: String,
        message: String,
        destination: String = Destinations.HOME,
        notificationId: String? = null
    ) {
        if (!hasPermission(context)) return

        // The ID is different every time, so a new notification doesn't replace the old one.
        val id = System.currentTimeMillis().toInt()

        val openApp = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_DESTINATION, destination)
            if (notificationId != null) putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        // (the ID as request code, so each notification keeps its own destination)
        val pendingIntent = PendingIntent.getActivity(
            context, id, openApp, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)  // (a built-in icon for now, can be changed later)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))  // (shows the full text if it's long)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)                                 // (it disappears after tapping it)
            .build()

        NotificationManagerCompat.from(context).notify(id, notification)
    }
}