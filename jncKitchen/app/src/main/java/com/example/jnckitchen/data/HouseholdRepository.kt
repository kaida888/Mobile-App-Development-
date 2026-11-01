package com.example.jnckitchen.data

import com.example.jnckitchen.util.InviteCodeGenerator
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class HouseholdRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private val households = db.collection("households")

    /** Create a household. The creator becomes the first member and gets a fresh invite code. */
    suspend fun createHousehold(name: String): HouseholdId {
        val uid = auth.currentUser?.uid ?: error("Not signed in")
        val ref = households.document()
        val household = HouseholdId(
            name = name.trim(),
            inviteCode = uniqueInviteCode(),
            memberIds = listOf(uid)
        )
        ref.set(household).await()
        db.collection("users").document(uid).update("householdId", ref.id).await()
        return household.copy(id = ref.id)
    }

    /** Join with a code. Throws IllegalArgumentException if no household has that code. */
    suspend fun joinHousehold(code: String): HouseholdId {
        val uid = auth.currentUser?.uid ?: error("Not signed in")
        val snap = households
            .whereEqualTo("inviteCode", code.trim().uppercase())
            .limit(1)
            .get()
            .await()
        val doc = snap.documents.firstOrNull()
            ?: throw IllegalArgumentException("Invalid invite code")

        // arrayUnion adds the user only once, even if they tap "join" twice
        doc.reference.update("memberIds", FieldValue.arrayUnion(uid)).await()
        db.collection("users").document(uid).update("householdId", doc.id).await()

        return doc.reference.get().await().toObject(HouseholdId::class.java)
            ?: error("Household not found")
    }

    /** Live updates (e.g. when someone new joins). */
    fun observeHousehold(householdId: String): Flow<HouseholdId?> = callbackFlow {
        val registration = households.document(householdId)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snap?.toObject(HouseholdId::class.java))
            }
        awaitClose { registration.remove() }
    }

    private suspend fun uniqueInviteCode(): String {
        repeat(5) {
            val code = InviteCodeGenerator.generate()
            val taken = !households.whereEqualTo("inviteCode", code)
                .limit(1).get().await().isEmpty
            if (!taken) return code
        }
        error("Could not generate a unique invite code")
    }
}
