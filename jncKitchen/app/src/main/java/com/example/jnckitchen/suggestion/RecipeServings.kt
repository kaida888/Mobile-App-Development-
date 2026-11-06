package com.example.jnckitchen.suggestion

import com.example.jnckitchen.data.Item
import com.example.jnckitchen.data.Recipe
import kotlin.math.roundToLong

// servings stepper on the recipe screen
// recipes are saved for 1 serving so we multiply here
object RecipeServings {

    const val MIN_SERVINGS = 1
    const val MAX_SERVINGS = 20

    // same recipe with amounts for the chosen servings
    // ex: 150 g pork x 2 = 300 g, salt to taste stays 0
    // calories stay the same (per serving)
    fun scaleIngredients(recipe: Recipe, servings: Int): Recipe {
        val wanted = servings.coerceIn(MIN_SERVINGS, MAX_SERVINGS)
        val saved = recipe.servings.coerceAtLeast(1)  // servings 0 counts as 1
        val factor = wanted.toDouble() / saved
        return recipe.copy(
            servings = wanted,
            ingredients = recipe.ingredients.map { it.copy(quantity = roundAmount(it.quantity * factor)) }
        )
    }

    // checks one recipe for the chosen servings
    // screen uses it for in your fridge / missing
    // and add missing to cart gets these amounts too
    // null only if the recipe has no ingredients
    fun matchForServings(
        items: List<Item>,
        recipe: Recipe,
        myId: String,
        servings: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): RecipeMatch? =
        RecipeMatcher.suggestRecipes(items, listOf(scaleIngredients(recipe, servings)), myId, nowMillis).firstOrNull()

    // round to 2 decimals (0.1 x 3 = 0.3 not 0.30000000000000004)
    private fun roundAmount(amount: Double): Double = (amount * 100).roundToLong() / 100.0
}