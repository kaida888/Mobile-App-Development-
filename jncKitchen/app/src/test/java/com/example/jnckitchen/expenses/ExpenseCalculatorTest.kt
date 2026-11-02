package com.example.jnckitchen.expenses

import com.example.jnckitchen.data.CartItem
import com.example.jnckitchen.data.Expense
import com.example.jnckitchen.data.Settlement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// These are the tests for ExpenseCalculator. (right click this file -> Run to check them)
// The people are just called "A", "B" and "C" here, in the app they are user IDs.
// (money numbers are checked with ", 0.001" at the end, JUnit wants that for decimals)
class ExpenseCalculatorTest {

    // These are small helpers so each test is shorter. (the amount is the total of the shares)
    private fun expense(paidBy: String, vararg shares: Pair<String, Double>) =
        Expense(paidBy = paidBy, amount = shares.sumOf { it.second }, shares = shares.toMap())

    private fun shared(name: String, price: Double, vararg joiners: String, quantity: Int = 1) =
        CartItem(name = name, shared = true, price = price, quantity = quantity, joinerIds = joiners.toList())

    // This checks the equal split, and that the leftover cent goes to the payer.
    @Test
    fun leftoverCentGoesToPayer() {
        val split = ExpenseCalculator.splitEqually(1000, listOf("A", "B", "C"), payerId = "A")
        assertEquals(mapOf("A" to 334L, "B" to 333L, "C" to 333L), split)
    }

    // This checks the leftover cents when the payer isn't joining. (they go to the first joiners)
    @Test
    fun leftoverWhenPayerIsNotJoining() {
        val split = ExpenseCalculator.splitEqually(1001, listOf("B", "C", "D"), payerId = "A")
        assertEquals(mapOf("B" to 334L, "C" to 334L, "D" to 333L), split)
        assertEquals(1001L, split.values.sum())
    }

    // This checks the Shared cart line from the design. (Nicole ¥35.25 · Rere ¥23.25 · Jea ¥21.75 · Cat ¥15.75)
    @Test
    fun cartSharesMatchTheDesign() {
        val cart = listOf(
            shared("Rice", 45.0, "N", "R", "J", "C"),
            shared("Eggs", 15.0, "N", "R"),
            shared("Dish soap", 18.0, "N", "R", "J", "C"),
            shared("Soy sauce", 12.0, "N", "J"),
            shared("Cabbage", 6.0, "N"),
            CartItem(name = "My snack", shared = false, price = 99.0)   // (Personal cart, not counted)
        )
        assertEquals(mapOf("N" to 35.25, "R" to 23.25, "J" to 21.75, "C" to 15.75), ExpenseCalculator.calculateCartShares(cart))
        assertEquals(96.0, ExpenseCalculator.cartTotal(cart), 0.001)
    }

    // This checks that the quantity is counted. (2 x ¥7.50 between 2 people = ¥7.50 each)
    @Test
    fun quantityIsCounted() {
        val shares = ExpenseCalculator.calculateCartShares(listOf(shared("Milk", 7.5, "A", "B", quantity = 2)))
        assertEquals(mapOf("A" to 7.5, "B" to 7.5), shares)
    }

    // This checks the expense made when a Shared cart item is ticked.
    @Test
    fun expenseForTickedCartItem() {
        val expense = ExpenseCalculator.expenseForCartItem(shared("Rice", 10.0, "A", "B", "C"), payerId = "B")
        assertEquals("B", expense.paidBy)
        assertEquals(10.0, expense.amount, 0.001)
        assertEquals(mapOf("A" to 3.33, "B" to 3.34, "C" to 3.33), expense.shares)
        assertEquals("cart", expense.source)
        assertTrue(ExpenseCalculator.sharesAddUp(expense))
    }

    // This checks the normal case: A paid, and each person has their own amount.
    @Test
    fun oneRowPerPerson() {
        val rows = ExpenseCalculator.calculateBalances(listOf(expense("A", "A" to 10.0, "B" to 30.0, "C" to 10.0)))
        assertEquals(listOf(Debt("B", "A", 3000), Debt("C", "A", 1000)), rows)
    }

    // This checks that two directions become one row. (B owes A 10, A owes B 25 -> A owes B 15)
    @Test
    fun onePairOneRow() {
        val rows = ExpenseCalculator.calculateBalances(
            listOf(
                expense("A", "A" to 10.0, "B" to 10.0),
                expense("B", "A" to 25.0, "B" to 5.0)
            )
        )
        assertEquals(listOf(Debt("A", "B", 1500)), rows)
    }

    // This checks that people who never shared anything don't get a row.
    // (B owes A and C owes B, but C doesn't owe A)
    @Test
    fun onlyRealPairs() {
        val rows = ExpenseCalculator.calculateBalances(listOf(expense("A", "B" to 10.0), expense("B", "C" to 10.0)))
        assertEquals(setOf(Debt("B", "A", 1000), Debt("C", "B", 1000)), rows.toSet())
    }

    // This checks that a settlement takes the row away, and Undo brings it back.
    @Test
    fun settleUpAndUndo() {
        val expenses = listOf(expense("R", "N" to 24.0, "R" to 24.0))
        val settled = Settlement(fromUser = "N", toUser = "R", amount = 24.0)

        assertEquals(listOf(Debt("N", "R", 2400)), ExpenseCalculator.calculateBalances(expenses))
        assertTrue(ExpenseCalculator.calculateBalances(expenses, listOf(settled)).isEmpty())
        assertEquals(listOf(Debt("N", "R", 2400)), ExpenseCalculator.calculateBalances(expenses, listOf(settled.copy(undone = true))))
    }

    // This checks the "You owe / You are owed" box.
    @Test
    fun myBalanceBox() {
        val rows = listOf(Debt("me", "R", 2400), Debt("C", "me", 3600), Debt("J", "me", 2400), Debt("R", "J", 3000))
        val box = ExpenseCalculator.myBalance(rows, "me")
        assertEquals(24.0, box.owe, 0.001)
        assertEquals(60.0, box.owed, 0.001)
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
        val rows = ExpenseCalculator.calculateBalances(listOf(Expense(paidBy = "A", amount = 10.0)))
        assertTrue(rows.isEmpty())
    }
}