package com.example.jnckitchen.suggestion

import com.example.jnckitchen.data.CartItem
import com.example.jnckitchen.data.Ingredient
import com.example.jnckitchen.data.Recipe
import org.junit.Assert.assertEquals
import org.junit.Test

// These are the tests for MissingToCart. (right click this file -> Run to check them)
class MissingToCartTest {

    // This is a small helper that makes a match with only "toBuy" filled in.
    private fun matchToBuy(vararg toBuy: Ingredient) =
        RecipeMatch(
            recipe = Recipe(name = "Test"), have = emptyList(), notEnough = emptyList(), missing = emptyList(),
            expiringSoonUsed = emptyList(), soonestExpiryDays = null, canCook = false, matchPercent = 0,
            toBuy = toBuy.toList()
        )

    private fun show(lines: List<CartLine>) = lines.map { "${it.name} ${it.unitSize} ${it.unit} x${it.quantity}" }

    // This checks how each kind of amount becomes a cart line.
    @Test
    fun amountsBecomeCartLines() {
        val lines = MissingToCart.cartLines(
            matchToBuy(
                Ingredient("egg", 3.0, "pcs"),
                Ingredient("rice", 0.5, "kg"),
                Ingredient("salt", 0.0, "g")
            ),
            myCart = emptyList()
        )
        assertEquals(listOf("egg 1.0 pcs x3", "rice 500.0 g x1", "salt 1.0 pcs x1"), show(lines))
    }

    // This checks that food already waiting in the cart is skipped. ("Eggs" = "egg")
    @Test
    fun skipsWhatsAlreadyInTheCart() {
        val lines = MissingToCart.cartLines(
            matchToBuy(Ingredient("egg", 2.0, "pcs"), Ingredient("milk", 200.0, "ml")),
            myCart = listOf(CartItem(name = "Eggs"))
        )
        assertEquals(listOf("milk"), lines.map { it.name })
    }

    // This checks that an item that already went into the fridge doesn't block it.
    @Test
    fun itemInFridgeDoesNotBlock() {
        val lines = MissingToCart.cartLines(
            matchToBuy(Ingredient("milk", 200.0, "ml")),
            myCart = listOf(CartItem(name = "milk", inFridge = true))
        )
        assertEquals(listOf("milk"), lines.map { it.name })
    }
}