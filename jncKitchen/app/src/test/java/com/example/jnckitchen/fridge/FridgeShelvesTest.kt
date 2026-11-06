package com.example.jnckitchen.fridge

import com.example.jnckitchen.data.CartItem
import com.example.jnckitchen.data.FridgeCategories
import com.example.jnckitchen.data.Item
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Test

// tests for FridgeShelves and CartMath (right click -> Run)
class FridgeShelvesTest {

    // makes one item (expiresAt in seconds, null = no date)
    private fun item(name: String, owner: String = "", category: String = "other", expiresAt: Long? = null) =
        Item(name = name, ownerId = owner, category = category, expiryDate = expiresAt?.let { Timestamp(it, 0) })

    // --- amounts ---

    // total = per item x quantity
    @Test
    fun totalAmount() {
        assertEquals(1000.0, Item(name = "Milk", unitSize = 500.0, unit = "ml", quantity = 2.0).totalAmount(), 0.0001)
        assertEquals(10.0, Item(name = "Eggs", unitSize = 1.0, unit = "pcs", quantity = 10.0).totalAmount(), 0.0001)
    }

    // sticker text
    @Test
    fun amountText() {
        assertEquals("1 L", FridgeShelves.amountText(Item(name = "Milk", unitSize = 1.0, unit = "L", quantity = 1.0)))
        assertEquals("2 × 500 ml", FridgeShelves.amountText(Item(name = "Milk", unitSize = 500.0, unit = "ml", quantity = 2.0)))
        assertEquals("1 block", FridgeShelves.amountText(Item(name = "Tofu", unitSize = 1.0, unit = "block", quantity = 1.0)))
        assertEquals("0.5 × 300 g", FridgeShelves.amountText(Item(name = "Pork", unitSize = 300.0, unit = "g", quantity = 0.5)))
    }

    // --- shelves ---

    // Shared first, then members, empty shelf too
    @Test
    fun shelvesSharedFirstThenMembers() {
        val items = listOf(item("Milk"), item("Tofu", "R"), item("Apple", "N"), item("Rice"))
        val shelves = FridgeShelves.shelves(items, listOf("N", "R", "C"))
        assertEquals(listOf("", "N", "R", "C"), shelves.map { it.ownerId })
        assertEquals(listOf("Milk", "Rice"), shelves[0].items.map { it.name })
        assertEquals(0, shelves[3].items.size)  // Cat's shelf is empty
    }

    // --- search, filter, sort ---

    // search all shelves (capitals dont matter)
    @Test
    fun searchByName() {
        val items = listOf(item("Milk"), item("Oat milk", "N"), item("Tofu"))
        assertEquals(listOf("Milk", "Oat milk"), FridgeShelves.search(items, " MIL ").map { it.name })
        assertEquals(3, FridgeShelves.search(items, "").size)
    }

    // category filter + view by category
    @Test
    fun categories() {
        val items = listOf(item("Carrot", category = "vegetables"), item("Milk", category = "dairy"), item("Cabbage", category = "vegetables"))
        assertEquals(listOf("Carrot", "Cabbage"), FridgeShelves.filterByCategories(items, setOf("vegetables")).map { it.name })
        assertEquals(3, FridgeShelves.filterByCategories(items, emptySet()).size)
        assertEquals(listOf("vegetables", "dairy"), FridgeShelves.byCategory(items).keys.toList())
        assertEquals("other", FridgeCategories.normalize("Snacks"))
        assertEquals("meat", FridgeCategories.normalize(" Meat "))
    }

    // expiring first (no date at the bottom)
    @Test
    fun expiringFirst() {
        val items = listOf(item("Rice"), item("Milk", expiresAt = 2000), item("Tofu", expiresAt = 1000))
        assertEquals(listOf("Tofu", "Milk", "Rice"), FridgeShelves.expiringFirst(items).map { it.name })
    }

    // --- cart ---

    // cart total (96 like the design)
    @Test
    fun cartTotal() {
        val shared = listOf(
            CartItem(name = "Rice", shared = true, price = 45.0, quantity = 1),
            CartItem(name = "Eggs", shared = true, price = 15.0, quantity = 1),
            CartItem(name = "Dish soap", shared = true, price = 18.0, quantity = 1),
            CartItem(name = "Soy sauce", shared = true, price = 12.0, quantity = 1),
            CartItem(name = "Cabbage", shared = true, price = 6.0, quantity = 1)
        )
        assertEquals(96.0, CartMath.total(shared), 0.0001)
        assertEquals(0.3, CartMath.total(listOf(CartItem(price = 0.1, quantity = 3))), 0.0001)  // no 0.30000000000000004
    }

    // items to buy + put in fridge list
    @Test
    fun cartCounts() {
        val items = listOf(
            CartItem(name = "Green onion", checked = true, inFridge = true),
            CartItem(name = "Chili paste"),
            CartItem(name = "Tomatoes", checked = true),
            CartItem(name = "Yogurt")
        )
        assertEquals(2, CartMath.toBuy(items))
        assertEquals(listOf("Tomatoes"), CartMath.waitingForFridge(items).map { it.name })
    }
}