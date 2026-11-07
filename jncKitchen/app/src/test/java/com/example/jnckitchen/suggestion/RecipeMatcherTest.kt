package com.example.jnckitchen.suggestion

import com.example.jnckitchen.data.Ingredient
import com.example.jnckitchen.data.Item
import com.example.jnckitchen.data.Recipe
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone
import java.util.concurrent.TimeUnit

// tests for RecipeMatcher (right click -> Run)
class RecipeMatcherTest {

    // fixed today so it works any day
    private val now = 1_800_000_000_000L
    private val day = TimeUnit.DAYS.toMillis(1)

    // helpers to keep the tests short
    // ownerId "" = Shared, "me" = my shelf, "nicole" = someone else
    private fun item(name: String, qty: Double, unit: String = "pcs", expiresInDays: Long? = null, ownerId: String = "") =
        Item(
            name = name,
            unit = unit,
            unitSize = qty,
            quantity = 1.0,
            ownerId = ownerId,
            expiryDate = expiresInDays?.let { Timestamp((now + it * day) / 1000, 0) }
        )

    private fun ing(name: String, qty: Double, unit: String = "pcs") = Ingredient(name, qty, unit)

    private fun recipe(name: String, vararg ingredients: Ingredient) =
        Recipe(name = name, ingredients = ingredients.toList())

    private fun suggest(items: List<Item>, recipes: List<Recipe>) =
        RecipeMatcher.suggestRecipes(items, recipes, myId = "me", nowMillis = now, timeZone = TimeZone.getTimeZone("UTC"))

    // can cook when everything is there
    @Test
    fun canCookWhenEverythingIsInTheFridge() {
        val result = suggest(
            listOf(item("egg", 3.0), item("tomato", 2.0)),
            listOf(recipe("Tomato egg", ing("egg", 2.0), ing("tomato", 2.0)))
        )
        assertEquals(1, result.size)
        assertTrue(result[0].canCook)
        assertEquals(100, result[0].matchPercent)
    }

    // too little = notEnough
    @Test
    fun tooLittleCountsAsNotEnough() {
        val result = suggest(
            listOf(item("egg", 1.0)),
            listOf(recipe("Boiled eggs", ing("egg", 2.0)))
        )
        assertEquals(listOf("egg"), result[0].notEnough.map { it.name })
        assertFalse(result[0].canCook)
        assertEquals(100, result[0].matchPercent)  // egg is there, just not enough
    }

    // "You have 2/3" numbers (not enough still counts)
    @Test
    fun foundCountIncludesNotEnough() {
        val result = suggest(
            listOf(item("egg", 1.0), item("tomato", 2.0)),
            listOf(recipe("Tomato egg", ing("egg", 2.0), ing("tomato", 2.0), ing("onion", 1.0)))
        )
        assertEquals(2, result[0].foundCount)
        assertEquals(3, result[0].totalCount)
        assertEquals(66, result[0].matchPercent)
    }

    // expires today still counts even if saved as midnight
    // (only skipped from tomorrow, like the fridge label)
    @Test
    fun expiresTodayStillCounts() {
        val midnightToday = now - now % day
        val tofu = Item(
            name = "tofu", unit = "pcs", unitSize = 1.0, quantity = 1.0,
            expiryDate = Timestamp(midnightToday / 1000, 0)
        )
        val result = suggest(listOf(tofu), listOf(recipe("Tofu soup", ing("tofu", 1.0))))
        assertTrue(result[0].canCook)
        assertEquals(0, result[0].soonestExpiryDays)
        assertEquals(listOf("tofu"), result[0].expiringSoonUsed)
    }

    // "Eggs" = "egg" (capitals, plurals, spaces)
    @Test
    fun pluralsAndCapitalsMatch() {
        val result = suggest(
            listOf(item("  Eggs ", 3.0), item("Tomatoes", 2.0)),
            listOf(recipe("Tomato egg", ing("egg", 2.0), ing("tomato", 2.0)))
        )
        assertTrue(result[0].canCook)
    }

    // expired food doesnt count
    @Test
    fun expiredFoodIsIgnored() {
        val result = suggest(
            listOf(item("egg", 6.0, expiresInDays = -1), item("milk", 500.0, "ml")),
            listOf(recipe("Omelette", ing("egg", 2.0), ing("milk", 100.0, "ml")))
        )
        assertEquals(listOf("egg"), result[0].missing.map { it.name })
        assertFalse(result[0].canCook)
    }

