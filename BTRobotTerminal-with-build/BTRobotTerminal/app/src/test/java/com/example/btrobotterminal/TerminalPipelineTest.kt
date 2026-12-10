package com.example.btrobotterminal

import com.example.btrobotterminal.domain.LineSplitter
import com.example.btrobotterminal.domain.LogBuffer
import com.example.btrobotterminal.domain.LogKind
import com.example.btrobotterminal.domain.LogLine
import com.example.btrobotterminal.domain.NewlineMode
import com.example.btrobotterminal.domain.StreamDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalPipelineTest {
    @Test fun sendSuffixPerMode() {
        assertEquals("\r\n", NewlineMode.CRLF.sendSuffix(NewlineMode.LF))
        assertEquals("\n", NewlineMode.LF.sendSuffix(NewlineMode.CRLF))
        assertEquals("\r", NewlineMode.CR.sendSuffix(NewlineMode.CRLF))
        assertEquals("", NewlineMode.NONE.sendSuffix(NewlineMode.CRLF))
        assertEquals("\r\n", NewlineMode.AUTO.sendSuffix(NewlineMode.CRLF))
        assertEquals("\n", NewlineMode.AUTO.sendSuffix(NewlineMode.LF))
        assertEquals("\r\n", NewlineMode.AUTO.sendSuffix(NewlineMode.AUTO))
    }

    @Test fun labelParsing() {
        assertEquals(NewlineMode.CRLF, NewlineMode.fromLabel("CR+LF"))
        assertEquals(NewlineMode.AUTO, NewlineMode.fromLabel("auto"))
        assertNull(NewlineMode.fromLabel("bogus"))
    }

    @Test fun crlfSplitterHandlesChunkBoundaries() {
        val s = LineSplitter(NewlineMode.CRLF)
        assertEquals(emptyList<String>(), s.feed("hel"))
        assertEquals(emptyList<String>(), s.feed("lo\r")) // CR alone is not a CR+LF terminator
        assertEquals(listOf("hello", "", "next"), s.feed("\n\r\nnext\r\n"))
        assertTrue(!s.hasPending)
    }

    @Test fun autoSplitterAcceptsAnyTerminatorAndNeverDoubleCounts() {
        val s = LineSplitter(NewlineMode.AUTO)
        assertEquals(listOf("a", "b", "c"), s.feed("a\r\nb\nc\r"))
        assertEquals(emptyList<String>(), s.feed("\n")) // LF of a split CR+LF is swallowed
        assertEquals(listOf("d"), s.feed("d\n"))
    }

    @Test fun flushEmitsPartialLine() {
        val s = LineSplitter(NewlineMode.LF)
        s.feed("partial")
        assertTrue(s.hasPending)
        assertEquals("partial", s.flush())
        assertNull(s.flush())
    }

    @Test fun decoderReassemblesSplitMultibyteChars() {
        val bytes = "héllo €".toByteArray(Charsets.UTF_8)
        val d = StreamDecoder(Charsets.UTF_8)
        val sb = StringBuilder()
        bytes.forEach { sb.append(d.decode(byteArrayOf(it))) }
        assertEquals("héllo €", sb.toString())
    }

    @Test fun bufferTrimsOldestByCharCountButKeepsNewest() {
        val b = LogBuffer(20)
        repeat(10) { b.add(LogLine(it.toLong(), 0, LogKind.RX, "12345")) } // 6 chars each
        val ids = b.snapshot().map { it.id }
        assertEquals(listOf(7L, 8L, 9L), ids)
        b.add(LogLine(99, 0, LogKind.RX, "x".repeat(500)))
        assertEquals(listOf(99L), b.snapshot().map { it.id })
        b.clear()
        assertEquals(0, b.size)
    }

    @Test fun shrinkingBufferTrimsImmediately() {
        val b = LogBuffer(1000)
        repeat(10) { b.add(LogLine(it.toLong(), 0, LogKind.RX, "12345")) }
        b.maxChars = 12
        assertEquals(2, b.size)
    }
}
