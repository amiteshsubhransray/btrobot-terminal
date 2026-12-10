package com.example.btrobotterminal.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context

data class PairedDevice(val name: String, val address: String)

class PairedDevices(private val context: Context) {
    /** Returns null when the Bluetooth permission is missing. */
    @SuppressLint("MissingPermission")
    fun list(): List<PairedDevice>? {
        if (!BtPermissions.hasConnect(context)) return null
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return emptyList()
        return try {
            adapter.bondedDevices.orEmpty()
                .map { PairedDevice(it.name ?: it.address, it.address) }
                .sortedBy { it.name.lowercase() }
        } catch (e: SecurityException) {
            null
        }
    }
}
