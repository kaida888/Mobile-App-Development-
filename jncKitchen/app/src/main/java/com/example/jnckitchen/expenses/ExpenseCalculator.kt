package com.example.jnckitchen.expenses

import com.example.jnckitchen.data.Expense
import kotlin.math.roundToLong

// This is one payment that someone needs to make. ("from" pays "to")
data class Debt(
    val from: String,        // The user ID of the person who pays
    val to: String,          // The user ID of the person who gets the money
    val amountCents: Long    // The amount in cents (fen), so there are no rounding errors
) {
    // The amount as a normal number for showing on screen. (2550 -> 25.5)
    val amount: Double get() = amountCents / 100.0
}

// This calculates who owes whom from the household expenses.
// Every expense has its own amount for each person in "shares". (like Jea 30, Rere 20)
// It doesn't connect to Firebase, the expenses are given from the repository.
object ExpenseCalculator {

    // This gives each person's balance in cents.
    // (positive = other people owe them money, negative = they owe other people)
    fun balances(expenses: List<Expense>): Map<String, Long> {
        val balance = mutableMapOf<String, Long>()
        for (expense in expenses) {
            if (expense.paidBy.isEmpty() || expense.shares.isEmpty()) continue   // (skip expenses that are not filled in)

            for ((person, amount) in expense.shares) {
                val share = toCents(amount)
                // The person owes their share, and the payer gets it back.
                // (if the payer also has a share, these two cancel out for them)
                balance[person] = (balance[person] ?: 0L) - share
                balance[expense.paidBy] = (balance[expense.paidBy] ?: 0L) + share
            }
        }
        return balance.filterValues { it != 0L }
    }

    // This gives the shortest list of payments that makes everyone even.
    // (the person who owes the most pays the person who is owed the most, again and again)
    fun settleUp(expenses: List<Expense>): List<Debt> {
        val balance = balances(expenses)
        val owes = balance.filterValues { it < 0 }.map { Person(it.key, -it.value) }.toMutableList()
        val owed = balance.filterValues { it > 0 }.map { Person(it.key, it.value) }.toMutableList()
        val payments = mutableListOf<Debt>()

        while (owes.isNotEmpty() && owed.isNotEmpty()) {
            owes.sortByDescending { it.cents }
            owed.sortByDescending { it.cents }
            val payer = owes[0]
            val receiver = owed[0]

            val pay = minOf(payer.cents, receiver.cents)
            payments += Debt(from = payer.id, to = receiver.id, amountCents = pay)
            payer.cents -= pay
            receiver.cents -= pay

            if (payer.cents == 0L) owes.removeAt(0)
            if (receiver.cents == 0L) owed.removeAt(0)
        }
        return payments
    }

    // This checks if the shares add up to the full amount.
    // (the expense screen should use this to stop saving a wrong split)
    fun sharesAddUp(expense: Expense): Boolean =
        expense.shares.values.sumOf { toCents(it) } == toCents(expense.amount)

    // This changes money to cents. (25.5 -> 2550, the rounding fixes Double problems like 0.1 + 0.2)
    internal fun toCents(amount: Double): Long = (amount * 100).roundToLong()

    // This is one person and how much money is left for them. (only used inside settleUp)
    private class Person(val id: String, var cents: Long)
}