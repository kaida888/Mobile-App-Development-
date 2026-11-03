package com.example.jnckitchen.ui.fridge

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.jnckitchen.R
import com.example.jnckitchen.data.FridgeCategories
import com.example.jnckitchen.data.Item
import com.example.jnckitchen.data.ItemRepository
import com.example.jnckitchen.data.MemberRepository
import com.example.jnckitchen.ui.common.Choice
import com.example.jnckitchen.ui.common.FullScreen
import com.example.jnckitchen.ui.common.People
import com.example.jnckitchen.ui.common.goBack
import com.example.jnckitchen.ui.common.launchAction
import com.example.jnckitchen.ui.common.showChoices
import com.example.jnckitchen.ui.common.showGenericError
import com.example.jnckitchen.ui.common.withHousehold
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date
import java.util.concurrent.TimeUnit

// This is the Add item and Edit item screen. (screen 8c)
class AddItemFragment : Fragment(R.layout.fragment_add_item), FullScreen {

    private val itemId by lazy { arguments?.getString(ARG_ITEM) }
    private val repository = ItemRepository()

    private var householdId = ""
    private var original: Item? = null
    private var people = People(emptyList())

    private var category = "other"
    private var unit = "pcs"
    private var ownerId = ""
    private var boughtMillis = System.currentTimeMillis()
    private var expiryMillis = daysFromNow(3)
    private var quickExpiry = "3"

    private lateinit var name: EditText
    private lateinit var amount: EditText
    private lateinit var ownUnit: EditText
    private lateinit var quantity: EditText

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        name = view.findViewById(R.id.add_name)
        amount = view.findViewById(R.id.add_amount)
        ownUnit = view.findViewById(R.id.add_own_unit)
        quantity = view.findViewById(R.id.add_quantity)
        ownerId = arguments?.getString(ARG_OWNER).orEmpty()
        if (itemId == null) {
            amount.setText("1")
            quantity.setText("1")
        }

        view.findViewById<TextView>(R.id.add_title).setText(if (itemId == null) R.string.add_item_title else R.string.edit_item_title)
        view.findViewById<View>(R.id.add_back).setOnClickListener { goBack() }
        view.findViewById<View>(R.id.add_save).setOnClickListener { save() }
        view.findViewById<View>(R.id.add_delete).setOnClickListener { delete() }
        view.findViewById<View>(R.id.add_bought_change).setOnClickListener {
            pickDate(boughtMillis) { boughtMillis = it; showDates() }
        }
        view.findViewById<View>(R.id.add_expiry_row).setOnClickListener {
            pickDate(expiryMillis) { expiryMillis = it; quickExpiry = ""; showDates(); showChoices() }
        }
        listOf(amount, ownUnit, quantity).forEach { field -> field.doAfterTextChanged { showTotal() } }

        showChoices()
        showDates()
        showTotal()
        view.findViewById<View>(R.id.add_save).isEnabled = false

