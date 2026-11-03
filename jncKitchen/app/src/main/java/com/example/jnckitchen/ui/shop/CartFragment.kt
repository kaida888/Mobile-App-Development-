package com.example.jnckitchen.ui.shop

import android.content.Context
import android.graphics.Paint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import com.example.jnckitchen.R
import com.example.jnckitchen.data.CartItem
import com.example.jnckitchen.data.CartRepository
import com.example.jnckitchen.data.MemberRepository
import com.example.jnckitchen.expenses.ExpenseCalculator
import com.example.jnckitchen.fridge.CartMath
import com.example.jnckitchen.fridge.FridgeShelves
import com.example.jnckitchen.ui.common.Choice
import com.example.jnckitchen.ui.common.People
import com.example.jnckitchen.ui.common.dp
import com.example.jnckitchen.ui.common.goBack
import com.example.jnckitchen.ui.common.launchAction
import com.example.jnckitchen.ui.common.money
import com.example.jnckitchen.ui.common.openJoinersSheet
import com.example.jnckitchen.ui.common.openSheet
import com.example.jnckitchen.ui.common.outlined
import com.example.jnckitchen.ui.common.outlinedCircle
import com.example.jnckitchen.ui.common.showAvatar
import com.example.jnckitchen.ui.common.showChoices
import com.example.jnckitchen.ui.common.showJoiners
import com.example.jnckitchen.ui.common.showPayer
import com.example.jnckitchen.ui.common.withHousehold
import kotlinx.coroutines.flow.combine

// This is the Personal cart or the Shared cart. (screens 10b, 10c, 10d, 10g)
class CartFragment : Fragment(R.layout.fragment_cart) {

    private val shared by lazy { requireArguments().getBoolean(ARG_SHARED) }
    private val cart = CartRepository()

    private var items = emptyList<CartItem>()
    private var people = People(emptyList())
    private var householdId = ""
    private var myId = ""
    private val notNow = mutableSetOf<String>()   // The items where "Not now" was tapped
    private var savePrice: (() -> Unit)? = null   // Saves the price being typed (null = no price is being typed)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<TextView>(R.id.cart_title).setText(if (shared) R.string.shop_shared_cart else R.string.shop_personal_cart)
        view.findViewById<Button>(R.id.cart_add).apply {
            setText(if (shared) R.string.cart_add_shared_item else R.string.cart_add_item)
            setOnClickListener { openAddItem() }
        }
        view.findViewById<View>(R.id.cart_back).setOnClickListener {
            savePrice?.invoke()
            goBack()
        }
        view.findViewById<View>(R.id.cart_clear).setOnClickListener {
            savePrice?.invoke()
            clearBought()
        }
        render()

