package com.example.jnckitchen.ui.home

import android.graphics.Outline
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.jnckitchen.R
import com.example.jnckitchen.cleaning.CleaningSchedule
import com.example.jnckitchen.data.CleaningRepository
import com.example.jnckitchen.data.CleaningTask
import com.example.jnckitchen.data.ExpenseRepository
import com.example.jnckitchen.data.HouseholdRepository
import com.example.jnckitchen.data.Item
import com.example.jnckitchen.data.ItemRepository
import com.example.jnckitchen.data.MemberRepository
import com.example.jnckitchen.data.MemberStatuses
import com.example.jnckitchen.data.NotificationRepository
import com.example.jnckitchen.data.Recipe
import com.example.jnckitchen.data.RecipeRepository
import com.example.jnckitchen.data.User
import com.example.jnckitchen.expenses.ExpenseCalculator
import com.example.jnckitchen.suggestion.RecipeMatcher
import com.example.jnckitchen.ui.common.AvatarView
import com.example.jnckitchen.ui.common.Choice
import com.example.jnckitchen.ui.common.dp
import com.example.jnckitchen.ui.common.launchAction
import com.example.jnckitchen.ui.common.openScreen
import com.example.jnckitchen.ui.common.openSheet
import com.example.jnckitchen.ui.common.outlined
import com.example.jnckitchen.ui.common.showChoices
import com.example.jnckitchen.ui.common.withHousehold
import com.example.jnckitchen.ui.cook.RecipeDetailFragment
import com.example.jnckitchen.ui.cook.recipePhoto
import com.example.jnckitchen.ui.house.CleaningFragment
import com.example.jnckitchen.ui.house.HouseFragment
import com.example.jnckitchen.ui.shop.SplitFragment
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.TimeUnit
import com.example.jnckitchen.MainActivity

// The Home tab: a greeting, food to use up, recipes to cook and this week's money and chores.
class HomeFragment : Fragment(R.layout.fragment_home) {

    private var myId = ""
    private var members = emptyList<User>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val context = requireContext()
        view.findViewById<View>(R.id.home_cleaning_tile).background = context.outlined(R.color.lavender)
        view.findViewById<View>(R.id.home_balance_tile).background = context.outlined(R.color.pistachio)
        view.findViewById<View>(R.id.home_cleaning).setOnClickListener { openScreen(CleaningFragment()) }
        view.findViewById<View>(R.id.home_balance).setOnClickListener { openScreen(SplitFragment()) }
        view.findViewById<View>(R.id.home_see_fridge).setOnClickListener {
            (requireActivity() as MainActivity).selectTab(MainActivity.FRIDGE_TAB)
        }
        view.findViewById<View>(R.id.home_see_cook).setOnClickListener {
            (requireActivity() as MainActivity).selectTab(MainActivity.COOK_TAB)
        }
        view.findViewById<View>(R.id.home_household).apply {
            background = context.outlined(R.color.blush, radiusDp = 16f)
            setOnClickListener { openWhosHome() }
        }
        view.findViewById<View>(R.id.home_avatars).setOnClickListener { openWhosHome() }

