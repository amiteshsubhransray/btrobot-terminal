package com.example.btrobotterminal.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.btrobotterminal.bluetooth.BtPermissions
import com.example.btrobotterminal.bluetooth.ConnState
import com.example.btrobotterminal.domain.LogKind
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalScreen(onOpenSettings: () -> Unit, vm: TerminalViewModel = viewModel()) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val conn by vm.connState.collectAsStateWithLifecycle()
    val lines by vm.lines.collectAsStateWithLifecycle()
    val input by vm.input.collectAsStateWithLifecycle()
    val macros by vm.macros.collectAsStateWithLifecycle()
    val rx by vm.bytesRx.collectAsStateWithLifecycle()
    val tx by vm.bytesTx.collectAsStateWithLifecycle()

    var menuOpen by remember { mutableStateOf(false) }
    var showDevices by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (BtPermissions.hasConnect(ctx)) vm.connect()
        else vm.postStatus("Bluetooth permission denied. Grant \"Nearby devices\" in system settings to connect.")
    }

    fun requestConnect() {
        val missing = BtPermissions.missingForConnect(ctx)
        if (missing.isEmpty()) vm.connect() else permissionLauncher.launch(missing.toTypedArray())
    }

    val view = LocalView.current
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    val connected = conn is ConnState.Connected
    val linkActive = conn is ConnState.Connected || conn is ConnState.Connecting

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("BT Robot Terminal") },
                actions = {
                    TextButton(onClick = { if (linkActive) vm.disconnect() else requestConnect() }) {
                        Text(if (linkActive) "Disconnect" else "Connect")
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Menu")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(text = { Text("Devices") }, onClick = { menuOpen = false; showDevices = true })
                            DropdownMenuItem(text = { Text("Clear log") }, onClick = { menuOpen = false; vm.clearLog() })
                            DropdownMenuItem(text = { Text("Settings") }, onClick = { menuOpen = false; onOpenSettings() })
                        }
                    }
                },
            )
        },
    ) { inner ->
        Column(
            Modifier
                .padding(inner)
                .consumeWindowInsets(inner)
                .imePadding()
        ) {
            // ---- status header ----
            val (dot, label) = when (val c = conn) {
                ConnState.Disconnected -> MaterialTheme.colorScheme.outline to "Disconnected"
                ConnState.Connecting -> Color(0xFFF9A825) to "Connecting…"
                is ConnState.Connected -> Color(0xFF2E7D32) to "Connected"
                is ConnState.Error -> MaterialTheme.colorScheme.error to "Error: ${c.message}"
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(dot, CircleShape))
                    Spacer(Modifier.size(8.dp))
                    Text("${settings.deviceName} · ${settings.deviceAddress}", style = MaterialTheme.typography.labelLarge)
                }
                Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 3)
                Text("RX $rx B   TX $tx B", style = MaterialTheme.typography.labelSmall)
            }
            HorizontalDivider()

            // ---- log ----
            val visible = remember(lines, settings.showSend, settings.showStatus) {
                lines.filter {
                    when (it.kind) {
                        LogKind.TX -> settings.showSend
                        LogKind.STATUS -> settings.showStatus
                        LogKind.RX -> true
                    }
                }
            }
            val sdf = remember(settings.timestampFormat) {
                runCatching { SimpleDateFormat(settings.timestampFormat, Locale.US) }.getOrNull()
            }
            val listState = rememberLazyListState()
            LaunchedEffect(visible.lastOrNull()?.id, settings.autoScroll) {
                if (settings.autoScroll && visible.isNotEmpty()) listState.scrollToItem(visible.lastIndex)
            }
            val family = when (settings.fontFamily) {
                1 -> FontFamily.SansSerif
                2 -> FontFamily.Serif
                else -> FontFamily.Monospace
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp),
            ) {
                items(visible, key = { it.id }) { l ->
                    val prefix = when (l.kind) { LogKind.TX -> "> "; LogKind.STATUS -> "# "; LogKind.RX -> "" }
                    val color = when (l.kind) {
                        LogKind.RX -> MaterialTheme.colorScheme.onSurface
                        LogKind.TX -> MaterialTheme.colorScheme.primary
                        LogKind.STATUS -> MaterialTheme.colorScheme.tertiary
                    }
                    val ts = if (settings.showTimestamp && sdf != null) sdf.format(Date(l.time)) + " " else ""
                    Text(
                        text = ts + prefix + l.text,
                        color = color,
                        fontFamily = family,
                        fontSize = settings.fontSizeSp.sp,
                    )
                }
            }
            HorizontalDivider()

            // ---- macros ----
            if (macros.isNotEmpty()) {
                val perRow = ceil(macros.size / settings.macroRows.toFloat()).toInt().coerceAtLeast(1)
                Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    macros.chunked(perRow).forEach { row ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            row.forEach { m ->
                                FilledTonalButton(
                                    onClick = { vm.sendMacro(m) },
                                    enabled = connected,
                                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                                    contentPadding = PaddingValues(horizontal = 2.dp),
                                ) {
                                    Text(m.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }

            // ---- send bar ----
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = vm::setInput,
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text("Send text") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { if (connected) vm.sendInput() }),
                )
                Button(onClick = vm::sendInput, enabled = connected, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text("Send")
                }
            }
        }
    }

    if (showDevices) {
        val devices = remember { vm.pairedDevices() }
        AlertDialog(
            onDismissRequest = { showDevices = false },
            confirmButton = { TextButton(onClick = { showDevices = false }) { Text("Close") } },
            title = { Text("Paired devices") },
            text = {
                when {
                    devices == null -> Text("Bluetooth permission missing. Tap Connect once to grant it, then reopen this list.")
                    devices.isEmpty() -> Text("No paired devices. Pair the HC-05 in Android Bluetooth settings first (PIN 1234 or 0000).")
                    else -> LazyColumn {
                        items(devices, key = { it.address }) { d ->
                            ListItem(
                                headlineContent = { Text(d.name) },
                                supportingContent = { Text(d.address) },
                                modifier = Modifier.clickable {
                                    vm.selectDevice(d)
                                    showDevices = false
                                },
                            )
                        }
                    }
                }
            },
        )
    }
}
