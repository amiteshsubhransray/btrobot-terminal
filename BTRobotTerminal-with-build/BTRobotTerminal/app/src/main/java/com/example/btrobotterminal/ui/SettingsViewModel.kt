package com.example.btrobotterminal.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.btrobotterminal.BtRobotApp
import com.example.btrobotterminal.config.ImportResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsMessage(val text: String, val isError: Boolean)

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as BtRobotApp).container.config
    val config = repo.config

    private val _message = MutableStateFlow<SettingsMessage?>(null)
    val message: StateFlow<SettingsMessage?> = _message.asStateFlow()

    fun import(uri: Uri) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?: error("Cannot open file")
                    stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                }
            }.getOrElse {
                _message.value = SettingsMessage("Import failed: ${it.message}", true)
                return@launch
            }
            if (text.length > MAX_IMPORT_CHARS) {
                _message.value = SettingsMessage("Import failed: file is larger than 1 MB", true)
                return@launch
            }
            _message.value = when (val r = repo.import(text)) {
                is ImportResult.Ok -> SettingsMessage(
                    buildString {
                        append("Imported ${r.config.prefs.size} settings.")
                        r.warnings.forEach { append("\n• ").append(it) }
                    },
                    false,
                )
                is ImportResult.Failed -> SettingsMessage(
                    "Import rejected:\n" + r.errors.take(8).joinToString("\n") { "• $it" } +
                        if (r.errors.size > 8) "\n• …and ${r.errors.size - 8} more" else "",
                    true,
                )
            }
        }
    }

    fun export(uri: Uri) {
        viewModelScope.launch {
            val json = repo.exportJson()
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
                        ?.bufferedWriter(Charsets.UTF_8)?.use { it.write(json) }
                        ?: error("Cannot open destination")
                }
            }
            _message.value = result.fold(
                onSuccess = { SettingsMessage("Exported configuration.", false) },
                onFailure = { SettingsMessage("Export failed: ${it.message}", true) },
            )
        }
    }

    fun reset() {
        viewModelScope.launch {
            repo.reset()
            _message.value = SettingsMessage("Settings reset to defaults.", false)
        }
    }

    fun dismissMessage() { _message.value = null }

    private companion object { const val MAX_IMPORT_CHARS = 1_000_000 }
}
