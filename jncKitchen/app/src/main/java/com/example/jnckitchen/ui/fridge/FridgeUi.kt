package com.example.jnckitchen.ui.fridge

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import com.example.jnckitchen.R
import com.example.jnckitchen.data.FridgeCategories
import com.example.jnckitchen.data.Item
import com.example.jnckitchen.fridge.FridgeShelves
import com.example.jnckitchen.ui.common.Choice
import com.example.jnckitchen.ui.common.People
import com.example.jnckitchen.ui.common.dp
import com.example.jnckitchen.ui.common.openSheet
import com.example.jnckitchen.ui.common.outlined
import com.example.jnckitchen.ui.common.showAvatar
import com.example.jnckitchen.ui.common.showChecks
import com.example.jnckitchen.ui.common.showChoices
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

// The items that count as "expiring soon" expire in this many days or less.
const val EXPIRING_SOON_DAYS = 3

// How the Fridge screen lists the items.
enum class FridgeView { MEMBER, CATEGORY, EXPIRING }

// What the Filter sheet has chosen.
class FridgeFilter {
    var view = FridgeView.MEMBER
    var expiringFirst = true
    val categories = FridgeCategories.IDS.toMutableSet()

    fun reset() {
        view = FridgeView.MEMBER
        expiringFirst = true
        categories.addAll(FridgeCategories.IDS)
    }

    fun apply(items: List<Item>) = items.filter { it.category in categories }
}

@ColorRes
fun categoryColor(category: String): Int = when (category) {
    "vegetables" -> R.color.mint
    "fruits" -> R.color.blush
    "meat" -> R.color.meat
    "dairy" -> R.color.sky
    "drinks" -> R.color.peach
    else -> R.color.lavender
}

@DrawableRes
fun categoryIcon(category: String): Int = when (category) {
    "vegetables" -> R.drawable.ic_cat_vegetables
    "fruits" -> R.drawable.ic_cat_fruits
    "meat" -> R.drawable.ic_cat_meat
    "dairy" -> R.drawable.ic_cat_dairy
    "drinks" -> R.drawable.ic_cat_drinks
    else -> R.drawable.ic_cat_other
}

fun formatDate(date: Date): String = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(date)

// This gives the days until an item expires, counted in whole days. (null = no expiry date)
fun daysLeft(item: Item): Int? {
    val expiry = item.expiryDate?.toDate() ?: return null
    return TimeUnit.MILLISECONDS.toDays(startOfDay(expiry) - startOfDay(Date())).toInt()
}

private fun startOfDay(date: Date): Long = Calendar.getInstance().run {
    time = date
    set(Calendar.HOUR_OF_DAY, 12)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
    timeInMillis
}

fun isExpiringSoon(item: Item): Boolean = daysLeft(item)?.let { it <= EXPIRING_SOON_DAYS } ?: false

fun Context.expiryLabel(item: Item): String {
    val days = daysLeft(item) ?: return getString(R.string.fridge_no_date)
    return when {
        days < 0 -> getString(R.string.fridge_expired)
        days == 0 -> getString(R.string.fridge_today)
        else -> resources.getQuantityString(R.plurals.fridge_days, days, days)
    }
}

// Red for today or expired, orange for 2 or 3 days, green for later.
@ColorRes
fun expiryColor(item: Item): Int {
    val days = daysLeft(item) ?: return R.color.pistachio
    return when {
        days <= 1 -> R.color.coral
        days <= EXPIRING_SOON_DAYS -> R.color.soon
        else -> R.color.pistachio
    }
}

fun Context.itemCount(count: Int): String = resources.getQuantityString(R.plurals.fridge_items, count, count)

// This adds one item card to a list. (the owner tag is only shown on lists that mix shelves)
fun LinearLayout.addItemCard(item: Item, people: People?, onTap: (Item) -> Unit) {
    val card = LayoutInflater.from(context).inflate(R.layout.item_fridge_card, this, false)
    val line = item.boughtDate?.let {
        context.getString(R.string.fridge_item_line, FridgeShelves.amountText(item), formatDate(it.toDate()))
    } ?: FridgeShelves.amountText(item)
    card.findViewById<TextView>(R.id.card_name).text = item.name
    card.findViewById<TextView>(R.id.card_line).text = line
    card.findViewById<TextView>(R.id.card_badge).apply {
        text = context.expiryLabel(item)
        background = context.outlined(expiryColor(item), radiusDp = 12f)
    }
    if (people != null) {
        val shared = item.ownerId.isEmpty()
        val name = if (shared) context.getString(R.string.fridge_shared)
        else people.name(item.ownerId) ?: context.getString(R.string.fridge_someone)
        card.findViewById<View>(R.id.card_owner).visibility = View.VISIBLE
        card.findViewById<TextView>(R.id.card_owner_name).text = name
        card.findViewById<TextView>(R.id.card_owner_avatar).showAvatar(name, if (shared) R.color.peach else people.color(item.ownerId))
    }
    card.setOnClickListener { onTap(item) }
    addView(card)
}

