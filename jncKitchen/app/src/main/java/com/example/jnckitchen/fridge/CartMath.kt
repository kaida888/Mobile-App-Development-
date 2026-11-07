package com.example.jnckitchen.fridge

import com.example.jnckitchen.data.CartItem

// small maths for the cart screens
object CartMath {

    // how many still to buy (not ticked)
    fun toBuy(items: List<CartItem>): Int = items.count { !it.checked }

    // ticked but not in the fridge yet
    fun waitingForFridge(items: List<CartItem>): List<CartItem> = items.filter { it.checked && !it.inFridge }
}