        view.findViewById<View>(R.id.home_bell).setOnClickListener { openScreen(NotificationsFragment()) }
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                NotificationRepository().observeUnreadCount().collect { count ->
                    view.findViewById<TextView>(R.id.home_bell_badge).apply {
                        isVisible = count > 0
                        text = if (count > 9) "9+" else count.toString()
                        background = context.outlined(R.color.coral, strokeDp = 2f, radiusDp = 10f)
                    }
                    view.findViewById<View>(R.id.home_bell).contentDescription =
                        getString(R.string.notifications_open, count)
                }
            } catch (e: Exception) {
                // The bell still opens the page without a count.
            }
        }

        withHousehold { user ->
            myId = user.id
            val householdId = user.householdId
            coroutineScope {
                launch {
                    combine(
                        MemberRepository().observeMembers(householdId),
                        ItemRepository().observeItems(householdId),
                        CleaningRepository().observeTasks(householdId),
                        HouseholdRepository().observeHousehold(householdId),
                        RecipeRepository().observeRecipes()
                    ) { members, items, tasks, household, recipes ->
                        render(members, items, tasks, household?.name.orEmpty(), recipes)
                    }.collect {}
                }
                launch {
                    val expenses = ExpenseRepository()
                    combine(expenses.observeExpenses(householdId), expenses.observeSettlements(householdId)) { list, settled ->
                        val balance = ExpenseCalculator.myBalance(ExpenseCalculator.calculateBalances(list, settled), myId)
                        view.findViewById<TextView>(R.id.home_balance_text).text = when {
                            balance.oweCents > 0 -> getString(R.string.home_you_owe, money(balance.owe))
                            balance.owedCents > 0 -> getString(R.string.home_owed, money(balance.owed))
                            else -> getString(R.string.home_settled)
                        }
                    }.collect {}
                }
            }
        }
    }

    private fun render(members: List<User>, items: List<Item>, tasks: List<CleaningTask>, householdName: String, recipes: List<Recipe>) {
        val view = view ?: return
        this.members = members
        val me = members.firstOrNull { it.id == myId }
        view.findViewById<TextView>(R.id.home_greeting).text = getString(greeting(), me?.name.orEmpty())
        view.findViewById<TextView>(R.id.home_household_name).text = householdName
        showAvatars(view.findViewById(R.id.home_avatars), members)

        renderItems(view.findViewById(R.id.home_items), items)
        renderRecipes(view.findViewById(R.id.home_recipes), items, recipes)

        val now = System.currentTimeMillis()
        val left = tasks.count { myId in it.assigneeIds && !CleaningSchedule.isDoneThisWeek(it, now) }
        view.findViewById<TextView>(R.id.home_cleaning_count).text =
            if (left == 0) getString(R.string.home_no_tasks) else getString(R.string.home_your_tasks, left)
    }

    // Up to four overlapping member pictures beside the household name, then "+2" for the rest.
    private fun showAvatars(row: LinearLayout, members: List<User>) {
        row.removeAllViews()
        val size = row.context.dp(32f)
        val sorted = members.sortedWith(compareBy({ it.id != myId }, { it.name.lowercase() }))
        sorted.take(4).forEachIndexed { index, member ->
            val avatar = AvatarView(row.context)
            avatar.bind(member.avatar, member.name)
            row.addView(avatar, LinearLayout.LayoutParams(size, size).apply {
                if (index > 0) marginStart = -row.context.dp(8f)
            })
        }
        if (sorted.size > 4) {
            val more = TextView(row.context, null, 0, R.style.Text_Datou_Sub)
            more.text = "+${sorted.size - 4}"
            row.addView(more, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginStart = row.context.dp(6f)
            })
        }
    }

    // The "Who's home" sheet: everyone's status, and you can change yours here too.
    private fun openWhosHome() {
        requireContext().openSheet(R.layout.sheet_home_who) { sheet, dialog ->
            val list = sheet.findViewById<LinearLayout>(R.id.who_members)
            members.sortedWith(compareBy({ it.id != myId }, { it.name.lowercase() })).forEach { member ->
                val row = LayoutInflater.from(sheet.context).inflate(R.layout.item_house_member, list, false)
                row.setPadding(0, row.paddingTop, 0, row.paddingBottom)
                row.findViewById<AvatarView>(R.id.member_avatar).bind(member.avatar, member.name)
                row.findViewById<TextView>(R.id.member_name).text =
                    if (member.id == myId) getString(R.string.house_you, member.name) else member.name
                val label = MemberStatuses.LABELS[member.status]
                row.findViewById<TextView>(R.id.member_status).apply {
                    text = label.orEmpty()
                    visibility = if (label == null) View.GONE else View.VISIBLE
                    background = context.outlined(HouseFragment.STATUSES[member.status]?.second ?: R.color.card, radiusDp = 14f)
                }
                list.addView(row)
            }

            val mine = members.firstOrNull { it.id == myId }?.status.orEmpty()
            val choices = MemberStatuses.IDS.map { id ->
                Choice(id, MemberStatuses.LABELS.getValue(id), HouseFragment.STATUSES.getValue(id).first,
                    onColor = HouseFragment.STATUSES.getValue(id).second)
            }
            sheet.findViewById<LinearLayout>(R.id.who_status).showChoices(choices, 3, { it == mine }) { id ->
                launchAction { MemberRepository().setStatus(if (id == mine) "" else id) }
                dialog.dismiss()
            }
        }
    }

    // Food that expires within three days, soonest first.
    private fun renderItems(list: LinearLayout, items: List<Item>) {
        list.removeAllViews()
        val soon = items
            .mapNotNull { item -> item.expiryDate?.let { item to daysLeft(it.toDate().time) } }
            .filter { it.second <= 3 }
            .sortedBy { it.second }
            .take(5)
        if (soon.isEmpty()) return list.addEmpty(R.string.home_nothing_soon)

        soon.forEach { (item, days) ->
            val row = LayoutInflater.from(requireContext()).inflate(R.layout.item_home_item, list, false)
            row.findViewById<TextView>(R.id.home_item_name).text = item.name
            row.findViewById<TextView>(R.id.home_item_when).apply {
                text = when {
                    days < 0 -> getString(R.string.home_expired)
                    days == 0L -> getString(R.string.home_today)
                    days == 1L -> getString(R.string.home_tomorrow)
                    else -> getString(R.string.home_in_days, days.toInt())
                }
                background = context.outlined(if (days < 0) R.color.coral else R.color.soon, radiusDp = 14f)
            }
            list.addView(row)
        }
    }

    // The best recipes for what is in the fridge, as cards you swipe sideways (same matching as the Cook tab).
    private fun renderRecipes(list: LinearLayout, items: List<Item>, recipes: List<Recipe>) {
        list.removeAllViews()
        val matches = RecipeMatcher.suggestRecipes(items, recipes, myId).take(6)
        if (matches.isEmpty()) return list.addEmpty(R.string.home_no_recipes)

        matches.forEach { match ->
            val recipe = match.recipe
            val card = LayoutInflater.from(requireContext()).inflate(R.layout.item_home_recipe, list, false)
            card.findViewById<View>(R.id.home_recipe_photo_box).apply {
                // Rounds the photo's top corners to match the card.
                clipToOutline = true
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        val radius = view.context.dp(21f)
                        outline.setRoundRect(0, 0, view.width, view.height + radius, radius.toFloat())
                    }
                }
            }
            val photoId = requireContext().recipePhoto(recipe)
            card.findViewById<ImageView>(R.id.home_recipe_photo).apply {
                if (photoId != 0) setImageResource(photoId) else setImageResource(R.drawable.food_pot)
                scaleType = if (photoId != 0) ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.CENTER_INSIDE
            }
            card.findViewById<TextView>(R.id.home_recipe_name).text = recipe.name

            card.findViewById<TextView>(R.id.home_recipe_info).text =
                getString(R.string.home_ingredients, match.have.size, recipe.ingredients.size)
            // Kept but invisible when nothing is missing, so every card stays the same height.
            val missing = (match.missing + match.notEnough).map { it.name }
            card.findViewById<TextView>(R.id.home_recipe_missing).apply {
                text = getString(R.string.home_missing, missing.joinToString(", "))
                visibility = if (missing.isEmpty()) View.INVISIBLE else View.VISIBLE
            }

            val open = View.OnClickListener { openScreen(RecipeDetailFragment.newInstance(recipe.id)) }
            card.setOnClickListener(open)
            card.findViewById<View>(R.id.home_recipe_cook).setOnClickListener(open)
            list.addView(card)
        }
    }

    private fun LinearLayout.addEmpty(message: Int) {
        val empty = TextView(context, null, 0, R.style.Text_Datou_Body)
        empty.setText(message)
        val pad = context.dp(16f)
        empty.setPadding(pad, pad, pad, pad)
        addView(empty)
    }

    // Shows 24.0 as ¥24 and 25.5 as ¥25.50.
    private fun money(amount: Double): String =
        if (amount % 1.0 == 0.0) "¥${amount.toLong()}" else "¥" + String.format("%.2f", amount)

    // Counts whole days from today, so something expiring tonight is "Today".
    private fun daysLeft(expiry: Long): Long {
        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return Math.floorDiv(expiry - today, TimeUnit.DAYS.toMillis(1))
    }

    private fun greeting(): Int = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> R.string.home_morning
        in 12..17 -> R.string.home_afternoon
        else -> R.string.home_evening
    }
}