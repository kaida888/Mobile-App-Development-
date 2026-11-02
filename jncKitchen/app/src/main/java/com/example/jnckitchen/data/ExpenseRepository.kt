package com.example.jnckitchen.data

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import com.example.jnckitchen.expenses.Debt
import com.example.jnckitchen.expenses.ExpenseCalculator

/**
 * Grocery split bill. Lives at: households/{householdId}/expenses/{expenseId}
 * This class only stores and loads expenses. Working out "who owes whom"
 * from this list is Cat's job.
 */
// Settle up lives at households/{householdId}/settlements/{settlementId}. (Cat)
class ExpenseRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private fun expenses(householdId: String) =
        db.collection("households").document(householdId).collection("expenses")

    private fun settlements(householdId: String) =
        db.collection("households").document(householdId).collection("settlements")

    private fun uid(): String = auth.currentUser?.uid ?: error("Not signed in")

    /** Newest first. */
    fun observeExpenses(householdId: String): Flow<List<Expense>> =
        expenses(householdId)
            .orderBy("date", Query.Direction.DESCENDING)
            .asFlow(Expense::class.java)

    suspend fun addExpense(householdId: String, expense: Expense): String {
        require(expense.amount > 0) { "Amount must be more than 0" }
        require(expense.shares.isNotEmpty()) { "Choose who shares this expense" }
        require(ExpenseCalculator.sharesAddUp(expense)) { "The amounts for each person must add up to the total" }
        val ref = expenses(householdId).document()
        ref.set(expense.copy(date = expense.date ?: Timestamp.now(), source = "manual")).await()
        return ref.id
    }

    suspend fun deleteExpense(householdId: String, expenseId: String) {
        expenses(householdId).document(expenseId).delete().await()
    }

    // This is the live list of settlements. The Split page gives it to ExpenseCalculator.calculateBalances
    // together with the expenses.
    fun observeSettlements(householdId: String): Flow<List<Settlement>> =
        settlements(householdId).asFlow(Settlement::class.java)

    // This is the "Settle up" button on a row. ("from" paid "to" back the amount of the row)
    // Only the two people in the row can do it. It gives back the new settlement ID (for Undo).
    suspend fun settleUp(householdId: String, debt: Debt): String {
        val me = uid()
        require(me == debt.from || me == debt.to) { "Only the two people in this row can settle it" }
        require(debt.amountCents > 0) { "Nothing to settle" }
        val ref = settlements(householdId).document()
        val settlement = Settlement(
            fromUser = debt.from,
            toUser = debt.to,
            amount = debt.amount,
            date = Timestamp.now()
        )
        ref.set(settlement).await()
        return ref.id
    }

    // This is "Settled · Undo". It doesn't delete the settlement, it marks it as undone,
    // so the row comes back on the Split page.
    // (settlementId is the ID that settleUp gave back)
    suspend fun undoSettle(householdId: String, settlementId: String) {
        val me = uid()
        val ref = settlements(householdId).document(settlementId)
        val settlement = ref.get().await().toObject(Settlement::class.java) ?: error("Settlement not found")
        require(me == settlement.fromUser || me == settlement.toUser) { "Only the two people in this row can undo it" }
        ref.update("undone", true).await()
    }
}