    // every recipe comes back (RecipeFilter hides weak ones)
    @Test
    fun everyRecipeComesBack() {
        val result = suggest(
            listOf(item("egg", 5.0)),
            listOf(
                recipe("Cake", ing("egg", 2.0), ing("flour", 200.0, "g"), ing("milk", 100.0, "ml"), ing("sugar", 50.0, "g")),
                recipe("Omelette", ing("egg", 2.0), ing("milk", 50.0, "ml"))
            )
        )
        assertEquals(listOf("Omelette", "Cake"), result.map { it.recipe.name })
    }

    // only my shelf + Shared count
    @Test
    fun onlyMyShelfAndSharedCount() {
        val result = suggest(
            listOf(item("egg", 2.0, ownerId = "nicole"), item("milk", 500.0, "ml", ownerId = "me"), item("rice", 500.0, "g")),
            listOf(recipe("Rice milk egg", ing("egg", 1.0), ing("milk", 100.0, "ml"), ing("rice", 100.0, "g")))
        )
        assertEquals(listOf("egg"), result[0].missing.map { it.name })  // Nicole's eggs dont count
        assertEquals(listOf("milk", "rice"), result[0].have.map { it.name })
    }

    // what to buy: missing = all, not enough = the rest
    @Test
    fun toBuyHasOnlyWhatsNeeded() {
        val result = suggest(
            listOf(item("flour", 120.0, "g"), item("egg", 5.0)),
            listOf(recipe("Pancakes", ing("flour", 0.2, "kg"), ing("egg", 2.0), ing("milk", 300.0, "ml")))
        )
        val toBuy = result[0].toBuy.map { "${it.name} ${it.quantity} ${it.unit}" }
        assertEquals(listOf("flour 80.0 g", "milk 300.0 ml"), toBuy)  // 0.2 kg = 200 g, we have 120 g
    }

    // order: can cook -> expiring soon -> higher %
    @Test
    fun sortsCookableFirstThenExpiringSoonThenMatchPercent() {
        val result = suggest(
            listOf(
                item("egg", 5.0),
                item("spinach", 1.0, expiresInDays = 2),
                item("rice", 500.0, "g")
            ),
            listOf(
                recipe("Fried rice", ing("rice", 300.0, "g"), ing("egg", 2.0), ing("onion", 1.0)),  // 66%
                recipe("Spinach soup", ing("spinach", 1.0), ing("onion", 1.0)),  // 50% but spinach expires soon
                recipe("Boiled eggs", ing("egg", 2.0))  // can cook
            )
        )
        assertEquals(listOf("Boiled eggs", "Spinach soup", "Fried rice"), result.map { it.recipe.name })
        assertEquals(listOf("spinach"), result[1].expiringSoonUsed)
    }

    // kg and l get changed to g and ml
    @Test
    fun unitsAreConverted() {
        val result = suggest(
            listOf(item("rice", 0.5, "kg"), item("milk", 1.0, "l")),
            listOf(recipe("Rice pudding", ing("rice", 300.0, "g"), ing("milk", 1200.0, "ml")))
        )
        assertEquals(listOf("rice"), result[0].have.map { it.name })  // 500 g, enough
        assertEquals(listOf("milk"), result[0].notEnough.map { it.name })  // 1000 ml, not enough
    }

    // same food in 2 items gets added up
    @Test
    fun sameFoodInSeveralItemsIsAddedUp() {
        val result = suggest(
            listOf(item("egg", 2.0), item("Eggs", 2.0)),
            listOf(recipe("Big omelette", ing("egg", 4.0)))
        )
        assertTrue(result[0].canCook)
    }

    // in can cook, the one expiring first is on top
    @Test
    fun soonestExpiringFoodComesFirst() {
        val result = suggest(
            listOf(
                item("milk", 500.0, "ml", expiresInDays = 1),
                item("egg", 5.0, expiresInDays = 3),
                item("rice", 500.0, "g")
            ),
            listOf(
                recipe("Plain rice", ing("rice", 200.0, "g")),  // nothing expires
                recipe("Boiled eggs", ing("egg", 2.0)),  // eggs in 3 days
                recipe("Warm milk", ing("milk", 200.0, "ml"))  // milk in 1 day
            )
        )
        assertEquals(listOf("Warm milk", "Boiled eggs", "Plain rice"), result.map { it.recipe.name })
        assertEquals(1, result[0].soonestExpiryDays)
        assertEquals(null, result[2].soonestExpiryDays)
    }
}