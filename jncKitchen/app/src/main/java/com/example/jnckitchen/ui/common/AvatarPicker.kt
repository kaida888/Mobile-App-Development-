package com.example.jnckitchen.ui.common

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.isVisible
import com.example.jnckitchen.R
import com.example.jnckitchen.util.ImageUtils

// Choose a profile picture: your letter with a colour, a food avatar, or a gallery photo.
// value gives the text to save in User.avatar:
// "avatar_carrot", "avatar_letter_F9CEDC", or a compressed photo.
class AvatarPicker @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    var onPickPhoto: (() -> Unit)? = null
    var onChange: (() -> Unit)? = null

    private val cocoa = ContextCompat.getColor(context, R.color.cocoa)
    private val tiles = mutableMapOf<String, Tile>()
    private val colorDots = mutableMapOf<String, ImageView>()
    private val colorRow = HorizontalScrollView(context)
    private val letterView = TextView(context)
    private val photoView = ImageView(context)

    private var selected = "carrot"
    private var letterColor = COLORS.first().second
    private var photo: String? = null

    val value: String
        get() = when (selected) {
            LETTER -> "avatar_letter_$letterColor"
            PHOTO -> photo.orEmpty()
            else -> "avatar_$selected"
        }

    init {
        orientation = VERTICAL
        clipChildren = false
        clipToPadding = false
        addView(tileRow())
        addView(colorRow())
        render()
    }

    // On narrow phones the circles shrink so all the tiles still fit in one row.
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val perTile = MeasureSpec.getSize(widthMeasureSpec) / tiles.size
        val size = minOf(dp(40), perTile - dp(2))
        tiles.values.forEach { tile ->
            tile.circle.layoutParams.width = size
            tile.circle.layoutParams.height = size
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    fun setLetterFromName(name: String) {
        letterView.text = name.trim().take(1).uppercase().ifEmpty { "N" }
    }

    // Shows a saved User.avatar as the current choice.
    fun setValue(avatar: String) {
        val key = avatar.removePrefix("avatar_")
        when {
            avatar.startsWith("avatar_letter_") -> {
                val color = key.removePrefix("letter_")
                if (COLORS.any { it.second == color }) letterColor = color
                tiles.getValue(LETTER).circle.background = oval(letterColor, dp(2))
                selected = LETTER
            }
            avatar.startsWith("avatar_") && key in tiles -> selected = key
            avatar.isEmpty() -> selected = LETTER
            else -> return setPhoto(avatar)
        }
        render()
    }

    fun setPhoto(base64: String) {
        val bitmap = ImageUtils.base64ToBitmap(base64) ?: return
        photo = base64
        photoView.setImageBitmap(bitmap)
        photoView.scaleType = ImageView.ScaleType.CENTER_CROP
        photoView.setPadding(0, 0, 0, 0)
        selected = PHOTO
        render()
    }

    private fun tileRow() = LinearLayout(context).apply {
        orientation = HORIZONTAL
        clipChildren = false
        clipToPadding = false
        setPadding(0, dp(8), 0, 0)

        letterView.apply {
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18f) // Part of the picture, so it ignores font scale.
            typeface = ResourcesCompat.getFont(context, R.font.nunito_bold)
            setTextColor(cocoa)
            text = "N"
        }
        addView(tile(LETTER, COLORS.first().second, letterView, R.string.avatar_none) { select(LETTER) })

        FOODS.forEach { (key, art, color, name) ->
            val image = ImageView(context).apply {
                setImageResource(art)
                val inset = dp(5)
                setPadding(inset, inset, inset, inset)
            }
            addView(tile(key, color, image, name) { select(key) })
        }

        photoView.apply {
            setImageResource(R.drawable.ic_plus)
            val inset = dp(9)
            setPadding(inset, inset, inset, inset)
        }
        addView(tile(PHOTO, "FFFAF7", photoView, R.string.avatar_photo) {
            onPickPhoto?.invoke()
        })
    }

    private fun tile(key: String, color: String, content: View, label: Int, onTap: () -> Unit): FrameLayout {
        val circle = FrameLayout(context).apply {
            background = oval(color, dp(2))
            clipToOutline = true
            addView(content, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }
        val check = ImageView(context).apply {
            setImageResource(R.drawable.ic_check_small)
            background = oval("C9EBCB", dp(2))
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val holder = FrameLayout(context).apply {
            clipChildren = false
            isClickable = true
            isFocusable = true
            contentDescription = context.getString(label)
            setOnClickListener { onTap() }
            addView(circle, FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER))
            addView(check, FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER).apply {
                leftMargin = dp(15)
                bottomMargin = dp(15)
            })
        }
        tiles[key] = Tile(holder, circle, check)
        return holder.also { it.layoutParams = LayoutParams(0, dp(48), 1f) }
    }

    private fun colorRow(): View {
        val dots = LinearLayout(context).apply {
            orientation = HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        COLORS.forEach { (name, color) ->
            val dot = ImageView(context).apply {
                background = oval(color, dp(2))
                contentDescription = name
                val inset = dp(7)
                setPadding(inset, inset, inset, inset)
                setOnClickListener {
                    letterColor = color
                    tiles.getValue(LETTER).circle.background = oval(color, dp(2))
                    render()
                }
            }
            colorDots[color] = dot
            dots.addView(dot, LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(8) })
        }
        colorRow.apply {
            isHorizontalScrollBarEnabled = false
            addView(dots)
        }
        return colorRow
    }

    private fun select(key: String) {
        selected = key
        render()
    }

    private fun render() {
        onChange?.invoke()
        tiles.forEach { (key, tile) ->
            val on = key == selected
            tile.holder.isSelected = on
            tile.check.isVisible = on
            tile.holder.translationY = if (on) -dp(3).toFloat() else 0f
        }
        colorRow.isVisible = selected == LETTER
        colorDots.forEach { (color, dot) ->
            val on = color == letterColor
            dot.setImageDrawable(if (on) ContextCompat.getDrawable(context, R.drawable.ic_check_small) else null)
            dot.isSelected = on
        }
    }

    private fun oval(color: String, stroke: Int) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Color.parseColor("#$color"))
        setStroke(stroke, cocoa)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private class Tile(val holder: View, val circle: View, val check: View)

    private data class Food(val key: String, val art: Int, val color: String, val name: Int)

    private companion object {
        const val LETTER = "letter"
        const val PHOTO = "photo"

        val FOODS = listOf(
            Food("egg", R.drawable.avatar_egg, "F9CEDC", R.string.avatar_egg),
            Food("carrot", R.drawable.avatar_carrot, "CDE6F7", R.string.avatar_carrot),
            Food("tofu", R.drawable.avatar_tofu, "DDD3F5", R.string.avatar_tofu),
            Food("rice", R.drawable.avatar_rice, "BFE9E2", R.string.avatar_rice),
            Food("milk", R.drawable.avatar_milk, "FFF5CF", R.string.avatar_milk)
        )

        val COLORS = listOf(
            "Strawberry" to "F9CEDC", "Sakura" to "FFE3EB", "Guava" to "F7B5AE",
            "Peach" to "FBDDBD", "Mango" to "FBCB9B", "Butter" to "FFE89A",
            "Lemon" to "FFF5CF", "Pistachio" to "C9EBCB", "Matcha" to "DCE8B0",
            "Blueberry" to "BFD4F2", "Taro" to "CDBDEB", "Milk tea" to "E8D3C3"
        )
    }
}
