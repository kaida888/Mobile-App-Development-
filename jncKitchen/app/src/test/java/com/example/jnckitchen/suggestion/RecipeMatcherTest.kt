package com.example.jnckitchen.suggestion

import com.example.jnckitchen.data.Ingredient
import com.example.jnckitchen.data.Item
import com.example.jnckitchen.data.Recipe
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

// These are the tests for RecipeMatcher. (right click this file -> Run to check them)
class RecipeMatcherTest {

    // This is a fixed "today", so the tests give the same result on any day.
    private val now = 1_800_000_000_000L
    private val day = TimeUnit.DAYS.toMillis(1)

    // These are small helpers so each test is shorter.
    private fun item(name: String, qty: Double, unit: String = "pcs", expiresInDays: Long? = null) =
        Item(
            name = name,
            unit = unit,
            unitSize = qty,
            quantity = 1.0,
            expiryDate = expiresInDays?.let { Timestamp((now + it * day) / 1000, 0) }
        )

    private fun ing(name: String, qty: Double, unit: String = "pcs") = Ingredient(name, qty, unit)

    private fun recipe(name: String, vararg ingredients: Ingredient) =
        Recipe(name = name, ingredients = ingredients.toList())

    private fun suggest(items: List<Item>, recipes: List<Recipe>) =
        RecipeMatcher.suggestRecipes(items, recipes, nowMillis = now)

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
        assertEquals(0, result[0].matchPercent)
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

    // This checks that recipes missing more than 2 ingredients are hidden.
    @Test
    fun recipesMissingMoreThanTwoAreHidden() {
        val result = suggest(
            listOf(item("egg", 5.0)),
            listOf(
                recipe("Cake", ing("egg", 2.0), ing("flour", 200.0, "g"), ing("milk", 100.0, "ml"), ing("sugar", 50.0, "g")),
                recipe("Omelette", ing("egg", 2.0), ing("milk", 50.0, "ml"))
            )
        )
        assertEquals(listOf("Omelette"), result.map { it.recipe.name })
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