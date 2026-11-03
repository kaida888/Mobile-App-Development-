package com.example.jnckitchen.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

//Firestore needs a no-argument constructor

//Which notifications a person wants (all on until they change it)
data class NotificationSettings(
    val expiryAlerts: Boolean = true,       // "Expiry alerts"
    val cleaningReminders: Boolean = true,  // "Kitchen cleaning reminders"
    val nudges: Boolean = true              // "Nudges"
)

data class User(
    @DocumentId val id: String = "",
    val name: String = "",
    val avatar: String = "",
    val householdId: String = "",
    val fcmToken: String = "",     // The phone's address for push notifications
    val notificationSettings: NotificationSettings = NotificationSettings(),   // The on/off switches
    val status: String = ""        // Like "studying" or "cooking" (see MemberStatuses, "" = no status)
)

data class HouseholdId(
    @DocumentId val id: String = "",
    val name: String = "",
    val inviteCode: String = "",
    val memberIds: List<String> = emptyList(),
    val cleaningDay: String = "SATURDAY"      // The day for kitchen cleaning (MONDAY ... SUNDAY)
)

//For food item in the fridge
//The total amount = unitSize x quantity, like 2 bottles x 500 ml = 1000 ml
data class Item(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = "other",       // vegetables, fruits, meat, dairy, drinks or other (see FridgeCategories)
    val unitSize: Double = 1.0,           // The amount per item, like 500 (for a 500 ml bottle)
    val unit: String = "pcs",             // ml, l, g, kg, pcs, or a custom word like "pack"
    val quantity: Double = 1.0,           // How many items, like 2 (bottles)
    val boughtDate: Timestamp? = null,
    val expiryDate: Timestamp? = null,
    val ownerId: String = "",             // Whose shelf it is on ("" = the Shared shelf)
    val addedBy: String = ""
) {
    // This gives the total amount, like 2 x 500 ml = 1000 ml.
    // (a function, not a property, so it doesn't get saved to Firestore)
    fun totalAmount(): Double = unitSize * quantity
}

//Kitchen cleaning task. Users type the name themselves, and it comes back every week.
data class CleaningTask(
    @DocumentId val id: String = "",
    val name: String = "",                        // Like "Wash dishes" (typed by users)
    val assigneeIds: List<String> = emptyList(),  // The people who picked this task (empty = Unassigned)
    val doneWeek: String = "",                    // The week it was done, like "2026-W45" ("" = not done)
    val createdBy: String = ""                    // Who added the task
)

//Item in the Personal cart or the Shared cart
data class CartItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val shared: Boolean = false,                  // true = Shared cart, false = someone's Personal cart
    val ownerId: String = "",                     // Whose Personal cart it is (for the Shared cart: who added it)
    val unitSize: Double = 1.0,                   // The amount per item, like 500 (for 500 ml)
    val unit: String = "pcs",                     // ml, l, g, kg, pcs, or a custom word
    val quantity: Int = 1,                        // How many to buy (the - / + buttons)
    val price: Double = 0.0,                      // The price for one item (Shared cart only)
    val joinerIds: List<String> = emptyList(),    // Who pays for this item (Shared cart only)
    val checked: Boolean = false,                 // Ticked as bought
    val inFridge: Boolean = false,                // Already moved to the fridge
    val paidBy: String = "",                      // Who paid for it, the others owe them (Shared cart only, "" = whoever ticks it)
    val boughtBy: String = "",                    // Who ticked it as bought (Shared cart only)
    val expenseId: String = "",                   // The expense made when it was ticked ("" = no expense yet)
    val addedBy: String = "",
    @ServerTimestamp val addedAt: Timestamp? = null
)

//Spiltbill
data class Expense(
    @DocumentId val id: String = "",
    val paidBy: String = "",
    val amount: Double = 0.0,                       // The total amount
    val shares: Map<String, Double> = emptyMap(),   // The amount for each person (user ID -> amount)
    val date: Timestamp? = null,
    val note: String = "",
    val source: String = "manual"                   // "cart" = from a ticked Shared cart item, "manual" = Add expense
)

// Settle up: "fromUser" paid "toUser" back. (Undo sets undone to true, so it stops counting)
data class Settlement(
    @DocumentId val id: String = "",
    val fromUser: String = "",
    val toUser: String = "",
    val amount: Double = 0.0,
    val date: Timestamp? = null,
    val undone: Boolean = false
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
    val servings: Int = 0,            // The number of people the recipe is for
    val categories: List<String> = emptyList(),   // Like ["rice", "quick"] (see RecipeCategories)
    val description: String = "",     // One or two sentences under the title
    val imageUrl: String = ""         // A link to the photo ("" = no photo yet)
)

//Chat message
data class Message(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",            // The sender's name when they sent it
    val text: String = "",
    @ServerTimestamp val sentAt: Timestamp? = null   // The server fills in the time by itself
)

//One saved notification for the Notifications page (users/{uid}/notifications)
data class AppNotification(
    @DocumentId val id: String = "",
    val type: String = "",            // expiry, cleaning, nudge, expense, settle or chat
    val title: String = "",           // Like "Tofu expires today"
    val body: String = "",            // Like "Rere · Fridge"
    val destination: String = "",     // The screen to open when tapped (see Destinations)
    val read: Boolean = false,        // false = shows the unread dot
    @ServerTimestamp val createdAt: Timestamp? = null   // The server fills in the time by itself
)