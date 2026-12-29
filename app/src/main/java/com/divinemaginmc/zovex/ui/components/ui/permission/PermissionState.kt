package com.divinemaginmc.zovex.ui.components.ui.permission

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat

/**
 * Permission state manager
 */
@Stable
class PermissionState internal constructor(
    private val permissions: Set<PermissionInfo>,
    private val context: Context,
    private val activity: ComponentActivity
) {
    // permission-state map
    private val _permissionStates = mutableStateMapOf<String, PermissionStatus>()
    val permissionStates: Map<String, PermissionStatus> = _permissionStates

    // whether the rationale dialog is showing
    var showRationaleDialog by mutableStateOf(false)
        private set

    // the permission currently needing a rationale
    var currentRationalePermissions by mutableStateOf<List<PermissionInfo>>(emptyList())
        private set

    // permissions request launcher
    private var permissionLauncher: ActivityResultLauncher<Array<String>>? = null

    // single-permission request launcher
    private var singlePermissionLauncher: ActivityResultLauncher<String>? = null

    init {
        // Initialize permission states
        updatePermissionStates()
    }

    /**
     * Set the permissions request launcher
     */
    internal fun setPermissionLaunchers(
        multiplePermissionLauncher: ActivityResultLauncher<Array<String>>,
        singlePermissionLauncher: ActivityResultLauncher<String>
    ) {
        this.permissionLauncher = multiplePermissionLauncher
        this.singlePermissionLauncher = singlePermissionLauncher
    }

    /**
     * Refresh every permission state
     */
    fun updatePermissionStates() {
        permissions.forEach { permissionInfo ->
            val oldStatus = _permissionStates[permissionInfo.permission]
            val newStatus = getPermissionStatus(permissionInfo.permission, oldStatus)
            _permissionStates[permissionInfo.permission] = newStatus
        }
    }

    /**
     * Get one permission's state
     */
    private fun getPermissionStatus(permission: String, oldStatus: PermissionStatus? = null): PermissionStatus {
        return when {
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED -> {
                PermissionStatus.Granted
            }
            activity.shouldShowRequestPermissionRationale(permission) -> {
                PermissionStatus.Denied
            }
            // Previously denied (incl. permanently) and now no rationale shows + not granted -> permanently denied
            (oldStatus == PermissionStatus.Denied || oldStatus == PermissionStatus.DeniedPermanently) -> {
                PermissionStatus.DeniedPermanently
            }
            else -> {
                PermissionStatus.NotRequested
            }
        }
    }

    /**
     * Whether every permission is granted
     */
    val allPermissionsGranted: Boolean
        get() = permissions.all { permissionStates[it.permission] == PermissionStatus.Granted }

    /**
     * Whether every required permission is granted
     */
    val allRequiredPermissionsGranted: Boolean
        get() = permissions.filter { it.required }.all { permissionStates[it.permission] == PermissionStatus.Granted }

    /**
     * Collect the ungranted permissions
     */
    val deniedPermissions: List<PermissionInfo>
        get() = permissions.filter { permissionStates[it.permission] != PermissionStatus.Granted }

    /**
     * Collect permissions needing a rationale (permanently denied included)
     */
    private val permissionsNeedRationale: List<PermissionInfo>
        get() = permissions.filter {
            val status = permissionStates[it.permission]
            status == PermissionStatus.Denied && activity.shouldShowRequestPermissionRationale(it.permission) ||
            status == PermissionStatus.DeniedPermanently
        }

    /**
     * Collect the permanently denied permissions
     */
    val permanentlyDeniedPermissions: List<PermissionInfo>
        get() = permissions.filter { permissionStates[it.permission] == PermissionStatus.DeniedPermanently }

    /**
     * Request all ungranted permissions
     */
    fun requestPermissions() {
        val deniedPerms = deniedPermissions
        if (deniedPerms.isEmpty()) return

        val rationalePerms = permissionsNeedRationale
        if (rationalePerms.isNotEmpty()) {
            // Show the rationale dialog
            currentRationalePermissions = rationalePerms
            showRationaleDialog = true
        } else {
            // Request directly
            launchPermissionRequest(deniedPerms)
        }
    }

    /**
     * Request a specific permission
     */
    fun requestPermission(permission: String) {
        val permissionInfo = permissions.find { it.permission == permission } ?: return
        val status = permissionStates[permission] ?: return

        if (status == PermissionStatus.Granted) return

        when (status) {
            PermissionStatus.Denied -> {
                if (activity.shouldShowRequestPermissionRationale(permission)) {
                    // Show the rationale dialog
                    currentRationalePermissions = listOf(permissionInfo)
                    showRationaleDialog = true
                } else {
                    // Request directly
                    singlePermissionLauncher?.launch(permission)
                }
            }
            PermissionStatus.DeniedPermanently -> {
                // Permanently denied: show the rationale and route to Settings
                currentRationalePermissions = listOf(permissionInfo)
                showRationaleDialog = true
            }
            else -> {
                // NotRequested: request directly
                singlePermissionLauncher?.launch(permission)
            }
        }
    }

    /**
     * Continue the request from the rationale dialog
     */
    fun proceedFromRationale() {
        showRationaleDialog = false

        // Check for permanently denied permissions
        val permanentlyDenied = currentRationalePermissions.filter {
            permissionStates[it.permission] == PermissionStatus.DeniedPermanently
        }

        if (permanentlyDenied.isNotEmpty()) {
            // Any permanently denied -> go straight to Settings
            openAppSettings()
        } else {
            // None permanently denied -> request normally
            launchPermissionRequest(currentRationalePermissions)
        }

        currentRationalePermissions = emptyList()
    }

    /**
     * Cancel the permission request
     */
    fun cancelPermissionRequest() {
        showRationaleDialog = false
        currentRationalePermissions = emptyList()
    }

    /**
     * Launch the permission request
     */
    private fun launchPermissionRequest(permissionInfos: List<PermissionInfo>) {
        val permissionsToRequest = permissionInfos.map { it.permission }.toTypedArray()
        if (permissionsToRequest.size == 1) {
            singlePermissionLauncher?.launch(permissionsToRequest[0])
        } else {
            permissionLauncher?.launch(permissionsToRequest)
        }
    }

    /**
     * Open the app's Settings page
     */
    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        activity.startActivity(intent)
    }

    /**
     * Force-refresh permission states (used when returning to the foreground)
     * Re-checks every permission, especially ones the user may have changed in Settings
     */
    fun refreshPermissionStates() {
        permissions.forEach { permissionInfo ->
            val currentSystemStatus = ContextCompat.checkSelfPermission(context, permissionInfo.permission)
            val oldStatus = _permissionStates[permissionInfo.permission]

            val newStatus = when {
                // system reports granted
                currentSystemStatus == PackageManager.PERMISSION_GRANTED -> {
                    PermissionStatus.Granted
                }
                // system reports denied but a rationale can show
                activity.shouldShowRequestPermissionRationale(permissionInfo.permission) -> {
                    PermissionStatus.Denied
                }
                // system reports denied and no rationale can show
                else -> {
                    // previously NotRequested -> stay NotRequested
                    // any previous state -> treat as permanently denied
                    if (oldStatus == PermissionStatus.NotRequested || oldStatus == null) {
                        PermissionStatus.NotRequested
                    } else {
                        PermissionStatus.DeniedPermanently
                    }
                }
            }

            _permissionStates[permissionInfo.permission] = newStatus
        }
    }

    /**
     * Handle the permissions request result
     */
    internal fun handlePermissionResult(results: Map<String, Boolean>) {
        results.forEach { (permission, granted) ->
            _permissionStates[permission] = if (granted) {
                PermissionStatus.Granted
            } else {
                if (activity.shouldShowRequestPermissionRationale(permission)) {
                    PermissionStatus.Denied
                } else {
                    PermissionStatus.DeniedPermanently
                }
            }
        }
    }

    /**
     * Handle a single permission request result
     */
    internal fun handleSinglePermissionResult(permission: String, granted: Boolean) {
        handlePermissionResult(mapOf(permission to granted))
    }

    /**
     * Get the permission result
     */
    fun getPermissionResults(): MultiplePermissionResult {
        val results = permissions.associate { permissionInfo ->
            val status = permissionStates[permissionInfo.permission] ?: PermissionStatus.NotRequested
            permissionInfo.permission to PermissionResult(
                permission = permissionInfo.permission,
                status = status
            )
        }

        return MultiplePermissionResult(
            results = results,
            allRequiredGranted = permissions.filter { it.required }
                .all { permissionStates[it.permission] == PermissionStatus.Granted }
        )
    }
}
