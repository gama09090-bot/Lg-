package com.example.bluetooth

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.model.CommandCategory
import com.example.model.DeviceHardwareCapabilities
import com.example.model.DiagnosticCheckItem
import com.example.model.DiagnosticLevel
import com.example.model.DiscoverabilityState
import com.example.model.HidConnectionState
import com.example.model.HidDescriptorMode
import com.example.model.HidProxyState
import com.example.model.HidRegistrationState
import com.example.model.PairedBluetoothDevice
import com.example.model.RemoteCommand
import com.example.model.VerificationStatus

/**
 * Evaluates genuine Android hardware/OS Bluetooth HID Device compatibility
 * and computes the 10-point diagnostic checklist using strict GREEN/YELLOW/RED semantics:
 * - GREEN: Physically verified working (or confirmed active OS/hardware state)
 * - YELLOW: Command transmitted or step pending physical TV confirmation
 * - RED: Unsupported hardware/OS, missing permissions, or failed transmission
 */
class CompatibilityChecker(private val context: Context) {

    private val appContext = context.applicationContext

    fun requiredBluetoothPermissions(): List<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
        } else {
            // BLUETOOTH and BLUETOOTH_ADMIN are install-time permissions on API 28-30
            emptyList()
        }
    }

    fun inspectHardwareCapabilities(hidProxyState: HidProxyState): DeviceHardwareCapabilities {
        val apiLevel = Build.VERSION.SDK_INT
        val meetsMinApi = apiLevel >= Build.VERSION_CODES.P
        val hasBtFeature = appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)
        val adapter = appContext.getSystemService(BluetoothManager::class.java)?.adapter
        val hasAdapter = adapter != null
        val isEnabled = adapter?.isEnabled == true

        val required = requiredBluetoothPermissions()
        val missing = required.filter { perm ->
            ContextCompat.checkSelfPermission(appContext, perm) != PackageManager.PERMISSION_GRANTED
        }

        val warning = when {
            !meetsMinApi -> "Android 9 (API 28) or higher is required for BluetoothHidDevice."
            !hasBtFeature || !hasAdapter -> "No Bluetooth radio adapter detected on this device."
            missing.isNotEmpty() -> "Bluetooth runtime permissions are required before probing HID Device mode."
            !isEnabled -> "Bluetooth is currently turned off. Enable Bluetooth to probe HID Device support."
            hidProxyState == HidProxyState.UNAVAILABLE ->
                "This phone's Bluetooth stack did not provide BluetoothProfile.HID_DEVICE. Supporting Bluetooth audio (A2DP/HFP) does NOT guarantee HID Device peripheral support."
            else -> null
        }

        return DeviceHardwareCapabilities(
            androidApiLevel = apiLevel,
            androidVersionRelease = Build.VERSION.RELEASE ?: "Unknown",
            deviceManufacturer = Build.MANUFACTURER ?: "Unknown",
            deviceModel = Build.MODEL ?: "Unknown",
            meetsMinApi28 = meetsMinApi,
            hasBluetoothHardwareFeature = hasBtFeature,
            hasBluetoothAdapter = hasAdapter,
            isBluetoothEnabled = isEnabled,
            hasRequiredPermissions = missing.isEmpty(),
            missingPermissions = missing,
            hidProxyState = hidProxyState,
            compatibilityWarning = warning
        )
    }

    fun evaluateTenPointDiagnostics(
        capabilities: DeviceHardwareCapabilities,
        registrationState: HidRegistrationState,
        discoverabilityState: DiscoverabilityState,
        pairedDevices: List<PairedBluetoothDevice>,
        connectionState: HidConnectionState,
        connectedDeviceName: String?,
        descriptorMode: HidDescriptorMode,
        commandStatuses: Map<RemoteCommand, VerificationStatus>,
        lastKnownTvAddress: String?,
        reconnectAttempted: Boolean,
        reconnectSucceeded: Boolean
    ): List<DiagnosticCheckItem> {
        val checks = mutableListOf<DiagnosticCheckItem>()

        // 1. Phone Bluetooth availability
        checks += DiagnosticCheckItem(
            stepNumber = 1,
            title = "Phone Bluetooth Availability",
            level = when {
                !capabilities.hasBluetoothHardwareFeature || !capabilities.hasBluetoothAdapter -> DiagnosticLevel.RED
                !capabilities.isBluetoothEnabled || !capabilities.hasRequiredPermissions -> DiagnosticLevel.YELLOW
                else -> DiagnosticLevel.GREEN
            },
            summary = when {
                !capabilities.hasBluetoothAdapter -> "No Bluetooth hardware adapter"
                !capabilities.hasRequiredPermissions -> "Missing runtime Bluetooth permissions"
                !capabilities.isBluetoothEnabled -> "Bluetooth radio is turned OFF"
                else -> "Adapter enabled on Android ${capabilities.androidVersionRelease} (API ${capabilities.androidApiLevel})"
            },
            technicalDetail = "Device: ${capabilities.deviceManufacturer} ${capabilities.deviceModel} • Min required: API 28"
        )

        // 2. HID Device profile availability
        checks += DiagnosticCheckItem(
            stepNumber = 2,
            title = "HID Device Profile Availability",
            level = when (capabilities.hidProxyState) {
                HidProxyState.AVAILABLE -> DiagnosticLevel.GREEN
                HidProxyState.CHECKING -> DiagnosticLevel.YELLOW
                HidProxyState.UNAVAILABLE -> DiagnosticLevel.RED
            },
            summary = capabilities.hidProxyState.label,
            technicalDetail = when (capabilities.hidProxyState) {
                HidProxyState.AVAILABLE -> "BluetoothProfile.HID_DEVICE proxy bound successfully."
                HidProxyState.CHECKING -> "Waiting for Bluetooth enabled + permissions to bind HID_DEVICE proxy."
                HidProxyState.UNAVAILABLE -> "Phone firmware/chipset does not expose Bluetooth HID Device role."
            }
        )

        // 3. HID application registration
        checks += DiagnosticCheckItem(
            stepNumber = 3,
            title = "HID Application Registration",
            level = when (registrationState) {
                HidRegistrationState.REGISTERED -> DiagnosticLevel.GREEN
                HidRegistrationState.REGISTERING, HidRegistrationState.UNREGISTERED -> DiagnosticLevel.YELLOW
                HidRegistrationState.FAILED -> DiagnosticLevel.RED
            },
            summary = registrationState.label,
            technicalDetail = "Active descriptor: ${descriptorMode.displayName} (SDP Subclass: Keyboard)"
        )

        // 4. TV discoverability
        checks += DiagnosticCheckItem(
            stepNumber = 4,
            title = "Phone Discoverability to TV",
            level = when {
                connectionState == HidConnectionState.CONNECTED -> DiagnosticLevel.GREEN
                discoverabilityState == DiscoverabilityState.DISCOVERABLE -> DiagnosticLevel.GREEN
                discoverabilityState == DiscoverabilityState.CONNECTABLE -> DiagnosticLevel.YELLOW
                else -> DiagnosticLevel.RED
            },
            summary = discoverabilityState.label,
            technicalDetail = "Enable 120s discoverability from Pairing tab when adding phone in LG webOS Settings → General → Devices → External Devices → Bluetooth."
        )

        // 5. TV pairing
        val lgDevices = pairedDevices.filter { it.isLikelyLgTv }
        checks += DiagnosticCheckItem(
            stepNumber = 5,
            title = "TV Pairing (Bonded Devices)",
            level = when {
                lgDevices.isNotEmpty() -> DiagnosticLevel.GREEN
                pairedDevices.isNotEmpty() -> DiagnosticLevel.YELLOW
                else -> DiagnosticLevel.RED
            },
            summary = when {
                lgDevices.isNotEmpty() -> "${lgDevices.size} LG/TV device(s) paired (${pairedDevices.size} total bonded)"
                pairedDevices.isNotEmpty() -> "${pairedDevices.size} bonded device(s) found — none named LG/webOS"
                else -> "No paired Bluetooth devices found"
            },
            technicalDetail = "Pairing authorization must be completed through Android Bluetooth Settings and accepted on LG 32LQ640BPTA."
        )

        // 6. HID connection
        checks += DiagnosticCheckItem(
            stepNumber = 6,
            title = "HID Connection to TV",
            level = when (connectionState) {
                HidConnectionState.CONNECTED -> DiagnosticLevel.GREEN
                HidConnectionState.CONNECTING, HidConnectionState.DISCONNECTING -> DiagnosticLevel.YELLOW
                HidConnectionState.DISCONNECTED -> DiagnosticLevel.RED
            },
            summary = if (connectionState == HidConnectionState.CONNECTED) {
                "Connected to ${connectedDeviceName ?: "TV"}"
            } else {
                connectionState.label
            },
            technicalDetail = "Real BluetoothProfile.STATE_CONNECTED callback from BluetoothHidDevice."
        )

        // 7. Navigation commands
        checks += evaluateCategoryCheck(
            stepNumber = 7,
            title = "Navigation Commands (D-Pad & OK)",
            commands = RemoteCommand.entries.filter {
                it.category == CommandCategory.NAVIGATION || it.category == CommandCategory.SYSTEM_NAV
            },
            statuses = commandStatuses,
            descriptorMode = descriptorMode,
            emptyHint = "Send Up/Down/Left/Right/OK and physically confirm movement on TV."
        )

        // 8. Volume & Channel commands
        checks += evaluateCategoryCheck(
            stepNumber = 8,
            title = "Volume & Channel Commands",
            commands = RemoteCommand.entries.filter { it.category == CommandCategory.POWER_VOLUME },
            statuses = commandStatuses,
            descriptorMode = descriptorMode,
            emptyHint = "Test Vol+/Vol−/Mute (0x00E9/0x00EA/0x00E2) & Channel +/− (0x009C/0x009D) and verify TV OSD responds."
        )

        // 9. Media commands
        checks += evaluateCategoryCheck(
            stepNumber = 9,
            title = "Media Commands (Play, Pause, Stop)",
            commands = RemoteCommand.entries.filter { it.category == CommandCategory.MEDIA },
            statuses = commandStatuses,
            descriptorMode = descriptorMode,
            emptyHint = "Open a video player on webOS 22, transmit Play/Pause/Stop, and verify playback responds."
        )

        // 10. Reconnection
        checks += DiagnosticCheckItem(
            stepNumber = 10,
            title = "Reconnection Recovery",
            level = when {
                reconnectAttempted && reconnectSucceeded -> DiagnosticLevel.GREEN
                reconnectAttempted && !reconnectSucceeded -> DiagnosticLevel.RED
                lastKnownTvAddress != null -> DiagnosticLevel.YELLOW
                else -> DiagnosticLevel.RED
            },
            summary = when {
                reconnectAttempted && reconnectSucceeded -> "Reconnect to saved TV succeeded"
                reconnectAttempted && !reconnectSucceeded -> "Last reconnect attempt did not complete"
                lastKnownTvAddress != null -> "Saved TV ready ($lastKnownTvAddress) — test Reconnect"
                else -> "No previously connected TV stored yet"
            },
            technicalDetail = "Disconnect and use Reconnect Last TV to confirm LG 32LQ640BPTA accepts HID reconnection."
        )

        return checks
    }

    private fun evaluateCategoryCheck(
        stepNumber: Int,
        title: String,
        commands: List<RemoteCommand>,
        statuses: Map<RemoteCommand, VerificationStatus>,
        descriptorMode: HidDescriptorMode,
        emptyHint: String
    ): DiagnosticCheckItem {
        val availableCommands = commands.filter { it.isAvailableInMode(descriptorMode) }
        if (availableCommands.isEmpty()) {
            return DiagnosticCheckItem(
                stepNumber = stepNumber,
                title = title,
                level = DiagnosticLevel.RED,
                summary = "Unavailable in ${descriptorMode.displayName}",
                technicalDetail = "Switch to Composite (Keyboard + Consumer) mode to enable these HID reports."
            )
        }

        val verifiedCount = commands.count { statuses[it] == VerificationStatus.VERIFIED_WORKING }
        val transmittedCount = commands.count { statuses[it] == VerificationStatus.TRANSMITTED }
        val failedCount = commands.count { statuses[it] == VerificationStatus.UNSUPPORTED_OR_FAILED }

        val level = when {
            verifiedCount > 0 -> DiagnosticLevel.GREEN
            transmittedCount > 0 -> DiagnosticLevel.YELLOW
            failedCount > 0 -> DiagnosticLevel.RED
            else -> DiagnosticLevel.YELLOW
        }

        val summary = when {
            verifiedCount > 0 -> "$verifiedCount/${commands.size} physically verified working on TV"
            transmittedCount > 0 -> "$transmittedCount transmitted — awaiting physical TV verification"
            failedCount > 0 -> "$failedCount marked unsupported or failed"
            else -> "Not tested yet"
        }

        return DiagnosticCheckItem(
            stepNumber = stepNumber,
            title = title,
            level = level,
            summary = summary,
            technicalDetail = emptyHint
        )
    }
}