// This adds a message in the middle of a list.
fun LinearLayout.addMessage(text: String) {
    val message = TextView(context, null, 0, R.style.Text_Datou_Body).apply {
        this.text = text
        gravity = android.view.Gravity.CENTER
        setPadding(0, context.dp(24f), 0, context.dp(24f))
    }
    addView(message)
}

// The drawing for a food item on a shelf. Each category has its own one.
@DrawableRes
private fun stickerArt(category: String): Int = when (category) {
    "vegetables" -> R.drawable.food_vegetables
    "fruits" -> R.drawable.food_fruits
    "meat" -> R.drawable.food_meat
    "dairy" -> R.drawable.food_dairy
    "drinks" -> R.drawable.food_drinks
    else -> R.drawable.food_other
}

// This makes the small picture of a food item on a shelf.
fun Context.sticker(item: Item): ImageView = ImageView(this).apply {
    setImageResource(stickerArt(item.category))
    contentDescription = item.name
    layoutParams = LinearLayout.LayoutParams(dp(44f), dp(44f)).apply { marginEnd = dp(8f) }
}

// This opens the Filter sheet. The list updates straight away when something is tapped.
fun Context.openFridgeFilter(
    filter: FridgeFilter,
    showView: Boolean,
    showCategories: Boolean,
    showSort: Boolean,
    onChange: () -> Unit
) {
    openSheet(R.layout.sheet_fridge_filter) { sheet, dialog ->
        val views = listOf(
            Choice(FridgeView.MEMBER.name, getString(R.string.fridge_view_member)),
            Choice(FridgeView.CATEGORY.name, getString(R.string.fridge_view_category)),
            Choice(FridgeView.EXPIRING.name, getString(R.string.fridge_expiring_first))
        )
        val categories = FridgeCategories.IDS.map {
            Choice(it, FridgeCategories.LABELS.getValue(it), onColor = categoryColor(it))
        }
        val sort = listOf(Choice("expiring", getString(R.string.fridge_expiring_first)))

        fun draw() {
            sheet.findViewById<LinearLayout>(R.id.filter_view).showChoices(views, 3, { it == filter.view.name }) {
                filter.view = FridgeView.valueOf(it)
                onChange()
            }
            sheet.findViewById<LinearLayout>(R.id.filter_categories).showChecks(categories, 2, { it in filter.categories }) {
                if (!filter.categories.remove(it)) filter.categories.add(it)
                onChange()
            }
            sheet.findViewById<LinearLayout>(R.id.filter_sort).showChecks(sort, 1, { filter.expiringFirst }) {
                filter.expiringFirst = !filter.expiringFirst
                onChange()
            }
        }

        sheet.findViewById<View>(R.id.filter_view_group).visibility = if (showView) View.VISIBLE else View.GONE
        sheet.findViewById<View>(R.id.filter_categories_group).visibility = if (showCategories) View.VISIBLE else View.GONE
        sheet.findViewById<View>(R.id.filter_sort_group).visibility = if (showSort) View.VISIBLE else View.GONE
        sheet.findViewById<View>(R.id.filter_reset).setOnClickListener {
            filter.reset()
            draw()
            onChange()
        }
        sheet.findViewById<View>(R.id.filter_done).setOnClickListener { dialog.dismiss() }
        draw()
    }
}

// This draws the Filter button, coloured in when a filter is on.
fun View.showFilterChip(chosenCategories: Int, active: Boolean) {
    background = context.outlined(if (active) R.color.blush else R.color.card, radiusDp = 18f)
    findViewById<TextView>(R.id.filter_chip_label).text =
        if (chosenCategories < FridgeCategories.IDS.size) context.getString(R.string.fridge_filter_count, chosenCategories)
        else context.getString(R.string.fridge_filter)
}
