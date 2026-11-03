package com.example.jnckitchen.ui.common

import android.content.Context
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.LayoutRes
import androidx.core.content.ContextCompat
import com.example.jnckitchen.R
import com.example.jnckitchen.data.User
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog

fun Context.dp(value: Float): Int = (value * resources.displayMetrics.density).toInt()

// This makes a rounded box with a cocoa outline, in any colour.
fun Context.outlined(@ColorRes fill: Int, strokeDp: Float = 2.5f, radiusDp: Float = 16f) = GradientDrawable().apply {
    setColor(ContextCompat.getColor(this@outlined, fill))
    setStroke(dp(strokeDp), ContextCompat.getColor(this@outlined, R.color.cocoa))
    cornerRadius = dp(radiusDp).toFloat()
}

// This makes a circle with a cocoa outline, in any colour.
fun Context.outlinedCircle(@ColorRes fill: Int, strokeDp: Float = 2f) = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(ContextCompat.getColor(this@outlinedCircle, fill))
    setStroke(dp(strokeDp), ContextCompat.getColor(this@outlinedCircle, R.color.cocoa))
}

// This keeps a view's content inside rounded top corners, even while it scrolls.
fun View.clipTopCorners(radiusDp: Float) {
    val radius = context.dp(radiusDp)
    outlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            // (the bottom is drawn past the view, so only the top corners are rounded)
            outline.setRoundRect(0, 0, view.width, view.height + radius, radius.toFloat())
        }
    }
    clipToOutline = true
}

// This shows a recipe's photo across the whole width of its box, at the photo's own shape.
// (so nothing gets cropped or stretched) It returns false when there's no photo, so the pot stays.
fun ImageView.showRecipePhoto(imageName: String): Boolean {
    if (imageName.isEmpty()) return false
    val photoId = resources.getIdentifier(imageName, "drawable", context.packageName)
    if (photoId == 0) return false
    setImageResource(photoId)
    adjustViewBounds = true
    scaleType = ImageView.ScaleType.FIT_CENTER
    layoutParams = (layoutParams as FrameLayout.LayoutParams).apply {
        width = FrameLayout.LayoutParams.MATCH_PARENT
        height = FrameLayout.LayoutParams.WRAP_CONTENT
    }
    (parent as? View)?.let { box ->
        box.layoutParams = box.layoutParams.apply { height = FrameLayout.LayoutParams.WRAP_CONTENT }
    }
    return true
}

// This shows a person as the first letter of their name in a coloured circle.
fun TextView.showAvatar(name: String, @ColorRes color: Int) {
    text = name.take(1).uppercase()
    background = context.outlinedCircle(color)
}

// The people in a household. Everyone keeps the same colour on every screen.
class People(members: List<User>) {
    val all: List<User> = members.sortedBy { it.id }

    fun name(id: String): String? = all.firstOrNull { it.id == id }?.name

    @ColorRes
    fun color(id: String): Int {
        val colors = listOf(R.color.member_1, R.color.member_2, R.color.member_3, R.color.member_4)
        val index = all.indexOfFirst { it.id == id }
        return if (index < 0) R.color.peach else colors[index % colors.size]
    }
}

// One button in a row of choices.
class Choice(
    val key: String,
    val label: String,
    @DrawableRes val icon: Int = 0,
    val avatarName: String? = null,
    @ColorRes val avatarColor: Int = R.color.peach,
    @ColorRes val onColor: Int = R.color.blush
)

// This fills a vertical LinearLayout with rows of equal-width pieces.
private fun LinearLayout.showRows(
    choices: List<Choice>,
    columns: Int,
    @LayoutRes layout: Int,
    bind: (View, Choice) -> Unit
) {
    orientation = LinearLayout.VERTICAL
    removeAllViews()
    choices.chunked(columns).forEach { rowChoices ->
        val row = LinearLayout(context)
        addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        rowChoices.forEach { choice ->
            val piece = LayoutInflater.from(context).inflate(layout, row, false)
            bind(piece, choice)
            row.addView(piece)
        }
        repeat(columns - rowChoices.size) {
            // (an invisible copy of a choice, so the row stays the right height)
            val space = LayoutInflater.from(context).inflate(layout, row, false)
            space.visibility = View.INVISIBLE
            row.addView(space)
        }
    }
}

// This shows choice buttons where the picked ones are coloured in.
fun LinearLayout.showChoices(
    choices: List<Choice>,
    columns: Int,
    isOn: (String) -> Boolean,
    onTap: (String) -> Unit
) {
    showRows(choices, columns, R.layout.item_choice) { view, choice ->
        view.background = context.outlined(if (isOn(choice.key)) choice.onColor else R.color.card)
        view.findViewById<TextView>(R.id.choice_label).text = choice.label
        if (choice.icon != 0) {
            view.findViewById<ImageView>(R.id.choice_icon).apply {
                setImageResource(choice.icon)
                visibility = View.VISIBLE
            }
        }
        if (choice.avatarName != null) {
            // (a little more room, so the name stays clear of the outline)
            view.setPadding(context.dp(8f), context.dp(8f), context.dp(8f), context.dp(8f))
            view.findViewById<TextView>(R.id.choice_avatar).apply {
                showAvatar(choice.avatarName, choice.avatarColor)
                visibility = View.VISIBLE
            }
        }
        view.setOnClickListener {
            onTap(choice.key)
            showChoices(choices, columns, isOn, onTap)
        }
    }
}

// This shows tick boxes.
fun LinearLayout.showChecks(
    choices: List<Choice>,
    columns: Int,
    isOn: (String) -> Boolean,
    onTap: (String) -> Unit
) {
    showRows(choices, columns, R.layout.item_check) { view, choice ->
        val on = isOn(choice.key)
        view.background = context.outlined(R.color.card)
        view.findViewById<TextView>(R.id.check_label).text = choice.label
        view.findViewById<ImageView>(R.id.check_box).apply {
            background = context.outlined(if (on) choice.onColor else R.color.card, radiusDp = 8f)
            setImageResource(if (on) R.drawable.ic_check else 0)
        }
        view.setOnClickListener {
            onTap(choice.key)
            showChecks(choices, columns, isOn, onTap)
        }
    }
}

// This opens a bottom sheet with the app's rounded look, fully open.
fun Context.openSheet(@LayoutRes layout: Int, setUp: (View, BottomSheetDialog) -> Unit) {
    val dialog = BottomSheetDialog(this)
    val view = LayoutInflater.from(this).inflate(layout, null)
    dialog.setContentView(view)
    setUp(view, dialog)
    dialog.setOnShowListener {
        dialog.findViewById<FrameLayout>(com.google.android.material.R.id.design_bottom_sheet)?.setBackgroundResource(android.R.color.transparent)
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true
    }
    dialog.show()
}
