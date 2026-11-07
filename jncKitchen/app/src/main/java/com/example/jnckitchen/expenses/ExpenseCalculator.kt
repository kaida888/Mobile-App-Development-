package com.example.jnckitchen.expenses

import com.example.jnckitchen.data.CartItem
import com.example.jnckitchen.data.Expense
import com.example.jnckitchen.data.Settlement
import kotlin.math.roundToLong

// one row on the split page ("from" owes "to")
data class Debt(
    val from: String,  // who owes
    val to: String,  // who gets the money
    val amountCents: Long  // in cents so no rounding problems
) {
    // for showing, 2550 -> 25.5
    val amount: Double get() = amountCents / 100.0
}

// the you owe / you are owed box
data class MyBalance(
    val oweCents: Long,  // what I owe
    val owedCents: Long  // what people owe me
) {
    val owe: Double get() = oweCents / 100.0
    val owed: Double get() = owedCents / 100.0
}

// split bill + who owes who
// each expense has an amount per person in shares
// no firebase here so it can be tested
object ExpenseCalculator {

    // splits equally in cents
    // leftover cent goes to the payer so the total matches the receipt
    // ex: 10 yuan / 3 paid by A -> A 3.34, B 3.33, C 3.33
    // if the payer isnt joining, the first joiners get it
    fun splitEqually(totalCents: Long, joinerIds: List<String>, payerId: String): Map<String, Long> {
        val joiners = joinerIds.distinct()
        if (joiners.isEmpty() || totalCents <= 0) return emptyMap()

        val each = totalCents / joiners.size
        var leftover = totalCents % joiners.size
        val shares = joiners.associateWith { each }.toMutableMap()

        if (payerId in shares) {
            shares[payerId] = shares.getValue(payerId) + leftover
        } else {
            for (person in joiners) {
                if (leftover == 0L) break
                shares[person] = shares.getValue(person) + 1
                leftover--
            }
        }
        return shares
    }

    // the line under the shared cart (Nicole 35.25 · Rere 23.25...)
    // price x quantity split between the joiners, added up per person
    // personal items are skipped
    fun calculateCartShares(cartItems: List<CartItem>): Map<String, Double> {
        val total = mutableMapOf<String, Long>()
        for (item in cartItems.filter { it.shared }) {
            val split = splitEqually(itemCents(item), item.joinerIds, item.paidBy.ifEmpty { item.boughtBy })
            for ((person, cents) in split) {
                total[person] = (total[person] ?: 0L) + cents
            }
        }
        return total.mapValues { it.value / 100.0 }
    }

    // shared cart total
    fun cartTotal(cartItems: List<CartItem>): Double =
        cartItems.filter { it.shared }.sumOf { itemCents(it) } / 100.0

    // expense for a ticked shared item
    // payerId = whoever paid
    fun expenseForCartItem(item: CartItem, payerId: String): Expense {
        val cents = itemCents(item)
        return Expense(
            paidBy = payerId,
            amount = cents / 100.0,
            shares = splitEqually(cents, item.joinerIds, payerId).mapValues { it.value / 100.0 },
            note = item.name,
            source = "cart"
        )
    }

    // split page: one row per pair
    // ex: Nicole owes Rere 30, Rere owes Nicole 6 -> Nicole owes Rere 24
    // settlements count too (unless undone)
    fun calculateBalances(expenses: List<Expense>, settlements: List<Settlement> = emptyList()): List<Debt> {
        // owes[a to b] = how much a owes b
        val owes = mutableMapOf<Pair<String, String>, Long>()

        for (expense in expenses) {
            if (expense.paidBy.isEmpty() || expense.shares.isEmpty()) continue  // skip empty ones
            for ((person, amount) in expense.shares) {
                if (person == expense.paidBy) continue  // payer doesnt owe themselves
                val key = person to expense.paidBy
                owes[key] = (owes[key] ?: 0L) + toCents(amount)
            }
        }

        // settlement = fromUser paid back, so flip it
        for (settlement in settlements) {
            if (settlement.undone) continue
            val key = settlement.toUser to settlement.fromUser
            owes[key] = (owes[key] ?: 0L) + toCents(settlement.amount)
        }

        // put both directions together and keep the difference
        val rows = mutableListOf<Debt>()
        val people = owes.keys.flatMap { listOf(it.first, it.second) }.distinct().sorted()
        for (i in people.indices) {
            for (j in i + 1 until people.size) {
                val a = people[i]
                val b = people[j]
                val net = (owes[a to b] ?: 0L) - (owes[b to a] ?: 0L)
                when {
                    net > 0 -> rows += Debt(from = a, to = b, amountCents = net)
                    net < 0 -> rows += Debt(from = b, to = a, amountCents = -net)
                }
            }
        }
        return rows.sortedByDescending { it.amountCents }
    }

    // adds up my rows for the box
    fun myBalance(rows: List<Debt>, myId: String): MyBalance =
        MyBalance(
            oweCents = rows.filter { it.from == myId }.sumOf { it.amountCents },
            owedCents = rows.filter { it.to == myId }.sumOf { it.amountCents }
        )

    // balance per person in cents
    // + = people owe them, - = they owe
    fun balances(expenses: List<Expense>): Map<String, Long> {
        val balance = mutableMapOf<String, Long>()
        for (expense in expenses) {
            if (expense.paidBy.isEmpty() || expense.shares.isEmpty()) continue  // skip empty ones

            for ((person, amount) in expense.shares) {
                val share = toCents(amount)
                // person owes their share, payer gets it back
                // (cancels out if the payer has a share too)
                balance[person] = (balance[person] ?: 0L) - share
                balance[expense.paidBy] = (balance[expense.paidBy] ?: 0L) + share
            }
        }
        return balance.filterValues { it != 0L }
    }

    // checks if the shares add up to the total
    fun sharesAddUp(expense: Expense): Boolean =
        expense.shares.values.sumOf { toCents(it) } == toCents(expense.amount)

    // price x quantity in cents
    private fun itemCents(item: CartItem): Long = toCents(item.price) * item.quantity

    // money -> cents, 25.5 -> 2550 (rounding fixes 0.1 + 0.2 stuff)
    internal fun toCents(amount: Double): Long = (amount * 100).roundToLong()
}