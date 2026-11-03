package com.example.jnckitchen.ui.shop

import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.jnckitchen.R
import com.example.jnckitchen.data.CartItem
import com.example.jnckitchen.data.CartRepository
import com.example.jnckitchen.data.Expense
import com.example.jnckitchen.data.ExpenseRepository
import com.example.jnckitchen.data.HouseholdRepository
import com.example.jnckitchen.data.Settlement
import com.example.jnckitchen.expenses.ExpenseCalculator
import com.example.jnckitchen.fridge.CartMath
import com.example.jnckitchen.ui.common.money
import com.example.jnckitchen.ui.common.openScreen
import com.example.jnckitchen.ui.common.outlined
import com.example.jnckitchen.ui.common.withHousehold
import com.example.jnckitchen.ui.fridge.itemCount
import kotlinx.coroutines.flow.combine

// This is the Shop tab: the way in to the two carts and Split. (screen 10a)
class ShopFragment : Fragment(R.layout.fragment_shop) {

    private var personal = emptyList<CartItem>()
    private var shared = emptyList<CartItem>()
    private var expenses = emptyList<Expense>()
    private var settlements = emptyList<Settlement>()
    private var householdName = ""
    private var myId = ""

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setUpEntry(R.id.shop_personal, R.drawable.ic_person, R.color.blush, R.string.shop_personal_cart) {
            openScreen(CartFragment.newInstance(shared = false))
        }
        setUpEntry(R.id.shop_shared, R.drawable.ic_users, R.color.sky, R.string.shop_shared_cart) {
            openScreen(CartFragment.newInstance(shared = true))
        }
        setUpEntry(R.id.shop_split, R.drawable.ic_split, R.color.peach, R.string.shop_split) {
            openScreen(SplitFragment())
        }
        render()

        withHousehold { user ->
            myId = user.id
            val carts = CartRepository()
            val money = ExpenseRepository()
            val id = user.householdId
            val allCarts = combine(carts.observePersonalCart(id), carts.observeSharedCart(id)) { mine, ours ->
                personal = mine
                shared = ours
            }
            val split = combine(money.observeExpenses(id), money.observeSettlements(id)) { paid, settled ->
                expenses = paid
                settlements = settled
            }
            combine(allCarts, split, HouseholdRepository().observeHousehold(id)) { _, _, household ->
                householdName = household?.name.orEmpty()
            }.collect { render() }
        }
    }

    private fun setUpEntry(id: Int, icon: Int, color: Int, title: Int, onTap: () -> Unit) {
        val entry = requireView().findViewById<View>(id)
        entry.findViewById<ImageView>(R.id.entry_icon).apply {
            setImageResource(icon)
            background = context.outlined(color, strokeDp = 3f, radiusDp = 24f)
        }
        entry.findViewById<TextView>(R.id.entry_title).setText(title)
        entry.setOnClickListener { onTap() }
    }

    private fun render() {
        val page = view ?: return
        val context = requireContext()
        page.findViewById<TextView>(R.id.shop_household).text = householdName

        val toBuy = CartMath.toBuy(personal)
        page.findViewById<View>(R.id.shop_personal).findViewById<TextView>(R.id.entry_line_1).text =
            resources.getQuantityString(R.plurals.shop_to_buy, toBuy, toBuy)
        page.findViewById<View>(R.id.shop_shared).findViewById<TextView>(R.id.entry_line_1).text = getString(
            R.string.shop_shared_summary, context.itemCount(shared.size), money(ExpenseCalculator.cartTotal(shared))
        )

        val balance = ExpenseCalculator.myBalance(ExpenseCalculator.calculateBalances(expenses, settlements), myId)
        val split = page.findViewById<View>(R.id.shop_split)
        split.findViewById<TextView>(R.id.entry_line_1).text = getString(R.string.shop_you_owe, money(balance.owe))
        split.findViewById<TextView>(R.id.entry_line_2).apply {
            text = getString(R.string.shop_you_are_owed, money(balance.owed))
            visibility = View.VISIBLE
        }
    }
}
