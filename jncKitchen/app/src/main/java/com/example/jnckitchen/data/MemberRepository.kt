package com.example.jnckitchen.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

// household members + their status
class MemberRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    // live list of members, updates when someone changes status/joins/leaves
    fun observeMembers(householdId: String): Flow<List<User>> =
        db.collection("users").whereEqualTo("householdId", householdId).asFlow(User::class.java)

    // sets my status ("" to clear it)
    suspend fun setStatus(status: String) {
        val clean = status.trim().lowercase()
        require(clean.isEmpty() || clean in MemberStatuses.IDS) { "Unknown status: $status" }
        val uid = auth.currentUser?.uid ?: error("Not signed in")
        db.collection("users").document(uid).update("status", clean).await()
    }
}