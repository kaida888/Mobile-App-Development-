package com.example.jnckitchen.notifications

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

// gets push notifications from firebase cloud messaging
// registered in AndroidManifest so android starts it
class MyFirebaseMessagingService : FirebaseMessagingService() {

    // new token from firebase
    // (token = the phones push address, can change)
    override fun onNewToken(token: String) {
        Log.d(TAG, "New FCM token: $token")
        saveToken(token)
    }

    // push arrives while the app is open
    // (when closed android shows it by itself)
    // "destination" in the data = screen to open
    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: message.data["title"] ?: "jncKitchen"
        val body = message.notification?.body ?: message.data["body"] ?: return
        val destination = message.data[NotificationHelper.EXTRA_DESTINATION] ?: Destinations.HOME
        NotificationHelper.show(applicationContext, title, body, destination, message.data[NotificationHelper.EXTRA_NOTIFICATION_ID])
    }

    companion object {
        // logcat tag (filter "FCM" to see the token)
        private const val TAG = "FCM"

        // gets the token and saves it
        // called when the app starts, should also be after login
        fun fetchAndSaveToken() {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token ->
                    Log.d(TAG, "FCM token: $token")
                    saveToken(token)
                }
                .addOnFailureListener { error ->
                    Log.w(TAG, "Could not get the FCM token", error)
                }
        }

        // saves it to users/{uid}.fcmToken
        // does nothing if not logged in yet
        private fun saveToken(token: String) {
            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
            FirebaseFirestore.getInstance()
                .collection("users").document(uid)
                .set(mapOf("fcmToken" to token), SetOptions.merge())  // merge = only change fcmToken
                .addOnFailureListener { error ->
                    Log.w(TAG, "Could not save the FCM token", error)
                }
        }
    }
}