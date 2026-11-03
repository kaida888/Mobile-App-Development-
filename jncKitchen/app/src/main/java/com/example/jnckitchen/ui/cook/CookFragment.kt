package com.example.jnckitchen.ui.cook

import android.graphics.Outline
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import com.example.jnckitchen.R
import com.example.jnckitchen.data.Item
import com.example.jnckitchen.data.ItemRepository
import com.example.jnckitchen.data.Recipe
import com.example.jnckitchen.data.RecipeCategories
import com.example.jnckitchen.data.RecipeRepository
import com.example.jnckitchen.suggestion.RecipeFilter
import com.example.jnckitchen.suggestion.RecipeMatch
import com.example.jnckitchen.suggestion.RecipeMatcher
import com.example.jnckitchen.ui.common.Choice
import com.example.jnckitchen.ui.common.dp
import com.example.jnckitchen.ui.common.openScreen
import com.example.jnckitchen.ui.common.openSheet
import com.example.jnckitchen.ui.common.outlined
import com.example.jnckitchen.ui.common.showChecks
import com.example.jnckitchen.ui.common.showChoices
import com.example.jnckitchen.ui.common.showRecipePhoto
import com.example.jnckitchen.ui.common.withHousehold
import kotlinx.coroutines.flow.combine

// This is the Cook tab: the recipe list, search and filter. (screens 9a, 9b, 9f, 9g)
class CookFragment : Fragment(R.layout.fragment_cook) {

    private var recipes = emptyList<Recipe>()
    private var items = emptyList<Item>()
    private var myId = ""
    private var browseAll = false
    private val categories = mutableSetOf<String>()
    private var query = ""

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.cook_filter).setOnClickListener { openFilter() }
        view.findViewById<EditText>(R.id.cook_search).doAfterTextChanged {
            query = it?.toString().orEmpty()
            render()
        }
        render()

        withHousehold { user ->
            myId = user.id
            combine(RecipeRepository().observeRecipes(), ItemRepository().observeItems(user.householdId)) { allRecipes, fridgeItems ->
                recipes = allRecipes
                items = fridgeItems
            }.collect { render() }
        }
    }

    private fun render() {
        if (view == null) return   // (the Filter sheet can still be open after this screen has closed)
        val page = requireView()
        val matches = RecipeMatcher.suggestRecipes(items, recipes, myId)
        val shown = RecipeFilter.searchRecipes(RecipeFilter.filterRecipes(matches, categories, browseAll), query)

        page.findViewById<TextView>(R.id.cook_sub)
            .setText(if (browseAll) R.string.cook_browse_all else R.string.cook_with_what_i_have)
        page.findViewById<View>(R.id.cook_filter).background =
            requireContext().outlined(if (browseAll || categories.isNotEmpty()) R.color.blush else R.color.card, strokeDp = 3f)

        val content = page.findViewById<LinearLayout>(R.id.cook_content)
        content.removeAllViews()
        shown.forEach { content.addRecipeCard(it) }

        val empty = shown.isEmpty()
        page.findViewById<View>(R.id.cook_scroll).visibility = if (empty) View.GONE else View.VISIBLE
        page.findViewById<View>(R.id.cook_empty).visibility = if (empty) View.VISIBLE else View.GONE
        page.findViewById<TextView>(R.id.cook_empty_text)
            .setText(if (browseAll) R.string.cook_no_match else R.string.cook_nothing_yet)
        page.findViewById<Button>(R.id.cook_empty_action).apply {
            setText(if (browseAll) R.string.cook_clear_filters else R.string.cook_browse_all)
            setOnClickListener {
                if (browseAll) {
                    categories.clear()
                    page.findViewById<EditText>(R.id.cook_search).setText("")
                } else {
                    browseAll = true
                }
                render()
            }
        }
    }

    private fun LinearLayout.addRecipeCard(match: RecipeMatch) {
        val card = LayoutInflater.from(context).inflate(R.layout.item_recipe_card, this, false)
        val recipe = match.recipe
        val total = match.totalCount
        val have = match.foundCount

        card.findViewById<View>(R.id.recipe_photo).apply {
            setBackgroundResource(R.drawable.bg_recipe_photo)
            // Rounds the photo's top corners to match the card.
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    val radius = view.context.dp(21f)
                    outline.setRoundRect(0, 0, view.width, view.height + radius, radius.toFloat())
                }
            }
        }
        val photoId = context.recipePhoto(recipe)
        card.findViewById<ImageView>(R.id.recipe_image).apply {
            isVisible = photoId != 0
            if (photoId != 0) showRecipePhoto(photoId)
        }
        card.findViewById<View>(R.id.recipe_pot).isVisible = photoId == 0
        card.findViewById<TextView>(R.id.recipe_name).text = recipe.name
        card.findViewById<TextView>(R.id.recipe_time).apply {
            text = getString(R.string.cook_minutes, recipe.cookingMinutes)
            visibility = if (recipe.cookingMinutes > 0) View.VISIBLE else View.GONE
        }

        // The pill fills up as you have more of the ingredients. (green when you have them all)
        val pill = card.findViewById<View>(R.id.recipe_pill)
        val fill = card.findViewById<View>(R.id.recipe_pill_fill)
        pill.background = context.outlined(R.color.card, strokeDp = 2f, radiusDp = 12f)
        card.findViewById<TextView>(R.id.recipe_pill_text).text = getString(R.string.cook_you_have, have, total)
        fill.background = context.outlined(if (have == total) R.color.pistachio else R.color.peach, strokeDp = 2f, radiusDp = 12f)
        pill.post {
            fill.layoutParams = fill.layoutParams.apply {
                width = pill.width * have / total
                height = pill.height
            }
        }

        card.setOnClickListener { openScreen(RecipeDetailFragment.newInstance(recipe.id)) }
        addView(card)
    }

    private fun openFilter() {
        val show = listOf(
            Choice("have", getString(R.string.cook_with_what_i_have)),
            Choice("all", getString(R.string.cook_browse_all))
        )
        val colors = mapOf(
            "quick" to R.color.peach, "rice" to R.color.sky, "noodles" to R.color.lavender,
            "soup" to R.color.blush, "dessert" to R.color.mint, "beverage" to R.color.member_4
        )
        val choices = RecipeCategories.IDS.map {
            Choice(it, RecipeCategories.LABELS.getValue(it), onColor = colors.getValue(it))
        }
        requireContext().openSheet(R.layout.sheet_cook_filter) { sheet, dialog ->
            fun draw() {
                sheet.findViewById<LinearLayout>(R.id.cook_filter_show).showChoices(show, 2, { (it == "all") == browseAll }) {
                    browseAll = it == "all"
                    render()
                }
                sheet.findViewById<LinearLayout>(R.id.cook_filter_categories).showChecks(choices, 2, { it in categories }) {
                    if (!categories.remove(it)) categories.add(it)
                    render()
                }
            }
            sheet.findViewById<View>(R.id.cook_filter_reset).setOnClickListener {
                browseAll = false
                categories.clear()
                draw()
                render()
            }
            sheet.findViewById<View>(R.id.cook_filter_done).setOnClickListener { dialog.dismiss() }
            draw()
        }
    }
}
