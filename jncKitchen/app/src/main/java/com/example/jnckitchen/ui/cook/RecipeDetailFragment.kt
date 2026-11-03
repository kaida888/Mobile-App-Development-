package com.example.jnckitchen.ui.cook

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.jnckitchen.R
import com.example.jnckitchen.data.CartRepository
import com.example.jnckitchen.data.Ingredient
import com.example.jnckitchen.data.Item
import com.example.jnckitchen.data.ItemRepository
import com.example.jnckitchen.data.MemberRepository
import com.example.jnckitchen.data.Recipe
import com.example.jnckitchen.data.RecipeRepository
import com.example.jnckitchen.suggestion.MissingToCart
import com.example.jnckitchen.suggestion.RecipeMatch
import com.example.jnckitchen.suggestion.RecipeServings
import com.example.jnckitchen.ui.common.FullScreen
import com.example.jnckitchen.ui.common.People
import com.example.jnckitchen.ui.common.clipTopCorners
import com.example.jnckitchen.ui.common.goBack
import com.example.jnckitchen.ui.common.launchAction
import com.example.jnckitchen.ui.common.openJoinersSheet
import com.example.jnckitchen.ui.common.openScreen
import com.example.jnckitchen.ui.common.openSheet
import com.example.jnckitchen.ui.common.outlinedCircle
import com.example.jnckitchen.ui.common.withHousehold
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

// This is one recipe: its ingredients, steps and the two main buttons. (screens 9c, 9d, 9h)
class RecipeDetailFragment : Fragment(R.layout.fragment_recipe_detail), FullScreen {

    private val recipeId by lazy { requireArguments().getString(ARG_RECIPE).orEmpty() }
    private val cart = CartRepository()

