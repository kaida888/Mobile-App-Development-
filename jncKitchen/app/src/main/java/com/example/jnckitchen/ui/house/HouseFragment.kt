package com.example.jnckitchen.ui.house

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.jnckitchen.R
import com.example.jnckitchen.cleaning.CleaningSchedule
import com.example.jnckitchen.data.AuthRepository
import com.example.jnckitchen.data.CleaningRepository
import com.example.jnckitchen.data.CleaningTask
import com.example.jnckitchen.data.HouseholdId
import com.example.jnckitchen.data.HouseholdRepository
import com.example.jnckitchen.data.MemberRepository
import com.example.jnckitchen.data.MemberStatuses
import com.example.jnckitchen.data.User
import com.example.jnckitchen.ui.auth.LoginActivity
import com.example.jnckitchen.ui.common.AvatarView
import com.example.jnckitchen.ui.common.Choice
import com.example.jnckitchen.ui.common.dp
import com.example.jnckitchen.ui.common.launchAction
import com.example.jnckitchen.ui.common.openScreen
import com.example.jnckitchen.ui.common.openSheet
import com.example.jnckitchen.ui.common.outlined
import com.example.jnckitchen.ui.common.showChoices
import com.example.jnckitchen.ui.common.withHousehold
import com.example.jnckitchen.util.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// The House tab: your profile, the household members and the cleaning progress.
class HouseFragment : Fragment(R.layout.fragment_house) {

    private var me = User()
    private var members = emptyList<User>()
    private var showMembers = false
    private var onPhotoPicked: ((String) -> Unit)? = null

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@registerForActivityResult // The user cancelled.
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val photo = withContext(Dispatchers.IO) {
                    ImageUtils.uriToAvatarBase64(requireContext(), uri)
                }
                onPhotoPicked?.invoke(photo)
            } catch (e: Exception) {
                Toast.makeText(requireContext(), R.string.error_photo, Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val context = requireContext()
        view.findViewById<View>(R.id.house_household_tile).background = context.outlined(R.color.blush)
        view.findViewById<View>(R.id.house_cleaning_tile).background = context.outlined(R.color.lavender)

        view.findViewById<View>(R.id.house_household).setOnClickListener {
            showMembers = !showMembers
            renderMembers()
        }
        view.findViewById<View>(R.id.house_edit_profile).setOnClickListener {
            openEditProfile(me) { onPicked ->
                onPhotoPicked = onPicked
                pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }
        view.findViewById<View>(R.id.house_edit_household).setOnClickListener { openScreen(EditHouseholdFragment()) }
        view.findViewById<View>(R.id.house_cleaning).setOnClickListener { openScreen(CleaningFragment()) }
        view.findViewById<View>(R.id.house_chat).setOnClickListener {
            // TODO: open the group chat here once it gets built.
            Toast.makeText(context, R.string.house_coming_soon, Toast.LENGTH_SHORT).show()
        }
        view.findViewById<View>(R.id.house_log_out).setOnClickListener { logOut() }

        withHousehold { user ->
            me = user
            combine(
                MemberRepository().observeMembers(user.householdId),
                HouseholdRepository().observeHousehold(user.householdId),
                CleaningRepository().observeTasks(user.householdId)
            ) { people, household, tasks ->
                members = people
                me = people.firstOrNull { it.id == user.id } ?: user
                render(household, tasks)
            }.collect {}
        }
    }

    private fun render(household: HouseholdId?, tasks: List<CleaningTask>) {
        val view = view ?: return
        view.findViewById<AvatarView>(R.id.house_avatar).bind(me.avatar, me.name)
        view.findViewById<TextView>(R.id.house_name).text = me.name
        view.findViewById<TextView>(R.id.house_household_name).text = household?.name.orEmpty()
        view.findViewById<TextView>(R.id.house_household_count).text =
            resources.getQuantityString(R.plurals.house_members, members.size, members.size)

        val (done, total) = CleaningSchedule.progress(tasks, System.currentTimeMillis())
        view.findViewById<TextView>(R.id.house_cleaning_count).text =
            getString(R.string.house_tasks_done, done, total)
        renderMembers()
    }

    private fun renderMembers() {
        val view = view ?: return
        view.findViewById<View>(R.id.house_members).isVisible = showMembers
        view.findViewById<ImageView>(R.id.house_chevron).rotation = if (showMembers) 180f else 0f

        val rows = view.findViewById<LinearLayout>(R.id.house_member_rows)
        rows.removeAllViews()
        // You come first, then everyone else by name.
        members.sortedWith(compareBy({ it.id != me.id }, { it.name.lowercase() })).forEach { member ->
            rows.addView(memberRow(member, rows))
        }
    }

    private fun memberRow(member: User, parent: LinearLayout): View {
        val row = LayoutInflater.from(requireContext()).inflate(R.layout.item_house_member, parent, false)
        val isMe = member.id == me.id
        row.findViewById<AvatarView>(R.id.member_avatar).bind(member.avatar, member.name)
        row.findViewById<TextView>(R.id.member_name).text =
            if (isMe) getString(R.string.house_you, member.name) else member.name

        val label = MemberStatuses.LABELS[member.status]
        row.findViewById<TextView>(R.id.member_status).apply {
            text = label ?: getString(R.string.house_add_status)
            isVisible = label != null || isMe
            background = context.outlined(STATUSES[member.status]?.second ?: R.color.card, radiusDp = 14f)
            if (isMe) {
                contentDescription = getString(R.string.house_your_status, text)
                setOnClickListener { pickStatus() }
            }
        }
        return row
    }

    private fun pickStatus() {
        requireContext().openSheet(R.layout.sheet_status) { sheet, dialog ->
            val choices = MemberStatuses.IDS.map { id ->
                Choice(id, MemberStatuses.LABELS.getValue(id), STATUSES.getValue(id).first, onColor = STATUSES.getValue(id).second)
            }
            val list = sheet.findViewById<LinearLayout>(R.id.status_choices)
            list.showChoices(choices, 3, { it == me.status }) { id ->
                // Tapping your current status clears it.
                val next = if (id == me.status) "" else id
                launchAction { MemberRepository().setStatus(next) }
                dialog.dismiss()
            }
            // Taller than the shared choice buttons, so the icons have room.
            val gap = list.context.dp(12f)
            list.children.forEach { row ->
                (row as ViewGroup).children.forEach { it.setPadding(0, gap, 0, gap) }
            }
        }
    }

    private fun logOut() {
        AuthRepository().signOut()
        startActivity(
            Intent(requireContext(), LoginActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
    }

    private companion object {
        val STATUSES = mapOf(
            "studying" to (R.drawable.ic_book to R.color.sky),
            "cooking" to (R.drawable.ic_hat to R.color.status_cooking),
            "gaming" to (R.drawable.ic_game to R.color.lavender),
            "jamming" to (R.drawable.ic_music to R.color.status_jamming),
            "sleeping" to (R.drawable.ic_moon to R.color.status_sleeping),
            "out" to (R.drawable.ic_pin to R.color.status_out)
        )
    }
}
