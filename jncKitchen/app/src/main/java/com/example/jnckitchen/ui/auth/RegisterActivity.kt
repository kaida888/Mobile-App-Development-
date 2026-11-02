package com.example.jnckitchen.ui.auth

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.util.Patterns
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.jnckitchen.R
import com.example.jnckitchen.data.AuthRepository
import com.example.jnckitchen.data.ProfileRepository
import com.example.jnckitchen.ui.common.AvatarPicker
import com.example.jnckitchen.ui.household.HouseholdSetupActivity
import com.example.jnckitchen.util.ImageUtils
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RegisterActivity : AppCompatActivity() {

    private lateinit var avatar: AvatarPicker
    private lateinit var name: EditText
    private lateinit var email: EditText
    private lateinit var password: EditText
    private lateinit var error: TextView
    private lateinit var create: View

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@registerForActivityResult // The user cancelled.
        lifecycleScope.launch {
            try {
                val photo = withContext(Dispatchers.IO) {
                    ImageUtils.uriToAvatarBase64(this@RegisterActivity, uri)
                }
                avatar.setPhoto(photo)
            } catch (e: Exception) {
                Toast.makeText(this@RegisterActivity, R.string.error_photo, Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContentView(R.layout.activity_register)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.register_scroll)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            val gap = resources.getDimensionPixelSize(R.dimen.space_16)
            v.setPadding(bars.left + gap, bars.top + gap, bars.right + gap, bars.bottom + gap)
            insets
        }

        avatar = findViewById(R.id.register_avatar)
        name = findViewById(R.id.register_name)
        email = findViewById(R.id.register_email)
        password = findViewById(R.id.register_password)
        error = findViewById(R.id.register_error)
        create = findViewById(R.id.register_button)

        avatar.onPickPhoto = {
            pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        name.doAfterTextChanged { avatar.setLetterFromName(it.toString()) }

        create.setOnClickListener { createAccount() }
        findViewById<View>(R.id.register_log_in).setOnClickListener { finish() }
        findViewById<ImageButton>(R.id.register_show_password).setOnClickListener { togglePassword(it as ImageButton) }
    }

    private fun createAccount() {
        val nameText = name.text.toString().trim()
        val emailText = email.text.toString().trim()
        val passwordText = password.text.toString()
        when {
            nameText.isEmpty() -> return showError(R.string.error_name_empty)
            emailText.isEmpty() -> return showError(R.string.error_email_empty)
            !Patterns.EMAIL_ADDRESS.matcher(emailText).matches() -> return showError(R.string.error_email_invalid)
            passwordText.length < MIN_PASSWORD -> return showError(R.string.error_password_short)
        }

        setBusy(true)
        lifecycleScope.launch {
            try {
                AuthRepository().signUp(nameText, emailText, passwordText)
            } catch (e: Exception) {
                setBusy(false)
                showError(messageFor(e))
                return@launch
            }
            // The account exists now, so a failed avatar save shouldn't stop them from continuing.
            try {
                ProfileRepository().updateProfile(avatar = avatar.value)
            } catch (e: Exception) {
                Toast.makeText(this@RegisterActivity, R.string.error_avatar_save, Toast.LENGTH_LONG).show()
            }
            openApp()
        }
    }

    private fun messageFor(e: Exception): Int = when (e) {
        is FirebaseAuthUserCollisionException -> R.string.error_email_taken
        is FirebaseAuthWeakPasswordException -> R.string.error_password_short
        is FirebaseAuthInvalidCredentialsException -> R.string.error_email_invalid
        is FirebaseNetworkException -> R.string.error_network
        else -> R.string.error_generic
    }

    private fun showError(message: Int) {
        error.setText(message)
        error.visibility = View.VISIBLE
    }

    private fun setBusy(busy: Boolean) {
        if (busy) error.visibility = View.GONE
        create.isEnabled = !busy
    }

    private fun togglePassword(button: ImageButton) {
        val hidden = password.inputType and InputType.TYPE_TEXT_VARIATION_PASSWORD == InputType.TYPE_TEXT_VARIATION_PASSWORD
        password.inputType = InputType.TYPE_CLASS_TEXT or
            if (hidden) InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD else InputType.TYPE_TEXT_VARIATION_PASSWORD
        password.setSelection(password.text.length)
        button.contentDescription = getString(if (hidden) R.string.hide_password else R.string.show_password)
    }

    // A new account has no household yet.
    private fun openApp() {
        startActivity(
            Intent(this, HouseholdSetupActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
    }

    private companion object {
        const val MIN_PASSWORD = 8
    }
}
