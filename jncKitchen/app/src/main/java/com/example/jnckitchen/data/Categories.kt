package com.example.jnckitchen.data

// fixed choices for the screens. ids get saved, labels are shown

// fridge categories
object FridgeCategories {
    val IDS = listOf("vegetables", "fruits", "meat", "dairy", "drinks", "other")
    val LABELS = mapOf(
        "vegetables" to "Vegetables", "fruits" to "Fruits", "meat" to "Meat",
        "dairy" to "Dairy", "drinks" to "Drinks", "other" to "Other"
    )

    // unknown or empty -> "other"
    fun normalize(category: String): String {
        val clean = category.trim().lowercase()
        return if (clean in IDS) clean else "other"
    }
}

// recipe categories for the cook filter
object RecipeCategories {
    val IDS = listOf("quick", "rice", "noodles", "soup", "dessert", "beverage")
    val LABELS = mapOf(
        "quick" to "Quick", "rice" to "Rice", "noodles" to "Noodles",
        "soup" to "Soup", "dessert" to "Dessert", "beverage" to "Beverage"
    )
}

// statuses for "set your status"
object MemberStatuses {
    val IDS = listOf("studying", "cooking", "gaming", "jamming", "sleeping", "out")
    val LABELS = mapOf(
        "studying" to "Studying", "cooking" to "Cooking", "gaming" to "Gaming",
        "jamming" to "Jamming", "sleeping" to "Sleeping", "out" to "Out"
    )
}