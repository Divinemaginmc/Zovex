package com.divinemaginmc.zovex.data.model

import java.time.Instant
import kotlin.uuid.Uuid

/**
 * Conversation folder (grouping inside an assistant).
 */
data class Folder(
    val id: Uuid = Uuid.random(),
    val assistantId: Uuid,
    val name: String,
    val sortIndex: Int = 0,
    val createAt: Instant = Instant.now(),
)
