package com.example.jnckitchen.data

import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Turns any Firestore collection or query into a live Flow.
 * Every time data changes on any phone, a new list is emitted.
 * Usage: db.collection("...").asFlow(Item::class.java)
 */
fun <T : Any> Query.asFlow(clazz: Class<T>): Flow<List<T>> = callbackFlow {
    val registration = addSnapshotListener { snap, error ->
        if (error != null) {
            close(error)
            return@addSnapshotListener
        }
        trySend(snap?.toObjects(clazz).orEmpty())
    }
    awaitClose { registration.remove() }
}