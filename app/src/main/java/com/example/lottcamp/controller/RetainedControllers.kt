package com.example.lottcamp.controller

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import kotlinx.coroutines.CoroutineScope

/**
 * Keeps controllers alive for as long as the activity, so their loaded data survives tab changes,
 * role switches and rotation instead of being fetched again.
 */
class RetainedControllers : ViewModel() {
    private val controllers = mutableMapOf<String, Any>()

    /** Returns the controller stored under [key], creating it with [create] the first time. */
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> get(key: String, create: (CoroutineScope) -> T): T =
        controllers.getOrPut(key) { create(viewModelScope) } as T

    /** Forgets every controller, so the next screens create them again and reload their data. */
    fun clear() = controllers.clear()
}

/**
 * Remembers the controller stored under [key] for the whole activity. [create] runs only once,
 * with a scope that outlives the screen, so it is the place to start the first load.
 */
@Composable
fun <T : Any> rememberRetained(key: String, create: (CoroutineScope) -> T): T {
    val activity = LocalActivity.current as ComponentActivity
    return remember(activity, key) {
        ViewModelProvider(activity)[RetainedControllers::class.java].get(key, create)
    }
}

/** Navigates with whichever [NavController] is showing, so retained controllers never keep a stale one. */
class NavRelay {
    internal var navController: NavController? = null

    fun navigate(route: String) { navController?.navigate(route) }
    fun back() { navController?.popBackStack() }
}

/** Retained [NavRelay] under [key] that always points at [navController]. */
@Composable
fun rememberNavRelay(key: String, navController: NavController): NavRelay {
    val relay = rememberRetained(key) { NavRelay() }
    DisposableEffect(relay, navController) {
        relay.navController = navController
        onDispose { relay.navController = null }
    }
    return relay
}
