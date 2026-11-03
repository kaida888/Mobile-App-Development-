package com.example.jnckitchen.ui.house

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.example.jnckitchen.R
import com.example.jnckitchen.data.ChatRepository
import com.example.jnckitchen.data.HouseholdRepository
import com.example.jnckitchen.data.MemberRepository
import com.example.jnckitchen.data.Message
import com.example.jnckitchen.ui.common.People
import com.example.jnckitchen.ui.common.dp
import com.example.jnckitchen.ui.common.goBack
import com.example.jnckitchen.ui.common.launchAction
import com.example.jnckitchen.ui.common.outlined
import com.example.jnckitchen.ui.common.withHousehold
import kotlinx.coroutines.flow.combine

// The household group chat.
class ChatFragment : Fragment(R.layout.fragment_chat) {

    private var householdId = ""
    private var myId = ""

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val input = view.findViewById<EditText>(R.id.chat_input)
        view.findViewById<View>(R.id.chat_back).setOnClickListener { goBack() }
        view.findViewById<View>(R.id.chat_send).setOnClickListener { send(input.text.toString()) { input.setText("") } }
        input.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEND) send(input.text.toString()) { input.setText("") }
            action == EditorInfo.IME_ACTION_SEND
        }
        showQuickMessages(view.findViewById(R.id.chat_quick))

        withHousehold { user ->
            householdId = user.householdId
            myId = user.id
            combine(
                ChatRepository().observeMessages(householdId),
                MemberRepository().observeMembers(householdId),
                HouseholdRepository().observeHousehold(householdId)
            ) { messages, members, household ->
                view.findViewById<TextView>(R.id.chat_title).text = household?.name.orEmpty()
                view.findViewById<TextView>(R.id.chat_count).text =
                    resources.getQuantityString(R.plurals.house_members, members.size, members.size)
                input.hint = getString(R.string.chat_hint, household?.name.orEmpty())
                render(messages.sortedBy { it.sentAt?.seconds ?: Long.MAX_VALUE }, People(members))
            }.collect {}
        }
    }

    private fun render(messages: List<Message>, people: People) {
        val view = view ?: return
        view.findViewById<View>(R.id.chat_empty).isVisible = messages.isEmpty()
        val list = view.findViewById<LinearLayout>(R.id.chat_messages)
        list.removeAllViews()
        messages.forEach { message ->
            val row = LayoutInflater.from(requireContext()).inflate(R.layout.item_chat_message, list, false) as LinearLayout
            val mine = message.senderId == myId
            row.gravity = if (mine) Gravity.END else Gravity.START
            row.findViewById<TextView>(R.id.message_who).text =
                if (mine) getString(R.string.chat_you) else people.name(message.senderId) ?: message.senderName
            row.findViewById<TextView>(R.id.message_text).apply {
                text = message.text
                background = context.outlined(people.color(message.senderId), radiusDp = 16f)
            }
            list.addView(row)
        }
        val scroll = view.findViewById<ScrollView>(R.id.chat_scroll)
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun showQuickMessages(row: LinearLayout) {
        resources.getStringArray(R.array.chat_quick).forEachIndexed { index, text ->
            val chip = TextView(requireContext(), null, 0, R.style.Text_Datou_Label).apply {
                this.text = text
                background = context.outlined(R.color.card, radiusDp = 16f)
                setPadding(context.dp(12f), context.dp(8f), context.dp(12f), context.dp(10f))
                setOnClickListener { send(text) {} }
            }
            row.addView(chip, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                if (index > 0) marginStart = requireContext().dp(8f)
            })
        }
    }

    private fun send(text: String, onSent: () -> Unit) {
        if (text.isBlank() || householdId.isEmpty()) return
        launchAction {
            ChatRepository().sendMessage(householdId, text.trim())
            onSent()
        }
    }
}