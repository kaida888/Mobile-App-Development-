package com.example.jnckitchen.ui.auth

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.lifecycleScope
import com.example.jnckitchen.MainActivity
import com.example.jnckitchen.R
import com.example.jnckitchen.data.AuthRepository
import com.example.jnckitchen.ui.household.HouseholdSetupActivity
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private val auth = AuthRepository()

    private lateinit var email: EditText
    private lateinit var password: EditText
    private lateinit var error: TextView
    private lateinit var logIn: View
    private lateinit var google: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Already signed in, so skip this screen.
        if (auth.isSignedIn) {
            openApp()
            return
        }

        // Dark status bar icons, because this app always has a light look.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContentView(R.layout.activity_login)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.login_scroll)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            val side = resources.getDimensionPixelSize(R.dimen.space_16)
            val vertical = resources.getDimensionPixelSize(R.dimen.space_16)
            v.setPadding(bars.left + side, bars.top + vertical + 4, bars.right + side, bars.bottom + vertical)
            insets
        }

        email = findViewById(R.id.login_email)
        password = findViewById(R.id.login_password)
        error = findViewById(R.id.login_error)
        logIn = findViewById(R.id.login_button)
        google = findViewById(R.id.login_google)

        logIn.setOnClickListener { signInWithEmail() }
        google.setOnClickListener { signInWithGoogle() }
        findViewById<ImageButton>(R.id.login_show_password).setOnClickListener { togglePassword(it as ImageButton) }
        findViewById<View>(R.id.login_sign_up).setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun signInWithEmail() {
        val emailText = email.text.toString().trim()
        val passwordText = password.text.toString()
        when {
            emailText.isEmpty() -> return showError(R.string.error_email_empty)
            passwordText.isEmpty() -> return showError(R.string.error_password_empty)
        }

        setBusy(true)
        lifecycleScope.launch {
            try {
                auth.signIn(emailText, passwordText)
                openApp()
            } catch (e: Exception) {
                setBusy(false)
                showError(messageFor(e))
            }
        }
    }

    private fun signInWithGoogle() {
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(getString(R.string.default_web_client_id))
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()

        setBusy(true)
        lifecycleScope.launch {
            try {
                val result = CredentialManager.create(this@LoginActivity)
                    .getCredential(this@LoginActivity, request)
                val idToken = GoogleIdTokenCredential.createFrom(result.credential.data).idToken
                auth.signInWithGoogle(idToken)
                openApp()
            } catch (e: GetCredentialCancellationException) {
                setBusy(false) // The user closed the Google sheet, so this is not an error.
            } catch (e: GetCredentialException) {
                setBusy(false)
                showError(R.string.error_google)
            } catch (e: Exception) {
                setBusy(false)
                showError(messageFor(e))
            }
        }
    }

    private fun messageFor(e: Exception): Int = when (e) {
        is FirebaseAuthInvalidCredentialsException,
        is FirebaseAuthInvalidUserException -> R.string.error_wrong_login
        is FirebaseNetworkException -> R.string.error_network
        else -> R.string.error_generic
    }

    private fun showError(message: Int) {
        error.setText(message)
        error.visibility = View.VISIBLE
    }

    private fun setBusy(busy: Boolean) {
        if (busy) error.visibility = View.GONE
        logIn.isEnabled = !busy
        google.isEnabled = !busy
    }

    private fun togglePassword(button: ImageButton) {
        val hidden = password.inputType and InputType.TYPE_TEXT_VARIATION_PASSWORD == InputType.TYPE_TEXT_VARIATION_PASSWORD
        password.inputType = InputType.TYPE_CLASS_TEXT or
            if (hidden) InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD else InputType.TYPE_TEXT_VARIATION_PASSWORD
        password.setSelection(password.text.length)
        button.contentDescription = getString(if (hidden) R.string.hide_password else R.string.show_password)
    }

    // People without a household choose or create one first.
    private fun openApp() {
        lifecycleScope.launch {
            val user = try {
                auth.getCurrentUser()
            } catch (e: Exception) {
                null // Can't tell right now, so don't send someone back to setup by mistake.
            }
            val next = if (user != null && user.householdId.isEmpty()) {
                HouseholdSetupActivity::class.java
            } else {
                MainActivity::class.java
            }
            startActivity(Intent(this@LoginActivity, next))
            finish()
        }
    }
}
