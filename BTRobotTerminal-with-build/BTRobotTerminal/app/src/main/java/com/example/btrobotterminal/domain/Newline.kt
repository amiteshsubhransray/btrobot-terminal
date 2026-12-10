package com.example.btrobotterminal.domain

enum class NewlineMode(val label: String, val sequence: String?) {
    AUTO("Auto", null),
    NONE("None", ""),
    LF("LF", "\n"),
    CR("CR", "\r"),
    CRLF("CR+LF", "\r\n");

    /** Terminator appended to outgoing lines. AUTO follows the receive newline; CR+LF if that is Auto/None. */
    fun sendSuffix(receive: NewlineMode): String = when (this) {
        AUTO -> when (receive) {
            AUTO, NONE -> "\r\n"
            else -> receive.sequence!!
        }
        NONE -> ""
        else -> sequence!!
    }

    companion object {
        fun fromLabel(s: String?): NewlineMode? = entries.firstOrNull { it.label.equals(s?.trim(), ignoreCase = true) }
    }
}
