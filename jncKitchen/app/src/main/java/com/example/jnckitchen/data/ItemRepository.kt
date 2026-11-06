package com.example.jnckitchen.data

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

// the fridge: households/{householdId}/items
// ownerId = whose shelf, "" = Shared
class ItemRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private fun items(householdId: String) =
        db.collection("households").document(householdId).collection("items")

    // gets all the items in the fridge (live)
    fun observeItems(householdId: String): Flow<List<Item>> =
        items(householdId).asFlow(Item::class.java)

    // one shelf only ("" = Shared)
    fun observeShelf(householdId: String, ownerId: String): Flow<List<Item>> =
        items(householdId).whereEqualTo("ownerId", ownerId).asFlow(Item::class.java)

    // adds an item, checks it first
    // boughtDate = today if empty
    suspend fun addItem(householdId: String, item: Item): String {
        val clean = check(item)
        val ref = items(householdId).document()
        ref.set(
            clean.copy(
                boughtDate = clean.boughtDate ?: Timestamp.now(),
                addedBy = auth.currentUser?.uid ?: error("Not signed in")
            )
        ).await()
        return ref.id
    }

    // saves the edited item
    suspend fun updateItem(householdId: String, item: Item) {
        require(item.id.isNotEmpty()) { "Item has no id" }
        items(householdId).document(item.id).set(check(item)).await()
    }

    // changes how many are left
    // 0 or less = used up, so delete it
    suspend fun setQuantity(householdId: String, itemId: String, quantity: Double) {
        if (quantity <= 0) deleteItem(householdId, itemId)
        else items(householdId).document(itemId).update("quantity", quantity).await()
    }

    // deletes it (screen keeps a copy for undo)
    suspend fun deleteItem(householdId: String, itemId: String) {
        items(householdId).document(itemId).delete().await()
    }

    // undo, puts it back with the same id
    suspend fun restoreItem(householdId: String, item: Item) {
        require(item.id.isNotEmpty()) { "Item has no id" }
        items(householdId).document(item.id).set(item).await()
    }

    // checks + cleans the item before saving
    private fun check(item: Item): Item {
        val name = item.name.trim()
        require(name.isNotEmpty()) { "Name is empty" }
        require(item.unitSize > 0) { "Amount per item must be more than 0" }
        require(item.quantity > 0) { "Quantity must be more than 0" }
        return item.copy(
            name = name,
            unit = item.unit.trim().ifEmpty { "pcs" },
            category = FridgeCategories.normalize(item.category)
        )
    }
}