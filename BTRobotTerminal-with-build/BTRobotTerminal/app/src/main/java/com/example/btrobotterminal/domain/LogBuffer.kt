package com.example.btrobotterminal.domain

enum class LogKind { RX, TX, STATUS }

data class LogLine(val id: Long, val time: Long, val kind: LogKind, val text: String)

/** Ring buffer bounded by total characters (pref_receive_buffer_size). Always keeps the newest line. */
class LogBuffer(initialMaxChars: Int) {
    private val items = ArrayDeque<LogLine>()
    private var chars = 0L

    var maxChars: Int = initialMaxChars.coerceAtLeast(1)
        set(value) {
            field = value.coerceAtLeast(1)
            trim()
        }

    val size: Int get() = items.size

    fun add(line: LogLine) {
        items.addLast(line)
        chars += cost(line)
        trim()
    }

    fun clear() {
        items.clear()
        chars = 0
    }

    fun snapshot(): List<LogLine> = items.toList()

    private fun cost(l: LogLine) = l.text.length + 1L

    private fun trim() {
        while (items.size > 1 && chars > maxChars) chars -= cost(items.removeFirst())
    }
}
