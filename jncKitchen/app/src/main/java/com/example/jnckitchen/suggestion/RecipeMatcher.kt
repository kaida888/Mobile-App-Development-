package com.example.jnckitchen.suggestion

import com.example.jnckitchen.data.Ingredient
import com.example.jnckitchen.data.Item
import com.example.jnckitchen.data.Recipe
import com.example.jnckitchen.notifications.ExpiryChecker
import java.util.TimeZone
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
    val matchPercent: Int,               // The match from 0 to 100 (counts "have" and "not enough", the food is in the fridge)
    val toBuy: List<Ingredient> = emptyList(),  // What to buy to cook it (missing = full amount, not enough = only the rest)
    val foundCount: Int = 0,             // How many ingredients are in the fridge (the "4" in "You have 4/5 ingredients")
    val totalCount: Int = 0              // How many ingredients the recipe has (the "5")
)

// This is the recipe matcher. It checks the fridge and tells which recipes we can cook.
// It doesn't connect to Firebase, the items and recipes are given from the repositories.
object RecipeMatcher {

    // The number of days that counts as "expiring soon"
    private const val EXPIRING_SOON_DAYS = 3

    // This is the main function that the screen calls.
    // It gives back EVERY recipe, checked and sorted. RecipeFilter then hides the weak matches
    // (so "Browse all" can still show everything).
    // myId is the signed-in user. Only their own shelf and the Shared shelf are counted,
    // because we can't cook with someone else's food.
    // The days are counted by date like the fridge labels, so food that "Expires today" is still used.
    // (nowMillis and timeZone are only changed in the tests, so the tests don't depend on today's date)
    fun suggestRecipes(
        items: List<Item>,
        recipes: List<Recipe>,
        myId: String,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<RecipeMatch> {
        // The fridge items we can use: my shelf + the Shared shelf, without the empty and expired ones.
        // They are grouped by name, so "egg" and "Eggs" go in the same group.
        val fridge: Map<String, List<Item>> = items
            .filter { it.ownerId == "" || it.ownerId == myId }
            .filter { it.quantity > 0 && !ExpiryChecker.isExpired(it, nowMillis, timeZone) }
            .groupBy { normalizeName(it.name) }

        // This checks every recipe, then sorts them.
        // The order is: can cook now -> uses the soonest expiring food -> higher match %
        // (so inside the "can cook" group, the recipe that saves the food expiring first is on top)
        return recipes
            .filter { it.ingredients.isNotEmpty() }
            .map { matchOne(it, fridge, nowMillis, timeZone) }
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
        nowMillis: Long,
        timeZone: TimeZone
    ): RecipeMatch {
        val have = mutableListOf<Ingredient>()
        val notEnough = mutableListOf<Ingredient>()
        val missing = mutableListOf<Ingredient>()
        val toBuy = mutableListOf<Ingredient>()
        val expiringSoon = mutableListOf<String>()
        var soonestDays: Int? = null   // The fewest days left of the food this recipe uses

        for (ingredient in recipe.ingredients) {
            val inFridge = fridge[normalizeName(ingredient.name)]
            if (inFridge.isNullOrEmpty()) {
                missing += ingredient
                toBuy += ingredient
                continue
            }

            // This checks how many days each fridge item has left. (null = no expiry date)
            val days = inFridge.mapNotNull { ExpiryChecker.daysLeft(it, nowMillis, timeZone) }
            if (days.any { it <= EXPIRING_SOON_DAYS }) {
                expiringSoon += ingredient.name
            }
            // This keeps the fewest days left we have seen so far.
            val fewest = days.minOrNull()
            if (fewest != null && (soonestDays == null || fewest < soonestDays)) {
                soonestDays = fewest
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
            soonestExpiryDays = soonestDays,
            canCook = notEnough.isEmpty() && missing.isEmpty(),
            matchPercent = (have.size + notEnough.size) * 100 / recipe.ingredients.size,
            toBuy = toBuy,
            foundCount = have.size + notEnough.size,
            totalCount = recipe.ingredients.size
        )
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