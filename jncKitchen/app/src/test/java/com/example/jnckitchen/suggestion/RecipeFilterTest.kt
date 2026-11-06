package com.example.jnckitchen.suggestion

import com.example.jnckitchen.data.Ingredient
import com.example.jnckitchen.data.Recipe
import org.junit.Assert.assertEquals
import org.junit.Test

// tests for RecipeFilter (right click -> Run)
class RecipeFilterTest {

    // helper, a match with a fixed %
    private fun match(name: String, percent: Int, categories: List<String> = emptyList(), vararg food: String) =
        RecipeMatch(
            recipe = Recipe(name = name, categories = categories, ingredients = food.map { Ingredient(it, 1.0, "pcs") }),
            have = emptyList(), notEnough = emptyList(), missing = emptyList(),
            expiringSoonUsed = emptyList(), soonestExpiryDays = null,
            canCook = percent == 100, matchPercent = percent
        )

    private val list = listOf(
        match("Egg fried rice", 100, listOf("rice", "quick"), "rice", "eggs", "spring onion"),
        match("Soto ayam", 60, listOf("soup"), "chicken", "egg", "noodles"),
        match("Pancakes", 40, listOf("dessert", "quick"), "flour", "milk"),
        match("Rendang", 0, listOf("rice"), "beef", "coconut milk")
    )

    // without browse all only 60% and up
    @Test
    fun onlyGoodMatchesByDefault() {
        val result = RecipeFilter.filterRecipes(list)
        assertEquals(listOf("Egg fried rice", "Soto ayam"), result.map { it.recipe.name })
    }

    // browse all shows everything
    @Test
    fun browseAllShowsEverything() {
        val result = RecipeFilter.filterRecipes(list, browseAll = true)
        assertEquals(4, result.size)
    }

    // category chips (any ticked one is enough)
    @Test
    fun categoryChipsFilter() {
        val result = RecipeFilter.filterRecipes(list, categories = setOf("quick"), browseAll = true)
        assertEquals(listOf("Egg fried rice", "Pancakes"), result.map { it.recipe.name })
    }

    // search by name
    @Test
    fun searchByName() {
        val result = RecipeFilter.searchRecipes(list, "  PANCAKE ")
        assertEquals(listOf("Pancakes"), result.map { it.recipe.name })
    }

    // search by ingredient ("Eggs" finds egg too)
    @Test
    fun searchByIngredient() {
        val result = RecipeFilter.searchRecipes(list, "Eggs")
        assertEquals(listOf("Egg fried rice", "Soto ayam"), result.map { it.recipe.name })
    }

    // empty search = whole list
    @Test
    fun emptySearchShowsAll() {
        assertEquals(4, RecipeFilter.searchRecipes(list, "  ").size)
    }
}