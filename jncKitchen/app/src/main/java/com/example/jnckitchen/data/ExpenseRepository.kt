package com.example.jnckitchen.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import com.example.jnckitchen.expenses.ExpenseCalculator

/**
 * Grocery split bill. Lives at: households/{householdId}/expenses/{expenseId}
 * This class only stores and loads expenses. Working out "who owes whom"
 * from this list is Cat's job.
 */
class ExpenseRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    private fun expenses(householdId: String) =
        db.collection("households").document(householdId).collection("expenses")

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
        ref.set(expense.copy(date = expense.date ?: Timestamp.now())).await()
        return ref.id
    }

    suspend fun deleteExpense(householdId: String, expenseId: String) {
        expenses(householdId).document(expenseId).delete().await()
    }
}