package com.example.jnckitchen.data

import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Profile and password features.
 * Name and avatar live in users/{uid}; the password is handled by Firebase Auth.
 */
class ProfileRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    private fun uid(): String = auth.currentUser?.uid ?: error("Not signed in")

    /**
     * Update name and/or avatar. Only the fields you pass are changed,
     * so householdId and fcmToken are never overwritten.
     * avatar is a String: a preset avatar id, or a small compressed image as text.
     */
    suspend fun updateProfile(name: String? = null, avatar: String? = null) {
        val changes = mutableMapOf<String, Any>()
        name?.trim()?.takeIf { it.isNotEmpty() }?.let { changes["name"] = it }
        avatar?.let { changes["avatar"] = it }
        if (changes.isEmpty()) return
        db.collection("users").document(uid()).update(changes).await()
    }

    /** Sends a "reset your password" email. Works from the login screen (not signed in). */
    suspend fun sendPasswordReset(email: String) {
        auth.sendPasswordResetEmail(email.trim()).await()
    }

    /**
     * Change password while signed in. Firebase requires the user to confirm their
     * current password first. A wrong current password throws an exception, so catch it in the UI.
     */
    suspend fun changePassword(currentPassword: String, newPassword: String) {
        val user = auth.currentUser ?: error("Not signed in")
        val email = user.email ?: error("This account has no email")
        require(newPassword.length >= 6) { "Password must be at least 6 characters" }
        user.reauthenticate(EmailAuthProvider.getCredential(email, currentPassword)).await()
        user.updatePassword(newPassword).await()
    }
}