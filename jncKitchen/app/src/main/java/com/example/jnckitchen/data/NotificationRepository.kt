package com.example.jnckitchen.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

// notifications page: users/{uid}/notifications
// saved so they still show after being swiped away
class NotificationRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private fun myInbox() =
        db.collection("users").document(auth.currentUser?.uid ?: error("Not signed in"))
            .collection("notifications")

    // newest first, only the last [limit] (live)
    fun observeNotifications(limit: Long = 50): Flow<List<AppNotification>> = callbackFlow {
        val registration = myInbox()
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                // ESTIMATE = still saving ones use the phone time
                trySend(snap?.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty())
            }
        awaitClose { registration.remove() }
    }

    // unread count for the bell (live)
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

    // saves a notification and returns its id
    // no await so it also works offline
    fun save(type: String, title: String, body: String, destination: String): String {
        val ref = myInbox().document()
        ref.set(AppNotification(type = type, title = title, body = body, destination = destination))
        return ref.id
    }

    // marks one as read when tapped
    suspend fun markAsRead(notificationId: String) {
        myInbox().document(notificationId).update("read", true).await()
    }

    // same but no waiting (easier to call from java)
    fun markAsReadInBackground(notificationId: String) {
        myInbox().document(notificationId).update("read", true)
    }

    // mark all as read button
    suspend fun markAllAsRead() {
        val unread = myInbox().whereEqualTo("read", false).get().await()
        if (unread.isEmpty) return
        val batch = db.batch()
        unread.documents.forEach { batch.update(it.reference, "read", true) }
        batch.commit().await()
    }
}