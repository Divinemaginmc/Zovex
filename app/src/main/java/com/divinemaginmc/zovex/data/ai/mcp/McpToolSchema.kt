package com.divinemaginmc.zovex.data.ai.mcp

import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import com.divinemaginmc.ai.core.InputSchema

private const val REF = "\$ref"

/**
 * Converts an MCP tool's inputSchema into the internal [InputSchema].
 *
 * [InputSchema.Obj] carries no `$defs`, and some providers (e.g. Gemini) reject `$ref`,
 * so in-document references (`#/...`) are inlined here — a dangling reference would get the whole request rejected.
 */
internal fun ToolSchema.toSchema(): InputSchema {
    val properties = properties ?: JsonObject(emptyMap())
    val root = JsonObject(buildMap {
        put("type", type ?: JsonPrimitive("object"))
        put("properties", properties)
        defs?.let { put("\$defs", it) }
    })
    return InputSchema.Obj(
        properties = inlineSchemaMap(properties, root, emptySet()),
        required = required,
    )
}

// Keywords whose value is a subschema (or an array of subschemas)
private val SCHEMA_KEYWORDS = setOf(
    "items", "prefixItems", "additionalItems", "unevaluatedItems", "contains",
    "additionalProperties", "unevaluatedProperties", "propertyNames",
    "allOf", "anyOf", "oneOf", "not", "if", "then", "else", "contentSchema",
)

// Keywords whose value is a name -> subschema map
private val SCHEMA_MAP_KEYWORDS = setOf(
    "properties", "patternProperties", "dependentSchemas", "\$defs", "definitions",
)

private fun inlineSchemaMap(schemas: JsonObject, root: JsonObject, resolving: Set<String>): JsonObject =
    JsonObject(schemas.mapValues { inlineSchema(it.value, root, resolving) })

/**
 * Walk only the keywords carrying subschemas; literal data such as `enum`, `const`, `default`, `examples`
 * is kept verbatim even if it happens to contain a `$ref` field.
 */
private fun inlineSchema(schema: JsonElement, root: JsonObject, resolving: Set<String>): JsonElement {
    if (schema !is JsonObject) return schema
    val ref = (schema[REF] as? JsonPrimitive)?.takeIf { it.isString }?.content
    val inlined = (if (ref != null) schema - REF else schema).mapValues { (key, value) ->
        when {
            key in SCHEMA_KEYWORDS && value is JsonArray ->
                JsonArray(value.map { inlineSchema(it, root, resolving) })

            key in SCHEMA_KEYWORDS -> inlineSchema(value, root, resolving)
            key in SCHEMA_MAP_KEYWORDS && value is JsonObject -> inlineSchemaMap(value, root, resolving)
            else -> value
        }
    }
    if (ref == null) return JsonObject(inlined)

    val target = root.resolvePointer(ref) as? JsonObject
    val expanded = when {
        // Unresolvable references (external URL, missing pointer) degrade to no type restriction
        target == null -> emptyMap()
        // Cyclic references cannot fully expand; keep only the type where a cycle returns to itself
        ref in resolving -> target.filterKeys { it == "type" }
        else -> inlineSchema(target, root, resolving + ref) as JsonObject
    }
    // Keywords sibling to $ref (description, default, ...) override the referenced definition
    return JsonObject(expanded + inlined)
}

/** Resolve an in-document JSON Pointer reference (e.g. `#/$defs/Foo`); returns null when missing. */
private fun JsonObject.resolvePointer(ref: String): JsonElement? {
    if (!ref.startsWith("#")) return null
    val tokens = ref.removePrefix("#").split("/").drop(1)
        .map { it.replace("~1", "/").replace("~0", "~") }
    return tokens.fold<String, JsonElement?>(this) { current, token ->
        when (current) {
            is JsonObject -> current[token]
            is JsonArray -> token.toIntOrNull()?.let(current::getOrNull)
            else -> null
        }
    }
}
