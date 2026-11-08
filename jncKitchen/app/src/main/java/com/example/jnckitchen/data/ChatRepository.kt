package com.example.jnckitchen.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

// household chat: households/{householdId}/messages
class ChatRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private fun messages(householdId: String) =
        db.collection("households").document(householdId).collection("messages")

    // live chat, oldest first, only the last [limit] messages
    fun observeMessages(householdId: String, limit: Long = 100): Flow<List<Message>> = callbackFlow {
        val registration = messages(householdId)
            .orderBy("sentAt", Query.Direction.DESCENDING)  // newest first so limit keeps the newest
            .limit(limit)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                // ESTIMATE = sending messages use the phone time for now
                val list = snap?.toObjects(Message::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .orEmpty()
                trySend(list.reversed())  // flip so newest is at the bottom
            }
        awaitClose { registration.remove() }
    }

    // sends a message as me
    // shows up right away, even offline
    suspend fun sendMessage(householdId: String, text: String) {
        val uid = auth.currentUser?.uid ?: error("Not signed in")
        val cleanText = ChatText.clean(text)
            ?: throw IllegalArgumentException("Message is empty or too long")

        // save the name too so the screen doesnt need to load users
        val name = db.collection("users").document(uid).get().await().getString("name").orEmpty()

        val message = Message(senderId = uid, senderName = name, text = cleanText)
        // no await so it doesnt freeze when internet is slow
        messages(householdId).add(message)
            .addOnFailureListener { error -> Log.w(TAG, "Could not send the message", error) }
    }

    companion object {
        private const val TAG = "ChatRepository"
    }
}