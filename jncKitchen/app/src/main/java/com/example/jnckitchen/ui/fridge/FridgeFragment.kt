package com.example.jnckitchen.ui.fridge

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import com.example.jnckitchen.R
import com.example.jnckitchen.data.FridgeCategories
import com.example.jnckitchen.data.HouseholdRepository
import com.example.jnckitchen.data.Item
import com.example.jnckitchen.data.ItemRepository
import com.example.jnckitchen.data.MemberRepository
import com.example.jnckitchen.fridge.FridgeShelves
import com.example.jnckitchen.ui.common.People
import com.example.jnckitchen.ui.common.dp
import com.example.jnckitchen.ui.common.openScreen
import com.example.jnckitchen.ui.common.outlined
import com.example.jnckitchen.ui.common.outlinedCircle
import com.example.jnckitchen.ui.common.showAvatar
import com.example.jnckitchen.ui.common.withHousehold
import kotlinx.coroutines.flow.combine

// This is the Fridge tab: the shelves, the other views, and search. (screens 8a, 8e, 8g, 8h, 8i)
class FridgeFragment : Fragment(R.layout.fragment_fridge) {

    private val filter = FridgeFilter()
    private var items = emptyList<Item>()
    private var people = People(emptyList())
    private var householdName = ""
    private var searching = false
    private var query = ""

    private lateinit var content: LinearLayout
    private lateinit var filterChip: View

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        content = view.findViewById(R.id.fridge_content)
        filterChip = view.findViewById(R.id.filter_chip)
        val input = view.findViewById<EditText>(R.id.fridge_search_input)

        filterChip.setOnClickListener {
            requireContext().openFridgeFilter(filter, showView = true, showCategories = true, showSort = false) { render() }
        }
        view.findViewById<View>(R.id.fridge_add).setOnClickListener { openScreen(AddItemFragment.newItem("")) }
        view.findViewById<View>(R.id.fridge_search).setOnClickListener { setSearching(true, input) }
        view.findViewById<View>(R.id.fridge_close_search).setOnClickListener { setSearching(false, input) }
        input.doAfterTextChanged {
            query = it?.toString().orEmpty()
            render()
        }
        render()

