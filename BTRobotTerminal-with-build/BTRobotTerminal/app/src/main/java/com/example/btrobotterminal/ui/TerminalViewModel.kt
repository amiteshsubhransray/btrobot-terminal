package com.example.btrobotterminal.ui

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.btrobotterminal.BtRobotApp
import com.example.btrobotterminal.bluetooth.PairedDevice
import com.example.btrobotterminal.domain.Macro
import com.example.btrobotterminal.domain.macros
import com.example.btrobotterminal.service.SerialService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TerminalViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as BtRobotApp).container
    private val session = c.session

    val settings = session.settings
    val lines = session.lines
    val connState = session.state
    val bytesRx = c.transport.bytesRx
    val bytesTx = c.transport.bytesTx

    val macros: StateFlow<List<Macro>> = c.config.config
        .map { it.macros() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, c.config.config.value.macros())

    private val _input = MutableStateFlow("")
    val input = _input.asStateFlow()

    fun setInput(s: String) { _input.value = s }

    fun sendInput() {
        session.send(_input.value)
        if (settings.value.clearSend) _input.value = ""
    }

    /** Phase 1: tap sends the macro value once (action 0 / mode 0). Repeat engine arrives in Phase 2. */
    fun sendMacro(m: Macro) = session.send(m.value)

    fun clearLog() = session.clear()
    fun postStatus(msg: String) = session.postStatus(msg)

    fun connect() {
        val s = settings.value
        if (s.deviceLe) session.postStatus("BLE mode is not implemented in this build; using Classic SPP.")
        c.transport.connect(s.deviceAddress, s.deviceName)
        try {
            val app = getApplication<Application>()
            ContextCompat.startForegroundService(app, Intent(app, SerialService::class.java))
        } catch (e: Exception) {
            session.postStatus("Could not start foreground service: ${e.message}")
        }
    }

    fun disconnect() = c.transport.disconnect()

    fun pairedDevices(): List<PairedDevice>? = c.pairedDevices.list()

    fun selectDevice(d: PairedDevice) {
        viewModelScope.launch {
            c.config.update("pref_device_name" to d.name, "pref_device_address" to d.address)
        }
    }
}
