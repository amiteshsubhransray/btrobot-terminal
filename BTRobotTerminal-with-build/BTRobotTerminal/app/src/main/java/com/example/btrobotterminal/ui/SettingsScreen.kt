package com.example.btrobotterminal.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, vm: SettingsViewModel = viewModel()) {
    val cfg by vm.config.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    var confirmReset by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.import(uri)
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.export(uri)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
            )
        },
    ) { inner ->
        Column(
            Modifier.padding(inner).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Configuration", style = MaterialTheme.typography.titleMedium)
            Button(
                onClick = { importLauncher.launch(arrayOf("application/json", "text/*", "application/octet-stream")) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Import config (JSON)") }
            OutlinedButton(
                onClick = {
                    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                    exportLauncher.launch("serial_bluetooth_terminal_settings_$stamp.json")
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Export config (JSON)") }
            OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Reset to defaults")
            }

            message?.let { m ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (m.isError) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.secondaryContainer
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(m.text)
                        TextButton(onClick = vm::dismissMessage) { Text("Dismiss") }
                    }
                }
            }

            Text("Active values (read-only in Phase 1)", style = MaterialTheme.typography.titleMedium)
            listOf(
                "Device" to "${cfg.str("pref_device_name")} · ${cfg.str("pref_device_address")}",
                "BLE mode" to cfg.bool("pref_device_le").toString(),
                "Charset" to cfg.str("pref_charset"),
                "Send newline" to cfg.str("pref_send_newline"),
                "Receive newline" to cfg.str("pref_receive_newline"),
                "Char / line delay (ms)" to "${cfg.str("pref_char_delay")} / ${cfg.str("pref_line_delay")}",
                "Buffer (chars)" to cfg.str("pref_receive_buffer_size"),
                "Timestamp" to "${cfg.bool("pref_show_timestamp")} · ${cfg.str("pref_timestamp_format")}",
                "Font" to "family ${cfg.str("pref_font_family")}, size ${cfg.str("pref_font_size")}",
                "Keep screen on" to cfg.bool("pref_keep_screen_on").toString(),
                "Auto-scroll" to cfg.bool("pref_auto_scroll").toString(),
            ).forEach { (k, v) ->
                Text("$k: $v", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset to defaults?") },
            text = { Text("All settings, macros and the saved device are replaced by defaults.") },
            confirmButton = { TextButton(onClick = { confirmReset = false; vm.reset() }) { Text("Reset") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}
