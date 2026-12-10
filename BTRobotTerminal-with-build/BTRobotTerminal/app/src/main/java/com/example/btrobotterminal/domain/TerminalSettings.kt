package com.example.btrobotterminal.domain

import com.example.btrobotterminal.config.AppConfig
import java.nio.charset.Charset

/** Typed snapshot of the preferences the terminal pipeline cares about. */
data class TerminalSettings(
    val autoScroll: Boolean,
    val charDelayMs: Int,
    val charset: Charset,
    val clearSend: Boolean,
    val deviceAddress: String,
    val deviceName: String,
    val deviceLe: Boolean,
    val fontFamily: Int,
    val fontSizeSp: Int,
    val keepScreenOn: Boolean,
    val lineDelayMs: Int,
    val macroRows: Int,
    val receiveBufferSize: Int,
    val receiveDisplayMode: Int,
    val receiveNewline: NewlineMode,
    val sendDisplayMode: Int,
    val sendNewline: NewlineMode,
    val showSend: Boolean,
    val showStatus: Boolean,
    val showTimestamp: Boolean,
    val timestampFormat: String,
) {
    companion object {
        fun from(c: AppConfig) = TerminalSettings(
            autoScroll = c.bool("pref_auto_scroll"),
            charDelayMs = c.int("pref_char_delay").coerceAtLeast(0),
            charset = runCatching { Charset.forName(c.str("pref_charset")) }.getOrDefault(Charsets.UTF_8),
            clearSend = c.bool("pref_clear_send"),
            deviceAddress = c.str("pref_device_address"),
            deviceName = c.str("pref_device_name"),
            deviceLe = c.bool("pref_device_le"),
            fontFamily = c.int("pref_font_family"),
            fontSizeSp = c.int("pref_font_size").coerceIn(6, 40),
            keepScreenOn = c.bool("pref_keep_screen_on"),
            lineDelayMs = c.int("pref_line_delay").coerceAtLeast(0),
            macroRows = c.int("pref_macro_rows").coerceIn(1, 6),
            receiveBufferSize = c.int("pref_receive_buffer_size").coerceAtLeast(1),
            receiveDisplayMode = c.int("pref_receive_display_mode"),
            receiveNewline = NewlineMode.fromLabel(c.str("pref_receive_newline")) ?: NewlineMode.CRLF,
            sendDisplayMode = c.int("pref_send_display_mode"),
            sendNewline = NewlineMode.fromLabel(c.str("pref_send_newline")) ?: NewlineMode.AUTO,
            showSend = c.bool("pref_show_send"),
            showStatus = c.bool("pref_show_status"),
            showTimestamp = c.bool("pref_show_timestamp"),
            timestampFormat = c.str("pref_timestamp_format"),
        )
    }
}
