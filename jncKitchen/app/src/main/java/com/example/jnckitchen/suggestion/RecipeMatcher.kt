package com.example.jnckitchen.suggestion

import com.example.jnckitchen.data.Ingredient
import com.example.jnckitchen.data.Item
import com.example.jnckitchen.data.Recipe
import com.example.jnckitchen.notifications.ExpiryChecker
import java.util.TimeZone
import kotlin.math.ceil

// result for one recipe
data class RecipeMatch(
    val recipe: Recipe,
    val have: List<Ingredient>,  // enough of these
    val notEnough: List<Ingredient>,  // have some but not enough
    val missing: List<Ingredient>,  // not in the fridge
    val expiringSoonUsed: List<String>,  // expiring in 3 days or less
    val soonestExpiryDays: Int?,  // days until the first one expires (null = none)
    val canCook: Boolean,  // nothing missing or not enough
    val matchPercent: Int,  // 0 to 100, have + not enough count
    val toBuy: List<Ingredient> = emptyList(),  // what to buy (missing = all, not enough = the rest)
    val foundCount: Int = 0,  // the 4 in "You have 4/5"
    val totalCount: Int = 0  // the 5
)

// recipe matcher, checks the fridge and says what we can cook
// no firebase, the repositories give it the items and recipes
object RecipeMatcher {

    // days that count as expiring soon
    private const val EXPIRING_SOON_DAYS = 3

    // main function for the screen
    // returns every recipe sorted, RecipeFilter hides the weak ones later
    // (so browse all still works)
    // only my shelf + Shared count, not other peoples food
    // days counted by date like the fridge labels, so expires today still counts
    // nowMillis/timeZone are only changed in tests
    fun suggestRecipes(
        items: List<Item>,
        recipes: List<Recipe>,
        myId: String,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<RecipeMatch> {
        // food I can use (my shelf + Shared, not empty, not expired)
        // grouped by name so "egg" and "Eggs" are together
        val fridge: Map<String, List<Item>> = items
            .filter { it.ownerId == "" || it.ownerId == myId }
            .filter { it.quantity > 0 && !ExpiryChecker.isExpired(it, nowMillis, timeZone) }
            .groupBy { normalizeName(it.name) }

        // check every recipe then sort
        // can cook -> soonest expiring -> higher match %
        return recipes
            .filter { it.ingredients.isNotEmpty() }
            .map { matchOne(it, fridge, nowMillis, timeZone) }
            .sortedWith(
                compareByDescending<RecipeMatch> { it.canCook }
                    .thenBy(nullsLast()) { it.soonestExpiryDays }  // fewer days first, no expiry last
                    .thenByDescending { it.matchPercent }
                    .thenBy { it.recipe.name.lowercase() }
            )
    }

    // checks one recipe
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
        var soonestDays: Int? = null  // fewest days left of the food it uses

        for (ingredient in recipe.ingredients) {
            val inFridge = fridge[normalizeName(ingredient.name)]
            if (inFridge.isNullOrEmpty()) {
                missing += ingredient
                toBuy += ingredient
                continue
            }

            // days left for each item (null = no date)
            val days = inFridge.mapNotNull { ExpiryChecker.daysLeft(it, nowMillis, timeZone) }
            if (days.any { it <= EXPIRING_SOON_DAYS }) {
                expiringSoon += ingredient.name
            }
            // keep the smallest
            val fewest = days.minOrNull()
            if (fewest != null && (soonestDays == null || fewest < soonestDays)) {
                soonestDays = fewest
            }

            // same unit first (kg -> g, l -> ml)
            // fridge amount = per item x quantity
            // then add up the ones with the same unit
            val (needed, neededUnit) = toBaseUnit(ingredient.quantity, ingredient.unit)
            val comparable = inFridge
                .map { toBaseUnit(it.totalAmount(), it.unit) }
                .filter { it.second == neededUnit }

            val weHave = comparable.sumOf { it.first }
            when {
                ingredient.quantity <= 0 -> have += ingredient  // like salt to taste
                comparable.isEmpty() -> have += ingredient  // cant compare (g vs pcs) so we trust its there
                weHave >= needed - 1e-9 -> have += ingredient
                else -> {
                    notEnough += ingredient
                    // only buy the rest, rounded up (need 200 g, have 120 g -> 80 g)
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

    // changes to a base unit so we can compare
    // 0.5 kg -> 500 g, 1 l -> 1000 ml, empty -> pcs
    // other units stay, so "cup" only matches "cup"
    internal fun toBaseUnit(quantity: Double, unit: String): Pair<Double, String> =
        when (unit.trim().lowercase()) {
            "kg", "kilo", "kilogram", "kilograms" -> quantity * 1000 to "g"
            "g", "gr", "gram", "grams" -> quantity to "g"
            "l", "liter", "liters", "litre", "litres" -> quantity * 1000 to "ml"
            "ml", "milliliter", "milliliters" -> quantity to "ml"
            "", "pc", "pcs", "piece", "pieces" -> quantity to "pcs"
            else -> quantity to unit.trim().lowercase()
        }

    // cleans the name so the same food matches
    // " Eggs " -> "egg", "Tomatoes" -> "tomato"
    // fridge + recipe names both go through this so it still matches
    // even if the plural rule isnt perfect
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