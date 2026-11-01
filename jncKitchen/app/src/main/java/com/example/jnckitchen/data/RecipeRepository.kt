package com.example.jnckitchen.data

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

/**
 * Recipes are shared by everyone and read-only in the app
 * (the security rules block writes). Add recipes in the Firebase console:
 * Firestore -> Data -> "recipes" collection.
 * Cat's recipe matching reads from here.
 */
class RecipeRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    fun observeRecipes(): Flow<List<Recipe>> =
        db.collection("recipes").asFlow(Recipe::class.java)

    suspend fun getRecipes(): List<Recipe> =
        db.collection("recipes").get().await().toObjects(Recipe::class.java)
}