package com.example.jnckitchen.notifications

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

// This is the service that receives push notifications from Firebase Cloud Messaging.
// It is registered in AndroidManifest.xml, so Android starts it by itself.
class MyFirebaseMessagingService : FirebaseMessagingService() {

    // This runs when Firebase gives this phone a new token.
    // (the token is like the phone's address for push notifications, it can change sometimes)
    override fun onNewToken(token: String) {
        Log.d(TAG, "New FCM token: $token")
        saveToken(token)
    }

    // This runs when a push notification arrives while the app is open.
    // (when the app is closed, Android shows the notification by itself)
    // The screen to open comes from the message's data: "destination" (like "fridge").
    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: message.data["title"] ?: "jncKitchen"
        val body = message.notification?.body ?: message.data["body"] ?: return
        val destination = message.data[NotificationHelper.EXTRA_DESTINATION] ?: Destinations.HOME
        NotificationHelper.show(applicationContext, title, body, destination, message.data[NotificationHelper.EXTRA_NOTIFICATION_ID])
    }

    companion object {
        // The tag for Logcat. (filter "FCM" in Logcat to find the token)
        private const val TAG = "FCM"

        // This gets the current token and saves it.
        // MainActivity calls this when the app starts, and it should also be called after login.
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

        // This saves the token to users/{uid}.fcmToken in Firestore.
        // (if nobody is logged in yet, it does nothing, so we call it again after login)
        private fun saveToken(token: String) {
            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
            FirebaseFirestore.getInstance()
                .collection("users").document(uid)
                .set(mapOf("fcmToken" to token), SetOptions.merge())  // (merge = only change fcmToken, keep the other fields)
                .addOnFailureListener { error ->
                    Log.w(TAG, "Could not save the FCM token", error)
                }
        }
    }
}