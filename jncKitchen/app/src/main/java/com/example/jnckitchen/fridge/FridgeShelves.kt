package com.example.jnckitchen.fridge

import com.example.jnckitchen.data.Item

// This is one shelf on the Fridge screen.
data class Shelf(
    val ownerId: String,       // The member's user ID ("" = the Shared shelf)
    val items: List<Item>
)

// This sorts, groups and searches the fridge items for the screens.
// It doesn't connect to Firebase, so it can be tested on the computer.
object FridgeShelves {

    // This makes the shelves for the Fridge screen: Shared first, then one shelf per member.
    // (members with no items still get an empty shelf, like "Cat's shelf is empty")
    fun shelves(items: List<Item>, memberIds: List<String>): List<Shelf> {
        val shared = Shelf("", items.filter { it.ownerId.isEmpty() })
        val perMember = memberIds.distinct().map { id -> Shelf(id, items.filter { it.ownerId == id }) }
        return listOf(shared) + perMember
    }

    // This finds items by name on every shelf. ("mil" finds "Milk", capitals don't matter)
    fun search(items: List<Item>, text: String): List<Item> {
        val query = text.trim().lowercase()
        if (query.isEmpty()) return items
        return items.filter { it.name.lowercase().contains(query) }
    }

    // This keeps only the chosen categories. (an empty choice means all categories)
    fun filterByCategories(items: List<Item>, categories: Set<String>): List<Item> =
        if (categories.isEmpty()) items else items.filter { it.category in categories }

    // This groups the items by category, in the screen's order. (View by category)
    // (categories with no items are left out)
    fun byCategory(items: List<Item>): Map<String, List<Item>> =
        com.example.jnckitchen.data.FridgeCategories.IDS
            .associateWith { cat -> items.filter { it.category == cat } }
            .filterValues { it.isNotEmpty() }

    // This sorts the items so the ones that expire first are on top. (Expiring first)
    // (items without an expiry date go to the bottom)
    fun expiringFirst(items: List<Item>): List<Item> =
        items.sortedWith(compareBy<Item> { it.expiryDate == null }.thenBy { it.expiryDate?.toDate()?.time ?: 0L })

    // This makes the amount text on a sticker, like "2 × 500 ml" or "1 block".
    fun amountText(item: Item): String {
        val size = trim(item.unitSize)
        val qty = trim(item.quantity)
        return if (item.quantity == 1.0) "$size ${item.unit}" else "$qty × $size ${item.unit}"
    }

    // This writes a number without ".0". (2.0 -> "2", 0.5 -> "0.5")
    private fun trim(number: Double): String =
        if (number % 1.0 == 0.0) number.toLong().toString() else number.toString()
}