package com.example.jnckitchen.expenses

import com.example.jnckitchen.data.CartItem
import com.example.jnckitchen.data.Expense
import com.example.jnckitchen.data.Settlement
import kotlin.math.roundToLong

// This is one row on the Split page. ("from" owes "to")
data class Debt(
    val from: String,        // The user ID of the person who owes
    val to: String,          // The user ID of the person who gets the money
    val amountCents: Long    // The amount in cents (fen), so there are no rounding errors
) {
    // The amount as a normal number for showing on screen. (2550 -> 25.5)
    val amount: Double get() = amountCents / 100.0
}

// This is the "You owe ¥24 / You are owed ¥60" box on the Shop page and Home.
data class MyBalance(
    val oweCents: Long,      // The total I owe other people
    val owedCents: Long      // The total other people owe me
) {
    val owe: Double get() = oweCents / 100.0
    val owed: Double get() = owedCents / 100.0
}

// This calculates the split and who owes whom.
// Every expense has its own amount for each person in "shares". (like Jea 30, Rere 20)
// It doesn't connect to Firebase, the expenses and settlements are given from the repository.
object ExpenseCalculator {

    // This splits an amount equally between the joiners, in cents.
    // The leftover cent goes to the payer, so the total still matches the receipt.
    // (¥10 between 3 people paid by A -> A 3.34, B 3.33, C 3.33)
    // If the payer isn't joining, the leftover cents go to the first joiners instead.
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

    // This is the per-person line under the Shared cart. ("Nicole ¥35.25 · Rere ¥23.25 · ...")
    // Each item's price x quantity is split equally between the people joining it, then added up per person.
    // Personal cart items are skipped.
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

    // This is the total of the Shared cart. ("Total ¥96")
    fun cartTotal(cartItems: List<CartItem>): Double =
        cartItems.filter { it.shared }.sumOf { itemCents(it) } / 100.0

    // This makes the expense for a Shared cart item that was ticked as bought.
    // The person who ticked it is the one who paid.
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

    // This is the Split page: who owes whom, one row per pair of people.
    // (if Nicole owes Rere 30 and Rere owes Nicole 6, it's just one row: Nicole owes Rere 24)
    // Settled rows are taken away, unless the settlement was undone.
    fun calculateBalances(expenses: List<Expense>, settlements: List<Settlement> = emptyList()): List<Debt> {
        // owes[a to b] = how much a owes b in total, before taking away what b owes a
        val owes = mutableMapOf<Pair<String, String>, Long>()

        for (expense in expenses) {
            if (expense.paidBy.isEmpty() || expense.shares.isEmpty()) continue   // (skip expenses that are not filled in)
            for ((person, amount) in expense.shares) {
                if (person == expense.paidBy) continue   // (the payer doesn't owe themselves)
                val key = person to expense.paidBy
                owes[key] = (owes[key] ?: 0L) + toCents(amount)
            }
        }

        // A settlement means "fromUser paid toUser back", so it counts like toUser now owes fromUser.
        for (settlement in settlements) {
            if (settlement.undone) continue
            val key = settlement.toUser to settlement.fromUser
            owes[key] = (owes[key] ?: 0L) + toCents(settlement.amount)
        }

        // This puts both directions of each pair together and keeps only the difference.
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

    // This adds up my rows for the "You owe / You are owed" box.
    fun myBalance(rows: List<Debt>, myId: String): MyBalance =
        MyBalance(
            oweCents = rows.filter { it.from == myId }.sumOf { it.amountCents },
            owedCents = rows.filter { it.to == myId }.sumOf { it.amountCents }
        )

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

    // This checks if the shares add up to the full amount.
    // (the expense screen should use this to stop saving a wrong split)
    fun sharesAddUp(expense: Expense): Boolean =
        expense.shares.values.sumOf { toCents(it) } == toCents(expense.amount)

    // This is the price of one cart line in cents. (price each x quantity)
    private fun itemCents(item: CartItem): Long = toCents(item.price) * item.quantity

    // This changes money to cents. (25.5 -> 2550, the rounding fixes Double problems like 0.1 + 0.2)
    internal fun toCents(amount: Double): Long = (amount * 100).roundToLong()
}