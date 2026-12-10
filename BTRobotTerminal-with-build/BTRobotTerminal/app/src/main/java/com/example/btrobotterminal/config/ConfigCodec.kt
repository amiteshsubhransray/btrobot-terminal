package com.example.btrobotterminal.config

import com.example.btrobotterminal.domain.NewlineMode
import org.json.JSONException
import org.json.JSONObject
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.Locale

sealed interface ImportResult {
    data class Ok(val config: AppConfig, val warnings: List<String>) : ImportResult
    data class Failed(val errors: List<String>) : ImportResult
}

object ConfigCodec {
    private val RESERVED_TOP_LEVEL = setOf("package", "date", "config")
    private val NON_NEGATIVE_INT_STRINGS = setOf(
        "pref_char_delay", "pref_line_delay", "pref_font_size",
        "pref_receive_buffer_size", "pref_macro_rows",
    )

    fun parse(text: String): ImportResult {
        val root = try {
            JSONObject(text)
        } catch (e: JSONException) {
            return ImportResult.Failed(listOf("Invalid JSON: ${e.message}"))
        }
        val cfg = root.optJSONObject("config")
            ?: return ImportResult.Failed(listOf("Missing \"config\" object"))

        val errors = mutableListOf<String>()
        val merged = LinkedHashMap<String, Any?>(ConfigDefaults.prefs)
        val importedKeys = LinkedHashSet<String>()
        val it = cfg.keys()
        while (it.hasNext()) {
            val k = it.next()
            val v = cfg.get(k)
            validate(k, v)?.let(errors::add)
            merged[k] = v
            importedKeys += k
        }
        if (errors.isNotEmpty()) return ImportResult.Failed(errors)

        val extras = LinkedHashMap<String, Any?>()
        val tk = root.keys()
        while (tk.hasNext()) {
            val k = tk.next()
            if (k !in RESERVED_TOP_LEVEL) extras[k] = root.get(k)
        }

        val warnings = mutableListOf<String>()
        val missing = ConfigDefaults.prefs.keys.count { it !in importedKeys }
        if (missing > 0) warnings += "$missing missing keys filled with defaults"
        val unknown = importedKeys.count { ConfigDefaults.expected(it) == null }
        if (unknown > 0) warnings += "$unknown unknown keys preserved"

        val pkg = root.optString("package", ConfigDefaults.EXPORT_PACKAGE)
        val date = root.optString("date", "").ifEmpty { null }
        return ImportResult.Ok(AppConfig(merged, extras, pkg, date), warnings)
    }

    fun encode(config: AppConfig, date: String): String {
        val root = JSONObject()
        root.put("package", config.packageName)
        root.put("date", date)
        val cfg = JSONObject()
        config.prefs.forEach { (k, v) -> cfg.put(k, v ?: JSONObject.NULL) }
        root.put("config", cfg)
        config.extras.forEach { (k, v) -> root.put(k, v ?: JSONObject.NULL) }
        return root.toString(2)
    }

    private fun validate(key: String, v: Any): String? {
        if (v == JSONObject.NULL) return null
        when (val expected = ConfigDefaults.expected(key)) {
            null -> return null // unknown key: preserved untouched
            is Boolean -> if (v !is Boolean) return "$key must be true/false"
            is Int -> {
                val ok = v is Number && v.toDouble() % 1.0 == 0.0
                if (!ok) return "$key must be an integer"
            }
            is String -> if (v !is String && v !is Number) return "$key must be a string"
        }
        val s = v.toString()
        return when {
            key == "pref_receive_newline" || key == "pref_send_newline" ->
                if (NewlineMode.fromLabel(s) == null) "$key: unsupported newline mode \"$s\"" else null
            key == "pref_charset" -> if (!charsetOk(s)) "pref_charset: unsupported charset \"$s\"" else null
            key == "pref_timestamp_format" -> if (!formatOk(s)) "pref_timestamp_format: invalid pattern \"$s\"" else null
            key in NON_NEGATIVE_INT_STRINGS ->
                if ((s.trim().toIntOrNull() ?: -1) < 0) "$key must be a non-negative integer" else null
            else -> null
        }
    }

    private fun charsetOk(name: String) = try { Charset.isSupported(name) } catch (e: Exception) { false }
    private fun formatOk(p: String) = try { SimpleDateFormat(p, Locale.US); p.isNotEmpty() } catch (e: Exception) { false }
}
