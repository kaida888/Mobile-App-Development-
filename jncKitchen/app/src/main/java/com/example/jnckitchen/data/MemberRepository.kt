package com.example.jnckitchen.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

// This is the household members and their status. ("Who's home" and the House screen)
// The status is saved at users/{uid}.status, like "studying".
class MemberRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    // This is the live list of members in a household, with name, avatar and status.
    // (it updates on every phone when someone changes their status, joins or leaves)
    fun observeMembers(householdId: String): Flow<List<User>> =
        db.collection("users").whereEqualTo("householdId", householdId).asFlow(User::class.java)

    // This sets the signed-in user's status. (one of MemberStatuses.IDS, or "" to clear it)
    suspend fun setStatus(status: String) {
        val clean = status.trim().lowercase()
        require(clean.isEmpty() || clean in MemberStatuses.IDS) { "Unknown status: $status" }
        val uid = auth.currentUser?.uid ?: error("Not signed in")
        db.collection("users").document(uid).update("status", clean).await()
    }
}