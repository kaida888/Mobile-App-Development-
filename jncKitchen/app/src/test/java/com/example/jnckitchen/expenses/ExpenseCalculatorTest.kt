package com.example.jnckitchen.expenses

import com.example.jnckitchen.data.Expense
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// These are the tests for ExpenseCalculator. (right click this file -> Run to check them)
// The people are just called "A", "B" and "C" here, in the app they are user IDs.
class ExpenseCalculatorTest {

    // This is a small helper so each test is shorter. (the amount is the total of the shares)
    private fun expense(paidBy: String, vararg shares: Pair<String, Double>) =
        Expense(paidBy = paidBy, amount = shares.sumOf { it.second }, shares = shares.toMap())

    // This checks the normal case: A paid, and each person has their own amount.
    @Test
    fun differentAmountsPerPerson() {
        val debts = ExpenseCalculator.settleUp(listOf(expense("A", "A" to 10.0, "B" to 30.0, "C" to 10.0)))
        assertEquals(setOf(Debt("B", "A", 3000), Debt("C", "A", 1000)), debts.toSet())
    }

    // This checks that the payer doesn't owe anything if they have no share.
    @Test
    fun payerWithNoShare() {
        val debts = ExpenseCalculator.settleUp(listOf(expense("A", "B" to 12.5, "C" to 7.5)))
        assertEquals(setOf(Debt("B", "A", 1250), Debt("C", "A", 750)), debts.toSet())
    }

    // This checks that several expenses are added together. (B owes A 10, A owes B 25)
    @Test
    fun severalExpensesAddUp() {
        val debts = ExpenseCalculator.settleUp(
            listOf(
                expense("A", "A" to 10.0, "B" to 10.0),
                expense("B", "A" to 25.0, "B" to 5.0)
            )
        )
        assertEquals(listOf(Debt("A", "B", 1500)), debts)   // (25 - 10 = 15)
    }

    // This checks that two people who paid the same for each other end up even.
    @Test
    fun expensesCancelOut() {
        val debts = ExpenseCalculator.settleUp(listOf(expense("A", "B" to 20.0), expense("B", "A" to 20.0)))
        assertTrue(debts.isEmpty())
    }

    // This checks that the list of payments is as short as possible.
    // (B owes A 10 and C owes B 10, so C can just pay A directly)
    @Test
    fun shortestListOfPayments() {
        val debts = ExpenseCalculator.settleUp(listOf(expense("A", "B" to 10.0), expense("B", "C" to 10.0)))
        assertEquals(listOf(Debt("C", "A", 1000)), debts)
    }

    // This checks the balances. (everything always adds up to zero)
    @Test
    fun balancesAddUpToZero() {
        val balances = ExpenseCalculator.balances(listOf(expense("A", "A" to 3.33, "B" to 3.33, "C" to 3.34)))
        assertEquals(667L, balances["A"])
        assertEquals(-333L, balances["B"])
        assertEquals(-334L, balances["C"])
        assertEquals(0L, balances.values.sum())
    }

    // This checks the helper that tells the screen if the shares match the total.
    @Test
    fun sharesAddUpCheck() {
        assertTrue(ExpenseCalculator.sharesAddUp(Expense(paidBy = "A", amount = 50.0, shares = mapOf("A" to 30.0, "B" to 20.0))))
        assertFalse(ExpenseCalculator.sharesAddUp(Expense(paidBy = "A", amount = 50.0, shares = mapOf("A" to 30.0, "B" to 10.0))))
        assertTrue(ExpenseCalculator.sharesAddUp(Expense(paidBy = "A", amount = 0.3, shares = mapOf("A" to 0.1, "B" to 0.2))))  // (no Double rounding problem)
    }

    // This checks that an expense that is not filled in is skipped.
    @Test
    fun emptyExpenseIsSkipped() {
        val debts = ExpenseCalculator.settleUp(listOf(Expense(paidBy = "A", amount = 10.0)))
        assertTrue(debts.isEmpty())
    }
}