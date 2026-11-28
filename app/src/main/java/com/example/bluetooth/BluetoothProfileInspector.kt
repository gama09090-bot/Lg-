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
import android.os.ParcelUuid
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.model.BluetoothProfileAudit
import com.example.model.DiagnosticLevel
import com.example.model.HidDescriptorMode
import com.example.model.HidProxyState
import com.example.model.ProfileInvestigationItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Uses public Android Bluetooth APIs (BluetoothDevice.uuids and fetchUuidsWithSdp())
 * to inspect real Bluetooth service records advertised by the paired LG 32LQ640BPTA TV.
 *
 * Explicitly separates A2DP Audio profiles from AVRCP Remote Control profiles,
 * and documents Android's public API boundary for AVRCP Controller vs HID Device.
 */
class BluetoothProfileInspector(private val context: Context) {

    private val appContext = context.applicationContext
    private val bluetoothManager: BluetoothManager? =
        appContext.getSystemService(BluetoothManager::class.java)
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val _discoveredUuids = MutableStateFlow<List<String>>(emptyList())
    val discoveredUuids: StateFlow<List<String>> = _discoveredUuids.asStateFlow()

    private val _inspectedDeviceName = MutableStateFlow<String?>(null)
    val inspectedDeviceName: StateFlow<String?> = _inspectedDeviceName.asStateFlow()

    private val _inspectedDeviceAddress = MutableStateFlow<String?>(null)
    val inspectedDeviceAddress: StateFlow<String?> = _inspectedDeviceAddress.asStateFlow()

    private val _isScanningSdp = MutableStateFlow(false)
    val isScanningSdp: StateFlow<Boolean> = _isScanningSdp.asStateFlow()

    private var receiverRegistered = false

