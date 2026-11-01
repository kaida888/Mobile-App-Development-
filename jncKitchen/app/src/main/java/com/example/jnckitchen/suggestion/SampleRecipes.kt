package com.example.jnckitchen.suggestion

import com.example.jnckitchen.data.Ingredient
import com.example.jnckitchen.data.Recipe

// These are 8 starter recipes for testing the matcher.
// (the real recipes are in the Firebase console, added with seed-recipes.js)
// Every recipe is for 1 serving. (the team decided this)
// The ingredient names are lowercase and singular so they match the fridge items.
// The units are only g, ml, or pcs. (0.5 pcs means half, like half an onion)
// The cooking time is in minutes. (rough guess, can be changed later)
// The difficulty is only "easy", "medium", or "hard" (lowercase).
object SampleRecipes {

    val all: List<Recipe> = listOf(
        Recipe(
            name = "Egg fried rice",
            cookingMinutes = 15,
            difficulty = "medium",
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
            cookingMinutes = 10,
            difficulty = "easy",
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
            cookingMinutes = 15,
            difficulty = "easy",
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
            cookingMinutes = 20,
            difficulty = "medium",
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
            cookingMinutes = 40,
            difficulty = "medium",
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
            cookingMinutes = 25,
            difficulty = "easy",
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
            cookingMinutes = 30,
            difficulty = "easy",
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
            cookingMinutes = 5,
            difficulty = "easy",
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
        )
    )
}