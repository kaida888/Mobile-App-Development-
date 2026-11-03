package com.example.jnckitchen.data

import com.example.jnckitchen.expenses.ExpenseCalculator
import com.example.jnckitchen.suggestion.MissingToCart
import com.example.jnckitchen.suggestion.RecipeMatch
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.WriteBatch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

// This is the Personal cart and the Shared cart.
// Cart items live at households/{householdId}/cartItems/{itemId}.
// No real money is moved here. When a Shared cart item is ticked as bought, an expense is made for it
// (the person chosen in Paid by paid), so the split still counts after "Clear bought items".
class CartRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private fun cart(householdId: String) =
        db.collection("households").document(householdId).collection("cartItems")

    private fun expenses(householdId: String) =
        db.collection("households").document(householdId).collection("expenses")

    private fun uid(): String = auth.currentUser?.uid ?: error("Not signed in")

    // This is the live Personal cart of the signed-in user. (only their own items)
    fun observePersonalCart(householdId: String): Flow<List<CartItem>> =
        cart(householdId)
            .whereEqualTo("shared", false)
            .whereEqualTo("ownerId", uid())
            .asFlow(CartItem::class.java)

    // This is the live Shared cart of the household.
    fun observeSharedCart(householdId: String): Flow<List<CartItem>> =
        cart(householdId)
            .whereEqualTo("shared", true)
            .asFlow(CartItem::class.java)

    // This adds an item to the signed-in user's Personal cart. (no price or joiners)
    suspend fun addPersonalItem(householdId: String, name: String, unitSize: Double, unit: String, quantity: Int): String =
        add(householdId, CartItem(name = name, shared = false, unitSize = unitSize, unit = unit, quantity = quantity))

    // This adds an item to the Shared cart, with the price for one item and who's joining.
    // (joinerIds is usually everyone in the household, the screen can untick people)
    suspend fun addSharedItem(
        householdId: String, name: String, unitSize: Double, unit: String,
        quantity: Int, price: Double, joinerIds: List<String>, paidBy: String = ""
    ): String {
        require(price >= 0) { "Price can't be negative" }
        require(joinerIds.isNotEmpty()) { "Choose who's joining" }
        return add(
            householdId,
            CartItem(
                name = name, shared = true, unitSize = unitSize, unit = unit,
                quantity = quantity, price = price, joinerIds = joinerIds.distinct(), paidBy = paidBy
            )
        )
    }

    // This changes how many to buy. (the - / + buttons, it never goes below 1)
    // If it's a Shared item that's already bought, its expense is changed too.
    suspend fun setQuantity(householdId: String, item: CartItem, quantity: Int) {
        val updated = item.copy(quantity = quantity.coerceAtLeast(1))
        val batch = db.batch()
        batch.update(cart(householdId).document(item.id), "quantity", updated.quantity)
        updateExpenseIfBought(householdId, updated, batch)
        batch.commit().await()
    }

    // This changes who's joining a Shared cart item.
    // If it's already bought, its expense is changed too.
    suspend fun setJoiners(householdId: String, item: CartItem, joinerIds: List<String>) {
        require(joinerIds.isNotEmpty()) { "Choose who's joining" }
        val updated = item.copy(joinerIds = joinerIds.distinct())
        val batch = db.batch()
        batch.update(cart(householdId).document(item.id), "joinerIds", updated.joinerIds)
        updateExpenseIfBought(householdId, updated, batch)
        batch.commit().await()
    }

    // This changes who paid for a Shared cart item.
    // If it's already bought, its expense is changed too.
    suspend fun setPaidBy(householdId: String, item: CartItem, paidBy: String) {
        require(item.id.isNotEmpty()) { "Item has no id" }
        require(paidBy.isNotEmpty()) { "Choose who paid" }
        val updated = item.copy(paidBy = paidBy)
        val batch = db.batch()
        batch.update(cart(householdId).document(item.id), "paidBy", paidBy)
        updateExpenseIfBought(householdId, updated, batch)
        batch.commit().await()
    }

    // This changes the price for one item. (like after "Add missing to cart", which starts at 0)
    // If it's a Shared item that's already bought, its expense is made, changed or removed too.
    suspend fun setPrice(householdId: String, item: CartItem, price: Double) {
        require(item.id.isNotEmpty()) { "Item has no id" }
        require(price >= 0) { "Price can't be negative" }
        val updated = item.copy(price = price)
        val itemRef = cart(householdId).document(item.id)
        val batch = db.batch()
        batch.update(itemRef, "price", price)

        if (item.shared && item.checked) {
            when {
                price == 0.0 && item.expenseId.isNotEmpty() -> {
                    batch.delete(expenses(householdId).document(item.expenseId))
                    batch.update(itemRef, "expenseId", "")
                }
                price > 0 && item.expenseId.isEmpty() -> {
                    val expenseRef = expenses(householdId).document()
                    val payer = item.paidBy.ifEmpty { item.boughtBy.ifEmpty { uid() } }
                    batch.set(expenseRef, ExpenseCalculator.expenseForCartItem(updated, payer).copy(date = Timestamp.now()))
                    batch.update(itemRef, "expenseId", expenseRef.id)
                }
                else -> updateExpenseIfBought(householdId, updated, batch)
            }
        }
        batch.commit().await()
    }

    // This ticks an item as bought, or un-ticks it.
    // For a Shared item with a price, ticking it also makes an expense (paidBy paid, or the signed-in user if no one was chosen),
    // and un-ticking it deletes that expense again. Both happen together.
    suspend fun setChecked(householdId: String, item: CartItem, checked: Boolean) {
        require(item.id.isNotEmpty()) { "Item has no id" }
        val itemRef = cart(householdId).document(item.id)
        val batch = db.batch()

        if (checked) {
            val me = uid()
            var expenseId = ""
            if (item.shared && item.price > 0 && item.expenseId.isEmpty()) {
                val expenseRef = expenses(householdId).document()
                batch.set(expenseRef, ExpenseCalculator.expenseForCartItem(item, item.paidBy.ifEmpty { me }).copy(date = Timestamp.now()))
                expenseId = expenseRef.id
            }
            batch.update(itemRef, mapOf("checked" to true, "boughtBy" to me, "expenseId" to expenseId.ifEmpty { item.expenseId }))
        } else {
            if (item.expenseId.isNotEmpty()) {
                batch.delete(expenses(householdId).document(item.expenseId))
            }
            batch.update(itemRef, mapOf("checked" to false, "boughtBy" to "", "expenseId" to ""))
        }
        batch.commit().await()
    }

    // This deletes an item. The screen should keep the item, so the Undo button can give it to restoreItem.
    suspend fun deleteItem(householdId: String, itemId: String) {
        cart(householdId).document(itemId).delete().await()
    }

    // This puts a deleted item back with the same ID. (for the Undo button)
    suspend fun restoreItem(householdId: String, item: CartItem) {
        require(item.id.isNotEmpty()) { "Item has no id" }
        cart(householdId).document(item.id).set(item).await()
    }

    // This is "Put it in the fridge?" -> Yes.
    // It makes a fridge item with the same name and amounts (Shared cart -> Shared shelf,
    // Personal cart -> the owner's shelf), and marks the cart item as "In fridge". Both happen together.
    suspend fun moveToFridge(
        householdId: String, item: CartItem,
        category: String = "other", expiryDate: Timestamp? = null
    ): String {
        require(item.id.isNotEmpty()) { "Item has no id" }
        val fridgeRef = db.collection("households").document(householdId).collection("items").document()
        val fridgeItem = Item(
            name = item.name,
            category = FridgeCategories.normalize(category),
            unitSize = item.unitSize,
            unit = item.unit,
            quantity = item.quantity.toDouble(),
            boughtDate = Timestamp.now(),
            expiryDate = expiryDate,
            ownerId = if (item.shared) "" else item.ownerId,
            addedBy = uid()
        )
        val batch = db.batch()
        batch.set(fridgeRef, fridgeItem)
        batch.update(cart(householdId).document(item.id), "inFridge", true)
        batch.commit().await()
        return fridgeRef.id
    }

    // This is the "Add missing to cart" button on a recipe.
    // It adds what's missing (and the rest of what's not enough) to the signed-in user's Personal cart.
    // Food that's already waiting in the cart is skipped. It gives back how many were added (0 = nothing new).
    suspend fun addMissingToCart(householdId: String, match: RecipeMatch): Int {
        val me = uid()
        val myCart = cart(householdId)
            .whereEqualTo("shared", false)
            .whereEqualTo("ownerId", me)
            .get().await()
            .toObjects(CartItem::class.java)

        val lines = MissingToCart.cartLines(match, myCart)
        if (lines.isEmpty()) return 0

        // All the lines are saved together. (so it's never half added)
        val batch = db.batch()
        for (line in lines) {
            val item = CartItem(
                name = line.name, shared = false, ownerId = me,
                unitSize = line.unitSize, unit = line.unit, quantity = line.quantity, addedBy = me
            )
            batch.set(cart(householdId).document(), item)
        }
        batch.commit().await()
        return lines.size
    }

    // This removes the ticked items from the signed-in user's Personal cart. ("Clear bought items")
    suspend fun clearBoughtPersonal(householdId: String) =
        clearChecked(cart(householdId).whereEqualTo("shared", false).whereEqualTo("ownerId", uid()))

    // This removes the ticked items from the Shared cart. ("Clear bought items")
    suspend fun clearBoughtShared(householdId: String) =
        clearChecked(cart(householdId).whereEqualTo("shared", true))

    // This rewrites the expense of a bought Shared item after its quantity or joiners change.
    // (the payer and the date stay the same)
    private fun updateExpenseIfBought(householdId: String, item: CartItem, batch: WriteBatch) {
        if (!item.shared || !item.checked || item.expenseId.isEmpty()) return
        val expense = ExpenseCalculator.expenseForCartItem(item, item.paidBy.ifEmpty { item.boughtBy })
        batch.update(
            expenses(householdId).document(item.expenseId),
            mapOf("paidBy" to expense.paidBy, "amount" to expense.amount, "shares" to expense.shares)
        )
    }

    // This checks a new item and saves it.
    private suspend fun add(householdId: String, item: CartItem): String {
        val name = item.name.trim()
        require(name.isNotEmpty()) { "Name is empty" }
        require(item.unitSize > 0) { "Unit size must be more than 0" }
        require(item.quantity >= 1) { "Quantity must be at least 1" }
        val me = uid()
        val ref = cart(householdId).document()
        ref.set(item.copy(name = name, unit = item.unit.trim().ifEmpty { "pcs" }, ownerId = me, addedBy = me)).await()
        return ref.id
    }

    // This deletes every ticked item in a cart, all at once.
    private suspend fun clearChecked(cartQuery: Query) {
        val ticked = cartQuery.whereEqualTo("checked", true).get().await()
        if (ticked.isEmpty) return
        val batch = db.batch()
        ticked.documents.forEach { batch.delete(it.reference) }
        batch.commit().await()
    }
}