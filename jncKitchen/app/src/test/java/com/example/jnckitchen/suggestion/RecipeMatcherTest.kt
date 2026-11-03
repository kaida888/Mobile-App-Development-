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

// These are the tests for RecipeMatcher. (right click this file -> Run to check them)
class RecipeMatcherTest {

    // This is a fixed "today", so the tests give the same result on any day.
    private val now = 1_800_000_000_000L
    private val day = TimeUnit.DAYS.toMillis(1)

    // These are small helpers so each test is shorter.
    // (ownerId "" = the Shared shelf, "me" = my shelf, "nicole" = someone else's shelf)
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

    // This checks that a recipe can be cooked when everything is in the fridge.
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

    // This checks that having too little goes to "notEnough".
    @Test
    fun tooLittleCountsAsNotEnough() {
        val result = suggest(
            listOf(item("egg", 1.0)),
            listOf(recipe("Boiled eggs", ing("egg", 2.0)))
        )
        assertEquals(listOf("egg"), result[0].notEnough.map { it.name })
        assertFalse(result[0].canCook)
        assertEquals(100, result[0].matchPercent)   // (the egg is in the fridge, there's just not enough)
    }

    // This checks the "You have 2/3 ingredients" numbers. (not enough still counts as found)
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

    // This checks that food that "Expires today" is still used, even if its date is saved as midnight.
    // (it's only skipped from tomorrow, the same as the "Expired" label in the fridge)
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

    // This checks that "Eggs" and "egg" are the same. (capitals, plurals, extra spaces)
    @Test
    fun pluralsAndCapitalsMatch() {
        val result = suggest(
            listOf(item("  Eggs ", 3.0), item("Tomatoes", 2.0)),
            listOf(recipe("Tomato egg", ing("egg", 2.0), ing("tomato", 2.0)))
        )
        assertTrue(result[0].canCook)
    }

    // This checks that expired food is not counted.
    @Test
    fun expiredFoodIsIgnored() {
        val result = suggest(
            listOf(item("egg", 6.0, expiresInDays = -1), item("milk", 500.0, "ml")),
            listOf(recipe("Omelette", ing("egg", 2.0), ing("milk", 100.0, "ml")))
        )
        assertEquals(listOf("egg"), result[0].missing.map { it.name })
        assertFalse(result[0].canCook)
    }

    // This checks that every recipe comes back, even the weak ones. (RecipeFilter hides them later)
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

    // This checks that only my shelf and the Shared shelf are counted, not someone else's.
    @Test
    fun onlyMyShelfAndSharedCount() {
        val result = suggest(
            listOf(item("egg", 2.0, ownerId = "nicole"), item("milk", 500.0, "ml", ownerId = "me"), item("rice", 500.0, "g")),
            listOf(recipe("Rice milk egg", ing("egg", 1.0), ing("milk", 100.0, "ml"), ing("rice", 100.0, "g")))
        )
        assertEquals(listOf("egg"), result[0].missing.map { it.name })   // (Nicole's eggs don't count)
        assertEquals(listOf("milk", "rice"), result[0].have.map { it.name })
    }

    // This checks "what to buy": missing = the full amount, not enough = only the rest.
    @Test
    fun toBuyHasOnlyWhatsNeeded() {
        val result = suggest(
            listOf(item("flour", 120.0, "g"), item("egg", 5.0)),
            listOf(recipe("Pancakes", ing("flour", 0.2, "kg"), ing("egg", 2.0), ing("milk", 300.0, "ml")))
        )
        val toBuy = result[0].toBuy.map { "${it.name} ${it.quantity} ${it.unit}" }
        assertEquals(listOf("flour 80.0 g", "milk 300.0 ml"), toBuy)   // (0.2 kg = 200 g, we have 120 g)
    }

    // This checks the order: can cook now -> expiring soon -> higher match %
    @Test
    fun sortsCookableFirstThenExpiringSoonThenMatchPercent() {
        val result = suggest(
            listOf(
                item("egg", 5.0),
                item("spinach", 1.0, expiresInDays = 2),
                item("rice", 500.0, "g")
            ),
            listOf(
                recipe("Fried rice", ing("rice", 300.0, "g"), ing("egg", 2.0), ing("onion", 1.0)), // (66%)
                recipe("Spinach soup", ing("spinach", 1.0), ing("onion", 1.0)),                      // (50%, but the spinach expires soon)
                recipe("Boiled eggs", ing("egg", 2.0))                                                // (can cook now)
            )
        )
        assertEquals(listOf("Boiled eggs", "Spinach soup", "Fried rice"), result.map { it.recipe.name })
        assertEquals(listOf("spinach"), result[1].expiringSoonUsed)
    }

    // This checks that kg and l are changed to g and ml before comparing.
    @Test
    fun unitsAreConverted() {
        val result = suggest(
            listOf(item("rice", 0.5, "kg"), item("milk", 1.0, "l")),
            listOf(recipe("Rice pudding", ing("rice", 300.0, "g"), ing("milk", 1200.0, "ml")))
        )
        assertEquals(listOf("rice"), result[0].have.map { it.name })      // (0.5 kg = 500 g, enough)
        assertEquals(listOf("milk"), result[0].notEnough.map { it.name }) // (1 l = 1000 ml, not enough)
    }

    // This checks that the same food in 2 items is added up.
    @Test
    fun sameFoodInSeveralItemsIsAddedUp() {
        val result = suggest(
            listOf(item("egg", 2.0), item("Eggs", 2.0)),
            listOf(recipe("Big omelette", ing("egg", 4.0)))
        )
        assertTrue(result[0].canCook)
    }

    // This checks that inside the "can cook" group, the food that expires first comes first.
    @Test
    fun soonestExpiringFoodComesFirst() {
        val result = suggest(
            listOf(
                item("milk", 500.0, "ml", expiresInDays = 1),
                item("egg", 5.0, expiresInDays = 3),
                item("rice", 500.0, "g")
            ),
            listOf(
                recipe("Plain rice", ing("rice", 200.0, "g")),           // (nothing expires)
                recipe("Boiled eggs", ing("egg", 2.0)),                  // (eggs expire in 3 days)
                recipe("Warm milk", ing("milk", 200.0, "ml"))            // (milk expires in 1 day)
            )
        )
        assertEquals(listOf("Warm milk", "Boiled eggs", "Plain rice"), result.map { it.recipe.name })
        assertEquals(1, result[0].soonestExpiryDays)
        assertEquals(null, result[2].soonestExpiryDays)
    }
}