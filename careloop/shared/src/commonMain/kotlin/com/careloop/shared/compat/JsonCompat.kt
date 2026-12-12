package com.careloop.shared.compat

import kotlinx.serialization.json.*

/** org.json karşılığı (yalnız dışa aktarmada kullanılan yazma API'si). */
class JSONObject {
    private val map = LinkedHashMap<String, Any?>()
    fun put(key: String, value: Any?): JSONObject { map[key] = value; return this }
    internal fun toElement(): JsonElement = JsonObject(map.mapValues { toJsonElement(it.value) })
    override fun toString(): String = toElement().toString()
    fun toString(indentSpaces: Int): String = pretty(indentSpaces).encodeToString(JsonElement.serializer(), toElement())

    companion object {
        val NULL: Any = JsonNull
    }
}

class JSONArray() {
    private val items = ArrayList<Any?>()
    constructor(collection: Collection<*>) : this() { items.addAll(collection) }
    fun put(value: Any?): JSONArray { items.add(value); return this }
    fun length(): Int = items.size
    internal fun toElement(): JsonElement = JsonArray(items.map { toJsonElement(it) })
    override fun toString(): String = toElement().toString()
    fun toString(indentSpaces: Int): String = pretty(indentSpaces).encodeToString(JsonElement.serializer(), toElement())
}

private fun pretty(indent: Int) = Json { prettyPrint = indent > 0; prettyPrintIndent = " ".repeat(indent.coerceAtLeast(1)) }

private fun toJsonElement(v: Any?): JsonElement = when (v) {
    null -> JsonNull
    is JsonElement -> v
    is JSONObject -> v.toElement()
    is JSONArray -> v.toElement()
    is String -> JsonPrimitive(v)
    is Boolean -> JsonPrimitive(v)
    is Number -> JsonPrimitive(v)
    is Map<*, *> -> JsonObject(v.entries.associate { it.key.toString() to toJsonElement(it.value) })
    is Collection<*> -> JsonArray(v.map { toJsonElement(it) })
    else -> JsonPrimitive(v.toString())
}
