package com.example.btrobotterminal.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.OutputStream
import java.util.UUID

private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

private class BtConnectException(message: String) : Exception(message)

/** Classic Bluetooth SPP/RFCOMM transport. All socket I/O runs on Dispatchers.IO. */
@SuppressLint("MissingPermission") // guarded by BtPermissions.hasConnect() in run()
class BluetoothSerialClient(
    context: Context,
    private val scope: CoroutineScope,
) : SerialTransport {

    private val appContext = context.applicationContext

    private val _state = MutableStateFlow<ConnState>(ConnState.Disconnected)
    override val state: StateFlow<ConnState> = _state.asStateFlow()

    private val _rx = MutableSharedFlow<ByteArray>(extraBufferCapacity = 512, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    override val rx: SharedFlow<ByteArray> = _rx.asSharedFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    override val events: SharedFlow<String> = _events.asSharedFlow()

    private val _bytesRx = MutableStateFlow(0L)
    override val bytesRx: StateFlow<Long> = _bytesRx.asStateFlow()
    private val _bytesTx = MutableStateFlow(0L)
    override val bytesTx: StateFlow<Long> = _bytesTx.asStateFlow()

    private val writeMutex = Mutex()
    @Volatile private var socket: BluetoothSocket? = null
    @Volatile private var output: OutputStream? = null
    @Volatile private var userStop = false
    private var job: Job? = null

    override fun connect(address: String, label: String?) {
        if (job?.isActive == true) return
        userStop = false
        _bytesRx.value = 0
        _bytesTx.value = 0
        _state.value = ConnState.Connecting
        job = scope.launch(Dispatchers.IO) { run(address.trim().uppercase(), label) }
    }

    override fun disconnect() {
        userStop = true
        closeQuietly(socket) // unblocks connect()/read(); run()'s finally publishes Disconnected
        if (job?.isActive != true) _state.value = ConnState.Disconnected
    }

    override suspend fun write(bytes: ByteArray) {
        withContext(Dispatchers.IO) {
            writeMutex.withLock {
                val o = output ?: throw IOException("Not connected")
                o.write(bytes)
                o.flush()
                _bytesTx.value += bytes.size
            }
        }
    }

    private suspend fun run(address: String, label: String?) {
        val display = label?.takeIf { it.isNotBlank() } ?: address
        var s: BluetoothSocket? = null
        try {
            if (!BtPermissions.hasConnect(appContext)) {
                throw BtConnectException("Bluetooth permission denied. Allow \"Nearby devices\" for this app and retry.")
            }
            val adapter = appContext.getSystemService(BluetoothManager::class.java)?.adapter
                ?: throw BtConnectException("This device has no Bluetooth adapter.")
            if (!adapter.isEnabled) throw BtConnectException("Bluetooth is turned off. Enable it and retry.")
            if (!BluetoothAdapter.checkBluetoothAddress(address)) {
                throw BtConnectException("Invalid device address \"$address\". Pick a device in Devices.")
            }
            val device = adapter.getRemoteDevice(address)
            if (device.bondState != BluetoothDevice.BOND_BONDED) {
                _events.tryEmit("Device is not paired yet; Android may ask for a PIN (HC-05 default: 1234 or 0000).")
            }
            adapter.cancelDiscovery()

            s = try {
                openSocket(device)
            } catch (e: IOException) {
                if (userStop) throw e
                throw BtConnectException(describeConnectFailure(e, display))
            }
            if (userStop) throw IOException("cancelled")

            output = s.outputStream
            _state.value = ConnState.Connected(display, address)

            val input = s.inputStream
            val buf = ByteArray(1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                if (n > 0) {
                    _bytesRx.value += n
                    _rx.tryEmit(buf.copyOf(n))
                }
            }
            if (!userStop) _state.value = ConnState.Error("$display closed the connection (powered off or out of range?).")
        } catch (e: CancellationException) {
            throw e
        } catch (e: BtConnectException) {
            _state.value = ConnState.Error(e.message ?: "Connection failed")
        } catch (e: SecurityException) {
            _state.value = ConnState.Error("Bluetooth permission denied. Allow \"Nearby devices\" and retry.")
        } catch (e: IOException) {
            if (!userStop) _state.value = ConnState.Error("Connection to $display lost: ${e.message ?: "I/O error"}")
        } catch (e: Exception) {
            _state.value = ConnState.Error("Unexpected error: ${e.message ?: e.javaClass.simpleName}")
        } finally {
            closeQuietly(s ?: socket)
            socket = null
            output = null
            if (userStop) _state.value = ConnState.Disconnected
        }
    }

    /** Standard SPP socket first; HC-05 clones that reject it get the reflective RFCOMM channel-1 fallback. */
    private fun openSocket(device: BluetoothDevice): BluetoothSocket {
        val firstError: IOException = try {
            val s = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket = s
            s.connect()
            return s
        } catch (e: IOException) {
            closeQuietly(socket)
            e
        }
        if (userStop) throw firstError
        _events.tryEmit("Standard SPP connect failed (${firstError.message}); retrying on RFCOMM channel 1.")
        try {
            val m = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
            val s = m.invoke(device, 1) as BluetoothSocket
            socket = s
            s.connect()
            return s
        } catch (e: Exception) {
            closeQuietly(socket)
            throw firstError
        }
    }

    private fun describeConnectFailure(e: IOException, name: String): String {
        val m = e.message.orEmpty()
        return when {
            m.contains("timeout", ignoreCase = true) -> "Timed out connecting to $name. Is it in range?"
            else -> "Could not connect to $name. Check that it is powered on, in range, paired (PIN 1234 or 0000) and not connected to another phone."
        }
    }

    private fun closeQuietly(s: BluetoothSocket?) {
        try { s?.close() } catch (e: IOException) { }
    }
}
