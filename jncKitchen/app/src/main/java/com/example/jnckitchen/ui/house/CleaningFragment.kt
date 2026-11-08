package com.example.jnckitchen.ui.house

import android.graphics.Paint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.example.jnckitchen.R
import com.example.jnckitchen.cleaning.CleaningSchedule
import com.example.jnckitchen.data.CleaningRepository
import com.example.jnckitchen.data.CleaningTask
import com.example.jnckitchen.data.MemberRepository
import com.example.jnckitchen.data.User
import com.example.jnckitchen.ui.common.AvatarView
import com.example.jnckitchen.ui.common.dp
import com.example.jnckitchen.ui.common.goBack
import com.example.jnckitchen.ui.common.launchAction
import com.example.jnckitchen.ui.common.openSheet
import com.example.jnckitchen.ui.common.outlined
import com.example.jnckitchen.ui.common.withHousehold
import kotlinx.coroutines.flow.combine
import kotlin.random.Random

// The Cleaning Duty screen: this week's kitchen tasks and who is doing them.
class CleaningFragment : Fragment(R.layout.fragment_cleaning) {

    private val repository = CleaningRepository()
    private var householdId = ""
    private var myId = ""
    private var members = emptyList<User>()
    private var tasks = emptyList<CleaningTask>()
    private var refreshManage: (() -> Unit)? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.cleaning_back).setOnClickListener { goBack() }
        view.findViewById<View>(R.id.cleaning_manage).setOnClickListener { openManage() }

        withHousehold { user ->
            householdId = user.householdId
            myId = user.id
            combine(
                MemberRepository().observeMembers(householdId),
                repository.observeTasks(householdId)
            ) { people, latest ->
                members = people
                tasks = latest
                render()
                refreshManage?.invoke()
            }.collect {}
        }
    }

    private fun render() {
        val view = view ?: return
        val (done, total) = CleaningSchedule.progress(tasks, System.currentTimeMillis())
        view.findViewById<TextView>(R.id.cleaning_hero_title).setText(
            if (total > 0 && done == total) R.string.cleaning_all_done else R.string.cleaning_this_week
        )
        view.findViewById<TextView>(R.id.cleaning_hero_count).text = getString(R.string.house_tasks_done, done, total)
        renderProgress(view.findViewById(R.id.cleaning_progress), done, total)

        view.findViewById<View>(R.id.cleaning_empty).isVisible = tasks.isEmpty()
        val list = view.findViewById<LinearLayout>(R.id.cleaning_list)
        list.removeAllViews()
        tasks.forEach { list.addView(taskRow(it, list)) }
    }

    private fun renderProgress(bar: LinearLayout, done: Int, total: Int) {
        bar.removeAllViews()
        repeat(maxOf(total, 1)) { index ->
            val piece = View(bar.context)
            piece.background = bar.context.outlined(if (index < done) R.color.butter else R.color.card, strokeDp = 2f, radiusDp = 4f)
            bar.addView(piece, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                if (index > 0) marginStart = bar.context.dp(4f)
            })
        }
    }

    private fun taskRow(task: CleaningTask, parent: LinearLayout): View {
        val context = requireContext()
        val row = LayoutInflater.from(context).inflate(R.layout.item_cleaning_task, parent, false)
        val done = CleaningSchedule.isDoneThisWeek(task, System.currentTimeMillis())

        row.findViewById<ImageView>(R.id.task_box).apply {
            background = context.outlined(if (done) R.color.blush else R.color.card, radiusDp = 8f)
            setImageResource(if (done) R.drawable.ic_check else 0)
        }
        row.findViewById<TextView>(R.id.task_name).apply {
            text = task.name
            setTextColor(ContextCompat.getColor(context, if (done) R.color.cocoa_mid else R.color.cocoa))
            paintFlags = if (done) paintFlags or Paint.STRIKE_THRU_TEXT_FLAG else paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
        }
        row.findViewById<View>(R.id.task_tick).setOnClickListener {
            val (doneNow, total) = CleaningSchedule.progress(tasks, System.currentTimeMillis())
            // Ticking the last open task makes confetti.
            if (!done && doneNow == total - 1) confetti()
            launchAction { repository.setDone(householdId, task.id, !done) }
        }

        row.findViewById<LinearLayout>(R.id.task_who_icons).showAssignees(task)
        row.findViewById<View>(R.id.task_who).apply {
            contentDescription = assignees(task)
            setOnClickListener { openWho(task) }
        }
        return row
    }

    // Shows up to three people as overlapping pictures, or a person icon if nobody picked the task.
    private fun LinearLayout.showAssignees(task: CleaningTask) {
        removeAllViews()
        if (task.assigneeIds.isEmpty()) {
            val icon = ImageView(context)
            icon.setImageResource(R.drawable.ic_person)
            addView(icon, LinearLayout.LayoutParams(context.dp(24f), context.dp(24f)))
            return
        }
        task.assigneeIds.take(3).forEachIndexed { index, id ->
            val member = members.firstOrNull { it.id == id }
            val avatar = AvatarView(context)
            avatar.bind(member?.avatar.orEmpty(), member?.name ?: "?")
            addView(avatar, LinearLayout.LayoutParams(context.dp(32f), context.dp(32f)).apply {
                if (index > 0) marginStart = -context.dp(10f)
            })
        }
    }

    // A short burst of coloured pieces falling over the screen.
    private fun confetti() {
        val root = requireActivity().findViewById<ViewGroup>(android.R.id.content)
        val colors = listOf(R.color.butter, R.color.pistachio, R.color.sky, R.color.blush, R.color.lavender)
        val width = root.width.coerceAtLeast(1)
        repeat(28) { index ->
            val piece = View(requireContext())
            piece.background = requireContext().outlined(colors[index % colors.size], strokeDp = 1.5f, radiusDp = 3f)
            val size = requireContext().dp(10f + Random.nextInt(6))
            root.addView(piece, FrameLayout.LayoutParams(size, (size * 1.4f).toInt()))
            piece.x = Random.nextInt(width).toFloat()
            piece.y = -size * 2f
            piece.rotation = Random.nextInt(360).toFloat()
            piece.animate()
                .translationY(root.height + size * 2f)
                .rotationBy(360f + Random.nextInt(360))
                .setStartDelay(Random.nextLong(250))
                .setDuration(1400L + Random.nextLong(600))
                .withEndAction { root.removeView(piece) }
                .start()
        }
    }

    private fun assignees(task: CleaningTask) =
        if (task.assigneeIds.isEmpty()) getString(R.string.cleaning_unassigned)
        else CleaningSchedule.assigneeLabel(task, members.associate { it.id to it.name })

    private fun displayName(member: User) =
        if (member.id == myId) getString(R.string.house_you, member.name) else member.name

    // Several people can share a task, so this works like tick boxes.
    private fun openWho(task: CleaningTask) {
        requireContext().openSheet(R.layout.sheet_cleaning_who) { sheet, dialog ->
            sheet.findViewById<TextView>(R.id.who_task).text = task.name
            val picked = task.assigneeIds.toMutableSet()
            sheet.findViewById<LinearLayout>(R.id.who_list).showMembers(picked) { id, assigned ->
                launchAction { repository.setAssigned(householdId, task.id, id, assigned) }
            }
            sheet.findViewById<View>(R.id.who_done).setOnClickListener { dialog.dismiss() }
        }
    }

    // This fills a list with tick-box rows, one for each member, and keeps picked up to date.
    private fun LinearLayout.showMembers(picked: MutableSet<String>, onToggle: (String, Boolean) -> Unit = { _, _ -> }) {
        removeAllViews()
        members.sortedWith(compareBy({ it.id != myId }, { it.name.lowercase() })).forEach { member ->
            val row = LayoutInflater.from(context).inflate(R.layout.item_cleaning_member, this, false)
            val on = member.id in picked
            row.background = context.outlined(R.color.card)
            row.findViewById<AvatarView>(R.id.member_avatar).bind(member.avatar, member.name)
            row.findViewById<TextView>(R.id.member_name).text = displayName(member)
            row.findViewById<ImageView>(R.id.member_box).apply {
                background = context.outlined(if (on) R.color.blush else R.color.card, radiusDp = 8f)
                setImageResource(if (on) R.drawable.ic_check else 0)
            }
            row.setOnClickListener {
                if (on) picked.remove(member.id) else picked.add(member.id)
                onToggle(member.id, !on)
                showMembers(picked, onToggle)
            }
            addView(row)
        }
    }

    private fun openManage() {
        requireContext().openSheet(R.layout.sheet_cleaning_manage) { sheet, dialog ->
            var deleted: CleaningTask? = null
            val undoBar = sheet.findViewById<View>(R.id.manage_undo_bar)
            undoBar.background = sheet.context.outlined(R.color.blush, radiusDp = 16f)

            fun refresh() {
                undoBar.isVisible = deleted != null
                deleted?.let {
                    sheet.findViewById<TextView>(R.id.manage_undo_text).text = getString(R.string.cleaning_deleted, it.name)
                }
                sheet.findViewById<View>(R.id.manage_empty).isVisible = tasks.isEmpty()
                val list = sheet.findViewById<LinearLayout>(R.id.manage_list)
                list.removeAllViews()
                tasks.forEach { task ->
                    val row = LayoutInflater.from(sheet.context).inflate(R.layout.item_cleaning_manage, list, false)
                    row.background = sheet.context.outlined(R.color.card, strokeDp = 3f)
                    row.findViewById<TextView>(R.id.manage_name).text = task.name
                    row.findViewById<TextView>(R.id.manage_who).text = assignees(task)
                    row.findViewById<ImageButton>(R.id.manage_delete).apply {
                        contentDescription = getString(R.string.cleaning_delete_task, task.name)
                        setOnClickListener {
                            deleted = task
                            launchAction { repository.deleteTask(householdId, task.id) }
                            refresh()
                        }
                    }
                    list.addView(row)
                }
            }

            sheet.findViewById<View>(R.id.manage_undo).setOnClickListener {
                deleted?.let { task -> launchAction { repository.restoreTask(householdId, task) } }
                deleted = null
                refresh()
            }
            sheet.findViewById<View>(R.id.manage_add).setOnClickListener { openAdd() }
            sheet.findViewById<View>(R.id.manage_done).setOnClickListener { dialog.dismiss() }
            dialog.setOnDismissListener { refreshManage = null }

            refreshManage = ::refresh
            refresh()
        }
    }

    private fun openAdd() {
        requireContext().openSheet(R.layout.sheet_cleaning_add) { sheet, dialog ->
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            val name = sheet.findViewById<EditText>(R.id.add_task_name)
            val error = sheet.findViewById<TextView>(R.id.add_task_error)
            val save = sheet.findViewById<View>(R.id.add_task_save)

            val picked = mutableSetOf(myId)
            sheet.findViewById<LinearLayout>(R.id.add_task_who).showMembers(picked)

            save.setOnClickListener {
                val text = CleaningSchedule.cleanName(name.text.toString())
                error.isVisible = text == null
                if (text == null) {
                    error.setText(R.string.cleaning_error_name)
                    return@setOnClickListener
                }
                save.isEnabled = false
                launchAction {
                    try {
                        repository.addTask(householdId, text, picked.toList())
                        dialog.dismiss()
                    } finally {
                        save.isEnabled = true
                    }
                }
            }
        }
    }
}
