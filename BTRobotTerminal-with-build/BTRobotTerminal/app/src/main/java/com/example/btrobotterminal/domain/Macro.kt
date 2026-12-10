package com.example.btrobotterminal.domain

import com.example.btrobotterminal.config.AppConfig

/** action == 0 && mode == 0 means "send [value] as text". Other values are reserved for future types. */
data class Macro(
    val index: Int,
    val name: String,
    val value: String,
    val action: Int,
    val mode: Int,
    val lineDelayMs: Int,
    val repeat: Boolean,
    val repeatCount: Int,
    val repeatDelayMs: Int,
    val repeatInfinite: Boolean,
)

/** Reads pref_m1_*, pref_m2_*, ... until the first missing index. */
fun AppConfig.macros(): List<Macro> {
    val out = ArrayList<Macro>()
    var i = 1
    while (has("pref_m${i}_name")) {
        out += Macro(
            index = i,
            name = str("pref_m${i}_name"),
            value = str("pref_m${i}_value"),
            action = int("pref_m${i}_action"),
            mode = int("pref_m${i}_mode"),
            lineDelayMs = int("pref_m${i}_line_delay"),
            repeat = bool("pref_m${i}_repeat"),
            repeatCount = int("pref_m${i}_repeat_count"),
            repeatDelayMs = int("pref_m${i}_repeat_delay"),
            repeatInfinite = bool("pref_m${i}_repeat_infinite"),
        )
        i++
    }
    return out
}
