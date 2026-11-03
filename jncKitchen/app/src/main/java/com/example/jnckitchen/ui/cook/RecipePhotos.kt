package com.example.jnckitchen.ui.cook

import android.annotation.SuppressLint
import android.content.Context
import androidx.annotation.DrawableRes
import com.example.jnckitchen.data.Recipe

// Finds a recipe's photo in res/drawable, like cheese_omelette.jpg for "Cheese omelette".
// It tries imageUrl first (a drawable name such as "cheese_omelette"), then the recipe name. 0 = no photo.
@SuppressLint("DiscouragedApi")
@DrawableRes
fun Context.recipePhoto(recipe: Recipe): Int =
    listOf(recipe.imageUrl.substringAfterLast('/').substringBeforeLast('.'), recipe.name)
        .map { it.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_') }
        .filter { it.isNotEmpty() }
        .firstNotNullOfOrNull { name -> resources.getIdentifier(name, "drawable", packageName).takeIf { it != 0 } }
        ?: 0
