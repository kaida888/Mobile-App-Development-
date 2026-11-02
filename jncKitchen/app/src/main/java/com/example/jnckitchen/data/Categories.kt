package com.example.jnckitchen.data

// These are the fixed choices the screens show. The ids are saved in Firestore,
// and the labels are what the user sees.

// The categories for food in the fridge. (Add item screen, Filter, View by category)
object FridgeCategories {
    val IDS = listOf("vegetables", "fruits", "meat", "dairy", "drinks", "other")
    val LABELS = mapOf(
        "vegetables" to "Vegetables", "fruits" to "Fruits", "meat" to "Meat",
        "dairy" to "Dairy", "drinks" to "Drinks", "other" to "Other"
    )

    // This cleans a category. (unknown or empty -> "other")
    fun normalize(category: String): String {
        val clean = category.trim().lowercase()
        return if (clean in IDS) clean else "other"
    }
}

// The categories for recipes. (the Cook filter: Quick, Rice, Noodles, Soup, Dessert, Beverage)
object RecipeCategories {
    val IDS = listOf("quick", "rice", "noodles", "soup", "dessert", "beverage")
    val LABELS = mapOf(
        "quick" to "Quick", "rice" to "Rice", "noodles" to "Noodles",
        "soup" to "Soup", "dessert" to "Dessert", "beverage" to "Beverage"
    )
}

// The statuses a member can pick in "Set your status".
object MemberStatuses {
    val IDS = listOf("studying", "cooking", "gaming", "jamming", "sleeping", "out")
    val LABELS = mapOf(
        "studying" to "Studying", "cooking" to "Cooking", "gaming" to "Gaming",
        "jamming" to "Jamming", "sleeping" to "Sleeping", "out" to "Out"
    )
}