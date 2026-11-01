package com.example.jnckitchen.data

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

/**
 * Kitchen cleaning schedule (every Saturday).
 * Lives at: households/{householdId}/cleaning/{weekOf}
 * The week (e.g. "2026-W44") is the document id, so one week can only have one person on duty.
 */
class CleaningRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    private fun duties(householdId: String) =
        db.collection("households").document(householdId).collection("cleaning")

    fun observeDuties(householdId: String): Flow<List<CleaningDuty>> =
        duties(householdId).asFlow(CleaningDuty::class.java)

    /** Assign (or re-assign) a person to a week. */
    suspend fun setDuty(householdId: String, duty: CleaningDuty) {
        require(duty.weekOf.isNotBlank()) { "weekOf is empty" }
        duties(householdId).document(duty.weekOf).set(duty).await()
    }

    suspend fun markDone(householdId: String, weekOf: String, done: Boolean) {
        duties(householdId).document(weekOf).update("done", done).await()
    }

    suspend fun deleteDuty(householdId: String, weekOf: String) {
        duties(householdId).document(weekOf).delete().await()
    }
}