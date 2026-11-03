package com.example.jnckitchen.ui.home

import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.jnckitchen.MainActivity
import com.example.jnckitchen.R
import com.example.jnckitchen.data.AppNotification
import com.example.jnckitchen.data.NotificationRepository
import com.example.jnckitchen.notifications.NotificationFormat
import com.example.jnckitchen.ui.common.goBack
import com.example.jnckitchen.ui.common.launchAction
import com.example.jnckitchen.ui.common.openScreen
import com.example.jnckitchen.ui.common.outlined
import com.example.jnckitchen.ui.common.outlinedCircle
import com.example.jnckitchen.ui.house.EditHouseholdFragment
import kotlinx.coroutines.launch

// The Notifications page: today's and earlier notifications. Tapping one opens its screen.
class NotificationsFragment : Fragment(R.layout.fragment_notifications) {

    private val repository = NotificationRepository()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.notifications_back).setOnClickListener { goBack() }
        view.findViewById<View>(R.id.notifications_mark_all).setOnClickListener {
            launchAction { repository.markAllAsRead() }
        }
        view.findViewById<View>(R.id.notifications_settings).setOnClickListener { openScreen(EditHouseholdFragment()) }

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                repository.observeNotifications().collect { render(it) }
            } catch (e: Exception) {
                render(emptyList())
            }
        }
    }

    private fun render(notifications: List<AppNotification>) {
        val view = view ?: return
        view.findViewById<View>(R.id.notifications_empty).isVisible = notifications.isEmpty()
        view.findViewById<View>(R.id.notifications_mark_all).isVisible = NotificationFormat.unreadCount(notifications) > 0

        val list = view.findViewById<LinearLayout>(R.id.notifications_list)
        list.removeAllViews()
        val now = System.currentTimeMillis()
        val (today, earlier) = NotificationFormat.sections(notifications, now)
        list.addSection(R.string.notifications_today, today, now)
        list.addSection(R.string.notifications_earlier, earlier, now)
    }

    private fun LinearLayout.addSection(title: Int, notifications: List<AppNotification>, now: Long) {
        if (notifications.isEmpty()) return
        val heading = TextView(context, null, 0, R.style.Text_Datou_H2)
        heading.setText(title)
        heading.setPadding(0, if (childCount == 0) 0 else resources.getDimensionPixelSize(R.dimen.space_16), 0, 0)
        addView(heading)
        notifications.forEach { addView(row(it, now)) }
    }

    private fun row(notification: AppNotification, now: Long): View {
        val context = requireContext()
        val row = LayoutInflater.from(context).inflate(R.layout.item_notification, null, false)
        val (icon, color) = STYLES[notification.type] ?: (R.drawable.ic_bell to R.color.blush)
        row.findViewById<ImageView>(R.id.notification_icon).apply {
            setImageResource(icon)
            background = context.outlined(color, radiusDp = 12f)
        }
        row.findViewById<TextView>(R.id.notification_title).apply {
            text = notification.title
            typeface = ResourcesCompat.getFont(context, if (notification.read) R.font.nunito_regular else R.font.nunito_bold)
                ?: Typeface.DEFAULT
        }
        row.findViewById<TextView>(R.id.notification_body).text = notification.body
        row.findViewById<TextView>(R.id.notification_time).text =
            NotificationFormat.timeLabel(notification.createdAt?.toDate()?.time, now)
        row.findViewById<View>(R.id.notification_dot).apply {
            isVisible = !notification.read
            background = context.outlinedCircle(R.color.coral)
        }
        row.contentDescription =
            if (notification.read) notification.title else getString(R.string.notifications_unread, notification.title)

        row.setOnClickListener {
            if (!notification.read) repository.markAsReadInBackground(notification.id)
            val destination = notification.destination.ifEmpty { NotificationFormat.destinationFor(notification.type) }
            (requireActivity() as MainActivity).openDestination(destination)
        }
        return row
    }

    private companion object {
        val STYLES = mapOf(
            "expiry" to (R.drawable.ic_fridge to R.color.peach),
            "cleaning" to (R.drawable.ic_spark to R.color.lavender),
            "nudge" to (R.drawable.ic_bell to R.color.lavender),
            "expense" to (R.drawable.ic_basket to R.color.pistachio),
            "settle" to (R.drawable.ic_basket to R.color.pistachio),
            "chat" to (R.drawable.ic_chat to R.color.sky)
        )
    }
}
