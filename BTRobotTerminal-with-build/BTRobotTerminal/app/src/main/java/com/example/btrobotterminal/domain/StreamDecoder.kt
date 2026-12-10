package com.example.btrobotterminal.domain

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import kotlin.math.ceil

/** Incremental decoder: multi-byte characters split across Bluetooth reads are reassembled. */
class StreamDecoder(val charset: Charset) {
    private val decoder = charset.newDecoder()
        .onMalformedInput(CodingErrorAction.REPLACE)
        .onUnmappableCharacter(CodingErrorAction.REPLACE)
    private var pending = ByteArray(0)

    fun decode(bytes: ByteArray): String {
        val data = if (pending.isEmpty()) bytes else pending + bytes
        val input = ByteBuffer.wrap(data)
        val capacity = ceil(data.size * decoder.maxCharsPerByte().toDouble()).toInt() + 4
        val out = CharBuffer.allocate(capacity)
        decoder.decode(input, out, false)
        pending = ByteArray(input.remaining()).also { input.get(it) }
        out.flip()
        return out.toString()
    }
}
