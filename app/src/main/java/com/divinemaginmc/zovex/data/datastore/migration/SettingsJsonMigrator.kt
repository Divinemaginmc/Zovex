package com.divinemaginmc.zovex.data.datastore.migration

import android.util.Log
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import com.divinemaginmc.zovex.utils.JsonInstant

private const val TAG = "SettingsJsonMigrator"

/**
 * Applies the same migration logic as the DataStore migration to settings.json inside a backup file.
 *
 * The DataStore migration works on scattered key-value storage, while settings.json in a backup
 * is the serialization of the whole [com.divinemaginmc.zovex.data.datastore.Settings] object.
 * This helper runs the equivalent migrations on the legacy JSON before deserialization.
 */
object SettingsJsonMigrator {

    /**
     * Apply every version's migration to a settings JSON string in order.
     * On any exception, return the original JSON without interrupting restore.
     */
    fun migrate(settingsJson: String): String {
        return runCatching {
            val root = JsonInstant.parseToJsonElement(settingsJson).jsonObject.toMutableMap()

            // V1: fix fully-qualified class names in mcpServers' type fields
            root["mcpServers"]?.let { element ->
                val migrated = migrateMcpServersJson(JsonInstant.encodeToString(element))
                root["mcpServers"] = JsonInstant.parseToJsonElement(migrated)
            }

            // V2: fix UIMessagePart type fields inside assistants
            root["assistants"]?.let { element ->
                val migrated = migrateAssistantsJson(JsonInstant.encodeToString(element))
                root["assistants"] = JsonInstant.parseToJsonElement(migrated)
            }

            // V3: extract assistants' embedded quickMessages into global quickMessages
            root["assistants"]?.let { element ->
                val (migratedAssistants, extractedQuickMessages) =
                    migrateAssistantsQuickMessages(JsonInstant.encodeToString(element))
                root["assistants"] = JsonInstant.parseToJsonElement(migratedAssistants)

                if (extractedQuickMessages.isNotEmpty()) {
                    val existing = root["quickMessages"]
                    val existingArray = existing?.let {
                        runCatching { JsonInstant.parseToJsonElement(JsonInstant.encodeToString(it)) as? JsonArray }.getOrNull()
                    } ?: JsonArray(emptyList())
                    val existingIds = existingArray.mapNotNull {
                        (it as? JsonObject)?.get("id")?.toString()?.trim('"')
                    }.toSet()
                    val merged = JsonArray(
                        existingArray + extractedQuickMessages.filter { e ->
                            val id = (e as? JsonObject)?.get("id")?.toString()?.trim('"')
                            id != null && id !in existingIds
                        }
                    )
                    root["quickMessages"] = merged
                }
            }

            // V4/V5: the previous migration encoded the old model-dependent default as 2k.
            // Remove only that legacy value. A missing/null field means the new 1%-of-context
            // default and must remain unset so it can adapt to the active model.
            if (root["contextCompactionTargetTokensK"]?.toString() == "2") {
                root["contextCompactionTargetTokensK"] = JsonNull
            }

            JsonInstant.encodeToString(JsonObject(root))
        }.onFailure {
            Log.e(TAG, "migrate: Failed to migrate settings JSON, using original", it)
        }.getOrDefault(settingsJson)
    }
}