        withHousehold { user ->
            householdId = user.householdId
            people = People(MemberRepository().observeMembers(householdId).first())
            itemId?.let { id ->
                val item = repository.observeItems(householdId).first().firstOrNull { it.id == id }
                if (item == null) {
                    showGenericError()
                    goBack()
                    return@withHousehold
                }
                fillIn(item)
            }
            showChoices()
            requireView().findViewById<View>(R.id.add_save).isEnabled = true
        }
    }

    // This puts an existing item into the form.
    private fun fillIn(item: Item) {
        original = item
        name.setText(item.name)
        category = item.category
        amount.setText(plain(item.unitSize))
        quantity.setText(plain(item.quantity))
        ownerId = item.ownerId
        if (item.unit in UNITS) {
            unit = item.unit
        } else {
            unit = OTHER_UNIT
            ownUnit.setText(item.unit)
        }
        item.boughtDate?.let { boughtMillis = it.toDate().time }
        item.expiryDate?.let { expiryMillis = it.toDate().time }
        quickExpiry = ""
        requireView().findViewById<View>(R.id.add_delete).visibility = View.VISIBLE
        showDates()
        showTotal()
    }

    private fun showChoices() {
        val page = requireView()
        val categories = FridgeCategories.IDS.map {
            val label = if (it == "vegetables") "Veg" else FridgeCategories.LABELS.getValue(it)
            Choice(it, label, icon = categoryIcon(it), onColor = categoryColor(it))
        }
        page.findViewById<LinearLayout>(R.id.add_categories).showChoices(categories, 6, { it == category }) { category = it }

        page.findViewById<LinearLayout>(R.id.add_units).showChoices(
            (UNITS + OTHER_UNIT).map { Choice(it, it) }, 6, { it == unit }
        ) {
            unit = it
            page.findViewById<View>(R.id.add_own_unit_row).visibility = if (it == OTHER_UNIT) View.VISIBLE else View.GONE
            showTotal()
        }
        page.findViewById<View>(R.id.add_own_unit_row).visibility = if (unit == OTHER_UNIT) View.VISIBLE else View.GONE

        val quick = listOf(
            Choice("3", getString(R.string.add_item_3_days), onColor = R.color.peach),
            Choice("7", getString(R.string.add_item_1_week), onColor = R.color.peach),
            Choice("14", getString(R.string.add_item_2_weeks), onColor = R.color.peach)
        )
        page.findViewById<LinearLayout>(R.id.add_expiry_quick).showChoices(quick, 3, { it == quickExpiry }) {
            quickExpiry = it
            expiryMillis = daysFromNow(it.toInt())
            showDates()
        }

        val shared = getString(R.string.fridge_shared)
        val owners = listOf(Choice("", shared, avatarName = shared, onColor = R.color.peach)) +
            people.all.map { Choice(it.id, it.name, avatarName = it.name, avatarColor = people.color(it.id), onColor = people.color(it.id)) }
        page.findViewById<LinearLayout>(R.id.add_owners).showChoices(owners, 3, { it == ownerId }) { ownerId = it }
    }

    private fun showDates() {
        val page = requireView()
        val today = formatDate(Date())
        val bought = formatDate(Date(boughtMillis))
        page.findViewById<TextView>(R.id.add_bought).text =
            getString(R.string.add_item_bought, if (bought == today) getString(R.string.add_item_bought_today) else bought)
        page.findViewById<TextView>(R.id.add_expiry).text = formatDate(Date(expiryMillis))
    }

    private fun showTotal() {
        val shownUnit = if (unit == OTHER_UNIT) ownUnit.text.toString().trim().ifEmpty { "unit" } else unit
        requireView().findViewById<TextView>(R.id.add_total).text = getString(
            R.string.add_item_total,
            quantity.text.toString().ifEmpty { "0" },
            amount.text.toString().ifEmpty { "0" },
            shownUnit
        )
    }

    private fun pickDate(startMillis: Long, onPicked: (Long) -> Unit) {
        val start = Calendar.getInstance().apply { timeInMillis = startMillis }
        DatePickerDialog(
            requireContext(),
            { _, year, month, day ->
                onPicked(Calendar.getInstance().apply { set(year, month, day, 12, 0, 0) }.timeInMillis)
            },
            start.get(Calendar.YEAR), start.get(Calendar.MONTH), start.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun save() {
        val nameText = name.text.toString().trim()
        val amountValue = amount.text.toString().toDoubleOrNull() ?: 0.0
        val quantityValue = quantity.text.toString().toDoubleOrNull() ?: 0.0
        val unitText = if (unit == OTHER_UNIT) ownUnit.text.toString().trim() else unit
        val problem = when {
            nameText.isEmpty() -> R.string.add_item_error_name
            amountValue <= 0 -> R.string.add_item_error_amount
            unitText.isEmpty() -> R.string.add_item_error_unit
            quantityValue <= 0 -> R.string.add_item_error_quantity
            else -> 0
        }
        val error = requireView().findViewById<TextView>(R.id.add_error)
        if (problem != 0) {
            error.setText(problem)
            error.visibility = View.VISIBLE
            return
        }
        error.visibility = View.GONE

        val item = (original ?: Item()).copy(
            name = nameText,
            category = category,
            unitSize = amountValue,
            unit = unitText,
            quantity = quantityValue,
            boughtDate = Timestamp(Date(boughtMillis)),
            expiryDate = Timestamp(Date(expiryMillis)),
            ownerId = ownerId
        )
        requireView().findViewById<View>(R.id.add_save).isEnabled = false
        launchAction {
            try {
                if (original == null) repository.addItem(householdId, item) else repository.updateItem(householdId, item)
                goBack()
            } finally {
                view?.findViewById<View>(R.id.add_save)?.isEnabled = true
            }
        }
    }

    // This deletes the item, and keeps it so the Undo button can put it back.
    private fun delete() {
        val item = original ?: return
        val activity = requireActivity() as AppCompatActivity
        launchAction {
            repository.deleteItem(householdId, item.id)
            goBack()
            Snackbar.make(activity.findViewById(R.id.main_container), getString(R.string.add_item_deleted, item.name), Snackbar.LENGTH_LONG)
                .setAction(R.string.action_undo) {
                    activity.lifecycleScope.launch {
                        runCatching { repository.restoreItem(householdId, item) }
                    }
                }
                .show()
        }
    }

    companion object {
        private const val ARG_ITEM = "item"
        private const val ARG_OWNER = "owner"
        private const val OTHER_UNIT = "Other"
        private val UNITS = listOf("ml", "L", "g", "kg", "pcs")

        private fun daysFromNow(days: Int) = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days.toLong())

        private fun plain(number: Double) = if (number % 1.0 == 0.0) number.toLong().toString() else number.toString()

        // ownerId = whose shelf it starts on ("" = the Shared shelf)
        fun newItem(ownerId: String) = AddItemFragment().apply {
            arguments = Bundle().apply { putString(ARG_OWNER, ownerId) }
        }

        fun editItem(itemId: String) = AddItemFragment().apply {
            arguments = Bundle().apply { putString(ARG_ITEM, itemId) }
        }
    }
}
