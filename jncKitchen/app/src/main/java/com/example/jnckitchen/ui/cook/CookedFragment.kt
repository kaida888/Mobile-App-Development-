package com.example.jnckitchen.ui.cook

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.jnckitchen.R
import com.example.jnckitchen.data.ItemRepository
import com.example.jnckitchen.ui.common.dp
import com.example.jnckitchen.ui.common.goBack
import com.example.jnckitchen.ui.common.launchAction
import com.example.jnckitchen.ui.common.outlined

// This is the success screen after "I cooked this!". (screen 9e)
class CookedFragment : Fragment(R.layout.fragment_cooked) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val originals = LastCooked.originals
        val count = originals.size
        view.findViewById<TextView>(R.id.cooked_removed).text =
            resources.getQuantityString(R.plurals.cook_removed, count, count)

        val chips = view.findViewById<ViewGroup>(R.id.cooked_items)
        originals.forEach { item ->
            chips.addView(TextView(requireContext(), null, 0, R.style.Text_Datou_Badge).apply {
                text = item.name
                minHeight = context.dp(32f)
                background = context.outlined(R.color.card)
            })
        }

        view.findViewById<View>(R.id.cooked_back).setOnClickListener { goBack() }
        view.findViewById<View>(R.id.cooked_undo).apply {
            visibility = if (originals.isEmpty()) View.GONE else View.VISIBLE
            setOnClickListener {
                isEnabled = false
                val repository = ItemRepository()
                launchAction {
                    try {
                        originals.forEach { repository.restoreItem(LastCooked.householdId, it) }
                        LastCooked.originals = emptyList()
                        goBack()
                    } finally {
                        isEnabled = true
                    }
                }
            }
        }
    }
}
