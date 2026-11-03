package com.example.jnckitchen.suggestion

import com.example.jnckitchen.data.Ingredient
import com.example.jnckitchen.data.Recipe

// These are 12 starter recipes for testing the matcher.
// (the real recipes are in the Firebase console, added with seed-recipes.js)
// Every recipe is for 1 serving. (the team decided this)
// The ingredient names are lowercase and singular so they match the fridge items.
// The units are only g, ml, or pcs. (0.5 pcs means half, like half an onion)
// The cooking time is in minutes, and the calories are for 1 serving (kcal).
// (both are rough estimates, they can be changed later)
// The categories are quick, rice, noodles, soup, dessert or beverage (see RecipeCategories).
// There are no photos yet, imageUrl stays empty until we have them.
object SampleRecipes {

    val all: List<Recipe> = listOf(
        Recipe(
            name = "Egg fried rice",
            imageUrl = "egg_fried_rice",
            description = "Leftover rice fried with egg, onion and soy sauce. Ready in 15 minutes.",
            categories = listOf("rice", "quick"),
            cookingMinutes = 15,
            calories = 650,
            servings = 1,
            ingredients = listOf(
                Ingredient("rice", 150.0, "g"),
                Ingredient("egg", 1.0, "pcs"),
                Ingredient("onion", 0.5, "pcs"),
                Ingredient("garlic", 1.0, "pcs"),
                Ingredient("soy sauce", 15.0, "ml")
            ),
            steps = listOf(
                "Cook the rice and let it cool.",
                "Fry the chopped onion and garlic.",
                "Add the egg and scramble.",
                "Add the rice and soy sauce, stir-fry for 3 minutes."
            )
        ),
        Recipe(
            name = "Cheese omelette",
            imageUrl = "cheese_omelette",
            description = "A soft omelette folded over melted cheese.",
            categories = listOf("quick"),
            cookingMinutes = 10,
            calories = 250,
            servings = 1,
            ingredients = listOf(
                Ingredient("egg", 2.0, "pcs"),
                Ingredient("milk", 30.0, "ml"),
                Ingredient("cheese", 20.0, "g")
            ),
            steps = listOf(
                "Beat the eggs with the milk.",
                "Pour into a hot pan.",
                "Add the cheese, fold, and serve."
            )
        ),
        Recipe(
            name = "Tomato and egg stir-fry",
            imageUrl = "tomato_and_egg_stir_fry",
            description = "Sweet and sour tomatoes with soft scrambled eggs. Great over rice.",
            categories = listOf("quick"),
            cookingMinutes = 15,
            calories = 270,
            servings = 1,
            ingredients = listOf(
                Ingredient("tomato", 1.0, "pcs"),
                Ingredient("egg", 2.0, "pcs"),
                Ingredient("sugar", 5.0, "g")
            ),
            steps = listOf(
                "Scramble the eggs and set aside.",
                "Fry the tomato pieces until soft.",
                "Add sugar and the eggs back in, stir and serve."
            )
        ),
        Recipe(
            name = "Pancakes",
            imageUrl = "pancakes",
            description = "Fluffy pancakes from flour, milk and eggs.",
            categories = listOf("dessert"),
            cookingMinutes = 20,
            calories = 390,
            servings = 1,
            ingredients = listOf(
                Ingredient("flour", 50.0, "g"),
                Ingredient("milk", 75.0, "ml"),
                Ingredient("egg", 1.0, "pcs"),
                Ingredient("sugar", 10.0, "g")
            ),
            steps = listOf(
                "Mix everything into a smooth batter.",
                "Pour small circles into a hot pan.",
                "Flip when bubbles appear."
            )
        ),
        Recipe(
            name = "Chicken curry",
            imageUrl = "chicken_curry",
            description = "Chicken and potato in a creamy coconut curry, served with rice.",
            categories = listOf("rice"),
            cookingMinutes = 40,
            calories = 610,
            servings = 1,
            ingredients = listOf(
                Ingredient("chicken", 150.0, "g"),
                Ingredient("potato", 1.0, "pcs"),
                Ingredient("onion", 0.5, "pcs"),
                Ingredient("curry paste", 15.0, "g"),
                Ingredient("coconut milk", 100.0, "ml")
            ),
            steps = listOf(
                "Fry the onion and curry paste.",
                "Add the chicken and brown it.",
                "Add potato and coconut milk, simmer 25 minutes."
            )
        ),
        Recipe(
            name = "Tomato spaghetti",
            imageUrl = "tomato_spaghetti",
            description = "Pasta in a simple tomato, garlic and onion sauce.",
            categories = listOf("noodles"),
            cookingMinutes = 25,
            calories = 520,
            servings = 1,
            ingredients = listOf(
                Ingredient("pasta", 100.0, "g"),
                Ingredient("tomato", 2.0, "pcs"),
                Ingredient("garlic", 1.0, "pcs"),
                Ingredient("onion", 0.5, "pcs")
            ),
            steps = listOf(
                "Boil the pasta.",
                "Fry onion and garlic, add chopped tomato, cook 10 minutes.",
                "Mix the sauce with the pasta."
            )
        ),
        Recipe(
            name = "Vegetable soup",
            imageUrl = "vegetable_soup",
            description = "A light soup with carrot, potato and cabbage.",
            categories = listOf("soup"),
            cookingMinutes = 30,
            calories = 180,
            servings = 1,
            ingredients = listOf(
                Ingredient("carrot", 1.0, "pcs"),
                Ingredient("potato", 1.0, "pcs"),
                Ingredient("onion", 0.5, "pcs"),
                Ingredient("cabbage", 100.0, "g")
            ),
            steps = listOf(
                "Chop all the vegetables.",
                "Boil in 400 ml of water for 20 minutes.",
                "Season with salt and pepper."
            )
        ),
        Recipe(
            name = "Banana smoothie",
            imageUrl = "banana_smoothie",
            description = "Banana blended with milk and yogurt.",
            categories = listOf("beverage", "quick"),
            cookingMinutes = 5,
            calories = 240,
            servings = 1,
            ingredients = listOf(
                Ingredient("banana", 1.0, "pcs"),
                Ingredient("milk", 150.0, "ml"),
                Ingredient("yogurt", 50.0, "g")
            ),
            steps = listOf(
                "Put everything in a blender.",
                "Blend until smooth."
            )
        ),
        Recipe(
            name = "Soto ayam",
            imageUrl = "soto_ayam",
            description = "Indonesian chicken soup with turmeric broth, vermicelli and egg.",
            categories = listOf("soup", "noodles"),
            cookingMinutes = 60,
            calories = 450,
            servings = 1,
            ingredients = listOf(
                Ingredient("chicken", 150.0, "g"),
                Ingredient("bean sprout", 50.0, "g"),
                Ingredient("egg", 1.0, "pcs"),
                Ingredient("rice vermicelli", 30.0, "g"),
                Ingredient("shallot", 3.0, "pcs"),
                Ingredient("garlic", 2.0, "pcs"),
                Ingredient("turmeric", 5.0, "g"),
                Ingredient("lemongrass", 1.0, "pcs")
            ),
            steps = listOf(
                "Boil the chicken and lemongrass in 500 ml of water for 30 minutes, then take the chicken out and shred it.",
                "Blend the shallot, garlic and turmeric, then fry the paste until fragrant.",
                "Add the paste to the broth and simmer for 10 minutes.",
                "Boil the egg, and soak the vermicelli in hot water until soft.",
                "Put the vermicelli, bean sprouts, chicken and egg in a bowl, then pour the hot broth on top."
            )
        ),
        Recipe(
            name = "Sushi",
            imageUrl = "sushi",
            description = "Salmon and cucumber rolls with seasoned rice and nori.",
            categories = listOf("rice"),
            cookingMinutes = 45,
            calories = 550,
            servings = 1,
            ingredients = listOf(
                Ingredient("rice", 100.0, "g"),
                Ingredient("nori", 2.0, "pcs"),
                Ingredient("salmon", 80.0, "g"),
                Ingredient("cucumber", 0.5, "pcs"),
                Ingredient("rice vinegar", 15.0, "ml"),
                Ingredient("sugar", 5.0, "g"),
                Ingredient("soy sauce", 15.0, "ml")
            ),
            steps = listOf(
                "Cook the rice, then mix in the rice vinegar and sugar while it's warm and let it cool.",
                "Cut the salmon and cucumber into long strips.",
                "Put a nori sheet on a bamboo mat, spread rice on it, add the salmon and cucumber.",
                "Roll it tightly, then cut it into pieces.",
                "Serve with soy sauce."
            )
        ),
        Recipe(
            name = "Sapo tahu",
            imageUrl = "sapo_tahu",
            description = "Fried tofu with chicken and vegetables in a thick savoury sauce.",
            categories = listOf("rice"),
            cookingMinutes = 30,
            calories = 380,
            servings = 1,
            ingredients = listOf(
                Ingredient("tofu", 200.0, "g"),
                Ingredient("chicken", 80.0, "g"),
                Ingredient("carrot", 0.5, "pcs"),
                Ingredient("bok choy", 50.0, "g"),
                Ingredient("mushroom", 30.0, "g"),
                Ingredient("garlic", 2.0, "pcs"),
                Ingredient("oyster sauce", 15.0, "ml"),
                Ingredient("cornstarch", 5.0, "g")
            ),
            steps = listOf(
                "Cut the tofu and fry it until golden.",
                "Fry the garlic, add the chicken and cook until it turns white.",
                "Add the carrot, mushroom, bok choy and 150 ml of water, cook for 5 minutes.",
                "Add the oyster sauce and the tofu.",
                "Thicken with the cornstarch mixed in a little water, then serve hot."
            )
        ),
        Recipe(
            name = "Rendang",
            imageUrl = "rendang",
            description = "Beef slowly cooked in coconut milk and spices until dark and dry.",
            categories = listOf("rice"),
            cookingMinutes = 180,
            calories = 750,
            servings = 1,
            ingredients = listOf(
                Ingredient("beef", 150.0, "g"),
                Ingredient("coconut milk", 200.0, "ml"),
                Ingredient("shallot", 4.0, "pcs"),
                Ingredient("garlic", 3.0, "pcs"),
                Ingredient("chili", 3.0, "pcs"),
                Ingredient("ginger", 10.0, "g"),
                Ingredient("galangal", 10.0, "g"),
                Ingredient("lemongrass", 1.0, "pcs")
            ),
            steps = listOf(
                "Blend the shallot, garlic, chili, ginger and galangal into a paste.",
                "Fry the paste with the lemongrass until fragrant.",
                "Add the beef and stir until it's coated.",
                "Pour in the coconut milk and cook on low heat, stirring often.",
                "Keep cooking for about 2.5 to 3 hours until the sauce is dry and dark brown."
            )
        )
    )
}