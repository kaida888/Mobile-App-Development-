package com.example.jnckitchen.suggestion

import com.example.jnckitchen.data.Ingredient
import com.example.jnckitchen.data.Item
import com.example.jnckitchen.data.Recipe
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

// This is the result for one recipe. Rere's recipe screen gets a list of these.
data class RecipeMatch(
    val recipe: Recipe,
    val have: List<Ingredient>,          // The ingredients we have enough of
    val notEnough: List<Ingredient>,     // The ingredients we have but too little
    val missing: List<Ingredient>,       // The ingredients that are not in the fridge
    val expiringSoonUsed: List<String>,  // The ingredients that expire in 3 days or less
    val soonestExpiryDays: Int?,         // The days until the first used ingredient expires (null = nothing expires)
    val canCook: Boolean,                // This is true if nothing is missing or not enough
    val matchPercent: Int,               // The match from 0 to 100 (only counts "have")
    val toBuy: List<Ingredient> = emptyList()  // What to buy to cook it (missing = full amount, not enough = only the rest)
)

// This is the recipe matcher. It checks the fridge and tells which recipes we can cook.
// It doesn't connect to Firebase, the items and recipes are given from the repositories.
object RecipeMatcher {

    // The number of days that counts as "expiring soon"
    private const val EXPIRING_SOON_DAYS = 3L

    // This is the main function that the screen calls.
    // It gives back EVERY recipe, checked and sorted. RecipeFilter then hides the weak matches
    // (so "Browse all" can still show everything).
    // myId is the signed-in user. Only their own shelf and the Shared shelf are counted,
    // because we can't cook with someone else's food.
    // (nowMillis is only changed in the tests, so the tests don't depend on today's date)
    fun suggestRecipes(
        items: List<Item>,
        recipes: List<Recipe>,
        myId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): List<RecipeMatch> {
        val soonLimit = nowMillis + TimeUnit.DAYS.toMillis(EXPIRING_SOON_DAYS)

        // The fridge items we can use: my shelf + the Shared shelf, without the empty and expired ones.
        // They are grouped by name, so "egg" and "Eggs" go in the same group.
        val fridge: Map<String, List<Item>> = items
            .filter { it.ownerId == "" || it.ownerId == myId }
            .filter { it.quantity > 0 && !isExpired(it, nowMillis) }
            .groupBy { normalizeName(it.name) }

        // This checks every recipe, then sorts them.
        // The order is: can cook now -> uses the soonest expiring food -> higher match %
        // (so inside the "can cook" group, the recipe that saves the food expiring first is on top)
        return recipes
            .filter { it.ingredients.isNotEmpty() }
            .map { matchOne(it, fridge, soonLimit, nowMillis) }
            .sortedWith(
                compareByDescending<RecipeMatch> { it.canCook }
                    .thenBy(nullsLast()) { it.soonestExpiryDays }  // (fewer days first, recipes with no expiry go last)
                    .thenByDescending { it.matchPercent }
                    .thenBy { it.recipe.name.lowercase() }
            )
    }

