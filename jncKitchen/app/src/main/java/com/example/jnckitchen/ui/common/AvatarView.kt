package com.example.jnckitchen.ui.common

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.isVisible
import com.example.jnckitchen.R
import com.example.jnckitchen.util.ImageUtils

// Shows a saved User.avatar: "avatar_carrot", "avatar_letter_F9CEDC", or a compressed photo.
// Anything empty or unknown falls back to the first letter of the name.
class AvatarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    private val image = ImageView(context)
    private val letter = TextView(context).apply {
        gravity = Gravity.CENTER
        typeface = ResourcesCompat.getFont(context, R.font.nunito_bold)
        setTextColor(ContextCompat.getColor(context, R.color.cocoa))
    }

    init {
        clipToOutline = true
        addView(image, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(letter, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        bind("", "")
    }

    fun bind(avatar: String, name: String) {
        val food = FOODS[avatar.removePrefix("avatar_")]
        val photo = if (avatar.startsWith("avatar_")) null else ImageUtils.base64ToBitmap(avatar)
        val inset = (5 * resources.displayMetrics.density).toInt()

        image.isVisible = food != null || photo != null
        letter.isVisible = !image.isVisible
        letter.text = name.trim().take(1).uppercase().ifEmpty { "N" }

        var color = DEFAULT_COLOR
        when {
            photo != null -> {
                image.setPadding(0, 0, 0, 0)
                image.scaleType = ImageView.ScaleType.CENTER_CROP
                image.setImageBitmap(photo)
            }
            food != null -> {
                image.setPadding(inset, inset, inset, inset)
                image.scaleType = ImageView.ScaleType.FIT_CENTER
                image.setImageResource(food.first)
                color = food.second
            }
            avatar.startsWith(LETTER_PREFIX) -> color = avatar.removePrefix(LETTER_PREFIX)
        }

        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(runCatching { Color.parseColor("#$color") }.getOrDefault(Color.parseColor("#$DEFAULT_COLOR")))
            setStroke((3 * resources.displayMetrics.density).toInt(), ContextCompat.getColor(context, R.color.cocoa))
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        letter.setTextSize(TypedValue.COMPLEX_UNIT_PX, h * 0.42f) // Part of the picture, so it ignores font scale.
    }

    private companion object {
        const val DEFAULT_COLOR = "F9CEDC"
        const val LETTER_PREFIX = "avatar_letter_"

        val FOODS = mapOf(
            "egg" to (R.drawable.avatar_egg to "F9CEDC"),
            "carrot" to (R.drawable.avatar_carrot to "CDE6F7"),
            "tofu" to (R.drawable.avatar_tofu to "DDD3F5"),
            "rice" to (R.drawable.avatar_rice to "BFE9E2"),
            "milk" to (R.drawable.avatar_milk to "FFF5CF")
        )
    }
}
