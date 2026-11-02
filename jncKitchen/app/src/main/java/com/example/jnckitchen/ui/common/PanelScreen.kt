package com.example.jnckitchen.ui.common

import android.graphics.Color
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.jnckitchen.R

// Sets up a screen with the gingham background and a panel that stays clear of
// the status bar, navigation bar and keyboard.
fun AppCompatActivity.setUpPanelScreen(layout: Int, scrollView: Int) {
    enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
    )
    setContentView(layout)
    ViewCompat.setOnApplyWindowInsetsListener(findViewById(scrollView)) { v, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
        val gap = resources.getDimensionPixelSize(R.dimen.space_16)
        v.setPadding(bars.left + gap, bars.top + gap, bars.right + gap, bars.bottom + gap)
        insets
    }
}