    private var recipe: Recipe? = null
    private var items = emptyList<Item>()
    private var householdId = ""
    private var myId = ""
    private var servings = 0
    private var addedToCart = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.detail_photo).setBackgroundResource(R.color.sky)
        view.findViewById<View>(R.id.detail_scroll).clipTopCorners(25f)
        view.findViewById<View>(R.id.detail_back).setOnClickListener { goBack() }
        view.findViewById<View>(R.id.detail_fewer).setOnClickListener { changeServings(-1) }
        view.findViewById<View>(R.id.detail_more).setOnClickListener { changeServings(1) }
        view.findViewById<View>(R.id.detail_add_missing).setOnClickListener { openAddMissing() }
        view.findViewById<View>(R.id.detail_cooked).setOnClickListener { cooked() }
        view.findViewById<View>(R.id.detail_cooked).isEnabled = false

        withHousehold { user ->
            householdId = user.householdId
            myId = user.id
            combine(RecipeRepository().observeRecipes(), ItemRepository().observeItems(householdId)) { allRecipes, fridgeItems ->
                recipe = allRecipes.firstOrNull { it.id == recipeId }
                items = fridgeItems
            }.collect { render() }
        }
    }

    private fun changeServings(change: Int) {
        servings = (servings + change).coerceIn(RecipeServings.MIN_SERVINGS, RecipeServings.MAX_SERVINGS)
        addedToCart = false
        render()
    }

    // This checks the recipe against the fridge for the chosen number of servings.
    private fun currentMatch(): RecipeMatch? {
        val base = recipe ?: return null
        if (servings == 0) servings = base.servings.coerceAtLeast(RecipeServings.MIN_SERVINGS)
        return RecipeServings.matchForServings(items, base, myId, servings)
    }

    private fun render() {
        val page = requireView()
        val match = currentMatch() ?: return
        val current = match.recipe

        page.findViewById<TextView>(R.id.detail_name).text = current.name
        val photo = page.findViewById<ImageView>(R.id.ivRecipeImage)
        val photoId = requireContext().recipePhoto(current)
        if (photoId != 0) {
            // The photo fills the whole banner. Without one, the pot stays small in the middle.
            photo.setImageResource(photoId)
            photo.setPadding(0, 0, 0, 0)
            photo.scaleType = ImageView.ScaleType.CENTER_CROP
        }
        page.findViewById<TextView>(R.id.detail_time).apply {
            text = getString(R.string.cook_minutes, current.cookingMinutes)
            visibility = if (current.cookingMinutes > 0) View.VISIBLE else View.GONE
        }
        val hasCalories = current.calories > 0
        page.findViewById<View>(R.id.detail_fire).visibility = if (hasCalories) View.VISIBLE else View.GONE
        page.findViewById<TextView>(R.id.detail_kcal).apply {
            text = getString(R.string.cook_kcal, current.calories)
            visibility = if (hasCalories) View.VISIBLE else View.GONE
        }
        page.findViewById<TextView>(R.id.detail_description).apply {
            text = current.description
            visibility = if (current.description.isEmpty()) View.GONE else View.VISIBLE
        }
        page.findViewById<TextView>(R.id.detail_servings).text = servings.toString()

        page.findViewById<View>(R.id.detail_have_section).visibility = if (match.have.isEmpty()) View.GONE else View.VISIBLE
        page.findViewById<LinearLayout>(R.id.detail_have).showIngredients(match.have, inFridge = true)
        page.findViewById<View>(R.id.detail_missing_section).visibility = if (match.toBuy.isEmpty()) View.GONE else View.VISIBLE
        page.findViewById<LinearLayout>(R.id.detail_missing).showIngredients(match.toBuy, inFridge = false)
        page.findViewById<Button>(R.id.detail_add_missing).apply {
            setText(if (addedToCart) R.string.cook_added else R.string.cook_add_missing)
            isEnabled = !addedToCart
        }

        val steps = page.findViewById<LinearLayout>(R.id.detail_steps)
        steps.removeAllViews()
        current.steps.forEachIndexed { index, step ->
            val row = LayoutInflater.from(requireContext()).inflate(R.layout.item_step, steps, false)
            row.findViewById<TextView>(R.id.step_number).apply {
                text = (index + 1).toString()
                background = context.outlinedCircle(R.color.blush)
            }
            row.findViewById<TextView>(R.id.step_text).text = step
            steps.addView(row)
        }

        page.findViewById<View>(R.id.detail_cooked).isEnabled = match.canCook
    }

    private fun LinearLayout.showIngredients(ingredients: List<Ingredient>, inFridge: Boolean) {
        removeAllViews()
        ingredients.forEach { ingredient ->
            val row = LayoutInflater.from(context).inflate(R.layout.item_ingredient, this, false)
            row.findViewById<ImageView>(R.id.ingredient_mark).apply {
                setImageResource(if (inFridge) R.drawable.ic_check else R.drawable.ic_close)
                background = context.outlinedCircle(if (inFridge) R.color.pistachio else R.color.coral, strokeDp = 2.5f)
            }
            row.findViewById<TextView>(R.id.ingredient_name).text =
                ingredient.name.replaceFirstChar { it.uppercase() }
            row.findViewById<TextView>(R.id.ingredient_amount).text = amountText(ingredient)
            addView(row)
        }
    }

    private fun openAddMissing() {
        requireContext().openSheet(R.layout.sheet_add_missing) { sheet, dialog ->
            sheet.findViewById<View>(R.id.missing_personal).setOnClickListener {
                dialog.dismiss()
                addMissing(joinerIds = null)
            }
            sheet.findViewById<View>(R.id.missing_shared).setOnClickListener {
                dialog.dismiss()
                chooseJoiners()
            }
        }
    }

    // This asks who's joining before anything goes in the Shared cart. (everyone is ticked at first)
    private fun chooseJoiners() {
        launchAction {
            val people = People(MemberRepository().observeMembers(householdId).first())
            requireContext().openJoinersSheet(people, people.all.map { it.id }, myId, R.string.cook_add_shared) { joiners, payer ->
                addMissing(joinerIds = joiners, paidBy = payer)
            }
        }
    }

    // joinerIds = who's joining in the Shared cart (null = the signed-in user's Personal cart)
    // TODO: open the cart on the Shop tab after this, once that screen is built.
    private fun addMissing(joinerIds: List<String>?, paidBy: String = "") {
        val match = currentMatch() ?: return
        launchAction {
            val added = if (joinerIds != null) addMissingToSharedCart(match, joinerIds, paidBy) else cart.addMissingToCart(householdId, match)
            addedToCart = true
            render()
            val message = if (added == 0) getString(R.string.cook_already_in_cart)
            else resources.getQuantityString(R.plurals.cook_added_count, added, added)
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }
    }

    // The price starts at 0. The Shared cart can change it later.
    private suspend fun addMissingToSharedCart(match: RecipeMatch, joinerIds: List<String>, paidBy: String): Int {
        val lines = MissingToCart.cartLines(match, cart.observeSharedCart(householdId).first())
        lines.forEach { cart.addSharedItem(householdId, it.name, it.unitSize, it.unit, it.quantity, 0.0, joinerIds, paidBy) }
        return lines.size
    }

    // This takes the food out of the fridge and keeps a copy, so the Undo button can put it back.
    private fun cooked() {
        val match = currentMatch() ?: return
        val uses = CookedPlan.uses(match, items, myId)
        val repository = ItemRepository()
        requireView().findViewById<View>(R.id.detail_cooked).isEnabled = false
        launchAction {
            try {
                uses.forEach { repository.setQuantity(householdId, it.item.id, it.newQuantity) }
                LastCooked.householdId = householdId
                LastCooked.originals = uses.map { it.item }
                goBack()
                openScreen(CookedFragment())
            } finally {
                view?.findViewById<View>(R.id.detail_cooked)?.isEnabled = true
            }
        }
    }

    companion object {
        private const val ARG_RECIPE = "recipe"

        fun newInstance(recipeId: String) = RecipeDetailFragment().apply {
            arguments = Bundle().apply { putString(ARG_RECIPE, recipeId) }
        }

        // This writes an amount like "2 pcs" or "1.5 tbsp". (no amount = nothing, like "salt to taste")
        private fun amountText(ingredient: Ingredient): String {
            if (ingredient.quantity <= 0) return ""
            val amount = ingredient.quantity
            val number = if (amount % 1.0 == 0.0) amount.toLong().toString() else amount.toString()
            return "$number ${ingredient.unit}".trim()
        }
    }
}

// What the last "I cooked this!" changed, for the Undo button on the next screen.
object LastCooked {
    var householdId = ""
    var originals = emptyList<Item>()
}
