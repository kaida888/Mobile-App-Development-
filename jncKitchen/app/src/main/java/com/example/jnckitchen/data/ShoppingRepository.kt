package com.example.jnckitchen.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

/**
 * "To buy" list. Lives at: households/{householdId}/shopping/{itemId}
 * No prices here: prices are logged afterwards as an Expense.
 */
class ShoppingRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    private fun items(householdId: String) =
        db.collection("households").document(householdId).collection("shopping")

    /** Everything (both carts). */
    fun observeItems(householdId: String): Flow<List<ShoppingItem>> =
        items(householdId).asFlow(ShoppingItem::class.java)

    /** Shared cart: items the whole household buys together. */
    fun observeSharedItems(householdId: String): Flow<List<ShoppingItem>> =
        items(householdId)
            .whereEqualTo("shared", true)
            .asFlow(ShoppingItem::class.java)

    /** "My cart": the signed-in user's own items. */
    fun observeMyItems(householdId: String, userId: String): Flow<List<ShoppingItem>> =
        items(householdId)
            .whereEqualTo("shared", false)
            .whereEqualTo("addedBy", userId)
            .asFlow(ShoppingItem::class.java)

    suspend fun addItem(householdId: String, item: ShoppingItem): String {
        val ref = items(householdId).document()
        ref.set(item).await()
        return ref.id
    }

    suspend fun setChecked(householdId: String, itemId: String, checked: Boolean) {
        items(householdId).document(itemId).update("checked", checked).await()
    }

    /** Move an item between "My cart" (false) and the shared cart (true). */
    suspend fun setShared(householdId: String, itemId: String, shared: Boolean) {
        items(householdId).document(itemId).update("shared", shared).await()
    }

    suspend fun deleteItem(householdId: String, itemId: String) {
        items(householdId).document(itemId).delete().await()
    }

    /** Remove ticked-off items from the shared cart (e.g. after coming back from the store). */
    suspend fun clearCheckedShared(householdId: String) =
        clearChecked(items(householdId).whereEqualTo("shared", true))

    /** Remove ticked-off items from the user's own cart. */
    suspend fun clearCheckedMine(householdId: String, userId: String) =
        clearChecked(
            items(householdId)
                .whereEqualTo("shared", false)
                .whereEqualTo("addedBy", userId)
        )

    private suspend fun clearChecked(cart: Query) {
        val checked = cart.whereEqualTo("checked", true).get().await()
        val batch = db.batch()
        checked.documents.forEach { batch.delete(it.reference) }
        batch.commit().await()
    }
}