package com.example.jnckitchen.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

//Firestore needs a no-argument constructor

data class User(
    @DocumentId val id: String = "",
    val name: String = "",
    val avatar: String = "",
    val householdId: String = "",
    val fcmToken: String = ""      // The phone's address for push notifications
)

data class HouseholdId(
    @DocumentId val id: String = "",
    val name: String = "",
    val inviteCode: String = "",
    val memberIds: List<String> = emptyList()
)
data class Owner(
    val userId: String = "",
    val quantity: Double = 0.0
)
//For food item
//For sharedItem = the shared quantity
//totalQuantity = sharedItem + sum of all owners' quantity
data class Item(
    @DocumentId val id: String = "",
    val name: String = "",
    val unit: String = "",
    val expiryDate: Timestamp? = null,
    val addedBy: String = "",
    val sharedItem: Double = 0.0,
    val owners: List<Owner> = emptyList(),
    val totalQuantity: Double = 0.0
)

//Piket every Saturday
data class CleaningDuty(
    @DocumentId val id: String = "",
    val assignedTo: String = "",
    val weekOf: String = "",
    val done: Boolean = false
)

//Shopping list
data class ShoppingItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val checked: Boolean = false,
    val addedBy: String = "",
    val shared: Boolean = true
)

//Spiltbill
data class Expense(
    @DocumentId val id: String = "",
    val paidBy: String = "",
    val amount: Double = 0.0,                       // The total amount
    val shares: Map<String, Double> = emptyMap(),   // The amount for each person (user ID -> amount)
    val date: Timestamp? = null,
    val note: String = ""
)

// One line of a recipe, e.g. 2 pcs egg or 300 g rice.
// name: lowercase and singular ("egg", not "Eggs") so it matches fridge items.
data class Ingredient(
    val name: String = "",
    val quantity: Double = 0.0,
    val unit: String = ""
)

data class Recipe(
    @DocumentId val id: String = "",
    val name: String = "",
    val ingredients: List<Ingredient> = emptyList(),
    val steps: List<String> = emptyList(),
    val cookingMinutes: Int = 0,      // The cooking time in minutes (0 = not set yet)
    val calories: Int = 0,            // The calories for 1 serving (kcal)
    val servings: Int = 0             // The number of people the recipe is for
)

//Chat message
data class Message(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",            // The sender's name when they sent it
    val text: String = "",
    @ServerTimestamp val sentAt: Timestamp? = null   // The server fills in the time by itself
)




