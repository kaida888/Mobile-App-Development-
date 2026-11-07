package com.example.jnckitchen.fridge

import com.example.jnckitchen.data.Item

// one shelf on the fridge screen
data class Shelf(
    val ownerId: String,  // "" = Shared
    val items: List<Item>
)

// sorting, grouping and search for the fridge
// no firebase so it can be tested
object FridgeShelves {

    // Shared first, then one shelf per member
    // (empty shelves still show)
    fun shelves(items: List<Item>, memberIds: List<String>): List<Shelf> {
        val shared = Shelf("", items.filter { it.ownerId.isEmpty() })
        val perMember = memberIds.distinct().map { id -> Shelf(id, items.filter { it.ownerId == id }) }
        return listOf(shared) + perMember
    }

    // search by name on all shelves ("mil" finds Milk)
    fun search(items: List<Item>, text: String): List<Item> {
        val query = text.trim().lowercase()
        if (query.isEmpty()) return items
        return items.filter { it.name.lowercase().contains(query) }
    }

    // only the picked categories (none picked = all)
    fun filterByCategories(items: List<Item>, categories: Set<String>): List<Item> =
        if (categories.isEmpty()) items else items.filter { it.category in categories }

    // groups by category (view by category)
    // empty categories are skipped
    fun byCategory(items: List<Item>): Map<String, List<Item>> =
        com.example.jnckitchen.data.FridgeCategories.IDS
            .associateWith { cat -> items.filter { it.category == cat } }
            .filterValues { it.isNotEmpty() }

    // expiring first
    // no expiry date goes last
    fun expiringFirst(items: List<Item>): List<Item> =
        items.sortedWith(compareBy<Item> { it.expiryDate == null }.thenBy { it.expiryDate?.toDate()?.time ?: 0L })

    // text like "2 × 500 ml"
    fun amountText(item: Item): String {
        val size = trim(item.unitSize)
        val qty = trim(item.quantity)
        return if (item.quantity == 1.0) "$size ${item.unit}" else "$qty × $size ${item.unit}"
    }

    // 2.0 -> "2"
    private fun trim(number: Double): String =
        if (number % 1.0 == 0.0) number.toLong().toString() else number.toString()
}