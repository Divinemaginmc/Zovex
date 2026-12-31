package com.divinemaginmc.zovex.ui.components.ui.permission

import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.divinemaginmc.zovex.utils.getComponentActivity

/**
 * Create and remember permission state
 *
 * @param permissions the permission infos
 * @return the PermissionState manager
 *
 * Example:
 * ```
 * val permissionState = rememberPermissionState(
 *     permissions = setOf(
 *         PermissionInfo(
 *             permission = Manifest.permission.CAMERA,
 *             usage = { Text("Camera permission is needed to take photos") },
 *             required = true
 *         ),
 *         PermissionInfo(
 *             permission = Manifest.permission.RECORD_AUDIO,
 *             usage = { Text("Microphone permission is needed to record video") },
 *             required = false
 *         )
 *     )
 * )
 *
 * // Request permissions
 * Button(onClick = { permissionState.requestPermissions() }) {
 *     Text("Request permissions")
 * }
 *
 * // Check permission state
 * if (permissionState.allRequiredPermissionsGranted) {
 *     Text("All required permissions granted")
 * }
 * ```
 */
@Composable
fun rememberPermissionState(
    permissions: Set<PermissionInfo>
): PermissionState {
    val context = LocalContext.current
    // Walk up the ContextWrapper chain to find the ComponentActivity. Inside a ModalBottomSheet
    // (or any dialog) LocalContext is a dialog wrapper, not the activity itself, so a direct cast
    // would throw. getComponentActivity() climbs baseContext until it reaches the activity.
    val activity = context.getComponentActivity()
        ?: throw IllegalStateException("rememberPermissionState must be used within a ComponentActivity")

    // Create the permission-state object
    val permissionState = remember(permissions) {
        PermissionState(permissions, context, activity)
    }

    // Multi-permission request launcher
    val multiplePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        permissionState.handlePermissionResult(results)
    }

    // Single-permission request launcher
    val singlePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        // Infer the last-requested permission (from the current rationale/denied permission)
        val lastRequestedPermission = permissionState.currentRationalePermissions.firstOrNull()?.permission
            ?: permissionState.deniedPermissions.firstOrNull()?.permission

        lastRequestedPermission?.let { permission ->
            permissionState.handleSinglePermissionResult(permission, granted)
        }
    }

    // Set the launchers
    LaunchedEffect(multiplePermissionLauncher, singlePermissionLauncher) {
        permissionState.setPermissionLaunchers(multiplePermissionLauncher, singlePermissionLauncher)
    }

    // Watch lifecycle changes and refresh permission states
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    // Force-refresh permission states when the app returns to the foreground
                     // using refreshPermissionStates to catch permissions changed in Settings
                    permissionState.refreshPermissionStates()
                }

                Lifecycle.Event.ON_RESUME -> {
                    // Refresh once on resume too, keeping states current
                    permissionState.refreshPermissionStates()
                }

                else -> {}
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Update permission states on initialization
    LaunchedEffect(Unit) {
        permissionState.updatePermissionStates()
    }

    return permissionState
}

/**
 * Create and remember a single permission's state
 *
 * @param permission the permission string
 * @param usage explanation of the permission's use
 * @param required whether the permission is required
 * @return the PermissionState manager
 */
@Composable
fun rememberPermissionState(
    permission: String,
    displayName: @Composable () -> Unit,
    usage: @Composable () -> Unit,
    required: Boolean = false
): PermissionState {
    return rememberPermissionState(
        permissions = setOf(
            PermissionInfo(
                permission = permission,
                displayName = displayName,
                usage = usage,
                required = required,
            )
        )
    )
}

@Composable
fun rememberPermissionState(
    info: PermissionInfo
): PermissionState {
    return rememberPermissionState(
        permissions = setOf(info)
    )
}
