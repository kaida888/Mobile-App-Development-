package com.example.jnckitchen.ui.common

import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.jnckitchen.R
import com.example.jnckitchen.data.AuthRepository
import com.example.jnckitchen.data.User
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// A screen with this hides the tab bar. (like Add item)
interface FullScreen

// This opens a screen on top of the current one.
fun Fragment.openScreen(next: Fragment) {
    parentFragmentManager.beginTransaction()
        .replace(R.id.main_container, next)
        .addToBackStack(null)
        .commit()
}

fun Fragment.goBack() {
    parentFragmentManager.popBackStack()
}

fun Fragment.showGenericError() {
    context?.let { Toast.makeText(it, R.string.error_generic, Toast.LENGTH_SHORT).show() }
}

// This runs a save or delete, and shows a message if it fails.
fun Fragment.launchAction(action: suspend () -> Unit) {
    viewLifecycleOwner.lifecycleScope.launch {
        try {
            action()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            showGenericError()
        }
    }
}

// This gets the signed-in user, then starts the screen.
// TODO: send people without a household to Household setup once that screen is built.
fun Fragment.withHousehold(onReady: suspend (User) -> Unit) {
    launchAction {
        val user = AuthRepository().getCurrentUser()
        if (user == null || user.householdId.isEmpty()) {
            parentFragmentManager.beginTransaction()
                .replace(R.id.main_container, PlaceholderFragment.newInstance(getString(R.string.no_household)))
                .commit()
        } else {
            onReady(user)
        }
    }
}
