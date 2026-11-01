package com.example.jnckitchen.suggestion

import com.example.jnckitchen.data.Ingredient
import com.example.jnckitchen.data.Recipe

// These are 8 starter recipes for testing the matcher.
// (the real recipes will be added in the Firebase console later)
// The ingredient names are lowercase and singular so they match the fridge items.
// The units are only g, ml, or pcs.
// The cooking time is in minutes. (rough guess, can be changed later)
// The difficulty is only "easy", "medium", or "hard" (lowercase).
// The servings is how many people the recipe is for.
object SampleRecipes {

    val all: List<Recipe> = listOf(
        Recipe(
            name = "Egg fried rice",
            cookingMinutes = 15,
            difficulty = "medium",
            servings = 2,
            ingredients = listOf(
                Ingredient("rice", 300.0, "g"),
                Ingredient("egg", 2.0, "pcs"),
                Ingredient("onion", 1.0, "pcs"),
                Ingredient("garlic", 2.0, "pcs"),
                Ingredient("soy sauce", 30.0, "ml")
            ),
            steps = listOf(
                "Cook the rice and let it cool.",
                "Fry the chopped onion and garlic.",
                "Add the eggs and scramble.",
                "Add the rice and soy sauce, stir-fry for 3 minutes."
            )
        ),
        Recipe(
            name = "Cheese omelette",
            cookingMinutes = 10,
            difficulty = "easy",
            servings = 1,
            ingredients = listOf(
                Ingredient("egg", 3.0, "pcs"),
                Ingredient("milk", 50.0, "ml"),
                Ingredient("cheese", 30.0, "g")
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
            servings = 2,
            ingredients = listOf(
                Ingredient("tomato", 2.0, "pcs"),
                Ingredient("egg", 3.0, "pcs"),
                Ingredient("sugar", 10.0, "g")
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
            servings = 4,
            ingredients = listOf(
                Ingredient("flour", 200.0, "g"),
                Ingredient("milk", 300.0, "ml"),
                Ingredient("egg", 2.0, "pcs"),
                Ingredient("sugar", 30.0, "g")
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
            servings = 4,
            ingredients = listOf(
                Ingredient("chicken", 500.0, "g"),
                Ingredient("potato", 2.0, "pcs"),
                Ingredient("onion", 1.0, "pcs"),
                Ingredient("curry paste", 50.0, "g"),
                Ingredient("coconut milk", 400.0, "ml")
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
            servings = 2,
            ingredients = listOf(
                Ingredient("pasta", 200.0, "g"),
                Ingredient("tomato", 3.0, "pcs"),
                Ingredient("garlic", 2.0, "pcs"),
                Ingredient("onion", 1.0, "pcs")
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
            servings = 4,
            ingredients = listOf(
                Ingredient("carrot", 2.0, "pcs"),
                Ingredient("potato", 2.0, "pcs"),
                Ingredient("onion", 1.0, "pcs"),
                Ingredient("cabbage", 300.0, "g")
            ),
            steps = listOf(
                "Chop all the vegetables.",
                "Boil in 1 litre of water for 20 minutes.",
                "Season with salt and pepper."
            )
        ),
        Recipe(
            name = "Banana smoothie",
            cookingMinutes = 5,
            difficulty = "easy",
            servings = 2,
            ingredients = listOf(
                Ingredient("banana", 2.0, "pcs"),
                Ingredient("milk", 300.0, "ml"),
                Ingredient("yogurt", 100.0, "g")
            ),
            steps = listOf(
                "Put everything in a blender.",
                "Blend until smooth."
            )
        )
    )
}