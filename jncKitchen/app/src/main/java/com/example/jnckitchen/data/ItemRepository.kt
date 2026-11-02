package com.example.jnckitchen.data

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

// This is the fridge. Items live at households/{householdId}/items/{itemId}.
// Each item sits on one member's shelf (ownerId) or on the Shared shelf (ownerId = "").
// The screens call these functions, they never touch Firestore directly.
class ItemRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private fun items(householdId: String) =
        db.collection("households").document(householdId).collection("items")

    // This is the live list of everything in the fridge. (it updates on every phone)
    fun observeItems(householdId: String): Flow<List<Item>> =
        items(householdId).asFlow(Item::class.java)

    // This is the live list of one shelf. (ownerId = a user ID, or "" for the Shared shelf)
    fun observeShelf(householdId: String, ownerId: String): Flow<List<Item>> =
        items(householdId).whereEqualTo("ownerId", ownerId).asFlow(Item::class.java)

    // This adds an item. The category, name and amounts are checked first.
    // (boughtDate is today if the screen didn't set one)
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

    // This saves changes to an item. (the Edit item screen)
    suspend fun updateItem(householdId: String, item: Item) {
        require(item.id.isNotEmpty()) { "Item has no id" }
        items(householdId).document(item.id).set(check(item)).await()
    }

    // This changes only how many are left. (like after cooking, or the - / + buttons)
    // (0 or less deletes the item, because it's used up)
    suspend fun setQuantity(householdId: String, itemId: String, quantity: Double) {
        if (quantity <= 0) deleteItem(householdId, itemId)
        else items(householdId).document(itemId).update("quantity", quantity).await()
    }

    // This deletes an item. The screen should keep the item, so the Undo button can give it to restoreItem.
    suspend fun deleteItem(householdId: String, itemId: String) {
        items(householdId).document(itemId).delete().await()
    }

    // This puts a deleted item back with the same ID. (for the Undo button)
    suspend fun restoreItem(householdId: String, item: Item) {
        require(item.id.isNotEmpty()) { "Item has no id" }
        items(householdId).document(item.id).set(item).await()
    }

    // This checks and cleans an item before saving it.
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