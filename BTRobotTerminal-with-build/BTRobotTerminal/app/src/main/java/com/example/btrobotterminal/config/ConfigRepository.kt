package com.example.btrobotterminal.config

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.dataStore by preferencesDataStore(name = "bt_robot_terminal")

/** Persists the whole config envelope as one JSON string so unknown keys survive. */
class ConfigRepository(private val context: Context, scope: CoroutineScope) {
    private val key = stringPreferencesKey("config_envelope_json")

    val config: StateFlow<AppConfig> = context.dataStore.data
        .map { decode(it[key]) }
        .stateIn(scope, SharingStarted.Eagerly, AppConfig.defaults())

    suspend fun import(text: String): ImportResult {
        val result = ConfigCodec.parse(text)
        if (result is ImportResult.Ok) {
            context.dataStore.edit { it[key] = ConfigCodec.encode(result.config, now()) }
        }
        return result
    }

    suspend fun update(vararg kv: Pair<String, Any>) {
        context.dataStore.edit { p ->
            val updated = decode(p[key]).withValues(*kv)
            p[key] = ConfigCodec.encode(updated, now())
        }
    }

    suspend fun reset() {
        context.dataStore.edit { it.remove(key) }
    }

    suspend fun exportJson(): String =
        ConfigCodec.encode(decode(context.dataStore.data.first()[key]), now())

    private fun decode(json: String?): AppConfig =
        json?.let { (ConfigCodec.parse(it) as? ImportResult.Ok)?.config } ?: AppConfig.defaults()

    private fun now(): String = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
}
