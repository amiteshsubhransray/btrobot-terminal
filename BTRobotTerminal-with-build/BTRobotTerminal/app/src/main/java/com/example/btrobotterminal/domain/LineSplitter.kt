package com.example.btrobotterminal.domain

/**
 * Splits decoded text into lines using the configured receive newline.
 * AUTO accepts CR, LF and CR+LF. NONE emits every chunk as its own line.
 */
class LineSplitter(val mode: NewlineMode) {
    private val sb = StringBuilder()
    private var skipLf = false

    val hasPending: Boolean get() = sb.isNotEmpty()

    fun feed(text: String): List<String> {
        val out = ArrayList<String>()
        when (mode) {
            NewlineMode.NONE -> {
                if (text.isNotEmpty()) out.add(text)
            }
            NewlineMode.AUTO -> for (c in text) {
                if (skipLf) {
                    skipLf = false
                    if (c == '\n') continue
                }
                when (c) {
                    '\r' -> { out.add(take()); skipLf = true }
                    '\n' -> out.add(take())
                    else -> sb.append(c)
                }
            }
            else -> {
                val terminator = mode.sequence!!
                sb.append(text)
                while (true) {
                    val i = sb.indexOf(terminator)
                    if (i < 0) break
                    out.add(sb.substring(0, i))
                    sb.delete(0, i + terminator.length)
                }
            }
        }
        return out
    }

    /** Emits an unterminated partial line (used after a short idle period). */
    fun flush(): String? = if (sb.isEmpty()) null else take()

    private fun take(): String {
        val s = sb.toString()
        sb.setLength(0)
        return s
    }
}
