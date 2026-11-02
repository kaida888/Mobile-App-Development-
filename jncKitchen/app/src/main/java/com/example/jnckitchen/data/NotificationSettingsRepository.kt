package com.example.jnckitchen.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

// This is the on/off switches for notifications in Edit household.
// They are saved for each person at users/{uid}.notificationSettings,
// so turning off your reminders doesn't turn them off for everyone.
class NotificationSettingsRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private fun me() = db.collection("users").document(auth.currentUser?.uid ?: error("Not signed in"))

    // This is the live settings of the signed-in user. (everything is on until the user changes it)
    fun observeSettings(): Flow<NotificationSettings> = callbackFlow {
        val registration = me().addSnapshotListener { snap, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            trySend(snap?.toObject(User::class.java)?.notificationSettings ?: NotificationSettings())
        }
        awaitClose { registration.remove() }
    }

    // The "Kitchen cleaning reminders" switch.
    suspend fun setCleaningReminders(on: Boolean) = setSwitch("cleaningReminders", on)

    // The "Expiry alerts" switch.
    suspend fun setExpiryAlerts(on: Boolean) = setSwitch("expiryAlerts", on)

    // The "Nudges" switch.
    suspend fun setNudges(on: Boolean) = setSwitch("nudges", on)

    // This changes only one switch, and keeps the others the same.
    private suspend fun setSwitch(name: String, on: Boolean) {
        me().update("notificationSettings.$name", on).await()
    }
}