        withHousehold { user ->
            householdId = user.householdId
            myId = user.id
            val list = if (shared) cart.observeSharedCart(householdId) else cart.observePersonalCart(householdId)
            combine(list, MemberRepository().observeMembers(householdId)) { cartItems, members ->
                items = cartItems.sortedByDescending { it.addedAt?.toDate()?.time ?: Long.MAX_VALUE }
                people = People(members)
            }.collect { render() }
        }
    }

    override fun onDestroyView() {
        savePrice = null
        super.onDestroyView()
    }

    private fun render() {
        val page = view ?: return
        val context = requireContext()
        // (the list stays still while a price is being typed, so the keyboard doesn't close)
        if (savePrice == null) {
            val list = page.findViewById<LinearLayout>(R.id.cart_list)
            list.removeAllViews()
            if (items.isEmpty()) {
                list.addView(TextView(context, null, 0, R.style.Text_Datou_Body).apply {
                    setText(R.string.cart_empty)
                    gravity = android.view.Gravity.CENTER
                    setPadding(0, context.dp(24f), 0, context.dp(24f))
                })
            }
            items.forEach { list.addRow(it) }
        }

        page.findViewById<View>(R.id.cart_clear).apply {
            val canClear = items.any { it.checked }
            isEnabled = canClear
            alpha = if (canClear) 1f else 0.5f
        }

        page.findViewById<TextView>(R.id.cart_shares).apply {
            val line = ExpenseCalculator.calculateCartShares(items).entries
                .filter { it.value > 0 }
                .joinToString(" · ") { getString(R.string.cart_share_line, people.name(it.key).orEmpty(), money(it.value)) }
            text = line
            visibility = if (shared && line.isNotEmpty()) View.VISIBLE else View.GONE
        }
        page.findViewById<View>(R.id.cart_total_box).visibility = if (shared) View.VISIBLE else View.GONE
        page.findViewById<TextView>(R.id.cart_total).text = money(ExpenseCalculator.cartTotal(items))
    }

    private fun LinearLayout.addRow(item: CartItem) {
        val row = LayoutInflater.from(context).inflate(R.layout.item_cart, this, false)
        row.findViewById<ImageButton>(R.id.row_check).apply {
            background = context.outlined(if (item.checked) R.color.blush else R.color.card, radiusDp = 8f)
            setImageResource(if (item.checked) R.drawable.ic_check else 0)
            setOnClickListener {
                savePrice?.invoke()
                launchAction { cart.setChecked(householdId, item, !item.checked) }
            }
        }
        row.findViewById<TextView>(R.id.row_name).apply {
            text = item.name
            paintFlags = if (item.checked) paintFlags or Paint.STRIKE_THRU_TEXT_FLAG else paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            setTextColor(context.getColor(if (item.checked) R.color.cocoa_mid else R.color.cocoa))
        }
        row.findViewById<TextView>(R.id.row_amount).text = amountText(item)

        // After it's ticked: ask about the fridge, or wait for a tap after "Not now".
        val waiting = item.id in CartMath.waitingForFridge(items).map { it.id }
        val asking = waiting && item.id !in notNow
        row.findViewById<View>(R.id.row_prompt).visibility = if (asking) View.VISIBLE else View.GONE
        row.findViewById<View>(R.id.row_tap_fridge).visibility = if (waiting && !asking) View.VISIBLE else View.GONE
        if (waiting && !asking) {
            row.findViewById<View>(R.id.row_text).setOnClickListener {
                notNow.remove(item.id)
                render()
            }
        }
        row.findViewById<View>(R.id.row_not_now).setOnClickListener {
            notNow.add(item.id)
            render()
        }
        row.findViewById<View>(R.id.row_yes).setOnClickListener {
            launchAction { cart.moveToFridge(householdId, item) }
        }
        row.findViewById<TextView>(R.id.row_in_fridge).apply {
            background = context.outlined(R.color.pistachio, radiusDp = 12f)
            visibility = if (item.inFridge) View.VISIBLE else View.GONE
        }

        row.findViewById<View>(R.id.row_quantity).visibility = if (item.inFridge) View.GONE else View.VISIBLE
        row.findViewById<TextView>(R.id.row_count).text = item.quantity.toString()
        row.findViewById<View>(R.id.row_fewer).setOnClickListener {
            savePrice?.invoke()
            if (item.quantity > 1) launchAction { cart.setQuantity(householdId, item, item.quantity - 1) }
        }
        row.findViewById<View>(R.id.row_more).setOnClickListener {
            savePrice?.invoke()
            launchAction { cart.setQuantity(householdId, item, item.quantity + 1) }
        }
        row.findViewById<View>(R.id.row_delete).setOnClickListener {
            savePrice?.invoke()
            delete(item)
        }

        if (shared) {
            row.findViewById<TextView>(R.id.row_price).apply {
                text = money(item.price * item.quantity)
                background = context.outlined(R.color.card, radiusDp = 12f)
                visibility = View.VISIBLE
                setOnClickListener { editPrice(row, item) }
            }
            row.findViewById<TextView>(R.id.row_paid_by).apply {
                val payer = item.paidBy.ifEmpty { item.boughtBy }
                text = getString(R.string.cart_paid_by_name, people.name(payer).orEmpty())
                visibility = if (people.name(payer) != null) View.VISIBLE else View.GONE
            }
            row.findViewById<LinearLayout>(R.id.row_joiners).apply {
                visibility = View.VISIBLE
                showSmallAvatars(item.joinerIds)
                setOnClickListener { changeJoiners(item) }
            }
        }
        addView(row)
    }

    // This turns the price on a row into a small box to type in. (the price for one item)
    private fun editPrice(row: View, item: CartItem) {
        savePrice?.invoke()
        val priceText = row.findViewById<View>(R.id.row_price)
        val input = row.findViewById<EditText>(R.id.row_price_input)
        val keyboard = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

        input.background = requireContext().outlined(R.color.card, radiusDp = 12f)
        input.setText(if (item.price > 0) plainPrice(item.price) else "")
        priceText.visibility = View.GONE
        input.visibility = View.VISIBLE
        input.requestFocus()
        input.setSelection(input.text.length)
        keyboard.showSoftInput(input, 0)

        savePrice = {
            savePrice = null
            keyboard.hideSoftInputFromWindow(input.windowToken, 0)
            input.clearFocus()
            val price = input.text.toString().toDoubleOrNull()
            if (price != null && price >= 0 && price != item.price) {
                launchAction { cart.setPrice(householdId, item, price) }
            }
            render()
        }
        input.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) savePrice?.invoke()
            action == EditorInfo.IME_ACTION_DONE
        }
        input.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) savePrice?.invoke()
        }
    }

    private fun LinearLayout.showSmallAvatars(ids: List<String>) {
        removeAllViews()
        ids.forEachIndexed { index, id ->
            addView(TextView(context, null, 0, R.style.Text_Datou_Avatar).apply {
                showAvatar(people.name(id).orEmpty(), people.color(id))
                background = context.outlinedCircle(people.color(id), strokeDp = 1.5f)
                layoutParams = LinearLayout.LayoutParams(context.dp(24f), context.dp(24f)).apply {
                    if (index > 0) marginStart = -context.dp(4f)
                }
            })
        }
    }

    private fun changeJoiners(item: CartItem) {
        val startPayer = item.paidBy.ifEmpty { item.boughtBy.ifEmpty { myId } }
        requireContext().openJoinersSheet(people, item.joinerIds, startPayer, R.string.cart_save_joiners) { joiners, payer ->
            launchAction {
                cart.setJoiners(householdId, item, joiners)
                if (payer != item.paidBy) cart.setPaidBy(householdId, item.copy(joinerIds = joiners), payer)
            }
        }
    }

    private fun delete(item: CartItem) {
        launchAction {
            cart.deleteItem(householdId, item.id)
            showNote(getString(R.string.cart_deleted, item.name)) {
                cart.restoreItem(householdId, item)
            }
        }
    }

    private fun clearBought() {
        val bought = items.filter { it.checked }
        if (bought.isEmpty()) return
        launchAction {
            if (shared) cart.clearBoughtShared(householdId) else cart.clearBoughtPersonal(householdId)
            showNote(resources.getQuantityString(R.plurals.cart_cleared, bought.size, bought.size)) {
                bought.forEach { cart.restoreItem(householdId, it) }
            }
        }
    }

    // This shows the small message with the Undo button above the list.
    private fun showNote(message: String, undo: suspend () -> Unit) {
        val page = view ?: return
        val note = page.findViewById<View>(R.id.cart_note)
        note.visibility = View.VISIBLE
        page.findViewById<TextView>(R.id.cart_note_text).text = message
        page.findViewById<View>(R.id.cart_note_undo).setOnClickListener {
            note.visibility = View.GONE
            launchAction { undo() }
        }
    }

    private fun openAddItem() {
        val context = requireContext()
        val units = listOf("ml", "L", "g", "kg", "pcs", OTHER_UNIT)
        val joining = people.all.map { it.id }.toMutableSet()
        var unit = "pcs"
        var payer = myId

        context.openSheet(R.layout.sheet_add_cart) { sheet, dialog ->
            val name = sheet.findViewById<EditText>(R.id.add_cart_name)
            val size = sheet.findViewById<EditText>(R.id.add_cart_size)
            val ownUnit = sheet.findViewById<EditText>(R.id.add_cart_own_unit)
            val quantity = sheet.findViewById<EditText>(R.id.add_cart_quantity)
            val price = sheet.findViewById<EditText>(R.id.add_cart_price)
            val result = sheet.findViewById<TextView>(R.id.add_cart_result)
            val error = sheet.findViewById<TextView>(R.id.add_cart_error)

            sheet.findViewById<TextView>(R.id.add_cart_title)
                .setText(if (shared) R.string.cart_add_shared_item else R.string.cart_add_personal_item)
            sheet.findViewById<View>(R.id.add_cart_shared_group).visibility = if (shared) View.VISIBLE else View.GONE

            sheet.findViewById<LinearLayout>(R.id.add_cart_units).showChoices(units.map { Choice(it, it) }, 6, { it == unit }) {
                unit = it
                sheet.findViewById<View>(R.id.add_cart_own_unit_row).visibility = if (it == OTHER_UNIT) View.VISIBLE else View.GONE
            }

            // This is the line that says what each person pays.
            fun showResult() {
                val total = (price.text.toString().toDoubleOrNull() ?: 0.0) * (quantity.text.toString().toIntOrNull() ?: 0)
                result.text = when (joining.size) {
                    0 -> getString(R.string.cook_choose_someone)
                    1 -> getString(R.string.add_cart_buying_alone, people.name(joining.first()).orEmpty())
                    else -> getString(R.string.add_cart_each, joining.size, money(total / joining.size))
                }
            }
            sheet.findViewById<LinearLayout>(R.id.add_cart_paid_by).showPayer(people, { payer }) { payer = it }
            sheet.findViewById<LinearLayout>(R.id.add_cart_joiners).showJoiners(people, joining) { showResult() }
            price.doAfterTextChanged { showResult() }
            quantity.doAfterTextChanged { showResult() }
            showResult()

            sheet.findViewById<View>(R.id.add_cart_save).setOnClickListener {
                val nameText = name.text.toString().trim()
                val sizeValue = size.text.toString().toDoubleOrNull() ?: 0.0
                val unitText = if (unit == OTHER_UNIT) ownUnit.text.toString().trim() else unit
                val quantityValue = quantity.text.toString().toIntOrNull() ?: 0
                val priceValue = price.text.toString().toDoubleOrNull() ?: 0.0
                val problem = when {
                    nameText.isEmpty() -> R.string.add_cart_error_name
                    sizeValue <= 0 -> R.string.add_cart_error_size
                    unitText.isEmpty() -> R.string.add_item_error_unit
                    quantityValue < 1 -> R.string.add_cart_error_quantity
                    shared && priceValue <= 0 -> R.string.add_cart_error_price
                    shared && joining.isEmpty() -> R.string.cook_choose_someone
                    else -> 0
                }
                if (problem != 0) {
                    error.setText(problem)
                    error.visibility = View.VISIBLE
                } else {
                    dialog.dismiss()
                    launchAction {
                        if (shared) {
                            cart.addSharedItem(householdId, nameText, sizeValue, unitText, quantityValue, priceValue, joining.toList(), payer)
                        } else {
                            cart.addPersonalItem(householdId, nameText, sizeValue, unitText, quantityValue)
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val ARG_SHARED = "shared"
        private const val OTHER_UNIT = "Other"

        private fun plainPrice(price: Double) =
            if (price % 1.0 == 0.0) price.toLong().toString() else price.toString()

        fun newInstance(shared: Boolean) = CartFragment().apply {
            arguments = Bundle().apply { putBoolean(ARG_SHARED, shared) }
        }

        // This writes the size of one item, like "500 ml". (the quantity has its own buttons)
        private fun amountText(item: CartItem): String =
            FridgeShelves.amountText(com.example.jnckitchen.data.Item(unitSize = item.unitSize, unit = item.unit, quantity = 1.0))
    }
}
