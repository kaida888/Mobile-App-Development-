package com.example.jnckitchen.suggestion

import com.example.jnckitchen.data.CartItem
import kotlin.math.ceil

// one line for the personal cart
data class CartLine(
    val name: String,
    val unitSize: Double,
    val unit: String,
    val quantity: Int
)

// recipe toBuy -> cart lines
// used by add missing to cart
// no firebase so it can be tested
object MissingToCart {

    // cart lines for one recipe
    // myCart = whats already in my cart, so nothing is added twice
    // (stuff already in the fridge doesnt count)
    fun cartLines(match: RecipeMatch, myCart: List<CartItem>): List<CartLine> {
        val alreadyInCart = myCart
            .filter { !it.inFridge }
            .map { RecipeMatcher.normalizeName(it.name) }
            .toMutableSet()

        val lines = mutableListOf<CartLine>()
        for (ingredient in match.toBuy) {
            val key = RecipeMatcher.normalizeName(ingredient.name)
            if (key in alreadyInCart) continue  // already in the cart
            alreadyInCart += key  // only once per recipe
            lines += toLine(ingredient.name.trim(), ingredient.quantity, ingredient.unit)
        }
        return lines
    }

    // one ingredient -> one cart line
    // pieces use quantity: 3 eggs -> 1 pcs x 3
    // others are one pack: 200 g -> 200 g x 1
    // no amount: salt -> 1 pcs x 1
    // unit gets cleaned first (kg -> g, piece -> pcs)
    private fun toLine(name: String, rawAmount: Double, rawUnit: String): CartLine {
        val (amount, unit) = RecipeMatcher.toBaseUnit(rawAmount, rawUnit)
        return when {
            amount <= 0 -> CartLine(name, 1.0, "pcs", 1)
            unit == "pcs" -> CartLine(name, 1.0, "pcs", ceil(amount - 1e-9).toInt().coerceAtLeast(1))
            else -> CartLine(name, amount, unit, 1)
        }
    }
}