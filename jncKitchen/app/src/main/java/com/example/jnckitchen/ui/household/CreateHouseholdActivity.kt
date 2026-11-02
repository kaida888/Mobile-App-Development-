package com.example.jnckitchen.ui.household

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.jnckitchen.R
import com.example.jnckitchen.data.HouseholdRepository
import com.example.jnckitchen.ui.common.setUpPanelScreen
import com.google.firebase.FirebaseNetworkException
import kotlinx.coroutines.launch

class CreateHouseholdActivity : AppCompatActivity() {

    private lateinit var name: EditText
    private lateinit var error: TextView
    private lateinit var create: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setUpPanelScreen(R.layout.activity_create_household, R.id.create_scroll)

        name = findViewById(R.id.create_name)
        error = findViewById(R.id.create_error)
        create = findViewById(R.id.create_button)

        findViewById<View>(R.id.create_back).setOnClickListener { finish() }
        create.setOnClickListener { createHousehold() }
    }

    private fun createHousehold() {
        val nameText = name.text.toString().trim()
        if (nameText.isEmpty()) return showError(R.string.error_household_empty)

        error.visibility = View.GONE
        create.isEnabled = false
        lifecycleScope.launch {
            try {
                val household = HouseholdRepository().createHousehold(nameText)
                startActivity(
                    Intent(this@CreateHouseholdActivity, HouseholdCreatedActivity::class.java)
                        .putExtra(HouseholdCreatedActivity.EXTRA_NAME, household.name)
                        .putExtra(HouseholdCreatedActivity.EXTRA_CODE, household.inviteCode)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                )
            } catch (e: Exception) {
                create.isEnabled = true
                showError(if (e is FirebaseNetworkException) R.string.error_network else R.string.error_generic)
            }
        }
    }

    private fun showError(message: Int) {
        error.setText(message)
        error.visibility = View.VISIBLE
    }
}
