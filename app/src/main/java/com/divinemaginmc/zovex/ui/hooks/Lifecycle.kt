package com.divinemaginmc.zovex.ui.hooks

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Remembers the current Lifecycle.State of the application's LifecycleOwner
 * (usually the Activity or Fragment hosting the Compose UI).
 *
 * The returned State object will update whenever the lifecycle state changes
 * (e.g., from STARTED to RESUMED).
 *
 * @return A State object holding the current Lifecycle.State.
 */
@Composable
fun rememberAppLifecycleState(): State<Lifecycle.State> {
    // 1. Get the current LifecycleOwner.
    // LocalLifecycleOwner is a CompositionLocal providing the current composition's LifecycleOwner.
    val lifecycleOwner: LifecycleOwner = LocalLifecycleOwner.current
    // 2. Use remember to create a MutableState holding the current lifecycle state.
    // Initialize it with the current lifecycle state.
    val lifecycleState = remember { mutableStateOf(lifecycleOwner.lifecycle.currentState) }
    // 3. Use DisposableEffect to add/remove a LifecycleObserver.
    // DisposableEffect fits side effects that must run and clean up as a Composable enters/leaves composition.
    // The key is lifecycleOwner.lifecycle, so the effect re-runs if the lifecycle object itself changes (rare).
    DisposableEffect(lifecycleOwner.lifecycle) {
        // Create a LifecycleEventObserver.
        // onStateChanged fires for any lifecycle event.
        val observer = LifecycleEventObserver { _, _ ->
            // After an event, update lifecycleState to the current lifecycle state.
            // That recomposes Composables reading lifecycleState.
            lifecycleState.value = lifecycleOwner.lifecycle.currentState
        }
        // Register the observer with the lifecycle.
        lifecycleOwner.lifecycle.addObserver(observer)
        // onDispose runs when the Composable leaves composition, cleaning up resources.
        onDispose {
            // Remove the observer to avoid a leak.
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    // 4. Return the State holding the lifecycle state.
    return lifecycleState
}
