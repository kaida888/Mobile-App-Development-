package com.example.jnckitchen.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

// notification switches in edit household
// saved per person in users/{uid}.notificationSettings
class NotificationSettingsRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private fun me() = db.collection("users").document(auth.currentUser?.uid ?: error("Not signed in"))

    // my settings (live), all on by default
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

    // cleaning reminders switch
    suspend fun setCleaningReminders(on: Boolean) = setSwitch("cleaningReminders", on)

    // expiry alerts switch
    suspend fun setExpiryAlerts(on: Boolean) = setSwitch("expiryAlerts", on)

    // nudges switch
    suspend fun setNudges(on: Boolean) = setSwitch("nudges", on)

    // only changes one switch
    private suspend fun setSwitch(name: String, on: Boolean) {
        me().update("notificationSettings.$name", on).await()
    }
}