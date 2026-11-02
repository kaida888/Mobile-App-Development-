package com.example.jnckitchen.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

// This is the Notifications page. Every notification is saved for each person at
// users/{uid}/notifications/{id}, so the page can list them after they were swiped away.
class NotificationRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private fun myInbox() =
        db.collection("users").document(auth.currentUser?.uid ?: error("Not signed in"))
            .collection("notifications")

    // This is the live list for the Notifications page, newest first. (only the last [limit] ones)
    fun observeNotifications(limit: Long = 50): Flow<List<AppNotification>> = callbackFlow {
        val registration = myInbox()
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                // ESTIMATE = a notification that is still saving gets the phone's time for now.
                trySend(snap?.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty())
            }
        awaitClose { registration.remove() }
    }

    // This is the live number on the bell. (how many are still unread)
    fun observeUnreadCount(): Flow<Int> = callbackFlow {
        val registration = myInbox()
            .whereEqualTo("read", false)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snap?.size() ?: 0)
            }
        awaitClose { registration.remove() }
    }

    // This saves a new notification and gives back its ID.
    // (no await on purpose: it also works offline and saves when the internet is back)
    fun save(type: String, title: String, body: String, destination: String): String {
        val ref = myInbox().document()
        ref.set(AppNotification(type = type, title = title, body = body, destination = destination))
        return ref.id
    }

    // This marks one notification as read. (when it's tapped)
    suspend fun markAsRead(notificationId: String) {
        myInbox().document(notificationId).update("read", true).await()
    }

    // This is the same as markAsRead, but without waiting. (easy to call from Java, like MainActivity)
    fun markAsReadInBackground(notificationId: String) {
        myInbox().document(notificationId).update("read", true)
    }

    // This is the "Mark all as read" button. (the bell number goes back to 0)
    suspend fun markAllAsRead() {
        val unread = myInbox().whereEqualTo("read", false).get().await()
        if (unread.isEmpty) return
        val batch = db.batch()
        unread.documents.forEach { batch.update(it.reference, "read", true) }
        batch.commit().await()
    }
}