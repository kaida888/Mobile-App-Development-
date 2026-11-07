package com.example.jnckitchen.fridge

import com.example.jnckitchen.data.CartItem

// small maths for the cart screens
object CartMath {

    // total price of a cart
    fun total(items: List<CartItem>): Double =
        Math.round(items.sumOf { it.price * it.quantity } * 100) / 100.0

    // how many still to buy (not ticked)
    fun toBuy(items: List<CartItem>): Int = items.count { !it.checked }

    // ticked but not in the fridge yet
    fun waitingForFridge(items: List<CartItem>): List<CartItem> = items.filter { it.checked && !it.inFridge }
}