    private val uuidReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action != BluetoothDevice.ACTION_UUID) return

            val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            }

            val parcelUuids: Array<ParcelUuid>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayExtra(BluetoothDevice.EXTRA_UUID, ParcelUuid::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayExtra(BluetoothDevice.EXTRA_UUID)
                    ?.mapNotNull { it as? ParcelUuid }
                    ?.toTypedArray()
            }

            if (device != null &&
                (_inspectedDeviceAddress.value == null ||
                    device.address.equals(_inspectedDeviceAddress.value, ignoreCase = true))
            ) {
                val collected = parcelUuids
                    ?.map { it.uuid.toString().uppercase() }
                    ?.distinct()
                    .orEmpty()
                if (collected.isNotEmpty()) {
                    _discoveredUuids.value = collected
                }
                _isScanningSdp.value = false
                Log.i(TAG, "SDP UUID scan finished for ${device.address}: ${collected.size} UUIDs")
            }
        }
    }

    fun startMonitoring() {
        if (!receiverRegistered) {
            ContextCompat.registerReceiver(
                appContext,
                uuidReceiver,
                IntentFilter(BluetoothDevice.ACTION_UUID),
                ContextCompat.RECEIVER_EXPORTED
            )
            receiverRegistered = true
        }
    }

    fun stopMonitoring() {
        if (receiverRegistered) {
            try {
                appContext.unregisterReceiver(uuidReceiver)
            } catch (_: IllegalArgumentException) {
                // Already unregistered
            }
            receiverRegistered = false
        }
    }

    @SuppressLint("MissingPermission")
    fun inspectDeviceSdp(address: String, displayName: String? = null): Boolean {
        val adapter = bluetoothAdapter ?: return false
        if (!adapter.isEnabled || !hasConnectPermission()) return false

        val device = try {
            adapter.getRemoteDevice(address)
        } catch (_: IllegalArgumentException) {
            return false
        }

        _inspectedDeviceAddress.value = device.address
        _inspectedDeviceName.value = displayName ?: try {
            device.name ?: device.address
        } catch (_: SecurityException) {
            device.address
        }

        // Immediately load cached SDP UUIDs exposed by Android Bluetooth stack
        val cached = try {
            device.uuids?.map { it.uuid.toString().uppercase() }?.distinct().orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        }
        _discoveredUuids.value = cached

        // Trigger fresh SDP lookup via public BluetoothDevice.fetchUuidsWithSdp()
        _isScanningSdp.value = true
        val started = try {
            device.fetchUuidsWithSdp()
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException calling fetchUuidsWithSdp", e)
            false
        } catch (e: Exception) {
            Log.w(TAG, "Error calling fetchUuidsWithSdp", e)
            false
        }

        if (!started) {
            _isScanningSdp.value = false
        }
        return started
    }

    fun buildAuditReport(
        hidProxyState: HidProxyState,
        descriptorMode: HidDescriptorMode,
        isHidConnected: Boolean
    ): BluetoothProfileAudit {
        val uuids = _discoveredUuids.value
        val hasScanned = _inspectedDeviceAddress.value != null

        val tvHasAvrcpTarget = uuids.any { it == UUID_AVRCP_TARGET || it == UUID_AVRCP }
        val tvHasAvrcpController = uuids.any { it == UUID_AVRCP_CONTROLLER }
        val tvHasA2dpSource = uuids.any { it == UUID_A2DP_SOURCE }
        val tvHasA2dpSink = uuids.any { it == UUID_A2DP_SINK }
        val tvHasHid = uuids.any { it == UUID_HID }

        val avrcpItem = ProfileInvestigationItem(
            profileName = "A. Bluetooth AVRCP (Remote Control)",
            level = DiagnosticLevel.RED,
            statusSummary = when {
                !hasScanned -> "Not inspected yet — connect or tap Inspect TV Profiles"
                tvHasAvrcpTarget -> "TV advertises AVRCP Target (0x110C/0x110E), but public Android SDK blocks AVRCP Controller role"
                tvHasAvrcpController -> "TV advertises AVRCP Controller only (for controlling Bluetooth audio sources)"
                tvHasA2dpSource || tvHasA2dpSink -> "TV advertises A2DP Audio only (A2DP audio != AVRCP TV remote control)"
                else -> "No compatible AVRCP Target service found in TV SDP records"
            },
            technicalLimitation = "Android's BluetoothAvrcpController profile is @hide/@SystemApi and cannot be invoked by public Android apps. Additionally, LG webOS 22 restricts AVRCP to Bluetooth audio playback (headphones/soundbars), not menus, channels, or D-pad navigation."
        )

        val hidKeyboardItem = ProfileInvestigationItem(
            profileName = "B. Bluetooth HID Keyboard (Report ID 1)",
            level = when {
                hidProxyState == HidProxyState.UNAVAILABLE -> DiagnosticLevel.RED
                isHidConnected -> DiagnosticLevel.GREEN
                hidProxyState == HidProxyState.AVAILABLE -> DiagnosticLevel.YELLOW
                else -> DiagnosticLevel.YELLOW
            },
            statusSummary = when {
                hidProxyState == HidProxyState.UNAVAILABLE -> "Phone lacks BluetoothProfile.HID_DEVICE"
                isHidConnected -> "Active via public BluetoothHidDevice (8-byte boot keyboard)"
                else -> "Ready — connect to LG TV to transmit navigation & text"
            },
            technicalLimitation = "Highest compatibility on LG 32LQ640BPTA (webOS 22). Supports Arrows, OK/Enter, Escape, Tab, and ASCII text input."
        )

        val consumerEnabled = descriptorMode != HidDescriptorMode.KEYBOARD_ONLY_SAFE
        val hidConsumerItem = ProfileInvestigationItem(
            profileName = "C. Bluetooth HID Consumer Control (Report ID 2)",
            level = when {
                hidProxyState == HidProxyState.UNAVAILABLE || !consumerEnabled -> DiagnosticLevel.RED
                isHidConnected -> DiagnosticLevel.YELLOW
                else -> DiagnosticLevel.YELLOW
            },
            statusSummary = when {
                hidProxyState == HidProxyState.UNAVAILABLE -> "Phone lacks BluetoothProfile.HID_DEVICE"
                !consumerEnabled -> "Disabled in Keyboard-Only Safe Mode"
                isHidConnected -> "Registered (16-bit Page 0x0C) — physically verify Vol/Ch/Media/Home on TV"
                else -> "Ready in ${descriptorMode.displayName}"
            },
            technicalLimitation = "Carries Volume, Mute, Channel +/- (0x009C/0x009D), Media (Play/Pause/Stop/Next/Prev), Back, Home, Power, Input, and Live TV. Individual usage acceptance depends on LG webOS 22 firmware."
        )

        val gamepadEnabled = descriptorMode == HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD
        val hidGamepadItem = ProfileInvestigationItem(
            profileName = "D. Bluetooth HID Gamepad (Report ID 3)",
            level = when {
                hidProxyState == HidProxyState.UNAVAILABLE || !gamepadEnabled -> DiagnosticLevel.RED
                isHidConnected -> DiagnosticLevel.YELLOW
                else -> DiagnosticLevel.YELLOW
            },
            statusSummary = when {
                hidProxyState == HidProxyState.UNAVAILABLE -> "Phone lacks BluetoothProfile.HID_DEVICE"
                !gamepadEnabled -> "Disabled (switch to Full TV Engine descriptor to enable Gamepad HID)"
                isHidConnected -> "Registered (Hat Switch D-Pad + A/B/Start) — test Gamepad navigation on TV"
                else -> "Ready when Full TV Engine descriptor is active"
            },
            technicalLimitation = "LG webOS 22 accepts standard Bluetooth HID Gamepad Hat Switch & A/B buttons in many launcher/app views; if your TV rejects 3-report descriptors, switch to Composite or Keyboard-Only mode."
        )

        return BluetoothProfileAudit(
            inspectedDeviceName = _inspectedDeviceName.value,
            inspectedDeviceAddress = _inspectedDeviceAddress.value,
            isScanningSdp = _isScanningSdp.value,
            rawSdpUuids = uuids,
            tvAdvertisesAvrcpTarget = tvHasAvrcpTarget,
            tvAdvertisesA2dpAudio = tvHasA2dpSource || tvHasA2dpSink,
            tvAdvertisesHid = tvHasHid,
            profiles = listOf(avrcpItem, hidKeyboardItem, hidConsumerItem, hidGamepadItem)
        )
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
        private const val TAG = "BluetoothProfileInspect"

        const val UUID_A2DP_SOURCE = "0000110A-0000-1000-8000-00805F9B34FB"
        const val UUID_A2DP_SINK = "0000110B-0000-1000-8000-00805F9B34FB"
        const val UUID_AVRCP_TARGET = "0000110C-0000-1000-8000-00805F9B34FB"
        const val UUID_AVRCP = "0000110E-0000-1000-8000-00805F9B34FB"
        const val UUID_AVRCP_CONTROLLER = "0000110F-0000-1000-8000-00805F9B34FB"
        const val UUID_HID = "00001124-0000-1000-8000-00805F9B34FB"
    }
}
