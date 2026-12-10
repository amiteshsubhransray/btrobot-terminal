package com.example.btrobotterminal

import android.app.Application
import android.content.Context
import com.example.btrobotterminal.bluetooth.BluetoothSerialClient
import com.example.btrobotterminal.bluetooth.PairedDevices
import com.example.btrobotterminal.bluetooth.SerialTransport
import com.example.btrobotterminal.config.ConfigRepository
import com.example.btrobotterminal.domain.TerminalSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Manual DI root; swap [transport] for a loopback/BLE implementation without touching the UI. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val config = ConfigRepository(appContext, appScope)
    val transport: SerialTransport = BluetoothSerialClient(appContext, appScope)
    val session = TerminalSession(transport, config.config, appScope)
    val pairedDevices = PairedDevices(appContext)
}

class BtRobotApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
