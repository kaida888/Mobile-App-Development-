package com.example.jnckitchen.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

//Firestore needs a no-argument constructor

//which notifications someone wants (all on by default)
data class NotificationSettings(
    val expiryAlerts: Boolean = true,  // expiry alerts
    val cleaningReminders: Boolean = true,  // cleaning reminders
    val nudges: Boolean = true  // nudges (not used anymore)
)

data class User(
    @DocumentId val id: String = "",
    val name: String = "",
    val avatar: String = "",
    val householdId: String = "",
    val fcmToken: String = "",  // push token
    val notificationSettings: NotificationSettings = NotificationSettings(),  // the on/off switches
    val status: String = ""  // studying, cooking... ("" = no status)
)

data class HouseholdId(
    @DocumentId val id: String = "",
    val name: String = "",
    val inviteCode: String = "",
    val memberIds: List<String> = emptyList(),
    val cleaningDay: String = "SATURDAY"  // MONDAY ... SUNDAY
)

//For food item in the fridge
//total = unitSize x quantity, ex: 2 x 500 ml
data class Item(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = "other",  // see FridgeCategories
    val unitSize: Double = 1.0,  // amount per item, ex: 500
    val unit: String = "pcs",  // ml, l, g, kg, pcs or custom
    val quantity: Double = 1.0,  // how many, ex: 2 bottles
    val boughtDate: Timestamp? = null,
    val expiryDate: Timestamp? = null,
    val ownerId: String = "",  // whose shelf ("" = Shared)
    val addedBy: String = ""
) {
    // 2 x 500 ml = 1000 ml
    // (fun not val so firestore doesnt save it)
    fun totalAmount(): Double = unitSize * quantity
}

//cleaning task, users type the name themselves
data class CleaningTask(
    @DocumentId val id: String = "",
    val name: String = "",  // ex: Wash dishes
    val assigneeIds: List<String> = emptyList(),  // empty = Unassigned
    val doneWeek: String = "",  // ex: "2026-W45", "" = not done
    val createdBy: String = ""
)

//item in the personal or shared cart
data class CartItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val shared: Boolean = false,  // true = shared cart
    val ownerId: String = "",  // whose personal cart (shared cart: who added it)
    val unitSize: Double = 1.0,  // amount per item
    val unit: String = "pcs",  // ml, l, g, kg, pcs or custom
    val quantity: Int = 1,  // how many to buy
    val price: Double = 0.0,  // price for 1 item (shared only)
    val joinerIds: List<String> = emptyList(),  // who's joining (shared only)
    val checked: Boolean = false,  // ticked as bought
    val inFridge: Boolean = false,  // already put in the fridge
    val paidBy: String = "",  // who paid ("" = whoever ticks it)
    val boughtBy: String = "",  // who ticked it
    val expenseId: String = "",  // expense made when ticked ("" = none yet)
    val addedBy: String = "",
    @ServerTimestamp val addedAt: Timestamp? = null
)

//Spiltbill
data class Expense(
    @DocumentId val id: String = "",
    val paidBy: String = "",
    val amount: Double = 0.0,
    val shares: Map<String, Double> = emptyMap(),  // userId -> amount
    val date: Timestamp? = null,
    val note: String = "",
    val source: String = "manual"  // cart or manual
)

//settle up: fromUser paid toUser back (undo = undone true)
data class Settlement(
    @DocumentId val id: String = "",
    val fromUser: String = "",
    val toUser: String = "",
    val amount: Double = 0.0,
    val date: Timestamp? = null,
    val undone: Boolean = false
)

//one line of a recipe, ex: 2 pcs egg
//name is lowercase + singular so it matches the fridge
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
    val cookingMinutes: Int = 0,  // minutes (0 = not set)
    val calories: Int = 0,  // kcal for 1 serving
    val servings: Int = 0,  // always 1 for now
    val categories: List<String> = emptyList(),  // ex: rice, quick
    val description: String = "",  // short text under the title
    val imageUrl: String = ""  // photo ("" = none)
)

//Chat message
data class Message(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",  // saved so we dont need to load the user
    val text: String = "",
    @ServerTimestamp val sentAt: Timestamp? = null  // server sets the time
)

//saved notification for the notifications page
data class AppNotification(
    @DocumentId val id: String = "",
    val type: String = "",  // expiry, cleaning, expense, settle, chat...
    val title: String = "",  // ex: Tofu expires today
    val body: String = "",
    val destination: String = "",  // screen to open (see Destinations)
    val read: Boolean = false,  // false = unread dot
    @ServerTimestamp val createdAt: Timestamp? = null  // server sets the time
)