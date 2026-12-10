package com.example.btrobotterminal.config

import org.json.JSONObject

/**
 * Immutable view of the exported config envelope.
 *  - [prefs]  : the "config" object (known keys + unknown keys, original JSON value types kept)
 *  - [extras] : unknown top-level keys next to package/date/config
 */
class AppConfig(
    val prefs: Map<String, Any?>,
    val extras: Map<String, Any?> = emptyMap(),
    val packageName: String = ConfigDefaults.EXPORT_PACKAGE,
    val date: String? = null,
) {
    private fun effective(key: String): Any? {
        val v = prefs[key]
        return if (v == null || v == JSONObject.NULL) ConfigDefaults.expected(key) else v
    }

    fun str(key: String): String = effective(key)?.toString() ?: ""

    fun bool(key: String): Boolean = when (val v = effective(key)) {
        is Boolean -> v
        is String -> v.equals("true", ignoreCase = true)
        is Number -> v.toInt() != 0
        else -> false
    }

    fun int(key: String): Int {
        fun fallback(): Int = when (val d = ConfigDefaults.expected(key)) {
            is Number -> d.toInt()
            is String -> d.trim().toIntOrNull() ?: 0
            else -> 0
        }
        return when (val v = effective(key)) {
            is Number -> v.toInt()
            is String -> v.trim().toIntOrNull() ?: fallback()
            else -> fallback()
        }
    }

    fun has(key: String) = prefs.containsKey(key)

    fun withValues(vararg kv: Pair<String, Any>): AppConfig {
        val m = LinkedHashMap(prefs)
        kv.forEach { (k, v) -> m[k] = v }
        return AppConfig(m, extras, packageName, date)
    }

    fun withPrefs(newPrefs: Map<String, Any?>): AppConfig = AppConfig(newPrefs, extras, packageName, date)

    companion object {
        fun defaults() = AppConfig(LinkedHashMap<String, Any?>(ConfigDefaults.prefs))
    }
}
