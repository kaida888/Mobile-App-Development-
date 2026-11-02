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

// This is the household chat. Messages live at households/{householdId}/messages/{messageId}.
// Nicole's chat screen calls these functions, it never touches Firestore directly.
// (the security rules already allow only household members, like the other subcollections)
class ChatRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private fun messages(householdId: String) =
        db.collection("households").document(householdId).collection("messages")

    // This is the live chat. It gives a new list every time someone sends a message, on any phone.
    // The list is oldest first (newest at the bottom), and only the last [limit] messages are loaded.
    fun observeMessages(householdId: String, limit: Long = 100): Flow<List<Message>> = callbackFlow {
        val registration = messages(householdId)
            .orderBy("sentAt", Query.Direction.DESCENDING)   // (newest first, so "limit" keeps the newest ones)
            .limit(limit)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                // ESTIMATE = a message that is still sending gets the phone's time for now, instead of null.
                // (so it shows up right away with a time, and the server time replaces it after)
                val list = snap?.toObjects(Message::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .orEmpty()
                trySend(list.reversed())                     // (flip it so the newest is at the bottom)
            }
        awaitClose { registration.remove() }
    }

    // This sends a message as the logged-in user.
    // The message appears in observeMessages right away, even before the server gets it. (also offline)
    suspend fun sendMessage(householdId: String, text: String) {
        val uid = auth.currentUser?.uid ?: error("Not signed in")
        val cleanText = ChatText.clean(text)
            ?: throw IllegalArgumentException("Message is empty or too long")

        // The sender's name is saved with the message, so the screen doesn't need to load every user.
        val name = db.collection("users").document(uid).get().await().getString("name").orEmpty()

        val message = Message(senderId = uid, senderName = name, text = cleanText)
        // (no await here on purpose, so the screen doesn't freeze when the internet is slow)
        messages(householdId).add(message)
            .addOnFailureListener { error -> Log.w(TAG, "Could not send the message", error) }
    }

    companion object {
        private const val TAG = "ChatRepository"
    }
}