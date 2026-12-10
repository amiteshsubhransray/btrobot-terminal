package com.example.btrobotterminal

import com.example.btrobotterminal.config.AppConfig
import com.example.btrobotterminal.config.ConfigCodec
import com.example.btrobotterminal.config.ConfigDefaults
import com.example.btrobotterminal.config.ImportResult
import com.example.btrobotterminal.domain.macros
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigCodecTest {
    private val sample = javaClass.classLoader!!.getResource("sbt_config.json")!!.readText()

    private fun ok(text: String) = (ConfigCodec.parse(text) as ImportResult.Ok)

    @Test fun importsProvidedConfig() {
        val c = ok(sample).config
        assertEquals("00:00:13:01:A7:C3", c.str("pref_device_address"))
        assertEquals("HC-05", c.str("pref_device_name"))
        assertEquals("CR+LF", c.str("pref_receive_newline"))
        assertEquals(listOf("stand", "walk", "auto", "sit", "shake", "stop"), c.macros().map { it.name })
        assertTrue(c.macros().all { it.action == 0 && it.mode == 0 && !it.repeat && it.repeatInfinite })
    }

    @Test fun everyImportedKeyKeepsItsValueAndType() {
        val original = JSONObject(sample).getJSONObject("config")
        val c = ok(sample).config
        original.keys().forEach { k -> assertEquals(k, original.get(k), c.prefs[k]) }
        assertEquals(original.length(), c.prefs.size)
    }

    @Test fun roundTripIsLossless() {
        val first = ok(sample).config
        val second = ok(ConfigCodec.encode(first, "20260101-000000")).config
        assertEquals(first.prefs, second.prefs)
        val out = JSONObject(ConfigCodec.encode(first, "20260101-000000"))
        assertEquals("de.kai_morich.serial_bluetooth_terminal", out.getString("package"))
        assertEquals("20260101-000000", out.getString("date"))
    }

    @Test fun preservesUnknownKeysAtBothLevels() {
        val root = JSONObject(sample)
        root.getJSONObject("config").put("pref_future_flag", "x").put("pref_future_obj", JSONObject().put("a", 1))
        root.put("top_extra", 42)
        val c = ok(root.toString()).config
        val back = JSONObject(ConfigCodec.encode(c, "d"))
        assertEquals("x", back.getJSONObject("config").getString("pref_future_flag"))
        assertEquals(1, back.getJSONObject("config").getJSONObject("pref_future_obj").getInt("a"))
        assertEquals(42, back.getInt("top_extra"))
    }

    @Test fun missingKeysGetDefaults() {
        val c = ok("""{"package":"p","config":{"pref_charset":"ISO-8859-1"}}""").config
        assertEquals("ISO-8859-1", c.str("pref_charset"))
        assertEquals(ConfigDefaults.DEFAULT_MAC, c.str("pref_device_address"))
        assertEquals(6, c.macros().size)
    }

    @Test fun rejectsBadInput() {
        assertTrue(ConfigCodec.parse("not json") is ImportResult.Failed)
        assertTrue(ConfigCodec.parse("""{"package":"p"}""") is ImportResult.Failed)
        listOf(
            """{"config":{"pref_auto_scroll":"yes"}}""",
            """{"config":{"pref_receive_newline":"CRLF2"}}""",
            """{"config":{"pref_charset":"NOPE-9"}}""",
            """{"config":{"pref_char_delay":"-5"}}""",
            """{"config":{"pref_m1_repeat_count":"ten"}}""",
        ).forEach { assertTrue(it, ConfigCodec.parse(it) is ImportResult.Failed) }
    }

    @Test fun defaultsEncodeAndParseBack() {
        val d = AppConfig.defaults()
        assertEquals(d.prefs.keys, ok(ConfigCodec.encode(d, "d")).config.prefs.keys)
    }
}
