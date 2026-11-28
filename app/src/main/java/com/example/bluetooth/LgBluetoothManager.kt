package com.example.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager as AndroidBluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.model.CommandTransmissionRecord
import com.example.model.DiscoverabilityState
import com.example.model.DiscoveredBluetoothDevice
import com.example.model.HidConnectionState
import com.example.model.HidDescriptorMode
import com.example.model.HidProxyState
import com.example.model.HidRegistrationState
import com.example.model.PairedBluetoothDevice
import com.example.model.RemoteCommand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Unified Bluetooth manager for LG 32LQ640BPTA (webOS 22) remote control.
 *
 * Coordinates:
 * 1. Real nearby Bluetooth Classic device scanning (`BluetoothAdapter.startDiscovery()` + `ACTION_FOUND`).
 * 2. Official Android pairing (`BluetoothDevice.createBond()`) & paired device enumeration.
 * 3. Bluetooth HID Device connection state (`BluetoothHidController`).
 * 4. Standard HID command transmission (`RemoteCommandManager`) with stuck-key safety.
 *
 * Strictly Bluetooth-only — never fabricates devices, connections, or TV responses.
 */
class LgBluetoothManager(
    context: Context,
    private val onAdapterStateChanged: (enabled: Boolean) -> Unit = {}
) {

    private val appContext = context.applicationContext
    private val systemBluetoothManager: AndroidBluetoothManager? =
        appContext.getSystemService(AndroidBluetoothManager::class.java)
    private val bluetoothAdapter: BluetoothAdapter?
        get() = systemBluetoothManager?.adapter

    val hidController: BluetoothHidController = BluetoothHidController(appContext)
    val commandManager: RemoteCommandManager = RemoteCommandManager(hidController)
    val pairingManager: BluetoothPairingManager = BluetoothPairingManager(
        context = appContext,
        onAdapterStateChanged = { enabled ->
            if (!enabled) {
                _isScanning.value = false
                _discoveredDevices.value = emptyList()
            }
            onAdapterStateChanged(enabled)
        }
    )

    // Exposed live connection & Bluetooth stack streams
    val hidProxyState: StateFlow<HidProxyState> = hidController.hidProxyState
    val registrationState: StateFlow<HidRegistrationState> = hidController.registrationState
    val connectionState: StateFlow<HidConnectionState> = hidController.connectionState
    val descriptorMode: StateFlow<HidDescriptorMode> = hidController.descriptorMode
    val connectedDeviceName: StateFlow<String?> = hidController.connectedDeviceName
    val connectedDeviceAddress: StateFlow<String?> = hidController.connectedDeviceAddress
    val isBluetoothEnabled: StateFlow<Boolean> = pairingManager.isBluetoothEnabled
    val discoverabilityState: StateFlow<DiscoverabilityState> = pairingManager.discoverabilityState
    val pairedDevices: StateFlow<List<PairedBluetoothDevice>> = pairingManager.pairedDevices
    val hidError: StateFlow<String?> = hidController.lastError

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<DiscoveredBluetoothDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<DiscoveredBluetoothDevice>> = _discoveredDevices.asStateFlow()

    private val _scanStatusMessage = MutableStateFlow<String?>(null)
    val scanStatusMessage: StateFlow<String?> = _scanStatusMessage.asStateFlow()

    private val discoveredMap = LinkedHashMap<String, DiscoveredBluetoothDevice>()
    private var isDiscoveryReceiverRegistered = false

    private val discoveryReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_DISCOVERY_STARTED -> {
                    _isScanning.value = true
                    _scanStatusMessage.value = "Scanning nearby Bluetooth devices…"
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _isScanning.value = false
                    val count = discoveredMap.size
                    _scanStatusMessage.value = if (count == 0) {
                        "Scan finished: no discoverable nearby Bluetooth devices found. Put LG 32LQ640BPTA in Bluetooth pairing mode or use BT Settings."
                    } else {
                        "Scan finished: found $count nearby Bluetooth device(s)."
                    }
                }
                BluetoothDevice.ACTION_FOUND -> {
                    val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    if (device == null) return

                    val rssiShort = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE)
                    val rssi = if (rssiShort != Short.MIN_VALUE) rssiShort.toInt() else null

                    val rawName = try {
                        if (hasConnectPermission()) {
                            device.name?.takeIf { it.isNotBlank() } ?: "Unnamed Bluetooth Device"
                        } else {
                            "Bluetooth Device"
                        }
                    } catch (_: SecurityException) {
                        "Bluetooth Device"
                    }

                    val bondState = try {
                        if (hasConnectPermission()) device.bondState else BluetoothDevice.BOND_NONE
                    } catch (_: SecurityException) {
                        BluetoothDevice.BOND_NONE
                    }

                    val entry = DiscoveredBluetoothDevice(
                        name = rawName,
                        address = device.address,
                        rssiDbm = rssi,
                        isLikelyLgTv = isLikelyLgTvName(rawName),
                        isPaired = bondState == BluetoothDevice.BOND_BONDED,
                        bondStateLabel = when (bondState) {
                            BluetoothDevice.BOND_BONDED -> "Paired"
                            BluetoothDevice.BOND_BONDING -> "Pairing…"
                            else -> "Not Paired"
                        }
                    )
                    discoveredMap[device.address] = entry
                    _discoveredDevices.value = sortDiscoveredDevices(discoveredMap.values)
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    // Keep discovered list bond labels in sync when pairing completes
                    val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    val addr = device?.address ?: return
                    val existing = discoveredMap[addr] ?: return
                    val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE)
                    discoveredMap[addr] = existing.copy(
                        isPaired = bondState == BluetoothDevice.BOND_BONDED,
                        bondStateLabel = when (bondState) {
                            BluetoothDevice.BOND_BONDED -> "Paired"
                            BluetoothDevice.BOND_BONDING -> "Pairing…"
                            else -> "Not Paired"
                        }
                    )
                    _discoveredDevices.value = sortDiscoveredDevices(discoveredMap.values)
                }
            }
        }
    }

    fun start(preferredMode: HidDescriptorMode? = null) {
        registerDiscoveryReceiver()
        pairingManager.startMonitoring(hidController.connectedDeviceAddress.value)
        hidController.initializeProfileProxy(preferredMode)
    }

    fun refreshState() {
        pairingManager.refreshDiscoverabilityState()
        pairingManager.refreshPairedDevices(hidController.connectedDeviceAddress.value)
        if (hidController.hidProxyState.value != HidProxyState.AVAILABLE) {
            hidController.initializeProfileProxy(hidController.descriptorMode.value)
        }
    }

    fun refreshPairedDevices(connectedAddress: String? = hidController.connectedDeviceAddress.value) {
        pairingManager.refreshDiscoverabilityState()
        pairingManager.refreshPairedDevices(connectedAddress)
    }

    /**
     * Initiates real Bluetooth Classic discovery via [BluetoothAdapter.startDiscovery].
     */
    @SuppressLint("MissingPermission")
    fun startDeviceScan(): Boolean {
        val adapter = bluetoothAdapter
        if (adapter == null) {
            _scanStatusMessage.value = "No Bluetooth adapter available on this phone."
            return false
        }
        if (!adapter.isEnabled) {
            _scanStatusMessage.value = "Turn on Bluetooth before scanning for nearby TVs."
            return false
        }
        if (!hasScanPermission()) {
            _scanStatusMessage.value = "Grant Bluetooth Scan permission before scanning nearby devices."
            return false
        }

        registerDiscoveryReceiver()
        discoveredMap.clear()
        _discoveredDevices.value = emptyList()

        return try {
            if (adapter.isDiscovering) {
                adapter.cancelDiscovery()
            }
            val started = adapter.startDiscovery()
            _isScanning.value = started
            _scanStatusMessage.value = if (started) {
                "Scanning nearby Bluetooth devices (12s window)…"
            } else {
                "Bluetooth discovery could not start. Check Bluetooth settings or pair directly via BT Settings."
            }
            started
        } catch (e: SecurityException) {
            _isScanning.value = false
            _scanStatusMessage.value = "Bluetooth scan permission denied: ${e.message}"
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun stopDeviceScan() {
        val adapter = bluetoothAdapter ?: return
        if (!hasScanPermission()) {
            _isScanning.value = false
            return
        }
        try {
            if (adapter.isDiscovering) {
                adapter.cancelDiscovery()
            }
        } catch (_: SecurityException) {
            // Ignore when permission revoked
        } finally {
            _isScanning.value = false
        }
    }

    /**
     * Triggers standard Android OS pairing (`createBond()`) with a discovered device.
     * Never bypasses TV/phone pairing authorization.
     */
    @SuppressLint("MissingPermission")
    fun pairDevice(address: String): Boolean {
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            _scanStatusMessage.value = "Turn on Bluetooth before pairing."
            return false
        }
        if (!hasConnectPermission()) {
            _scanStatusMessage.value = "Grant Bluetooth Connect permission before pairing."
            return false
        }

        stopDeviceScan()

        val device = try {
            adapter.getRemoteDevice(address)
        } catch (_: IllegalArgumentException) {
            _scanStatusMessage.value = "Invalid Bluetooth address: $address"
            return false
        }

        return try {
            if (device.bondState == BluetoothDevice.BOND_BONDED) {
                _scanStatusMessage.value = "Device is already paired. Connecting via Bluetooth HID…"
                hidController.connectByAddress(address)
            } else {
                val started = device.createBond()
                _scanStatusMessage.value = if (started) {
                    "Pairing requested — accept the PIN prompt on both your phone and LG TV."
                } else {
                    "Could not initiate bonding directly. Use BT Settings to pair your LG TV."
                }
                started
            }
        } catch (e: SecurityException) {
            _scanStatusMessage.value = "Bluetooth Connect permission required to pair: ${e.message}"
            false
        }
    }

    fun initializeHidProfile(mode: HidDescriptorMode = hidController.descriptorMode.value) {
        hidController.initializeProfileProxy(mode)
    }

    fun registerHidApp(mode: HidDescriptorMode = hidController.descriptorMode.value): Boolean {
        return hidController.registerHidApp(mode)
    }

    fun unregisterHidApp(): Boolean = hidController.unregisterHidApp()

    fun switchDescriptorMode(mode: HidDescriptorMode) {
        hidController.switchDescriptorMode(mode)
    }

    fun connect(address: String): Boolean {
        // Always cancel discovery before initiating HID L2CAP connection
        stopDeviceScan()
        return hidController.connectByAddress(address)
    }

    fun disconnect(): Boolean = hidController.disconnect()

    fun isHidConnected(): Boolean = hidController.isHidConnected()

    // --- Basic & Advanced HID Command Sending ---

    suspend fun sendCommand(command: RemoteCommand): CommandTransmissionRecord {
        return commandManager.sendTap(command)
    }

    suspend fun sendRawKeyboardKey(
        label: String,
        usageCode: Int,
        modifierMask: Int = HidKeyboardReport.MOD_NONE
    ): CommandTransmissionRecord {
        return commandManager.sendRawKeyboardKey(label, usageCode, modifierMask)
    }

    suspend fun sendText(text: String): CommandTransmissionRecord {
        return commandManager.sendText(text)
    }

    suspend fun releaseActiveKey() {
        commandManager.releaseActiveKey()
    }

    suspend fun releaseAllKeys(): CommandTransmissionRecord {
        return commandManager.releaseAllKeys()
    }

    fun releaseAllReportsImmediate(): Boolean = hidController.releaseAllReports()

    suspend fun probeActiveChannels(): SmartCommandDatabase.ChannelProbeSnapshot {
        return commandManager.probeActiveChannels()
    }

    fun createEnableBluetoothIntent(): Intent = pairingManager.createEnableBluetoothIntent()
    fun createDiscoverableIntent(durationSeconds: Int = 120): Intent =
        pairingManager.createDiscoverableIntent(durationSeconds)
    fun createBluetoothSettingsIntent(): Intent = pairingManager.createBluetoothSettingsIntent()

    fun close() {
        stopDeviceScan()
        unregisterDiscoveryReceiver()
        pairingManager.stopMonitoring()
        hidController.close()
    }

    private fun registerDiscoveryReceiver() {
        if (isDiscoveryReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(
            appContext,
            discoveryReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        isDiscoveryReceiverRegistered = true
    }

    private fun unregisterDiscoveryReceiver() {
        if (!isDiscoveryReceiverRegistered) return
        try {
            appContext.unregisterReceiver(discoveryReceiver)
        } catch (_: IllegalArgumentException) {
            // Already unregistered
        }
        isDiscoveryReceiverRegistered = false
    }

    private fun hasScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_SCAN
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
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

    companion object {
        fun isLikelyLgTvName(name: String): Boolean {
            val lower = name.lowercase()
            return lower.contains("lg") ||
                lower.contains("webos") ||
                lower.contains("32lq") ||
                lower.contains("tv")
        }

        fun sortDiscoveredDevices(
            devices: Collection<DiscoveredBluetoothDevice>
        ): List<DiscoveredBluetoothDevice> {
            return devices.sortedWith(
                compareByDescending<DiscoveredBluetoothDevice> { it.isLikelyLgTv }
                    .thenByDescending { it.isPaired }
                    .thenByDescending { it.rssiDbm ?: Int.MIN_VALUE }
                    .thenBy { it.name.lowercase() }
            )
        }
    }
}
