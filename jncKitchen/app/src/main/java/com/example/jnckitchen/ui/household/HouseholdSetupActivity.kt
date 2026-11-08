package com.example.jnckitchen.ui.household

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.jnckitchen.R
import com.example.jnckitchen.data.AuthRepository
import com.example.jnckitchen.ui.auth.LoginActivity
import com.example.jnckitchen.ui.common.setUpPanelScreen
import kotlinx.coroutines.launch

// People without a household choose here: create one, or join with a code.
class HouseholdSetupActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setUpPanelScreen(R.layout.activity_household_setup, R.id.setup_scroll)

        findViewById<android.view.View>(R.id.setup_create).setOnClickListener {
            startActivity(Intent(this, CreateHouseholdActivity::class.java))
        }
        findViewById<android.view.View>(R.id.setup_log_out).setOnClickListener {
            AuthRepository().signOut()
            startActivity(
                Intent(this, LoginActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            )
        }
        findViewById<android.view.View>(R.id.setup_join).setOnClickListener {
            startActivity(Intent(this, JoinHouseholdActivity::class.java))
        }

        lifecycleScope.launch {
            val name = try {
                AuthRepository().getCurrentUser()?.name.orEmpty()
            } catch (e: Exception) {
                "" // The greeting still works without a name.
            }
            if (name.isNotBlank()) {
                findViewById<TextView>(R.id.setup_title).text = getString(R.string.setup_title_name, name.trim())
            }
        }
    }
}
