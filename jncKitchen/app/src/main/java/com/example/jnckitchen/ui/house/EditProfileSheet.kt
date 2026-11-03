package com.example.jnckitchen.ui.house

import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.example.jnckitchen.R
import com.example.jnckitchen.data.ProfileRepository
import com.example.jnckitchen.data.User
import com.example.jnckitchen.ui.common.AvatarPicker
import com.example.jnckitchen.ui.common.AvatarView
import com.example.jnckitchen.ui.common.launchAction
import com.example.jnckitchen.ui.common.openSheet
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException

private const val MIN_PASSWORD = 8

// Edit your name, picture and password. pickPhoto opens the gallery and hands back a compressed photo.
fun Fragment.openEditProfile(me: User, pickPhoto: ((String) -> Unit) -> Unit) {
    requireContext().openSheet(R.layout.sheet_edit_profile) { sheet, dialog ->
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        var avatar = me.avatar
        val preview = sheet.findViewById<AvatarView>(R.id.edit_avatar)
        val name = sheet.findViewById<EditText>(R.id.edit_name)
        val current = sheet.findViewById<EditText>(R.id.edit_current)
        val new = sheet.findViewById<EditText>(R.id.edit_new)
        val confirm = sheet.findViewById<EditText>(R.id.edit_confirm)
        val nameError = sheet.findViewById<TextView>(R.id.edit_name_error)
        val currentError = sheet.findViewById<TextView>(R.id.edit_current_error)
        val newError = sheet.findViewById<TextView>(R.id.edit_new_error)
        val confirmError = sheet.findViewById<TextView>(R.id.edit_confirm_error)
        val save = sheet.findViewById<View>(R.id.edit_save)

        preview.bind(avatar, me.name)
        name.setText(me.name)

        // Google accounts have no password to change.
        sheet.findViewById<View>(R.id.edit_password_section).isVisible =
            FirebaseAuth.getInstance().currentUser?.providerData.orEmpty()
                .any { it.providerId == EmailAuthProvider.PROVIDER_ID }

        sheet.findViewById<View>(R.id.edit_picture).setOnClickListener {
            val typedName = name.text.toString()
            openProfilePicture(avatar, typedName, pickPhoto) { picked ->
                avatar = picked
                preview.bind(picked, typedName)
            }
        }

        save.setOnClickListener {
            val nameText = name.text.toString().trim()
            val currentText = current.text.toString()
            val newText = new.text.toString()
            val confirmText = confirm.text.toString()
            val changingPassword = currentText.isNotEmpty() || newText.isNotEmpty() || confirmText.isNotEmpty()

            nameError.showError(if (nameText.isEmpty()) R.string.error_name_empty else null)
            currentError.showError(if (changingPassword && currentText.isEmpty()) R.string.edit_error_current else null)
            newError.showError(
                when {
                    !changingPassword -> null
                    newText.length < MIN_PASSWORD -> R.string.edit_error_short
                    newText == currentText -> R.string.edit_error_same
                    else -> null
                }
            )
            confirmError.showError(if (changingPassword && confirmText != newText) R.string.edit_error_match else null)
            if (listOf(nameError, currentError, newError, confirmError).any { it.isVisible }) return@setOnClickListener

            save.isEnabled = false
            launchAction {
                try {
                    // The password goes first, so a wrong one saves nothing.
                    if (changingPassword) ProfileRepository().changePassword(currentText, newText)
                    ProfileRepository().updateProfile(nameText, avatar)
                    if (changingPassword) {
                        Toast.makeText(sheet.context, R.string.edit_password_changed, Toast.LENGTH_SHORT).show()
                    }
                    dialog.dismiss()
                } catch (e: FirebaseAuthInvalidCredentialsException) {
                    currentError.showError(R.string.edit_error_wrong)
                } finally {
                    save.isEnabled = true
                }
            }
        }
    }
}

private fun Fragment.openProfilePicture(
    avatar: String,
    name: String,
    pickPhoto: ((String) -> Unit) -> Unit,
    onDone: (String) -> Unit
) {
    requireContext().openSheet(R.layout.sheet_profile_picture) { sheet, dialog ->
        val preview = sheet.findViewById<AvatarView>(R.id.picture_preview)
        val picker = sheet.findViewById<AvatarPicker>(R.id.picture_picker)

        picker.setLetterFromName(name)
        picker.setValue(avatar)
        preview.bind(picker.value, name)
        picker.onChange = { preview.bind(picker.value, name) }
        picker.onPickPhoto = { pickPhoto { photo -> picker.setPhoto(photo) } }

        sheet.findViewById<View>(R.id.picture_done).setOnClickListener { dialog.dismiss() }
        dialog.setOnDismissListener { onDone(picker.value) }
    }
}

private fun TextView.showError(message: Int?) {
    isVisible = message != null
    if (message != null) setText(message)
}
