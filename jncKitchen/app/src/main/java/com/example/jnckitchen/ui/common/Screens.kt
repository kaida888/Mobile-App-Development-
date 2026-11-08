package com.example.jnckitchen.ui.common

import android.content.Intent
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.jnckitchen.R
import com.example.jnckitchen.data.AuthRepository
import com.example.jnckitchen.data.User
import com.example.jnckitchen.ui.household.HouseholdSetupActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// screens with this hide the tab bar, like Add item
interface FullScreen

// opens a screen on top of the current one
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

// runs a save or delete, and shows a message if it fails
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

// gets the signed in user, then starts the screen
// people without a household go to household setup
fun Fragment.withHousehold(onReady: suspend (User) -> Unit) {
    launchAction {
        val user = AuthRepository().getCurrentUser()
        val activity = requireActivity()
        if (user != null && user.householdId.isEmpty()) {
            if (!activity.isFinishing) {
                activity.startActivity(Intent(activity, HouseholdSetupActivity::class.java))
                activity.finish()
            }
        } else if (user == null) {
            // can't tell right now, so don't send them to setup by mistake
            parentFragmentManager.beginTransaction()
                .replace(R.id.main_container, PlaceholderFragment.newInstance(getString(R.string.no_household)))
                .commit()
        } else {
            onReady(user)
        }
    }
}
