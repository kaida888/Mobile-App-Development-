package com.example.jnckitchen.suggestion

import com.example.jnckitchen.data.Ingredient
import com.example.jnckitchen.data.Item
import com.example.jnckitchen.data.Recipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// These are the tests for RecipeServings. (right click this file -> Run to check them)
class RecipeServingsTest {

    private val mapoTofu = Recipe(
        name = "Mapo tofu",
        servings = 1,
        calories = 420,
        ingredients = listOf(
            Ingredient("tofu", 1.0, "pcs"),
            Ingredient("pork belly", 150.0, "g"),
            Ingredient("soy sauce", 0.1, "l"),
            Ingredient("salt", 0.0, "")
        )
    )

    private fun amounts(recipe: Recipe) = recipe.ingredients.map { "${it.name} ${it.quantity}" }

    // This checks that 2 servings doubles every amount.
    @Test
    fun twoServingsDoubleTheAmounts() {
        val scaled = RecipeServings.scaleIngredients(mapoTofu, 2)
        assertEquals(listOf("tofu 2.0", "pork belly 300.0", "soy sauce 0.2", "salt 0.0"), amounts(scaled))
        assertEquals(2, scaled.servings)
        assertEquals(420, scaled.calories)   // (calories are per serving, they don't change)
    }

    // This checks that the decimals stay clean. (0.1 x 3 = 0.3)
    @Test
    fun decimalsStayClean() {
        val scaled = RecipeServings.scaleIngredients(mapoTofu, 3)
        assertEquals(0.3, scaled.ingredients[2].quantity, 0.0)
    }

    // This checks that the stepper can't go below 1.
    @Test
    fun servingsNeverBelowOne() {
        assertEquals(1, RecipeServings.scaleIngredients(mapoTofu, 0).servings)
    }

    // This checks that more servings can turn "have" into "not enough", and the cart amount follows.
    // (1 block of tofu is enough for 1 serving, but 2 servings need 2 blocks)
    @Test
    fun moreServingsNeedMoreFood() {
        val fridge = listOf(
            Item(name = "tofu", unitSize = 1.0, unit = "pcs", quantity = 1.0),
            Item(name = "pork belly", unitSize = 500.0, unit = "g", quantity = 1.0),
            Item(name = "soy sauce", unitSize = 500.0, unit = "ml", quantity = 1.0),
            Item(name = "salt", unitSize = 1.0, unit = "pcs", quantity = 1.0)
        )
        val one = RecipeServings.matchForServings(fridge, mapoTofu, myId = "me", servings = 1)!!
        val two = RecipeServings.matchForServings(fridge, mapoTofu, myId = "me", servings = 2)!!

        assertTrue(one.canCook)
        assertFalse(two.canCook)
        assertEquals(listOf("tofu"), two.notEnough.map { it.name })
        assertEquals(listOf("tofu 1.0 pcs"), two.toBuy.map { "${it.name} ${it.quantity} ${it.unit}" })   // (only 1 more block)
    }
}