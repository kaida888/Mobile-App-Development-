package com.example.jnckitchen.ui.cook

import com.example.jnckitchen.data.Item
import com.example.jnckitchen.notifications.ExpiryChecker
import com.example.jnckitchen.suggestion.RecipeMatch
import com.example.jnckitchen.suggestion.RecipeMatcher

// This is one fridge item that changes after cooking. (newQuantity 0 = it's used up)
data class FridgeUse(val item: Item, val newQuantity: Double)

// This works out what "I cooked this!" takes out of the fridge.
// It doesn't connect to Firebase, so it can be tested on the computer.
object CookedPlan {

    fun uses(
        match: RecipeMatch,
        items: List<Item>,
        myId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): List<FridgeUse> {
        // The same food the matcher counts: my shelf + the Shared shelf, without the expired ones.
        // The food that expires first is used first.
        val usable = items
            .filter { it.ownerId.isEmpty() || it.ownerId == myId }
            .filter { it.quantity > 0 && !ExpiryChecker.isExpired(it, nowMillis) }
            .sortedBy { it.expiryDate?.toDate()?.time ?: Long.MAX_VALUE }

        val left = mutableMapOf<String, Double>()   // Item ID -> the amount left, in the item's base unit
        for (ingredient in match.have + match.notEnough) {
            var needed = RecipeMatcher.toBaseUnit(ingredient.quantity, ingredient.unit).first
            val neededUnit = RecipeMatcher.toBaseUnit(ingredient.quantity, ingredient.unit).second
            val name = RecipeMatcher.normalizeName(ingredient.name)
            if (needed <= 0) continue   // (like "salt to taste", there's no amount to take)

            for (item in usable) {
                if (needed <= 0) break
                if (RecipeMatcher.normalizeName(item.name) != name) continue
                val (total, unit) = RecipeMatcher.toBaseUnit(item.totalAmount(), item.unit)
                if (unit != neededUnit) continue   // (units can't be compared, like g and pcs)
                val amount = left[item.id] ?: total
                val taken = minOf(amount, needed)
                left[item.id] = amount - taken
                needed -= taken
            }
        }

        return usable.mapNotNull { item ->
            val amount = left[item.id] ?: return@mapNotNull null
            val perItem = RecipeMatcher.toBaseUnit(item.unitSize, item.unit).first
            val quantity = amount / perItem
            FridgeUse(item, if (quantity < 1e-9) 0.0 else quantity)
        }.filter { it.newQuantity != it.item.quantity }
    }
}
