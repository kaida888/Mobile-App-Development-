package com.example.jnckitchen.ui.shop

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import com.example.jnckitchen.R
import com.example.jnckitchen.data.Expense
import com.example.jnckitchen.data.ExpenseRepository
import com.example.jnckitchen.data.MemberRepository
import com.example.jnckitchen.data.Settlement
import com.example.jnckitchen.expenses.Debt
import com.example.jnckitchen.expenses.ExpenseCalculator
import com.example.jnckitchen.ui.common.Choice
import com.example.jnckitchen.ui.common.People
import com.example.jnckitchen.ui.common.dp
import com.example.jnckitchen.ui.common.goBack
import com.example.jnckitchen.ui.common.launchAction
import com.example.jnckitchen.ui.common.money
import com.example.jnckitchen.ui.common.openSheet
import com.example.jnckitchen.ui.common.outlined
import com.example.jnckitchen.ui.common.showAvatar
import com.example.jnckitchen.ui.common.showChoices
import com.example.jnckitchen.ui.common.showJoiners
import com.example.jnckitchen.ui.common.withHousehold
import kotlinx.coroutines.flow.combine
import kotlin.math.roundToLong

// This is the Split page: who owes whom, Settle up, and Add expense. (screens 10e, 10f)
class SplitFragment : Fragment(R.layout.fragment_split) {

    private val repository = ExpenseRepository()

    private var expenses = emptyList<Expense>()
    private var settlements = emptyList<Settlement>()
    private var people = People(emptyList())
    private var householdId = ""
    private var myId = ""
    private val justSettled = mutableListOf<Pair<Debt, String>>()   // The row and its settlement ID, for Undo

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.split_back).setOnClickListener { goBack() }
        view.findViewById<View>(R.id.split_add).setOnClickListener { openAddExpense() }
        render()

        withHousehold { user ->
            householdId = user.householdId
            myId = user.id
            val money = combine(repository.observeExpenses(householdId), repository.observeSettlements(householdId)) { paid, settled ->
                expenses = paid
                settlements = settled
            }
            combine(money, MemberRepository().observeMembers(householdId)) { _, members ->
                people = People(members)
            }.collect { render() }
        }
    }

    private fun render() {
        val page = view ?: return
        val list = page.findViewById<LinearLayout>(R.id.split_list)
        list.removeAllViews()
        val rows = ExpenseCalculator.calculateBalances(expenses, settlements)
        rows.forEach { list.addRow(it, settlementId = null) }
        justSettled.forEach { (debt, id) -> list.addRow(debt, settlementId = id) }
        if (rows.isEmpty() && justSettled.isEmpty()) {
            list.addView(TextView(requireContext(), null, 0, R.style.Text_Datou_Body).apply {
                setText(R.string.split_all_settled)
                gravity = android.view.Gravity.CENTER
                setPadding(0, context.dp(24f), 0, context.dp(24f))
            })
        }
    }

    // settlementId = this row was just settled, so it offers Undo
    private fun LinearLayout.addRow(debt: Debt, settlementId: String?) {
        val row = LayoutInflater.from(context).inflate(R.layout.item_balance, this, false)
        val mine = debt.from == myId || debt.to == myId
        val fromName = people.name(debt.from).orEmpty()
        val toName = people.name(debt.to).orEmpty()

        row.findViewById<LinearLayout>(R.id.balance_avatars).apply {
            listOf(debt.from to fromName, debt.to to toName).forEachIndexed { index, (id, name) ->
                addView(TextView(context, null, 0, R.style.Text_Datou_Avatar).apply {
                    showAvatar(name, people.color(id))
                    layoutParams = LinearLayout.LayoutParams(context.dp(28f), context.dp(28f)).apply {
                        if (index > 0) marginStart = -context.dp(8f)
                    }
                })
            }
        }
        row.findViewById<TextView>(R.id.balance_text).text = when (myId) {
            debt.from -> getString(R.string.split_you_owe, toName, money(debt.amount))
            debt.to -> getString(R.string.split_owes_you, fromName, money(debt.amount))
            else -> getString(R.string.split_owes, fromName, toName, money(debt.amount))
        }
        // Only the two people in a row can settle it.
        if (mine) {
            row.findViewById<TextView>(R.id.balance_action).apply {
                visibility = View.VISIBLE
                if (settlementId == null) {
                    setText(R.string.split_settle_up)
                    setBackgroundResource(R.drawable.bg_button_butter_small)
                    setOnClickListener { settle(debt) }
                } else {
                    setText(R.string.split_settled_undo)
                    setOnClickListener { undo(debt, settlementId) }
                }
            }
        }
        addView(row)
    }

    private fun settle(debt: Debt) {
        launchAction {
            val id = repository.settleUp(householdId, debt)
            justSettled.add(debt to id)
            render()
        }
    }

    private fun undo(debt: Debt, settlementId: String) {
        launchAction {
            repository.undoSettle(householdId, settlementId)
            justSettled.removeAll { it.second == settlementId && it.first == debt }
            render()
        }
    }

    private fun openAddExpense() {
        val joining = people.all.map { it.id }.toMutableSet()
        var paidBy = myId

        requireContext().openSheet(R.layout.sheet_add_expense) { sheet, dialog ->
            val amount = sheet.findViewById<EditText>(R.id.expense_amount)
            val note = sheet.findViewById<EditText>(R.id.expense_note)
            val result = sheet.findViewById<TextView>(R.id.expense_result)
            val error = sheet.findViewById<TextView>(R.id.expense_error)

            fun showResult() {
                val value = amount.text.toString().toDoubleOrNull() ?: 0.0
                result.text = if (joining.isEmpty()) getString(R.string.cook_choose_someone)
                else getString(R.string.split_each, money(value / joining.size))
            }
            amount.doAfterTextChanged { showResult() }

            val payers = people.all.map {
                Choice(it.id, it.name, avatarName = it.name, avatarColor = people.color(it.id), onColor = R.color.butter)
            }
            sheet.findViewById<LinearLayout>(R.id.expense_paid_by).showChoices(payers, 3, { it == paidBy }) { paidBy = it }
            sheet.findViewById<LinearLayout>(R.id.expense_joiners).showJoiners(people, joining) { showResult() }
            showResult()

            sheet.findViewById<View>(R.id.expense_save).setOnClickListener {
                val value = amount.text.toString().toDoubleOrNull() ?: 0.0
                val problem = when {
                    value <= 0 -> R.string.split_error_amount
                    joining.isEmpty() -> R.string.cook_choose_someone
                    else -> 0
                }
                if (problem != 0) {
                    error.setText(problem)
                    error.visibility = View.VISIBLE
                } else {
                    dialog.dismiss()
                    val cents = (value * 100).roundToLong()
                    val shares = ExpenseCalculator.splitEqually(cents, joining.toList(), paidBy).mapValues { it.value / 100.0 }
                    launchAction {
                        repository.addExpense(
                            householdId,
                            Expense(paidBy = paidBy, amount = cents / 100.0, shares = shares, note = note.text.toString().trim())
                        )
                    }
                }
            }
        }
    }
}
