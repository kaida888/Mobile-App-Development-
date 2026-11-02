package com.example.jnckitchen.data

import com.example.jnckitchen.util.InviteCodeGenerator
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Households and invite codes.
 *
 *   households/{householdId}   -> { name, inviteCode, memberIds }   (members can read it)
 *   inviteCodes/{CODE}         -> { householdId }                   (readable only by exact code, never listed)
 *
 * Joining reads inviteCodes/{CODE} directly. It never searches the households collection,
 * because the security rules do not allow browsing other households.
 */
class HouseholdRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private val households = db.collection("households")
    private val inviteCodes = db.collection("inviteCodes")

    /**
     * Create a household. The creator becomes the first member and gets a fresh invite code.
     * The household and its code are saved together in one batch, so you never get one without the other.
     */
    suspend fun createHousehold(name: String): HouseholdId {
        val uid = auth.currentUser?.uid ?: error("Not signed in")
        val cleanName = name.trim()
        val ref = households.document()

        repeat(MAX_CODE_ATTEMPTS) {
            val code = InviteCodeGenerator.generate()
            val household = HouseholdId(name = cleanName, inviteCode = code, memberIds = listOf(uid))

            val batch = db.batch()
            batch.set(ref, household)
            batch.set(inviteCodes.document(code), mapOf("householdId" to ref.id))

            try {
                batch.commit().await()
            } catch (e: FirebaseFirestoreException) {
                // The rules refuse to overwrite an existing code, so a taken code shows up as
                // PERMISSION_DENIED. Try another code.
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) return@repeat
                throw e
            }

            db.collection("users").document(uid).update("householdId", ref.id).await()
            return household.copy(id = ref.id)
        }
        error("Could not create the household. Check your internet and the Firestore rules, then try again.")
    }

    /** Join with a code. Throws IllegalArgumentException if the code does not exist. */
    suspend fun joinHousehold(code: String): HouseholdId {
        val uid = auth.currentUser?.uid ?: error("Not signed in")
        val cleanCode = code.trim().uppercase()
        // Also stops "/" and other characters that cannot be part of a document id
        if (!CODE_FORMAT.matches(cleanCode)) throw IllegalArgumentException("Invalid invite code")

        // Direct lookup by document id (not a search)
        val codeDoc = inviteCodes.document(cleanCode).get().await()
        val householdId = codeDoc.getString("householdId")
            ?: throw IllegalArgumentException("Invalid invite code")

        val ref = households.document(householdId)
        // arrayUnion adds the user only once, even if they tap "join" twice
        ref.update("memberIds", FieldValue.arrayUnion(uid)).await()
        db.collection("users").document(uid).update("householdId", householdId).await()

        // Only possible now that we are a member
        return ref.get().await().toObject(HouseholdId::class.java)
            ?: error("Household not found")
    }

    /** Rename the household. Any member can do this. */
    suspend fun renameHousehold(householdId: String, newName: String) {
        val cleanName = newName.trim()
        require(cleanName.isNotEmpty()) { "Name cannot be empty" }
        households.document(householdId).update("name", cleanName).await()
    }

    /** Leave the household. Things you added (items, expenses) stay behind for the others. */
    suspend fun leaveHousehold(householdId: String) {
        val uid = auth.currentUser?.uid ?: error("Not signed in")
        households.document(householdId).update("memberIds", FieldValue.arrayRemove(uid)).await()
        db.collection("users").document(uid).update("householdId", "").await()
    }

    /** Live updates (e.g. when someone new joins). Only works for members of that household. */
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

    private companion object {
        const val MAX_CODE_ATTEMPTS = 5
        val CODE_FORMAT = Regex("[A-Z0-9]{4,12}")
    }
}
