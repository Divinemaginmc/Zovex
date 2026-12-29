package kotlinx.serialization.json

/** Minimal stubs of kotlinx.serialization.json — shape only, enough to typecheck real files. */
sealed class JsonElement

class JsonObject(private val content: Map<String, JsonElement>) : JsonElement(), Map<String, JsonElement> by content {
    constructor() : this(emptyMap())
}

class JsonArray(private val content: List<JsonElement>) : JsonElement(), List<JsonElement> by content {
    constructor() : this(emptyList())
}

class JsonPrimitive(value: String? = null) : JsonElement() {
    val content: String = value ?: ""
    constructor(value: Number) : this(value.toString())
    constructor(value: Boolean) : this(value.toString())
}

class JsonBuilder {
    var ignoreUnknownKeys: Boolean = false
    var encodeDefaults: Boolean = false
    var explicitNulls: Boolean = true
}

class Json(private val builderAction: JsonBuilder.() -> Unit = {}) {
    val configuration: JsonBuilder = JsonBuilder().apply(builderAction)

    fun parseToJsonElement(string: String): JsonElement =
        if (string.trimStart().startsWith("[")) JsonArray() else JsonObject()

    fun encodeToString(value: JsonElement): String = "{}"
    fun decodeFromJsonElement(element: JsonElement): JsonElement = element
}

inline fun buildJsonArray(builderAction: JsonArrayBuilder.() -> Unit): JsonArray = JsonArray()

class JsonArrayBuilder {
    fun add(element: JsonElement) {}
    fun add(number: Number?) {}
    fun add(string: String?) {}
    fun add(boolean: Boolean?) {}
}
