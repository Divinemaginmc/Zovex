package com.divinemaginmc.zovex.ui.context

import androidx.compose.runtime.compositionLocalOf
import com.divinemaginmc.zovex.ui.hooks.CustomTtsState

val LocalTTSState = compositionLocalOf<CustomTtsState> { error("Not provided yet") }
