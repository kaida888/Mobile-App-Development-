package com.example.jnckitchen.suggestion

import com.example.jnckitchen.data.CartItem
import kotlin.math.ceil

// This is one line that goes into the Personal cart. (the same fields the cart uses)
data class CartLine(
    val name: String,
    val unitSize: Double,
    val unit: String,
    val quantity: Int
)

// This turns "what to buy for this recipe" into cart lines.
// It's used by CartRepository.addMissingToCart (the "Add missing to cart" button).
// It doesn't connect to Firebase, so it can be tested.
object MissingToCart {

    // This makes the cart lines for one recipe.
    // myCart = what's already in the user's Personal cart, so the same food isn't added twice.
    // (an item that already went into the fridge doesn't count, it's not waiting to be bought anymore)
    fun cartLines(match: RecipeMatch, myCart: List<CartItem>): List<CartLine> {
        val alreadyInCart = myCart
            .filter { !it.inFridge }
            .map { RecipeMatcher.normalizeName(it.name) }
            .toMutableSet()

        val lines = mutableListOf<CartLine>()
        for (ingredient in match.toBuy) {
            val key = RecipeMatcher.normalizeName(ingredient.name)
            if (key in alreadyInCart) continue   // (it's already in the cart)
            alreadyInCart += key                 // (so the same food in one recipe is only added once)
            lines += toLine(ingredient.name.trim(), ingredient.quantity, ingredient.unit)
        }
        return lines
    }

    // This changes one ingredient into a cart line.
    // Pieces are counted with quantity:   3 eggs  -> 1 pcs x 3
    // Everything else is one pack:        200 g   -> 200 g x 1
    // No amount (like "salt to taste"):   salt    -> 1 pcs x 1
    // (the unit is cleaned first, so "kg" becomes "g" and "piece" becomes "pcs")
    private fun toLine(name: String, rawAmount: Double, rawUnit: String): CartLine {
        val (amount, unit) = RecipeMatcher.toBaseUnit(rawAmount, rawUnit)
        return when {
            amount <= 0 -> CartLine(name, 1.0, "pcs", 1)
            unit == "pcs" -> CartLine(name, 1.0, "pcs", ceil(amount - 1e-9).toInt().coerceAtLeast(1))
            else -> CartLine(name, amount, unit, 1)
        }
    }
}