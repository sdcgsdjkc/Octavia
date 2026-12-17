package com.vladislav.carcontrol.data

import org.json.JSONArray
import org.json.JSONObject

// StarLine отдаёт числа то строками, то числами — читаем терпимо.

fun Any?.asInt(): Int? = when (this) {
    null, JSONObject.NULL -> null
    is Boolean -> if (this) 1 else 0
    is Number -> toInt()
    is String -> toIntOrNull() ?: toDoubleOrNull()?.toInt()
    else -> null
}

fun Any?.asDouble(): Double? = when (this) {
    null, JSONObject.NULL -> null
    is Number -> toDouble()
    is String -> toDoubleOrNull()
    else -> null
}

fun Any?.asStr(): String? = when (this) {
    null, JSONObject.NULL -> null
    is String -> this
    is Int, is Long -> toString()
    is Number -> toLong().toString()
    else -> null
}

fun Any?.asBool(): Boolean = when (this) {
    is Boolean -> this
    is Number -> toInt() != 0
    is String -> this == "1" || equals("true", ignoreCase = true)
    else -> false
}

fun JSONObject.obj(k: String): JSONObject? = optJSONObject(k)
fun JSONObject.arr(k: String): JSONArray? = optJSONArray(k)
fun JSONObject.value(k: String): Any? = if (has(k) && !isNull(k)) get(k) else null

fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