    // This checks one recipe against the fridge.
    private fun matchOne(
        recipe: Recipe,
        fridge: Map<String, List<Item>>,
        soonLimit: Long,
        nowMillis: Long
    ): RecipeMatch {
        val have = mutableListOf<Ingredient>()
        val notEnough = mutableListOf<Ingredient>()
        val missing = mutableListOf<Ingredient>()
        val toBuy = mutableListOf<Ingredient>()
        val expiringSoon = mutableListOf<String>()
        var soonestExpiryMillis: Long? = null   // The earliest expiry date of the food this recipe uses

        for (ingredient in recipe.ingredients) {
            val inFridge = fridge[normalizeName(ingredient.name)]
            if (inFridge.isNullOrEmpty()) {
                missing += ingredient
                toBuy += ingredient
                continue
            }

            if (inFridge.any { expiresBy(it, soonLimit) }) {
                expiringSoon += ingredient.name
            }

            // This keeps the earliest expiry date we have seen so far.
            for (item in inFridge) {
                val expiry = item.expiryDate?.toDate()?.time ?: continue
                if (soonestExpiryMillis == null || expiry < soonestExpiryMillis) {
                    soonestExpiryMillis = expiry
                }
            }

            // The amounts are changed to the same unit first (kg to g, l to ml).
            // (a fridge item's amount is amount per item x quantity, like 2 x 500 ml = 1000 ml)
            // Then only the fridge items with the same unit are added up.
            val (needed, neededUnit) = toBaseUnit(ingredient.quantity, ingredient.unit)
            val comparable = inFridge
                .map { toBaseUnit(it.totalAmount(), it.unit) }
                .filter { it.second == neededUnit }

            val weHave = comparable.sumOf { it.first }
            when {
                ingredient.quantity <= 0 -> have += ingredient            // (like "salt to taste", any amount is ok)
                comparable.isEmpty() -> have += ingredient                // (units can't be compared, like g and pcs, so we trust it's there)
                weHave >= needed - 1e-9 -> have += ingredient
                else -> {
                    notEnough += ingredient
                    // Only the rest is bought, rounded up. (need 200 g, have 120 g -> buy 80 g)
                    toBuy += Ingredient(ingredient.name, ceil(needed - weHave - 1e-9), neededUnit)
                }
            }
        }

        return RecipeMatch(
            recipe = recipe,
            have = have,
            notEnough = notEnough,
            missing = missing,
            expiringSoonUsed = expiringSoon,
            soonestExpiryDays = soonestExpiryMillis?.let { ((it - nowMillis) / TimeUnit.DAYS.toMillis(1)).toInt() },
            canCook = notEnough.isEmpty() && missing.isEmpty(),
            matchPercent = have.size * 100 / recipe.ingredients.size,
            toBuy = toBuy
        )
    }

    // This checks if the item is already expired. (no expiry date means it never expires)
    private fun isExpired(item: Item, nowMillis: Long): Boolean {
        val expiry = item.expiryDate ?: return false
        return expiry.toDate().time < nowMillis
    }

    // This checks if the item expires before the limit.
    private fun expiresBy(item: Item, limitMillis: Long): Boolean {
        val expiry = item.expiryDate ?: return false
        return expiry.toDate().time <= limitMillis
    }

    // This changes the amount to a base unit so we can compare them.
    // (0.5 kg -> 500 g, 1 l -> 1000 ml, empty unit -> pcs)
    // Other units stay the same, so "2 cup" can only be compared with "cup".
    internal fun toBaseUnit(quantity: Double, unit: String): Pair<Double, String> =
        when (unit.trim().lowercase()) {
            "kg", "kilo", "kilogram", "kilograms" -> quantity * 1000 to "g"
            "g", "gr", "gram", "grams" -> quantity to "g"
            "l", "liter", "liters", "litre", "litres" -> quantity * 1000 to "ml"
            "ml", "milliliter", "milliliters" -> quantity to "ml"
            "", "pc", "pcs", "piece", "pieces" -> quantity to "pcs"
            else -> quantity to unit.trim().lowercase()
        }

    // This cleans the name so the same food matches even if it's typed differently.
    // (" Eggs " -> "egg", "Tomatoes" -> "tomato", "Strawberries" -> "strawberry")
    // The fridge names and recipe names both go through this, so they still match
    // even if the plural rule is not perfect English.
    internal fun normalizeName(raw: String): String {
        val name = raw.trim().lowercase().replace(Regex("\\s+"), " ")
        return when {
            name.endsWith("ies") && name.length > 4 -> name.dropLast(3) + "y"
            name.endsWith("oes") -> name.dropLast(2)
            name.endsWith("ches") || name.endsWith("shes") ||
                    name.endsWith("xes") || name.endsWith("sses") -> name.dropLast(2)
            name.endsWith("s") && !name.endsWith("ss") && name.length > 3 -> name.dropLast(1)
            else -> name
        }
    }
}