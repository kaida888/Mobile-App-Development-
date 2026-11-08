package com.example.jnckitchen.ui.household

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.jnckitchen.MainActivity
import com.example.jnckitchen.R
import com.example.jnckitchen.data.AuthRepository
import com.example.jnckitchen.ui.common.AvatarView
import com.example.jnckitchen.ui.common.setUpPanelScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// shows the invite code right after creating a household
class HouseholdCreatedActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setUpPanelScreen(R.layout.activity_household_created, R.id.created_scroll)

        val name = intent.getStringExtra(EXTRA_NAME).orEmpty()
        val code = intent.getStringExtra(EXTRA_CODE).orEmpty()

        findViewById<TextView>(R.id.created_name).text = name
        findViewById<TextView>(R.id.created_code).apply {
            text = spacedCode(code)
            contentDescription = getString(R.string.invite_code_description, code)
        }

        val copy = findViewById<ImageButton>(R.id.created_copy)
        copy.setOnClickListener { copyCode(code, copy) }
        findViewById<ImageButton>(R.id.created_share).setOnClickListener { shareCode(name, code) }

        findViewById<Button>(R.id.created_go).apply {
            text = getString(R.string.action_go_to, name)
            setOnClickListener {
                startActivity(
                    Intent(this@HouseholdCreatedActivity, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                )
            }
        }

        showMe()
    }

    private fun showMe() {
        lifecycleScope.launch {
            val user = try {
                AuthRepository().getCurrentUser()
            } catch (e: Exception) {
                null
            } ?: return@launch
            findViewById<AvatarView>(R.id.created_my_avatar).bind(user.avatar, user.name)
            findViewById<TextView>(R.id.created_my_name).text = getString(R.string.member_you, user.name)
        }
    }

    private fun copyCode(code: String, button: ImageButton) {
        getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText(getString(R.string.label_invite_code), code))
        button.setImageResource(R.drawable.ic_check_small)
        button.contentDescription = getString(R.string.code_copied)
        lifecycleScope.launch {
            delay(1500)
            button.setImageResource(R.drawable.ic_copy)
            button.contentDescription = getString(R.string.action_copy_code)
        }
    }

    private fun shareCode(name: String, code: String) {
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, getString(R.string.share_invite, name, code))
        startActivity(Intent.createChooser(send, getString(R.string.action_share_code)))
    }

    companion object {
        const val EXTRA_NAME = "name"
        const val EXTRA_CODE = "code"
    }
}

// shows K7M2QX as K7M 2QX so it is easier to read out (Edit household uses it too)
internal fun spacedCode(code: String) =
    if (code.length == 6) code.take(3) + " " + code.drop(3) else code
