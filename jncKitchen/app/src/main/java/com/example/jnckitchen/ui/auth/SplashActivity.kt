package com.example.jnckitchen.ui.auth

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.jnckitchen.R
import com.example.jnckitchen.data.AuthRepository
import com.example.jnckitchen.ui.common.dp
import com.example.jnckitchen.ui.common.outlinedCircle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// The first screen: the mascot and the app name. New people tap to continue to Login.
// People who are already signed in go on by themselves after a moment.
class SplashActivity : AppCompatActivity() {

    private var opened = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContentView(R.layout.activity_splash)

        findViewById<View>(R.id.splash_root).setOnClickListener { next() }
        val hint = findViewById<View>(R.id.splash_continue)
        ObjectAnimator.ofFloat(hint, View.ALPHA, 1f, 0.35f).apply {
            duration = 900
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            start()
        }

        bounceDots(findViewById(R.id.splash_dots))

        if (AuthRepository().isSignedIn) {
            hint.visibility = View.INVISIBLE
            lifecycleScope.launch {
                delay(1800)
                next()
            }
        }
    }

    // Three coloured dots that bounce one after another.
    private fun bounceDots(row: LinearLayout) {
        listOf(R.color.pistachio, R.color.blush, R.color.butter).forEachIndexed { index, color ->
            val dot = View(this)
            dot.background = outlinedCircle(color)
            row.addView(dot, LinearLayout.LayoutParams(dp(12f), dp(12f)).apply { if (index > 0) marginStart = dp(8f) })
            ObjectAnimator.ofFloat(dot, View.TRANSLATION_Y, 0f, -dp(8f).toFloat()).apply {
                duration = 450
                startDelay = index * 150L
                repeatMode = ValueAnimator.REVERSE
                repeatCount = ValueAnimator.INFINITE
                start()
            }
        }
    }

    // Login sends signed-in people straight on to the app.
    private fun next() {
        if (opened) return
        opened = true
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }
}
