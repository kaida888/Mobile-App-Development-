package com.example.jnckitchen.fridge

import com.example.jnckitchen.data.CartItem

// This is the small maths for the cart screens.
// It doesn't connect to Firebase, so it can be tested on the computer.
object CartMath {

    // This gives the total price of a cart, like ¥96 on the Shop screen. (price x quantity for each item)
    fun total(items: List<CartItem>): Double =
        Math.round(items.sumOf { it.price * it.quantity } * 100) / 100.0

    // This counts the items that are still to buy, like "4 items to buy". (not ticked yet)
    fun toBuy(items: List<CartItem>): Int = items.count { !it.checked }

    // This gives the ticked items that are not in the fridge yet. (for "Put it in the fridge?")
    fun waitingForFridge(items: List<CartItem>): List<CartItem> = items.filter { it.checked && !it.inFridge }
}