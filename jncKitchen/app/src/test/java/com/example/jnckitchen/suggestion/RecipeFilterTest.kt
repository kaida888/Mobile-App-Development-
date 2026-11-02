package com.example.jnckitchen.suggestion

import com.example.jnckitchen.data.Ingredient
import com.example.jnckitchen.data.Recipe
import org.junit.Assert.assertEquals
import org.junit.Test

// These are the tests for RecipeFilter. (right click this file -> Run to check them)
class RecipeFilterTest {

    // This is a small helper that makes a match with a fixed match %.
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

    // This checks that without "Browse all", only 60% and up are shown.
    @Test
    fun onlyGoodMatchesByDefault() {
        val result = RecipeFilter.filterRecipes(list)
        assertEquals(listOf("Egg fried rice", "Soto ayam"), result.map { it.recipe.name })
    }

    // This checks that "Browse all" shows everything, in the same order.
    @Test
    fun browseAllShowsEverything() {
        val result = RecipeFilter.filterRecipes(list, browseAll = true)
        assertEquals(4, result.size)
    }

    // This checks the category chips. (any ticked chip is enough)
    @Test
    fun categoryChipsFilter() {
        val result = RecipeFilter.filterRecipes(list, categories = setOf("quick"), browseAll = true)
        assertEquals(listOf("Egg fried rice", "Pancakes"), result.map { it.recipe.name })
    }

    // This checks the search by recipe name. (capitals don't matter)
    @Test
    fun searchByName() {
        val result = RecipeFilter.searchRecipes(list, "  PANCAKE ")
        assertEquals(listOf("Pancakes"), result.map { it.recipe.name })
    }

    // This checks the search by ingredient. ("Eggs" finds both "eggs" and "egg")
    @Test
    fun searchByIngredient() {
        val result = RecipeFilter.searchRecipes(list, "Eggs")
        assertEquals(listOf("Egg fried rice", "Soto ayam"), result.map { it.recipe.name })
    }

    // This checks that an empty search gives back the whole list.
    @Test
    fun emptySearchShowsAll() {
        assertEquals(4, RecipeFilter.searchRecipes(list, "  ").size)
    }
}