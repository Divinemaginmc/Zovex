package com.divinemaginmc.ai.util

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

class HttpException(
    message: String,
    val statusCode: Int? = null,
) : RuntimeException(message)

fun JsonElement.parseErrorDetail(): HttpException {
    return when (this) {
        is JsonObject -> {
            // Try the common error fields
            val errorFields = listOf("error", "detail", "message", "description")

            // Find the first error field that exists
            val foundField = errorFields.firstOrNull { this[it] != null }

            if (foundField != null) {
                // Recursively parse the found field value
                this[foundField]!!.parseErrorDetail()
            } else {
                // With no error field found, serialize the whole object
                HttpException(Json.encodeToString(JsonElement.serializer(), this))
            }
        }

        is JsonArray -> {
            if (this.isEmpty()) {
                HttpException("Unknown error: Empty JSON array")
            } else {
                // Recursively parse the array's first element
                this.first().parseErrorDetail()
            }
        }

        is JsonPrimitive -> {
            // For primitives, use the content directly (covers JsonNull too — it's a JsonPrimitive subclass)
            HttpException(this.jsonPrimitive.content)
        }
    }
}
