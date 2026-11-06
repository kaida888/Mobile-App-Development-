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

// personal cart + shared cart: households/{householdId}/cartItems
// ticking a shared item makes an expense, so the split still counts
// after clear bought items
class CartRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private fun cart(householdId: String) =
        db.collection("households").document(householdId).collection("cartItems")

    private fun expenses(householdId: String) =
        db.collection("households").document(householdId).collection("expenses")

    private fun uid(): String = auth.currentUser?.uid ?: error("Not signed in")

    // my personal cart (live)
    fun observePersonalCart(householdId: String): Flow<List<CartItem>> =
        cart(householdId)
            .whereEqualTo("shared", false)
            .whereEqualTo("ownerId", uid())
            .asFlow(CartItem::class.java)

    // the shared cart (live)
    fun observeSharedCart(householdId: String): Flow<List<CartItem>> =
        cart(householdId)
            .whereEqualTo("shared", true)
            .asFlow(CartItem::class.java)

    // adds to my personal cart (no price)
    suspend fun addPersonalItem(householdId: String, name: String, unitSize: Double, unit: String, quantity: Int): String =
        add(householdId, CartItem(name = name, shared = false, unitSize = unitSize, unit = unit, quantity = quantity))

    // adds to the shared cart with price + who's joining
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

    // - / + buttons, never below 1
    // if its bought, update the expense too
    suspend fun setQuantity(householdId: String, item: CartItem, quantity: Int) {
        val updated = item.copy(quantity = quantity.coerceAtLeast(1))
        val batch = db.batch()
        batch.update(cart(householdId).document(item.id), "quantity", updated.quantity)
        updateExpenseIfBought(householdId, updated, batch)
        batch.commit().await()
    }

    // who's joining a shared item
    // if its bought, update the expense too
    suspend fun setJoiners(householdId: String, item: CartItem, joinerIds: List<String>) {
        require(joinerIds.isNotEmpty()) { "Choose who's joining" }
        val updated = item.copy(joinerIds = joinerIds.distinct())
        val batch = db.batch()
        batch.update(cart(householdId).document(item.id), "joinerIds", updated.joinerIds)
        updateExpenseIfBought(householdId, updated, batch)
        batch.commit().await()
    }

    // who paid for a shared item
    // if its bought, update the expense too
    suspend fun setPaidBy(householdId: String, item: CartItem, paidBy: String) {
        require(item.id.isNotEmpty()) { "Item has no id" }
        require(paidBy.isNotEmpty()) { "Choose who paid" }
        val updated = item.copy(paidBy = paidBy)
        val batch = db.batch()
        batch.update(cart(householdId).document(item.id), "paidBy", paidBy)
        updateExpenseIfBought(householdId, updated, batch)
        batch.commit().await()
    }

    // price for 1 item (add missing to cart starts at 0)
    // if its bought, make/update/remove the expense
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

    // tick or untick an item
    // shared + has price -> ticking makes an expense, unticking deletes it
    // both in one batch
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

    // deletes it (screen keeps a copy for undo)
    suspend fun deleteItem(householdId: String, itemId: String) {
        cart(householdId).document(itemId).delete().await()
    }

    // undo, same id
    suspend fun restoreItem(householdId: String, item: CartItem) {
        require(item.id.isNotEmpty()) { "Item has no id" }
        cart(householdId).document(item.id).set(item).await()
    }

    // "put it in the fridge?" -> yes
    // makes a fridge item (shared cart -> shared shelf) and marks it in fridge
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

    // add missing to cart button on a recipe
    // adds whats missing (or the rest if not enough) to my personal cart
    // skips stuff already in the cart, returns how many got added
    suspend fun addMissingToCart(householdId: String, match: RecipeMatch): Int {
        val me = uid()
        val myCart = cart(householdId)
            .whereEqualTo("shared", false)
            .whereEqualTo("ownerId", me)
            .get().await()
            .toObjects(CartItem::class.java)

        val lines = MissingToCart.cartLines(match, myCart)
        if (lines.isEmpty()) return 0

        // all in one batch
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

    // clear bought items (personal)
    suspend fun clearBoughtPersonal(householdId: String) =
        clearChecked(cart(householdId).whereEqualTo("shared", false).whereEqualTo("ownerId", uid()))

    // clear bought items (shared)
    suspend fun clearBoughtShared(householdId: String) =
        clearChecked(cart(householdId).whereEqualTo("shared", true))

    // updates the expense after quantity/joiners/payer change
    private fun updateExpenseIfBought(householdId: String, item: CartItem, batch: WriteBatch) {
        if (!item.shared || !item.checked || item.expenseId.isEmpty()) return
        val expense = ExpenseCalculator.expenseForCartItem(item, item.paidBy.ifEmpty { item.boughtBy })
        batch.update(
            expenses(householdId).document(item.expenseId),
            mapOf("paidBy" to expense.paidBy, "amount" to expense.amount, "shares" to expense.shares)
        )
    }

    // checks a new item and saves it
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

    // deletes all ticked items at once
    private suspend fun clearChecked(cartQuery: Query) {
        val ticked = cartQuery.whereEqualTo("checked", true).get().await()
        if (ticked.isEmpty) return
        val batch = db.batch()
        ticked.documents.forEach { batch.delete(it.reference) }
        batch.commit().await()
    }
}