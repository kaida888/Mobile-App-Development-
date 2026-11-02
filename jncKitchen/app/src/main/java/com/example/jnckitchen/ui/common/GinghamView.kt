package com.example.jnckitchen.ui.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.example.jnckitchen.R

// The pink gingham background used behind the app's panels.
class GinghamView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val cell = 28f * resources.displayMetrics.density
    private val soft = Paint().apply { color = ContextCompat.getColor(context, R.color.gingham_soft) }
    private val deep = Paint().apply { color = ContextCompat.getColor(context, R.color.gingham_deep) }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(ContextCompat.getColor(context, R.color.gingham_base))
        var x = 0
        while (x * cell < width) {
            var y = 0
            while (y * cell < height) {
                val oddX = x % 2 == 1
                val oddY = y % 2 == 1
                if (oddX || oddY) {
                    canvas.drawRect(
                        x * cell, y * cell, (x + 1) * cell, (y + 1) * cell,
                        if (oddX && oddY) deep else soft
                    )
                }
                y++
            }
            x++
        }
    }
}
