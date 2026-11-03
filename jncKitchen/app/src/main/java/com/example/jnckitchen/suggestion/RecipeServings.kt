package com.example.jnckitchen.suggestion

import com.example.jnckitchen.data.Item
import com.example.jnckitchen.data.Recipe
import kotlin.math.roundToLong

// This is the Servings stepper on the recipe detail screen. (1 -> 2 -> 3)
// All our recipes are saved for 1 serving, so the amounts are multiplied here.
// It doesn't connect to Firebase.
object RecipeServings {

    const val MIN_SERVINGS = 1
    const val MAX_SERVINGS = 20

    // This gives the same recipe with the amounts changed for the chosen servings.
    // (1 serving 150 g pork -> 2 servings 300 g pork, "salt to taste" (0) stays 0)
    // Calories stay the same, because they're for one serving.
    fun scaleIngredients(recipe: Recipe, servings: Int): Recipe {
        val wanted = servings.coerceIn(MIN_SERVINGS, MAX_SERVINGS)
        val saved = recipe.servings.coerceAtLeast(1)   // (a recipe with servings 0 counts as 1)
        val factor = wanted.toDouble() / saved
        return recipe.copy(
            servings = wanted,
            ingredients = recipe.ingredients.map { it.copy(quantity = roundAmount(it.quantity * factor)) }
        )
    }

    // This checks one recipe against the fridge for the chosen servings.
    // The screen uses it for the "In your fridge / Missing" lists, and gives the result to
    // CartRepository.addMissingToCart, so the cart gets the amounts for these servings too.
    // (it's null only if the recipe has no ingredients)
    fun matchForServings(
        items: List<Item>,
        recipe: Recipe,
        myId: String,
        servings: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): RecipeMatch? =
        RecipeMatcher.suggestRecipes(items, listOf(scaleIngredients(recipe, servings)), myId, nowMillis).firstOrNull()

    // This rounds an amount to 2 decimals. (so 0.1 x 3 shows 0.3, not 0.30000000000000004)
    private fun roundAmount(amount: Double): Double = (amount * 100).roundToLong() / 100.0
}