package com.example.jnckitchen.ui.cook

import com.example.jnckitchen.data.Ingredient
import com.example.jnckitchen.data.Item
import com.example.jnckitchen.data.Recipe
import com.example.jnckitchen.suggestion.RecipeMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CookedPlanTest {

    private fun uses(ingredients: List<Ingredient>, items: List<Item>): List<FridgeUse> {
        val recipe = Recipe(name = "Test", ingredients = ingredients)
        val match = RecipeMatcher.suggestRecipes(items, listOf(recipe), "me").first()
        return CookedPlan.uses(match, items, "me")
    }

    @Test
    fun takesOnlyWhatTheRecipeNeeds() {
        val milk = Item(id = "1", name = "Milk", unitSize = 500.0, unit = "ml", quantity = 2.0)
        val result = uses(listOf(Ingredient("milk", 250.0, "ml")), listOf(milk))
        assertEquals(1, result.size)
        assertEquals(1.5, result[0].newQuantity, 1e-9)
    }

    @Test
    fun changesUnitsBeforeTaking() {
        val rice = Item(id = "1", name = "Rice", unitSize = 1.0, unit = "kg", quantity = 1.0)
        val result = uses(listOf(Ingredient("rice", 300.0, "g")), listOf(rice))
        assertEquals(0.7, result[0].newQuantity, 1e-9)
    }

    @Test
    fun usesUpOneItemThenTheNext() {
        val first = Item(id = "1", name = "Egg", unit = "pcs", quantity = 1.0)
        val second = Item(id = "2", name = "Eggs", unit = "pcs", quantity = 3.0)
        val result = uses(listOf(Ingredient("egg", 2.0, "pcs")), listOf(first, second))
        assertEquals(0.0, result.first { it.item.id == "1" }.newQuantity, 1e-9)
        assertEquals(2.0, result.first { it.item.id == "2" }.newQuantity, 1e-9)
    }

    @Test
    fun neverTakesFromSomeoneElsesShelf() {
        val theirs = Item(id = "1", name = "Egg", unit = "pcs", quantity = 5.0, ownerId = "someone")
        assertTrue(uses(listOf(Ingredient("egg", 2.0, "pcs")), listOf(theirs)).isEmpty())
    }

    @Test
    fun skipsFoodWithNoAmount() {
        val salt = Item(id = "1", name = "Salt", unit = "pcs", quantity = 1.0)
        assertTrue(uses(listOf(Ingredient("salt", 0.0, "")), listOf(salt)).isEmpty())
    }

    @Test
    fun takesWhatIsLeftWhenThereIsNotEnough() {
        val rice = Item(id = "1", name = "Rice", unitSize = 100.0, unit = "g", quantity = 1.0)
        val result = uses(listOf(Ingredient("rice", 300.0, "g")), listOf(rice))
        assertEquals(0.0, result[0].newQuantity, 1e-9)
    }
}
