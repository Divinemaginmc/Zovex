package com.divinemaginmc.zovex.ui.context

import androidx.compose.runtime.staticCompositionLocalOf
import com.divinemaginmc.zovex.data.datastore.Settings

val LocalSettings = staticCompositionLocalOf<Settings> {
    error("No SettingsStore provided")
}
