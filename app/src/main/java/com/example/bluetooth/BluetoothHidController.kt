package com.example.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.model.HidConnectionState
import com.example.model.HidDescriptorMode
import com.example.model.HidProxyState
import com.example.model.HidRegistrationState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Abstraction over low-level HID report transmission so RemoteCommandManager
 * can be rigorously unit tested without physical Bluetooth hardware.
 */
interface HidReportTransmitter {
    fun isHidConnected(): Boolean
    fun activeDescriptorMode(): HidDescriptorMode
    fun sendHidReport(reportId: Int, data: ByteArray): Boolean
}

/**
 * Manages the native Android BluetoothHidDevice profile lifecycle:
 * - Acquires BluetoothProfile.HID_DEVICE proxy
 * - Registers SDP HID application (Composite or Keyboard-Only Safe Mode)
 * - Initiates and monitors HID Host connections to the LG 32LQ640BPTA TV
 * - Sends real Keyboard & Consumer Control HID input reports
 * - Handles host GET_REPORT / SET_REPORT handshakes and clean teardown
 */
class BluetoothHidController(
    private val context: Context
) : HidReportTransmitter {

    private val appContext = context.applicationContext
    private val bluetoothManager: BluetoothManager? =
        appContext.getSystemService(BluetoothManager::class.java)
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val callbackExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var hidDeviceProxy: BluetoothHidDevice? = null

    @Volatile
    private var connectedDevice: BluetoothDevice? = null

    @Volatile
    private var pendingReconnectAddress: String? = null

    @Volatile
    private var reregisterAfterUnregister: Boolean = false

    private var proxyWatchdogJob: Job? = null

    private val _hidProxyState = MutableStateFlow(HidProxyState.CHECKING)
    val hidProxyState: StateFlow<HidProxyState> = _hidProxyState.asStateFlow()

    private val _registrationState = MutableStateFlow(HidRegistrationState.UNREGISTERED)
    val registrationState: StateFlow<HidRegistrationState> = _registrationState.asStateFlow()

    private val _connectionState = MutableStateFlow(HidConnectionState.DISCONNECTED)
    val connectionState: StateFlow<HidConnectionState> = _connectionState.asStateFlow()

    private val _descriptorMode = MutableStateFlow(HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD)
    val descriptorMode: StateFlow<HidDescriptorMode> = _descriptorMode.asStateFlow()

    private val _connectedDeviceName = MutableStateFlow<String?>(null)
    val connectedDeviceName: StateFlow<String?> = _connectedDeviceName.asStateFlow()

    private val _connectedDeviceAddress = MutableStateFlow<String?>(null)
    val connectedDeviceAddress: StateFlow<String?> = _connectedDeviceAddress.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val hidCallback = BluetoothHidCallback(
        onAppRegistrationChanged = { pluggedDevice, registered ->
            if (registered) {
                _registrationState.value = HidRegistrationState.REGISTERED
                _lastError.value = null
                val targetAddress = pendingReconnectAddress
                if (targetAddress != null) {
                    pendingReconnectAddress = null
                    connectByAddress(targetAddress)
                } else if (pluggedDevice != null && _connectionState.value == HidConnectionState.DISCONNECTED) {
                    // Record plugged host if already connected
                    syncConnectedDeviceState(pluggedDevice)
                }
            } else {
                _registrationState.value = HidRegistrationState.UNREGISTERED
                connectedDevice = null
                _connectedDeviceName.value = null
                _connectedDeviceAddress.value = null
                _connectionState.value = HidConnectionState.DISCONNECTED

                if (reregisterAfterUnregister) {
                    reregisterAfterUnregister = false
                    scope.launch {
                        delay(200L)
                        registerHidApp(_descriptorMode.value)
                    }
                }
            }
        },
        onHostConnectionStateChanged = { device, state ->
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectedDevice = device
                    _connectionState.value = HidConnectionState.CONNECTED
                    _connectedDeviceAddress.value = device?.address
                    _connectedDeviceName.value = safeDeviceName(device)
                    _lastError.value = null
                }
                BluetoothProfile.STATE_CONNECTING -> {
                    _connectionState.value = HidConnectionState.CONNECTING
                    _connectedDeviceAddress.value = device?.address
                    _connectedDeviceName.value = safeDeviceName(device)
                }
                BluetoothProfile.STATE_DISCONNECTING -> {
                    _connectionState.value = HidConnectionState.DISCONNECTING
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (connectedDevice?.address == device?.address || device == null) {
                        connectedDevice = null
                        _connectedDeviceName.value = null
                        _connectedDeviceAddress.value = null
                    }
                    _connectionState.value = HidConnectionState.DISCONNECTED
                }
            }
        },
        onGetReportRequested = { device, type, id, _ ->
            handleGetReport(device, type, id)
        },
        onSetReportRequested = { device, _, _, _ ->
            handleSetReport(device)
        },
        onVirtualCableUnplugged = { _ ->
            connectedDevice = null
            _connectedDeviceName.value = null
            _connectedDeviceAddress.value = null
            _connectionState.value = HidConnectionState.DISCONNECTED
            _lastError.value = "TV unplugged virtual HID cable. Re-pair or reconnect from Pairing screen."
        }
    )

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile == BluetoothProfile.HID_DEVICE && proxy is BluetoothHidDevice) {
                proxyWatchdogJob?.cancel()
                hidDeviceProxy = proxy
                _hidProxyState.value = HidProxyState.AVAILABLE
                _lastError.value = null
                Log.i(TAG, "BluetoothHidDevice profile proxy connected.")
                registerHidApp(_descriptorMode.value)
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                Log.w(TAG, "BluetoothHidDevice profile proxy disconnected.")
                hidDeviceProxy = null
                connectedDevice = null
                _registrationState.value = HidRegistrationState.UNREGISTERED
                _connectionState.value = HidConnectionState.DISCONNECTED
                _connectedDeviceName.value = null
                _connectedDeviceAddress.value = null
                _hidProxyState.value = HidProxyState.UNAVAILABLE
            }
        }
    }

    fun initializeProfileProxy(preferredMode: HidDescriptorMode? = null) {
        if (preferredMode != null) {
            _descriptorMode.value = preferredMode
        }

        val adapter = bluetoothAdapter
        if (adapter == null) {
            _hidProxyState.value = HidProxyState.UNAVAILABLE
            _lastError.value = "No Bluetooth hardware adapter detected on this device."
            return
        }

        if (!adapter.isEnabled) {
            _hidProxyState.value = HidProxyState.CHECKING
            _registrationState.value = HidRegistrationState.UNREGISTERED
            _connectionState.value = HidConnectionState.DISCONNECTED
            return
        }

        if (!hasBluetoothConnectPermission()) {
            _lastError.value = "Bluetooth Connect permission is required before accessing HID Device profile."
            return
        }

        if (hidDeviceProxy != null) {
            _hidProxyState.value = HidProxyState.AVAILABLE
            if (_registrationState.value == HidRegistrationState.UNREGISTERED) {
                registerHidApp(_descriptorMode.value)
            }
            return
        }

        _hidProxyState.value = HidProxyState.CHECKING
        val requested = try {
            adapter.getProfileProxy(appContext, profileListener, BluetoothProfile.HID_DEVICE)
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException requesting HID_DEVICE proxy", e)
            _lastError.value = "Permission denied while requesting Bluetooth HID Device profile."
            false
        } catch (e: Exception) {
            Log.e(TAG, "Error requesting HID_DEVICE proxy", e)
            _lastError.value = "Failed to query Bluetooth HID Device profile: ${e.message}"
            false
        }

        if (!requested) {
            _hidProxyState.value = HidProxyState.UNAVAILABLE
            _lastError.value =
                "Bluetooth HID Device profile (BluetoothProfile.HID_DEVICE) is not supported by this phone's Bluetooth stack."
            return
        }

        // Guard against OEM stacks where getProfileProxy returns true but never binds
        proxyWatchdogJob?.cancel()
        proxyWatchdogJob = scope.launch {
            delay(4000L)
            if (hidDeviceProxy == null && _hidProxyState.value == HidProxyState.CHECKING) {
                _hidProxyState.value = HidProxyState.UNAVAILABLE
                _lastError.value =
                    "HID Device service did not respond within 4 seconds. This phone firmware may disable Bluetooth HID Device mode even though Bluetooth audio works."
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun registerHidApp(mode: HidDescriptorMode = _descriptorMode.value): Boolean {
        _descriptorMode.value = mode
        val proxy = hidDeviceProxy
        if (proxy == null) {
            _lastError.value = "HID Device profile proxy is not bound yet."
            return false
        }
        if (!hasBluetoothConnectPermission()) {
            _lastError.value = "Missing BLUETOOTH_CONNECT permission to register HID app."
            return false
        }

        _registrationState.value = HidRegistrationState.REGISTERING
        val sdpSettings = BluetoothHidDeviceAppSdpSettings(
            HidReportDescriptor.SDP_NAME,
            HidReportDescriptor.SDP_DESCRIPTION,
            HidReportDescriptor.SDP_PROVIDER,
            HidReportDescriptor.sdpSubclass(),
            HidReportDescriptor.descriptorFor(mode)
        )

        return try {
            val accepted = proxy.registerApp(sdpSettings, null, null, callbackExecutor, hidCallback)
            if (!accepted) {
                _registrationState.value = HidRegistrationState.FAILED
                _lastError.value =
                    "registerApp() returned false. Another HID app may be registered or this phone's stack blocked SDP HID registration."
            }
            accepted
        } catch (e: SecurityException) {
            _registrationState.value = HidRegistrationState.FAILED
            _lastError.value = "SecurityException during registerApp(): ${e.message}"
            false
        } catch (e: Exception) {
            _registrationState.value = HidRegistrationState.FAILED
            _lastError.value = "Unexpected error during registerApp(): ${e.message}"
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun switchDescriptorMode(newMode: HidDescriptorMode) {
        if (_descriptorMode.value == newMode && _registrationState.value == HidRegistrationState.REGISTERED) {
            return
        }
        val previousTv = connectedDevice?.address
        _descriptorMode.value = newMode
        if (hidDeviceProxy == null) {
            return
        }

        releaseAllReports()
        if (_registrationState.value == HidRegistrationState.REGISTERED) {
            pendingReconnectAddress = previousTv
            reregisterAfterUnregister = true
            unregisterHidApp()
        } else {
            pendingReconnectAddress = previousTv
            registerHidApp(newMode)
        }
    }

    @SuppressLint("MissingPermission")
    fun unregisterHidApp(): Boolean {
        val proxy = hidDeviceProxy ?: return false
        if (!hasBluetoothConnectPermission()) return false

        releaseAllReports()
        return try {
            val result = proxy.unregisterApp()
            if (!result) {
                _registrationState.value = HidRegistrationState.UNREGISTERED
            }
            result
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException unregistering HID app", e)
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun connectByAddress(address: String): Boolean {
        val adapter = bluetoothAdapter
        val proxy = hidDeviceProxy
        if (adapter == null || !adapter.isEnabled) {
            _lastError.value = "Turn on Bluetooth before connecting."
            return false
        }
        if (proxy == null) {
            _lastError.value = "Bluetooth HID Device profile is unavailable."
            return false
        }
        if (!hasBluetoothConnectPermission()) {
            _lastError.value = "Missing BLUETOOTH_CONNECT permission."
            return false
        }
        if (_registrationState.value != HidRegistrationState.REGISTERED) {
            pendingReconnectAddress = address
            registerHidApp(_descriptorMode.value)
            return true
        }

        val device = try {
            adapter.getRemoteDevice(address)
        } catch (e: IllegalArgumentException) {
            _lastError.value = "Invalid Bluetooth MAC address: $address"
            return false
        }

        return try {
            _connectionState.value = HidConnectionState.CONNECTING
            _connectedDeviceAddress.value = device.address
            _connectedDeviceName.value = safeDeviceName(device)
            val initiated = proxy.connect(device)
            if (!initiated) {
                _connectionState.value = HidConnectionState.DISCONNECTED
                _lastError.value =
                    "connect() returned false. Ensure the LG TV is powered on, paired in Android Bluetooth Settings, and accepts Bluetooth keyboards."
            }
            initiated
        } catch (e: SecurityException) {
            _connectionState.value = HidConnectionState.DISCONNECTED
            _lastError.value = "Permission denied calling connect(): ${e.message}"
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect(): Boolean {
        val proxy = hidDeviceProxy ?: return false
        val device = connectedDevice ?: return false
        if (!hasBluetoothConnectPermission()) return false

        releaseAllReports()
        return try {
            _connectionState.value = HidConnectionState.DISCONNECTING
            val result = proxy.disconnect(device)
            if (!result) {
                _connectionState.value = HidConnectionState.DISCONNECTED
                connectedDevice = null
                _connectedDeviceName.value = null
                _connectedDeviceAddress.value = null
            }
            result
        } catch (e: SecurityException) {
            _lastError.value = "Permission denied calling disconnect(): ${e.message}"
            false
        }
    }

    override fun isHidConnected(): Boolean {
        return hidDeviceProxy != null &&
            connectedDevice != null &&
            _registrationState.value == HidRegistrationState.REGISTERED &&
            _connectionState.value == HidConnectionState.CONNECTED
    }

    override fun activeDescriptorMode(): HidDescriptorMode = _descriptorMode.value

    @SuppressLint("MissingPermission")
    override fun sendHidReport(reportId: Int, data: ByteArray): Boolean {
        val proxy = hidDeviceProxy ?: return false
        val device = connectedDevice ?: return false
        if (_connectionState.value != HidConnectionState.CONNECTED) return false
        if (!hasBluetoothConnectPermission()) return false

        return try {
            proxy.sendReport(device, reportId, data)
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException sending HID report", e)
            _lastError.value = "Bluetooth permission revoked while sending report."
            false
        } catch (e: Exception) {
            Log.e(TAG, "Error sending HID report id=$reportId", e)
            false
        }
    }

    /**
     * Unconditionally transmits zeroed release reports to prevent stuck keys on the TV.
     */
    fun releaseAllReports(): Boolean {
        if (!isHidConnected()) return false
        val kbReleased = sendHidReport(
            HidReportDescriptor.REPORT_ID_KEYBOARD,
            HidKeyboardReport.buildReleaseReport()
        )
        val consumerReleased = if (_descriptorMode.value != HidDescriptorMode.KEYBOARD_ONLY_SAFE) {
            sendHidReport(
                HidReportDescriptor.REPORT_ID_CONSUMER,
                HidConsumerControlReport.buildReleaseReport()
            )
        } else {
            true
        }
        val gamepadReleased = if (_descriptorMode.value == HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD) {
            sendHidReport(
                HidReportDescriptor.REPORT_ID_GAMEPAD,
                HidGamepadReport.buildReleaseReport()
            )
        } else {
            true
        }
        return kbReleased && consumerReleased && gamepadReleased
    }

    @SuppressLint("MissingPermission")
    private fun handleGetReport(device: BluetoothDevice, type: Byte, id: Byte) {
        val proxy = hidDeviceProxy ?: return
        if (!hasBluetoothConnectPermission()) return
        try {
            when (id.toInt()) {
                HidReportDescriptor.REPORT_ID_KEYBOARD -> {
                    proxy.replyReport(device, type, id, HidKeyboardReport.buildReleaseReport())
                }
                HidReportDescriptor.REPORT_ID_CONSUMER -> {
                    if (_descriptorMode.value != HidDescriptorMode.KEYBOARD_ONLY_SAFE) {
                        proxy.replyReport(device, type, id, HidConsumerControlReport.buildReleaseReport())
                    } else {
                        proxy.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID)
                    }
                }
                HidReportDescriptor.REPORT_ID_GAMEPAD -> {
                    if (_descriptorMode.value == HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD) {
                        proxy.replyReport(device, type, id, HidGamepadReport.buildReleaseReport())
                    } else {
                        proxy.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID)
                    }
                }
                else -> {
                    proxy.replyReport(device, type, id, HidKeyboardReport.buildReleaseReport())
                }
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException replying to GET_REPORT", e)
        }
    }

    @SuppressLint("MissingPermission")
    private fun handleSetReport(device: BluetoothDevice) {
        val proxy = hidDeviceProxy ?: return
        if (!hasBluetoothConnectPermission()) return
        try {
            proxy.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS)
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException replying to SET_REPORT", e)
        }
    }

    @SuppressLint("MissingPermission")
    private fun syncConnectedDeviceState(device: BluetoothDevice) {
        val proxy = hidDeviceProxy ?: return
        if (!hasBluetoothConnectPermission()) return
        try {
            val state = proxy.getConnectionState(device)
            if (state == BluetoothProfile.STATE_CONNECTED) {
                connectedDevice = device
                _connectionState.value = HidConnectionState.CONNECTED
                _connectedDeviceAddress.value = device.address
                _connectedDeviceName.value = safeDeviceName(device)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException reading connection state", e)
        }
    }

    @SuppressLint("MissingPermission")
    private fun safeDeviceName(device: BluetoothDevice?): String? {
        if (device == null) return null
        if (!hasBluetoothConnectPermission()) return device.address
        return try {
            device.name?.takeIf { it.isNotBlank() } ?: device.address
        } catch (e: SecurityException) {
            device.address
        }
    }

    private fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun close() {
        proxyWatchdogJob?.cancel()
        releaseAllReports()
        unregisterHidApp()
        val adapter = bluetoothAdapter
        val proxy = hidDeviceProxy
        if (adapter != null && proxy != null) {
            try {
                adapter.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy)
            } catch (e: Exception) {
                Log.w(TAG, "Error closing HID profile proxy", e)
            }
        }
        hidDeviceProxy = null
        connectedDevice = null
        _registrationState.value = HidRegistrationState.UNREGISTERED
        _connectionState.value = HidConnectionState.DISCONNECTED
        scope.cancel()
        callbackExecutor.shutdownNow()
    }

    companion object {
        private const val TAG = "BluetoothHidController"
    }
}
