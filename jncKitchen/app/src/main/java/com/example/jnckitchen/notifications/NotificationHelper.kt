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

// shows notifications on the phone
// used by the reminders and push notifications
object NotificationHelper {

    // our channel id (android 8+ needs one)
    const val CHANNEL_ID = "household_reminders"

    // extras so the app knows what to open when tapped
    // ("destination" is also the key for pushes from the firebase console)
    const val EXTRA_DESTINATION = "destination"
    const val EXTRA_NOTIFICATION_ID = "notificationId"

    // makes the channel, safe to call every time
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Household reminders",  // shown in the phone settings
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Reminders about food, cleaning and the household"
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    // are we allowed to show notifications?
    // (only android 13+ asks)
    fun hasPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    // shows one notification, tapping opens [destination]
    // notificationId = the saved one, so it can be marked read
    // permission is checked first so the warning is off on purpose
    @SuppressLint("MissingPermission")
    fun show(
        context: Context,
        title: String,
        message: String,
        destination: String = Destinations.HOME,
        notificationId: String? = null
    ) {
        if (!hasPermission(context)) return

        // new id every time so it doesnt replace the old one
        val id = System.currentTimeMillis().toInt()

        val openApp = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_DESTINATION, destination)
            if (notificationId != null) putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        // id as request code so each keeps its own destination
        val pendingIntent = PendingIntent.getActivity(
            context, id, openApp, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)  // built in icon for now
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))  // full text if its long
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)  // goes away after tapping
            .build()

        NotificationManagerCompat.from(context).notify(id, notification)
    }
}