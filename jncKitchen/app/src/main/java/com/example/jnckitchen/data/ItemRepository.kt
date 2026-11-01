package com.example.jnckitchen.data

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Fridge items live at: households/{householdId}/items/{itemId}
 * Rere's screens call these functions; they never touch Firestore directly.
 */
class ItemRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    private fun items(householdId: String) =
        db.collection("households").document(householdId).collection("items")

    /** Live list: emits a new list every time anything in the fridge changes on any phone. */
    fun observeItems(householdId: String): Flow<List<Item>> = callbackFlow {
        val registration = items(householdId).addSnapshotListener { snap, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            trySend(snap?.toObjects(Item::class.java).orEmpty())
        }
        awaitClose { registration.remove() }
    }

    suspend fun addItem(householdId: String, item: Item): String {
        val ref = items(householdId).document()
        ref.set(item.withTotal()).await()
        return ref.id
    }

    suspend fun updateItem(householdId: String, item: Item) {
        require(item.id.isNotEmpty()) { "Item has no id" }
        items(householdId).document(item.id).set(item.withTotal()).await()
    }

    suspend fun deleteItem(householdId: String, itemId: String) {
        items(householdId).document(itemId).delete().await()
    }

    /**
     * Take some from the SHARED pool. Only sharedItem (and the total) go down;
     * each owner's own quantity stays the same. The UI should stop the user
     * from taking more than what is left.
     */
    suspend fun useFromShared(householdId: String, itemId: String, amount: Double) {
        items(householdId).document(itemId).update(
            "sharedItem", FieldValue.increment(-amount),
            "totalQuantity", FieldValue.increment(-amount)
        ).await()
    }

    private fun Item.withTotal() = copy(totalQuantity = sharedItem + owners.sumOf { it.quantity })
}