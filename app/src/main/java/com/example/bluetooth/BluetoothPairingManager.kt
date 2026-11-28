package com.example.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.model.DiscoverabilityState
import com.example.model.PairedBluetoothDevice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages real Bluetooth adapter monitoring, discoverability state,
 * paired/bonded device enumeration, and standard Android Bluetooth Settings intents.
 * Never fabricates or hardcodes TV entries.
 */
class BluetoothPairingManager(
    private val context: Context,
    private val onAdapterStateChanged: (enabled: Boolean) -> Unit
) {

    private val appContext = context.applicationContext
    private val bluetoothManager: BluetoothManager? =
        appContext.getSystemService(BluetoothManager::class.java)
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val _isBluetoothEnabled = MutableStateFlow(bluetoothAdapter?.isEnabled == true)
    val isBluetoothEnabled: StateFlow<Boolean> = _isBluetoothEnabled.asStateFlow()

    private val _discoverabilityState = MutableStateFlow(DiscoverabilityState.NONE)
    val discoverabilityState: StateFlow<DiscoverabilityState> = _discoverabilityState.asStateFlow()

    private val _pairedDevices = MutableStateFlow<List<PairedBluetoothDevice>>(emptyList())
    val pairedDevices: StateFlow<List<PairedBluetoothDevice>> = _pairedDevices.asStateFlow()

    private var isReceiverRegistered = false

    private val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    val enabled = state == BluetoothAdapter.STATE_ON
                    _isBluetoothEnabled.value = enabled
                    refreshDiscoverabilityState()
                    refreshPairedDevices(null)
                    onAdapterStateChanged(enabled)
                }
                BluetoothAdapter.ACTION_SCAN_MODE_CHANGED -> {
                    val mode = intent.getIntExtra(
                        BluetoothAdapter.EXTRA_SCAN_MODE,
                        BluetoothAdapter.SCAN_MODE_NONE
                    )
                    _discoverabilityState.value = mapScanMode(mode)
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    refreshPairedDevices(null)
                }
            }
        }
    }

    fun startMonitoring(connectedAddress: String?) {
        if (!isReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(BluetoothAdapter.ACTION_SCAN_MODE_CHANGED)
                addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            }
            ContextCompat.registerReceiver(
                appContext,
                bluetoothReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            isReceiverRegistered = true
        }
        _isBluetoothEnabled.value = bluetoothAdapter?.isEnabled == true
        refreshDiscoverabilityState()
        refreshPairedDevices(connectedAddress)
    }

    fun stopMonitoring() {
        if (isReceiverRegistered) {
            try {
                appContext.unregisterReceiver(bluetoothReceiver)
            } catch (_: IllegalArgumentException) {
                // Already unregistered
            }
            isReceiverRegistered = false
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshDiscoverabilityState() {
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled || !hasConnectPermission()) {
            _discoverabilityState.value = DiscoverabilityState.NONE
            return
        }
        val mode = try {
            adapter.scanMode
        } catch (_: SecurityException) {
            BluetoothAdapter.SCAN_MODE_NONE
        }
        _discoverabilityState.value = mapScanMode(mode)
    }

    @SuppressLint("MissingPermission")
    fun refreshPairedDevices(connectedAddress: String?) {
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled || !hasConnectPermission()) {
            _pairedDevices.value = emptyList()
            return
        }

        val bonded = try {
            adapter.bondedDevices.orEmpty()
        } catch (_: SecurityException) {
            emptySet()
        }

        val mapped = bonded.map { device ->
            val rawName = try {
                device.name?.takeIf { it.isNotBlank() } ?: "Unnamed Bluetooth Device"
            } catch (_: SecurityException) {
                "Bluetooth Device"
            }
            val lower = rawName.lowercase()
            val likelyLg = lower.contains("lg") ||
                lower.contains("webos") ||
                lower.contains("32lq") ||
                lower.contains("tv")

            val bondLabel = when (device.bondState) {
                BluetoothDevice.BOND_BONDED -> "Paired"
                BluetoothDevice.BOND_BONDING -> "Pairing…"
                else -> "Not Paired"
            }

            PairedBluetoothDevice(
                name = rawName,
                address = device.address,
                isLikelyLgTv = likelyLg,
                isConnected = connectedAddress != null && device.address.equals(connectedAddress, ignoreCase = true),
                bondStateLabel = bondLabel
            )
        }.sortedWith(
            compareByDescending<PairedBluetoothDevice> { it.isConnected }
                .thenByDescending { it.isLikelyLgTv }
                .thenBy { it.name.lowercase() }
        )

        _pairedDevices.value = mapped
    }

    fun createEnableBluetoothIntent(): Intent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)

    fun createDiscoverableIntent(durationSeconds: Int = 120): Intent =
        Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
            putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, durationSeconds)
        }

    fun createBluetoothSettingsIntent(): Intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS)

    private fun mapScanMode(scanMode: Int): DiscoverabilityState = when (scanMode) {
        BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE -> DiscoverabilityState.DISCOVERABLE
        BluetoothAdapter.SCAN_MODE_CONNECTABLE -> DiscoverabilityState.CONNECTABLE
        else -> DiscoverabilityState.NONE
    }

    private fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}
