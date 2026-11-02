package com.example.jnckitchen.suggestion

// This is the Cook page filter and search. It only works on the list from RecipeMatcher,
// so the order (can cook first, expiring food first) stays the same.
// It doesn't connect to Firebase.
object RecipeFilter {

    // A recipe is a "good match" if we have at least this much of its ingredients. (from Lynn's doc)
    const val GOOD_MATCH_PERCENT = 60

    // This is the filter. The screen calls it every time a chip or the "Browse all" switch changes.
    // categories = the ticked category chips, like setOf("rice", "quick") (empty = all categories)
    // browseAll = true shows every recipe, false only shows the good matches
    fun filterRecipes(
        matches: List<RecipeMatch>,
        categories: Set<String> = emptySet(),
        browseAll: Boolean = false
    ): List<RecipeMatch> {
        val wanted = categories.map { it.trim().lowercase() }.toSet()
        return matches
            .filter { browseAll || it.matchPercent >= GOOD_MATCH_PERCENT }
            .filter { wanted.isEmpty() || it.recipe.categories.any { c -> c.trim().lowercase() in wanted } }
    }

    // This is the search bar. It looks in the recipe name and the ingredient names.
    // ("egg" finds "Egg fried rice" and every recipe that uses eggs, "Eggs" works too)
    // An empty search gives back the whole list.
    fun searchRecipes(matches: List<RecipeMatch>, query: String): List<RecipeMatch> {
        val text = query.trim().lowercase()
        if (text.isEmpty()) return matches
        val food = RecipeMatcher.normalizeName(text)   // (so "Eggs" is searched as "egg")
        return matches.filter { match ->
            match.recipe.name.lowercase().contains(text) ||
                    match.recipe.ingredients.any { RecipeMatcher.normalizeName(it.name).contains(food) }
        }
    }
}