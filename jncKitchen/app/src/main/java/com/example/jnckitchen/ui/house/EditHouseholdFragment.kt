package com.example.jnckitchen.ui.house

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.appcompat.widget.SwitchCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.jnckitchen.R
import com.example.jnckitchen.data.AuthRepository
import com.example.jnckitchen.data.CleaningRepository
import com.example.jnckitchen.data.HouseholdId
import com.example.jnckitchen.data.HouseholdRepository
import com.example.jnckitchen.data.NotificationSettings
import com.example.jnckitchen.data.NotificationSettingsRepository
import com.example.jnckitchen.ui.common.goBack
import com.example.jnckitchen.ui.common.launchAction
import com.example.jnckitchen.ui.common.openSheet
import com.example.jnckitchen.ui.common.outlined
import com.example.jnckitchen.ui.common.withHousehold
import com.example.jnckitchen.ui.household.HouseholdSetupActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

// Rename the household, share its invite code, set notifications, or leave.
class EditHouseholdFragment : Fragment(R.layout.fragment_edit_household) {

    private var household = HouseholdId()
    private var userId = ""

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.edit_household_tile).background = requireContext().outlined(R.color.peach, radiusDp = 12f)
        view.findViewById<View>(R.id.edit_household_back).setOnClickListener { goBack() }
        view.findViewById<View>(R.id.edit_household_rename).setOnClickListener { rename() }
        view.findViewById<View>(R.id.edit_household_leave).setOnClickListener { leave() }

        val copy = view.findViewById<ImageButton>(R.id.edit_household_copy)
        copy.setOnClickListener { copyCode(copy) }
        view.findViewById<View>(R.id.edit_household_share).setOnClickListener { shareCode() }

        withHousehold { user ->
            userId = user.id
            combine(
                HouseholdRepository().observeHousehold(user.householdId),
                NotificationSettingsRepository().observeSettings()
            ) { latest, settings ->
                if (latest != null) household = latest
                render(settings)
            }.collect {}
        }
    }

    private fun render(settings: NotificationSettings) {
        val view = view ?: return
        view.findViewById<TextView>(R.id.edit_household_name).text = household.name
        view.findViewById<TextView>(R.id.edit_household_count).text =
            resources.getQuantityString(R.plurals.house_members, household.memberIds.size, household.memberIds.size)
        view.findViewById<TextView>(R.id.edit_household_code).apply {
            text = spaced(household.inviteCode)
            contentDescription = getString(R.string.invite_code_description, household.inviteCode)
        }

        val repository = NotificationSettingsRepository()
        val switches = view.findViewById<LinearLayout>(R.id.edit_household_switches)
        switches.removeAllViews()
        switches.addSwitch(R.string.notify_expiry, R.string.notify_expiry_sub, settings.expiryAlerts) { repository.setExpiryAlerts(it) }
        switches.addSwitch(R.string.notify_cleaning, R.string.notify_cleaning_sub, settings.cleaningReminders) { repository.setCleaningReminders(it) }
        switches.addSwitch(R.string.notify_nudges, R.string.notify_nudges_sub, settings.nudges) { repository.setNudges(it) }
    }

    private fun LinearLayout.addSwitch(
        @StringRes title: Int,
        @StringRes sub: Int,
        on: Boolean,
        save: suspend (Boolean) -> Unit
    ) {
        val row = LayoutInflater.from(context).inflate(R.layout.item_house_switch, this, false)
        row.findViewById<TextView>(R.id.switch_title).setText(title)
        row.findViewById<TextView>(R.id.switch_sub).setText(sub)
        row.findViewById<SwitchCompat>(R.id.switch_toggle).apply {
            contentDescription = context.getString(title)
            isChecked = on
            setOnCheckedChangeListener { _, checked -> launchAction { save(checked) } }
        }
        addView(row)
    }

    private fun rename() {
        requireContext().openSheet(R.layout.sheet_rename_household) { sheet, dialog ->
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            val name = sheet.findViewById<EditText>(R.id.rename_name)
            val error = sheet.findViewById<TextView>(R.id.rename_error)
            name.setText(household.name)

            sheet.findViewById<View>(R.id.rename_save).setOnClickListener {
                val text = name.text.toString().trim()
                error.isVisible = text.isEmpty()
                if (text.isEmpty()) {
                    error.setText(R.string.error_household_empty)
                    return@setOnClickListener
                }
                launchAction {
                    HouseholdRepository().renameHousehold(household.id, text)
                    dialog.dismiss()
                }
            }
        }
    }

    private fun leave() {
        requireContext().openSheet(R.layout.sheet_leave_household) { sheet, dialog ->
            sheet.findViewById<TextView>(R.id.leave_title).text = getString(R.string.leave_title, household.name)
            sheet.findViewById<View>(R.id.leave_stay).setOnClickListener { dialog.dismiss() }

            val confirm = sheet.findViewById<View>(R.id.leave_confirm)
            confirm.setOnClickListener {
                confirm.isEnabled = false
                launchAction {
                    try {
                        // This has to come first, because only members can change the tasks.
                        CleaningRepository().unassignFromAllTasks(household.id, userId)
                        HouseholdRepository().leaveHousehold(household.id)
                        dialog.dismiss()
                        startActivity(
                            Intent(requireContext(), HouseholdSetupActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        )
                    } finally {
                        confirm.isEnabled = true
                    }
                }
            }
        }
    }

    private fun copyCode(button: ImageButton) {
        requireContext().getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText(getString(R.string.label_invite_code), household.inviteCode))
        button.setImageResource(R.drawable.ic_check_small)
        button.contentDescription = getString(R.string.code_copied)
        viewLifecycleOwner.lifecycleScope.launch {
            delay(1500)
            button.setImageResource(R.drawable.ic_copy)
            button.contentDescription = getString(R.string.action_copy_code)
        }
    }

    private fun shareCode() {
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, getString(R.string.share_invite, household.name, household.inviteCode))
        startActivity(Intent.createChooser(send, getString(R.string.action_share_code)))
    }

    // Shows K7M2QX as K7M 2QX so it is easier to read out.
    private fun spaced(code: String) =
        if (code.length == 6) code.take(3) + " " + code.drop(3) else code
}
