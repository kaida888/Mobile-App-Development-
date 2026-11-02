package com.example.jnckitchen.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import com.google.firebase.auth.GoogleAuthProvider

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

    /** Sign in with a Google ID token. Creates the users/{uid} document on first login. */
    suspend fun signInWithGoogle(idToken: String): User {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val firebaseUser = auth.signInWithCredential(credential).await().user
            ?: error("Google sign-in failed")
        val userRef = db.collection("users").document(firebaseUser.uid)
        userRef.get().await().toObject(User::class.java)?.let { return it }
        val user = User(id = firebaseUser.uid, name = firebaseUser.displayName ?: "")
        userRef.set(user).await()
        return user
    }

    fun signOut() = auth.signOut()

    suspend fun getUser(uid: String): User? =
        db.collection("users").document(uid).get().await().toObject(User::class.java)

    suspend fun getCurrentUser(): User? = currentUserId?.let { getUser(it) }
}