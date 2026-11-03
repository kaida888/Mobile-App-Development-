package com.example.jnckitchen.ui.common

import android.content.Context
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import androidx.core.view.doOnLayout
import androidx.core.view.updateLayoutParams
import com.example.jnckitchen.R
import java.util.Locale

// This writes money like the prototype. (96.0 -> "¥96", 12.5 -> "¥12.50")
fun money(amount: Double): String =
    if (Math.round(amount * 100) % 100 == 0L) "¥${Math.round(amount)}"
    else String.format(Locale.US, "¥%.2f", amount)

private fun People.choices() = all.map {
    Choice(it.id, it.name, avatarName = it.name, avatarColor = color(it.id), onColor = R.color.butter)
}

// The choice buttons for "Who's joining?". Everyone in the household can be picked.
fun LinearLayout.showJoiners(people: People, joining: MutableSet<String>, onChange: () -> Unit = {}) {
    showChoices(people.choices(), 3, { it in joining }) {
        if (!joining.remove(it)) joining.add(it)
        onChange()
    }
}

// The choice buttons for "Paid by". Only one person can be picked.
fun LinearLayout.showPayer(people: People, payer: () -> String, onPick: (String) -> Unit) {
    showChoices(people.choices(), 3, { it == payer() }, onPick)
}

// This is the small "Paid by" and "Who's joining?" sheet. It never goes past half the screen.
// (a long member list scrolls inside it)
fun Context.openJoinersSheet(
    people: People,
    startJoiners: Collection<String>,
    startPayer: String,
    buttonText: Int,
    onDone: (joiners: List<String>, payer: String) -> Unit
) {
    val joining = startJoiners.toMutableSet()
    var payer = startPayer
    openSheet(R.layout.sheet_choose_joiners) { sheet, dialog ->
        val error = sheet.findViewById<View>(R.id.joiners_error)
        sheet.doOnLayout {
            val extra = sheet.height - resources.displayMetrics.heightPixels / 2
            if (extra > 0) {
                val lists = sheet.findViewById<View>(R.id.joiners_scroll)
                lists.updateLayoutParams { height = lists.height - extra }
            }
        }
        sheet.findViewById<LinearLayout>(R.id.joiners_paid_by).showPayer(people, { payer }) { payer = it }
        sheet.findViewById<LinearLayout>(R.id.joiners_members).showJoiners(people, joining) { error.visibility = View.GONE }
        sheet.findViewById<Button>(R.id.joiners_add).apply {
            setText(buttonText)
            setOnClickListener {
                if (joining.isEmpty()) {
                    error.visibility = View.VISIBLE
                } else {
                    dialog.dismiss()
                    onDone(joining.toList(), payer)
                }
            }
        }
    }
}
