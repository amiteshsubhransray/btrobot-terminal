package com.example.btrobotterminal.domain

import com.example.btrobotterminal.bluetooth.SerialTransport
import kotlinx.coroutines.delay

/** Encodes text with the configured charset/newline and writes it with optional char/line delays. */
class SerialSender(private val transport: SerialTransport) {

    /** Each "\n"-separated line gets its own terminator; [onLineSent] fires after each line is written. */
    suspend fun send(text: String, s: TerminalSettings, onLineSent: (String) -> Unit) {
        val suffix = s.sendNewline.sendSuffix(s.receiveNewline)
        val lines = text.replace("\r\n", "\n").split("\n")
        lines.forEachIndexed { idx, line ->
            val wire = line + suffix
            if (s.charDelayMs > 0) {
                var i = 0
                while (i < wire.length) {
                    val n = Character.charCount(wire.codePointAt(i))
                    transport.write(wire.substring(i, i + n).toByteArray(s.charset))
                    i += n
                    if (i < wire.length) delay(s.charDelayMs.toLong())
                }
            } else if (wire.isNotEmpty()) {
                transport.write(wire.toByteArray(s.charset))
            }
            onLineSent(line)
            if (idx < lines.lastIndex && s.lineDelayMs > 0) delay(s.lineDelayMs.toLong())
        }
    }
}
