package com.example.jnckitchen.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    val currentUserId: String? get() = auth.currentUser?.uid

    val isSignedIn: Boolean get() = auth.currentUser != null

    /** Creates the login AND the matching document in the "users" collection. */
    suspend fun signUp(name: String, email: String, password: String): User {
        val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val uid = result.user?.uid ?: error("Sign-up failed")
        val user = User(id = uid, name = name.trim())
        db.collection("users").document(uid).set(user).await()
        return user
    }

    suspend fun signIn(email: String, password: String) {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    fun signOut() = auth.signOut()

    suspend fun getUser(uid: String): User? =
        db.collection("users").document(uid).get().await().toObject(User::class.java)

    suspend fun getCurrentUser(): User? = currentUserId?.let { getUser(it) }
}