package com.example.jnckitchen.suggestion

// cook page filter + search
// keeps the order from RecipeMatcher
object RecipeFilter {

    // good match = at least this % (from Lynn's doc)
    const val GOOD_MATCH_PERCENT = 60

    // the filter, runs when a chip or browse all changes
    // categories = ticked chips (empty = all)
    // browseAll = show everything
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

    // search bar, looks in recipe names + ingredients
    // ("egg" also finds recipes that use eggs)
    // empty search = whole list
    fun searchRecipes(matches: List<RecipeMatch>, query: String): List<RecipeMatch> {
        val text = query.trim().lowercase()
        if (text.isEmpty()) return matches
        val food = RecipeMatcher.normalizeName(text)  // so "Eggs" becomes "egg"
        return matches.filter { match ->
            match.recipe.name.lowercase().contains(text) ||
                    match.recipe.ingredients.any { RecipeMatcher.normalizeName(it.name).contains(food) }
        }
    }
}