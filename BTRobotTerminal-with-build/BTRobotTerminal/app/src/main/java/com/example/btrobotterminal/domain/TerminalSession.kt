package com.example.btrobotterminal.domain

import com.example.btrobotterminal.bluetooth.ConnState
import com.example.btrobotterminal.bluetooth.SerialTransport
import com.example.btrobotterminal.config.AppConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

/**
 * App-scoped receive/send pipeline. Lives outside the Activity so data keeps flowing into the
 * log while the foreground service holds the connection and the UI is gone.
 * Must be driven from a single-threaded scope (Dispatchers.Main.immediate).
 */
class TerminalSession(
    private val transport: SerialTransport,
    config: StateFlow<AppConfig>,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    val settings: StateFlow<TerminalSettings> = config
        .map { TerminalSettings.from(it) }
        .stateIn(scope, SharingStarted.Eagerly, TerminalSettings.from(config.value))

    val state: StateFlow<ConnState> = transport.state

    private val buffer = LogBuffer(settings.value.receiveBufferSize)
    private val _lines = MutableStateFlow<List<LogLine>>(emptyList())
    val lines: StateFlow<List<LogLine>> = _lines.asStateFlow()

    private var nextId = 0L
    private var decoder = StreamDecoder(settings.value.charset)
    private var splitter = LineSplitter(settings.value.receiveNewline)
    private var flushJob: Job? = null
    private val sendMutex = Mutex()
    private var sawFirstState = false

    init {
        scope.launch {
            settings.collect { s ->
                buffer.maxChars = s.receiveBufferSize
                if (decoder.charset != s.charset) decoder = StreamDecoder(s.charset)
                if (splitter.mode != s.receiveNewline) {
                    flushPending()
                    splitter = LineSplitter(s.receiveNewline)
                }
                _lines.value = buffer.snapshot()
            }
        }
        scope.launch { transport.rx.collect { onRx(it) } }
        scope.launch { transport.events.collect { postStatus(it) } }
        scope.launch { transport.state.collect { onState(it) } }
    }

    fun postStatus(text: String) = addLine(LogKind.STATUS, text)

    fun clear() {
        buffer.clear()
        _lines.value = emptyList()
    }

    /** Fire-and-forget send; failures are reported as status lines. */
    fun send(text: String) {
        scope.launch { sendText(text) }
    }

    suspend fun sendText(text: String): Boolean = try {
        val s = settings.value
        sendMutex.withLock {
            SerialSender(transport).send(text, s) { addLine(LogKind.TX, it) }
        }
        true
    } catch (e: IOException) {
        postStatus("Send failed: ${e.message ?: "I/O error"}")
        false
    }

    private fun onRx(bytes: ByteArray) {
        val text = decoder.decode(bytes)
        if (text.isEmpty()) return
        splitter.feed(text).forEach { addLine(LogKind.RX, it) }
        flushJob?.cancel()
        if (splitter.hasPending) {
            flushJob = scope.launch {
                delay(PARTIAL_FLUSH_MS)
                flushPending()
            }
        }
    }

    private fun flushPending() {
        flushJob?.cancel()
        splitter.flush()?.let { addLine(LogKind.RX, it) }
    }

    private fun onState(st: ConnState) {
        when (st) {
            ConnState.Disconnected -> {
                flushPending()
                if (sawFirstState) postStatus("Disconnected")
            }
            ConnState.Connecting -> postStatus("Connecting to ${settings.value.deviceName} (${settings.value.deviceAddress})…")
            is ConnState.Connected -> postStatus("Connected to ${st.name}")
            is ConnState.Error -> {
                flushPending()
                postStatus("Error: ${st.message}")
            }
        }
        sawFirstState = true
    }

    private fun addLine(kind: LogKind, text: String) {
        buffer.add(LogLine(nextId++, clock(), kind, text))
        _lines.value = buffer.snapshot()
    }

    companion object {
        const val PARTIAL_FLUSH_MS = 250L
    }
}
