package com.example.jnckitchen.ui.household

import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.jnckitchen.MainActivity
import com.example.jnckitchen.R
import com.example.jnckitchen.data.HouseholdId
import com.example.jnckitchen.data.HouseholdRepository
import com.example.jnckitchen.ui.common.setUpPanelScreen
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch

class JoinHouseholdActivity : AppCompatActivity() {

    private lateinit var input: EditText
    private lateinit var error: TextView
    private lateinit var join: View
    private lateinit var boxes: List<TextView>
    private var joined = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setUpPanelScreen(R.layout.activity_join_household, R.id.join_scroll)
        val sheet = findViewById<View>(R.id.joined_sheet)
        val sheetBottom = sheet.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(sheet) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, sheetBottom + bars.bottom)
            insets
        }

        input = findViewById(R.id.join_input)
        error = findViewById(R.id.join_error)
        join = findViewById(R.id.join_button)
        boxes = listOf(R.id.join_box1, R.id.join_box2, R.id.join_box3, R.id.join_box4, R.id.join_box5, R.id.join_box6)
            .map { findViewById(it) }

        input.doAfterTextChanged { onCodeChanged() }
        findViewById<View>(R.id.join_boxes_area).setOnClickListener { showKeyboard() }
        findViewById<View>(R.id.join_back).setOnClickListener { finish() }
        findViewById<View>(R.id.join_paste).setOnClickListener { pasteCode() }
        join.setOnClickListener { joinHousehold() }

        onCodeChanged()
        showKeyboard()
    }

    private fun onCodeChanged() {
        val code = input.text.toString()
        boxes.forEachIndexed { index, box ->
            box.text = code.getOrNull(index)?.uppercaseChar()?.toString().orEmpty()
            box.isSelected = index == code.length // The next box to fill in.
            box.isEnabled = index <= code.length
        }
        findViewById<View>(R.id.join_boxes_area).contentDescription =
            getString(R.string.code_progress, code.length, CODE_LENGTH)
        join.isEnabled = code.length == CODE_LENGTH
        error.visibility = View.GONE
    }

    private fun pasteCode() {
        val text = getSystemService(ClipboardManager::class.java).primaryClip
            ?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
        val code = text.uppercase().filter { it.isLetterOrDigit() }.take(CODE_LENGTH)
        if (code.isEmpty()) return showError(R.string.error_clipboard_empty)
        input.setText(code)
        input.setSelection(code.length)
    }

    private fun joinHousehold() {
        join.isEnabled = false
        error.visibility = View.GONE
        lifecycleScope.launch {
            try {
                showJoined(HouseholdRepository().joinHousehold(input.text.toString()))
            } catch (e: Exception) {
                join.isEnabled = true
                showError(
                    when {
                        e is IllegalArgumentException -> R.string.error_code_not_found
                        e is FirebaseNetworkException -> R.string.error_network
                        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE -> R.string.error_network
                        else -> R.string.error_generic
                    }
                )
            }
        }
    }

    // The code is checked by joining, so this shows the household after joining.
    private fun showJoined(household: HouseholdId) {
        joined = true
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(input.windowToken, 0)
        findViewById<TextView>(R.id.joined_name).text = household.name
        val count = household.memberIds.size
        findViewById<TextView>(R.id.joined_members).text =
            resources.getQuantityString(R.plurals.member_count, count, count)
        findViewById<Button>(R.id.joined_go).apply {
            text = getString(R.string.action_go_to, household.name)
            setOnClickListener {
                startActivity(
                    Intent(this@JoinHouseholdActivity, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                )
            }
        }
        findViewById<View>(R.id.joined_overlay).visibility = View.VISIBLE
    }

    private fun showKeyboard() {
        if (joined) return
        input.requestFocus()
        input.post { getSystemService(InputMethodManager::class.java).showSoftInput(input, 0) }
    }

    private fun showError(message: Int) {
        error.setText(message)
        error.visibility = View.VISIBLE
    }

    private companion object {
        const val CODE_LENGTH = 6
    }
}
