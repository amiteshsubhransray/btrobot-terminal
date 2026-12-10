package com.example.btrobotterminal.config

/** Default values for every known key of the exported "config" object. */
object ConfigDefaults {
    const val EXPORT_PACKAGE = "de.kai_morich.serial_bluetooth_terminal"
    const val DEFAULT_MAC = "00:00:13:01:A7:C3"
    const val DEFAULT_NAME = "HC-05"
    val DEFAULT_MACROS = listOf("stand", "walk", "auto", "sit", "shake", "stop")

    /** Template for one macro; also used to type-check macro keys with any index. */
    fun macroDefaults(n: Int, name: String, value: String = name): Map<String, Any> = mapOf(
        "pref_m${n}_action" to 0,
        "pref_m${n}_line_delay" to 0,
        "pref_m${n}_mode" to 0,
        "pref_m${n}_name" to name,
        "pref_m${n}_repeat" to false,
        "pref_m${n}_repeat_count" to 10,
        "pref_m${n}_repeat_delay" to 0,
        "pref_m${n}_repeat_infinite" to true,
        "pref_m${n}_value" to value,
    )

    private val MACRO_KEY = Regex("^pref_m\\d+_(.+)$")

    /** Default (and therefore expected type) for [key], or null if the key is unknown. */
    fun expected(key: String): Any? {
        prefs[key]?.let { return it }
        val suffix = MACRO_KEY.matchEntire(key)?.groupValues?.get(1) ?: return null
        return macroDefaults(1, "", "")["pref_m1_$suffix"]
    }

    /** Alphabetically sorted, matching the order of the reference export. */
    val prefs: Map<String, Any> = buildMap<String, Any> {
        put("pref_auto_scroll", true)
        put("pref_char_delay", "0")
        put("pref_charset", "UTF-8")
        put("pref_clear_send", false)
        put("pref_device_address", DEFAULT_MAC)
        put("pref_device_le", false)
        put("pref_device_name", DEFAULT_NAME)
        put("pref_device_tab", 0)
        put("pref_font_family", "0")
        put("pref_font_size", "12")
        put("pref_keep_screen_on", false)
        put("pref_line_delay", "0")
        put("pref_macro_rows", "1")
        put("pref_receive_buffer_size", "10000")
        put("pref_receive_display_mode", "0")
        put("pref_receive_newline", "CR+LF")
        put("pref_send_display_mode", "0")
        put("pref_send_newline", "Auto")
        put("pref_show_send", true)
        put("pref_show_status", true)
        put("pref_show_timestamp", true)
        put("pref_timestamp_format", "HH:mm:ss.SSS")
        DEFAULT_MACROS.forEachIndexed { i, n -> putAll(macroDefaults(i + 1, n)) }
    }.toSortedMap()
}
