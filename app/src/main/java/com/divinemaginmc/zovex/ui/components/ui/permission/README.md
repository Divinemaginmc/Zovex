# Permission Management Library Guide

A complete Android runtime permission request library with automatic permission-rationale dialogs.

## Key Features

- 🎯 **Declarative API**: Compose-style declarative permission management
- 🔄 **State management**: Automatically tracks permission state changes
- 💬 **Smart dialogs**: Automatically shows permission rationale dialogs
- 🎨 **Material Design 3**: Follows the latest design guidelines
- 🔧 **Flexible configuration**: Supports required/optional permission grouping
- 🔄 **Lifecycle awareness**: Permission states auto-refresh when the app returns to the foreground
- ⚡ **Permanent-denial handling**: Intelligently handles permanently denied permissions and guides the user to Settings

## Basic Usage

### 1. Single permission

```kotlin
@Composable
fun CameraScreen() {
    val cameraPermission = rememberPermissionState(
        permission = Manifest.permission.CAMERA,
        usage = { 
            Text(
                text = "The camera permission is needed to take photos and record video",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        required = true
    )
    
    PermissionManager(permissionState = cameraPermission) {
        PermissionCheck(
            permissionState = cameraPermission,
            onGranted = {
                // Permission granted: show the camera UI
                CameraContent()
            },
            onDenied = { state ->
                // Permission denied: show custom content
                Button(onClick = { state.requestPermissions() }) {
                    Text("Request camera permission")
                }
            }
        )
    }
}
```

### 2. Multiple permissions

```kotlin
@Composable
fun MediaScreen() {
    val mediaPermissions = rememberPermissionState(
        permissions = setOf(
            PermissionInfo(
                permission = Manifest.permission.CAMERA,
                usage = { 
                    Text("The camera permission is needed to take photos")
                },
                required = true
            ),
            PermissionInfo(
                permission = Manifest.permission.RECORD_AUDIO,
                usage = { 
                    Text("The microphone permission is needed to record video")
                },
                required = false
            ),
            PermissionInfo(
                permission = Manifest.permission.READ_EXTERNAL_STORAGE,
                usage = { 
                    Text("The storage permission is needed to save media files")
                },
                required = true
            )
        )
    )
    
    PermissionManager(permissionState = mediaPermissions) {
        when {
            mediaPermissions.allRequiredPermissionsGranted -> {
                // All required permissions granted
                MediaContent(hasAudioPermission = mediaPermissions.permissionStates[Manifest.permission.RECORD_AUDIO] == PermissionStatus.Granted)
            }
            else -> {
                // Show the permission request UI
                Column {
                    Text("Permissions are needed to continue")
                    Button(onClick = { mediaPermissions.requestPermissions() }) {
                        Text("Request permissions")
                    }
                }
            }
        }
    }
}
```

### 3. Permission state checks

```kotlin
@Composable
fun PermissionStatusExample() {
    val permissionState = rememberPermissionState(...)
    
    // Check all permissions
    if (permissionState.allPermissionsGranted) {
        Text("All permissions granted")
    }
    
    // Check required permissions
    if (permissionState.allRequiredPermissionsGranted) {
        Text("Required permissions granted")
    }
    
    // Check a single permission
    when (permissionState.permissionStates[Manifest.permission.CAMERA]) {
        PermissionStatus.Granted -> Text("Camera permission granted")
        PermissionStatus.Denied -> Text("Camera permission denied")
        PermissionStatus.DeniedPermanently -> Text("Camera permission permanently denied")
        PermissionStatus.NotRequested -> Text("Camera permission not requested")
        null -> Text("Permission state unknown")
    }
}
```

### 4. Manual permission management

```kotlin
@Composable
fun ManualPermissionExample() {
    val permissionState = rememberPermissionState(...)
    
    Column {
        Button(onClick = { 
            // Request all permissions
            permissionState.requestPermissions() 
        }) {
            Text("Request all permissions")
        }
        
        Button(onClick = { 
            // Request a specific permission
            permissionState.requestPermission(Manifest.permission.CAMERA) 
        }) {
            Text("Request camera permission")
        }
        
        Button(onClick = { 
            // Jump to app settings
            permissionState.openAppSettings() 
        }) {
            Text("Open settings")
        }
        
        Button(onClick = { 
            // Update permission states
            permissionState.updatePermissionStates() 
        }) {
            Text("Refresh permission states")
        }
    }
}
```

## API Reference

### PermissionInfo

```kotlin
data class PermissionInfo(
    val permission: String,        // Android permission string
    val usage: @Composable () -> Unit,  // Permission usage explanation
    val required: Boolean = false  // Whether this permission is required
)
```

### PermissionState

Key properties:
- `permissionStates: Map<String, PermissionStatus>` - permission state map
- `allPermissionsGranted: Boolean` - whether every permission is granted
- `allRequiredPermissionsGranted: Boolean` - whether every required permission is granted
- `deniedPermissions: List<PermissionInfo>` - the denied permissions

Key methods:
- `requestPermissions()` - request every ungranted permission
- `requestPermission(permission: String)` - request a specific permission
- `updatePermissionStates()` - update permission states
- `refreshPermissionStates()` - force-refresh permission states (used on lifecycle changes)
- `openAppSettings()` - jump to the app's settings page

### PermissionStatus

```kotlin
enum class PermissionStatus {
    NotRequested,      // not requested yet
    Granted,          // granted
    Denied,           // denied but can be requested again
    DeniedPermanently // denied and the user chose "don't ask again"
}
```

## Notes

1. **Activity requirement**: `rememberPermissionState` must be used inside a `ComponentActivity`
2. **Manifest declaration**: make sure every needed permission is declared in `AndroidManifest.xml`
3. **Lifecycle awareness**: permission states auto-refresh when the app returns to the foreground
4. **Dialogs**: the rationale dialog shows automatically when needed
5. **Settings jump**: permanently denied permissions offer a jump-to-settings option
6. **State sync**: permission changes made in Settings are reflected immediately on return to the app

## Best Practices

1. **Request on demand**: ask for a permission only when the feature needs it
2. **Explain clearly**: describe the permission's purpose clearly in `usage`
3. **Group sensibly**: use the `required` flag to separate required from optional permissions
4. **Degrade gracefully**: provide a fallback experience for denied permissions
5. **Durable state**: permission states survive configuration changes
