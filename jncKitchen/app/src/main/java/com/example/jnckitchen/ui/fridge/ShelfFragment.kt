package com.example.jnckitchen.ui.fridge

import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.jnckitchen.R
import com.example.jnckitchen.data.FridgeCategories
import com.example.jnckitchen.data.Item
import com.example.jnckitchen.data.ItemRepository
import com.example.jnckitchen.data.MemberRepository
import com.example.jnckitchen.fridge.FridgeShelves
import com.example.jnckitchen.ui.common.People
import com.example.jnckitchen.ui.common.goBack
import com.example.jnckitchen.ui.common.openScreen
import com.example.jnckitchen.ui.common.outlinedCircle
import com.example.jnckitchen.ui.common.showAvatar
import com.example.jnckitchen.ui.common.withHousehold
import kotlinx.coroutines.flow.combine

// This is one shelf: a member's, the Shared one, or one category. (screens 8b, 8d, 8f, 8j)
class ShelfFragment : Fragment(R.layout.fragment_shelf) {

    private val ownerId by lazy { arguments?.getString(ARG_OWNER) }
    private val category by lazy { arguments?.getString(ARG_CATEGORY) }

    private val filter = FridgeFilter()
    private var items = emptyList<Item>()
    private var people = People(emptyList())
    private var myId = ""

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val addItem = View.OnClickListener { openScreen(AddItemFragment.newItem(ownerId.orEmpty())) }
        view.findViewById<View>(R.id.shelf_back).setOnClickListener { goBack() }
        view.findViewById<View>(R.id.shelf_add).setOnClickListener(addItem)
        view.findViewById<View>(R.id.shelf_empty_add).setOnClickListener(addItem)
        view.findViewById<View>(R.id.filter_chip).setOnClickListener {
            requireContext().openFridgeFilter(filter, showView = false, showCategories = category == null, showSort = true) { render() }
        }
        render()

        withHousehold { user ->
            myId = user.id
            combine(
                ItemRepository().observeItems(user.householdId),
                MemberRepository().observeMembers(user.householdId)
            ) { fridgeItems, members ->
                items = fridgeItems
                people = People(members)
            }.collect { render() }
        }
    }

    private fun render() {
        if (view == null) return   // (the Filter sheet can still be open after this screen has closed)
        val page = requireView()
        val onShelf = category?.let { cat -> items.filter { it.category == cat } }
            ?: items.filter { it.ownerId == ownerId }
        val shown = if (category == null) filter.apply(onShelf) else onShelf
        val sorted = if (filter.expiringFirst) FridgeShelves.expiringFirst(shown)
        else shown.sortedBy { FridgeCategories.IDS.indexOf(it.category) }

        showHeader(sorted)

        val empty = onShelf.isEmpty()
        page.findViewById<View>(R.id.shelf_scroll).visibility = if (empty) View.GONE else View.VISIBLE
        page.findViewById<View>(R.id.shelf_empty).visibility = if (empty) View.VISIBLE else View.GONE
        page.findViewById<View>(R.id.shelf_add).visibility = if (empty) View.GONE else View.VISIBLE
        page.findViewById<View>(R.id.filter_chip).visibility = if (empty) View.INVISIBLE else View.VISIBLE
        page.findViewById<TextView>(R.id.shelf_empty_text).setText(
            if (ownerId == myId) R.string.fridge_your_shelf_empty else R.string.fridge_shelf_empty
        )

        val content = page.findViewById<LinearLayout>(R.id.shelf_content)
        content.removeAllViews()
        if (sorted.isEmpty()) content.addMessage(getString(R.string.fridge_no_filter_match))
        val owners = if (category != null) people else null
        sorted.forEach { item -> content.addItemCard(item, owners) { openScreen(AddItemFragment.editItem(it.id)) } }

        page.findViewById<View>(R.id.filter_chip).showFilterChip(
            if (category == null) filter.categories.size else FridgeCategories.IDS.size,
            !filter.expiringFirst || (category == null && filter.categories.size < FridgeCategories.IDS.size)
        )
    }

    private fun showHeader(shown: List<Item>) {
        val context = requireContext()
        val page = requireView()
        val avatar = page.findViewById<TextView>(R.id.shelf_page_avatar)
        val icon = page.findViewById<ImageView>(R.id.shelf_page_icon)
        val cat = category
        val owner = ownerId
        val title: String
        when {
            cat != null -> {
                title = getString(R.string.fridge_category_shelf, FridgeCategories.LABELS[cat].orEmpty())
                icon.setImageResource(categoryIcon(cat))
                icon.background = context.outlinedCircle(categoryColor(cat))
                icon.visibility = View.VISIBLE
            }
            owner.isNullOrEmpty() -> {
                title = getString(R.string.fridge_shared_shelf)
                icon.setImageResource(R.drawable.ic_users)
                icon.background = context.outlinedCircle(R.color.peach)
                icon.visibility = View.VISIBLE
            }
            else -> {
                val name = people.name(owner).orEmpty()
                title = getString(R.string.fridge_member_shelf, name)
                avatar.showAvatar(name, people.color(owner))
                avatar.visibility = View.VISIBLE
            }
        }
        page.findViewById<TextView>(R.id.shelf_page_title).text = title
        page.findViewById<TextView>(R.id.shelf_page_sub).text =
            if (shown.isEmpty()) context.itemCount(0)
            else getString(R.string.fridge_shelf_sub, context.itemCount(shown.size), shown.count { isExpiringSoon(it) })
    }

    companion object {
        private const val ARG_OWNER = "owner"
        private const val ARG_CATEGORY = "category"

        // ownerId = a user ID, or "" for the Shared shelf
        fun forOwner(ownerId: String) = ShelfFragment().apply {
            arguments = Bundle().apply { putString(ARG_OWNER, ownerId) }
        }

        fun forCategory(category: String) = ShelfFragment().apply {
            arguments = Bundle().apply { putString(ARG_CATEGORY, category) }
        }
    }
}
