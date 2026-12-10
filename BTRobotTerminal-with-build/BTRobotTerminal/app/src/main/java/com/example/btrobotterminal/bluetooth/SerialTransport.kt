package com.example.btrobotterminal.bluetooth

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

sealed interface ConnState {
    data object Disconnected : ConnState
    data object Connecting : ConnState
    data class Connected(val name: String, val address: String) : ConnState
    data class Error(val message: String) : ConnState
}

/** Byte-level link. Classic SPP now; BLE and a loopback/mock implementation can plug in later. */
interface SerialTransport {
    val state: StateFlow<ConnState>
    val rx: SharedFlow<ByteArray>
    val events: SharedFlow<String>
    val bytesRx: StateFlow<Long>
    val bytesTx: StateFlow<Long>

    /** Non-blocking; progress is reported through [state]. */
    fun connect(address: String, label: String?)
    fun disconnect()

    /** Throws java.io.IOException when not connected or the write fails. */
    suspend fun write(bytes: ByteArray)
}