        withHousehold { user ->
            combine(
                ItemRepository().observeItems(user.householdId),
                MemberRepository().observeMembers(user.householdId),
                HouseholdRepository().observeHousehold(user.householdId)
            ) { fridgeItems, members, household ->
                items = fridgeItems
                people = People(members)
                householdName = household?.name.orEmpty()
            }.collect { render() }
        }
    }

    private fun setSearching(on: Boolean, input: EditText) {
        searching = on
        val page = requireView()
        page.findViewById<View>(R.id.fridge_header).visibility = if (on) View.GONE else View.VISIBLE
        page.findViewById<View>(R.id.fridge_search_bar).visibility = if (on) View.VISIBLE else View.GONE
        val keyboard = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        if (on) {
            input.requestFocus()
            keyboard.showSoftInput(input, 0)
        } else {
            input.setText("")
            keyboard.hideSoftInputFromWindow(input.windowToken, 0)
        }
        render()
    }

    private fun render() {
        if (view == null) return   // (the Filter sheet can still be open after this screen has closed)
        val context = requireContext()
        val visible = filter.apply(items)
        val sub = context.itemCount(visible.size)
        requireView().findViewById<TextView>(R.id.fridge_sub).text =
            if (householdName.isEmpty()) sub else getString(R.string.fridge_sub, householdName, sub)
        filterChip.showFilterChip(
            filter.categories.size,
            filter.categories.size < FridgeCategories.IDS.size || filter.view != FridgeView.MEMBER
        )

        content.removeAllViews()
        when {
            searching -> showList(FridgeShelves.expiringFirst(FridgeShelves.search(items, query)), R.string.fridge_no_search_match)
            filter.view == FridgeView.EXPIRING -> showList(FridgeShelves.expiringFirst(visible), R.string.fridge_no_filter_match)
            filter.view == FridgeView.CATEGORY -> showCategories()
            else -> showMembers()
        }
    }

    private fun showList(list: List<Item>, emptyMessage: Int) {
        if (list.isEmpty()) content.addMessage(getString(emptyMessage))
        list.forEach { item -> content.addItemCard(item, people) { openScreen(AddItemFragment.editItem(it.id)) } }
    }

    private fun showMembers() {
        val shelves = shelvesBox()
        FridgeShelves.shelves(items, people.all.map { it.id }).forEach { shelf ->
            val shared = shelf.ownerId.isEmpty()
            val name = if (shared) getString(R.string.fridge_shared) else people.name(shelf.ownerId).orEmpty()
            shelves.addShelfRow(
                title = name,
                plank = if (shared) R.color.peach else people.color(shelf.ownerId),
                shelfItems = shelf.items,
                showAvatar = { avatar, icon ->
                    if (shared) showIcon(icon, R.drawable.ic_users, R.color.peach)
                    else avatar.apply { showAvatar(name, people.color(shelf.ownerId)); visibility = View.VISIBLE }
                },
                onOpen = { openScreen(ShelfFragment.forOwner(shelf.ownerId)) },
                onAdd = { openScreen(AddItemFragment.newItem(shelf.ownerId)) }
            )
        }
    }

    private fun showCategories() {
        val chosen = FridgeCategories.IDS.filter { it in filter.categories }
        if (chosen.isEmpty()) {
            content.addMessage(getString(R.string.fridge_no_filter_match))
            return
        }
        val shelves = shelvesBox()
        chosen.forEach { category ->
            shelves.addShelfRow(
                title = FridgeCategories.LABELS.getValue(category),
                plank = categoryColor(category),
                shelfItems = items.filter { it.category == category },
                showAvatar = { _, icon -> showIcon(icon, categoryIcon(category), categoryColor(category)) },
                onOpen = { openScreen(ShelfFragment.forCategory(category)) },
                onAdd = { openScreen(AddItemFragment.newItem("")) }
            )
        }
    }

    // This is the light blue box that holds the shelves.
    private fun shelvesBox(): LinearLayout {
        val pad = requireContext().dp(16f)
        return LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_shelves)
            setPadding(pad, pad, pad, pad + requireContext().dp(4f))
            content.addView(this)
        }
    }

    private fun showIcon(icon: ImageView, drawable: Int, color: Int) {
        icon.setImageResource(drawable)
        icon.background = requireContext().outlinedCircle(color)
        icon.visibility = View.VISIBLE
    }

    // This adds one shelf, with up to 4 stickers and a coloured plank under them.
    private fun LinearLayout.addShelfRow(
        title: String,
        plank: Int,
        shelfItems: List<Item>,
        showAvatar: (TextView, ImageView) -> Unit,
        onOpen: () -> Unit,
        onAdd: () -> Unit
    ) {
        val context = requireContext()
        val shown = filter.apply(shelfItems)
        val row = LayoutInflater.from(context).inflate(R.layout.item_shelf_row, this, false)
        val line = row.findViewById<LinearLayout>(R.id.shelf_line)

        showAvatar(row.findViewById(R.id.shelf_avatar), row.findViewById(R.id.shelf_icon))
        row.findViewById<TextView>(R.id.shelf_title).text = title
        row.findViewById<TextView>(R.id.shelf_count).text =
            if (shelfItems.isEmpty()) "" else "· ${context.itemCount(shown.size)}"
        row.findViewById<View>(R.id.shelf_plank).background = context.outlined(plank, strokeDp = 2f, radiusDp = 0f)

        // The dot warns when something on the shelf is about to expire.
        val days = shown.mapNotNull { daysLeft(it) }.minOrNull()
        if (days != null && days <= EXPIRING_SOON_DAYS) {
            row.findViewById<View>(R.id.shelf_dot).apply {
                background = context.outlinedCircle(if (days <= 1) R.color.coral else R.color.soon)
                visibility = View.VISIBLE
            }
        }

        when {
            shelfItems.isEmpty() -> {
                line.addView(TextView(context, null, 0, R.style.Text_Datou_Body).apply {
                    text = getString(R.string.fridge_empty_line)
                    textSize = 13f
                })
                line.addView(TextView(context, null, 0, R.style.Text_Datou_Link).apply {
                    text = getString(R.string.fridge_add_short)
                    textSize = 13f
                    setPadding(context.dp(8f), context.dp(8f), context.dp(8f), context.dp(8f))
                    setOnClickListener { onAdd() }
                })
            }
            shown.isEmpty() -> line.addView(TextView(context, null, 0, R.style.Text_Datou_Body).apply {
                text = getString(R.string.fridge_no_match_short)
                textSize = 13f
            })
            else -> {
                val sorted = FridgeShelves.expiringFirst(shown)
                sorted.take(MAX_STICKERS).forEach { line.addView(context.sticker(it)) }
                if (sorted.size > MAX_STICKERS) {
                    line.addView(TextView(context, null, 0, R.style.Text_Datou_Badge).apply {
                        text = "+${sorted.size - MAX_STICKERS}"
                        background = context.outlined(R.color.blush, strokeDp = 2f, radiusDp = 12f)
                    })
                }
            }
        }

        row.setOnClickListener { onOpen() }
        addView(row)
        if (indexOfChild(row) > 0) {
            (row.layoutParams as LinearLayout.LayoutParams).topMargin = context.dp(16f)
        }
    }

    private companion object {
        const val MAX_STICKERS = 4
    }
}
