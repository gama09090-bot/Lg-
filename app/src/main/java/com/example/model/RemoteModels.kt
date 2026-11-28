package com.example.model

enum class CommandCategory(val title: String, val priority: Int) {
    POWER_VOLUME("Power, Volume & Channels", 1),
    NAVIGATION("Navigation & D-Pad", 2),
    SYSTEM_NAV("Back, Escape & Home", 3),
    MEDIA("Media Transport", 4),
    SMART_TV("Smart TV & System Keys", 5),
    GAMEPAD("Gamepad HID Controls", 6)
}

enum class HidReportKind {
    KEYBOARD,
    CONSUMER_CONTROL,
    GAMEPAD
}

enum class HidDescriptorMode(
    val displayName: String,
    val subtitle: String
) {
    FULL_ENGINE_KB_CONSUMER_GAMEPAD(
        displayName = "Full Engine (KB + Consumer + Gamepad)",
        subtitle = "Report ID 1 (Keyboard) + ID 2 (Consumer Control) + ID 3 (Gamepad HID) for complete LG TV testing"
    ),
    COMPOSITE_KEYBOARD_CONSUMER(
        displayName = "Composite (Keyboard + Consumer)",
        subtitle = "Report ID 1 (Keyboard) + Report ID 2 (Consumer Control) — fallback if TV rejects Gamepad collection"
    ),
    KEYBOARD_ONLY_SAFE(
        displayName = "Keyboard-Only Safe Mode",
        subtitle = "Strict Report ID 1 standard keyboard only — fallback if webOS 22 rejects Consumer Control"
    )
}

enum class RemoteCommand(
    val displayName: String,
    val shortLabel: String,
    val category: CommandCategory,
    val primaryReportKind: HidReportKind,
    val primaryUsageCode: Int,
    val primaryModifierMask: Int = 0x00,
    val keyboardFallbackUsageCode: Int? = null,
    val keyboardFallbackModifierMask: Int = 0x00,
    val supportsHoldRepeat: Boolean = false,
    val webOsCompatibilityNote: String
) {
    // Priority 1: Power, Volume & Channels
    POWER(
        displayName = "Power",
        shortLabel = "POWER",
        category = CommandCategory.POWER_VOLUME,
        primaryReportKind = HidReportKind.CONSUMER_CONTROL,
        primaryUsageCode = 0x0030,
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "Consumer Power (0x0030). May put TV into standby while connected, but Bluetooth HID cannot power ON a fully off LG TV without Wake-on-BT standby."
    ),
    VOLUME_UP(
        displayName = "Volume Up",
        shortLabel = "VOL +",
        category = CommandCategory.POWER_VOLUME,
        primaryReportKind = HidReportKind.CONSUMER_CONTROL,
        primaryUsageCode = 0x00E9,
        keyboardFallbackUsageCode = 0x80,
        supportsHoldRepeat = true,
        webOsCompatibilityNote = "Consumer Volume Increment (0x00E9). Keyboard fallback 0x80 may be ignored by webOS 22."
    ),
    VOLUME_DOWN(
        displayName = "Volume Down",
        shortLabel = "VOL −",
        category = CommandCategory.POWER_VOLUME,
        primaryReportKind = HidReportKind.CONSUMER_CONTROL,
        primaryUsageCode = 0x00EA,
        keyboardFallbackUsageCode = 0x81,
        supportsHoldRepeat = true,
        webOsCompatibilityNote = "Consumer Volume Decrement (0x00EA). Keyboard fallback 0x81 may be ignored by webOS 22."
    ),
    MUTE(
        displayName = "Mute",
        shortLabel = "MUTE",
        category = CommandCategory.POWER_VOLUME,
        primaryReportKind = HidReportKind.CONSUMER_CONTROL,
        primaryUsageCode = 0x00E2,
        keyboardFallbackUsageCode = 0x7F,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "Consumer Mute (0x00E2). Keyboard fallback 0x7F depends on webOS HID keymap."
    ),
    CHANNEL_UP(
        displayName = "Channel Up",
        shortLabel = "CH +",
        category = CommandCategory.POWER_VOLUME,
        primaryReportKind = HidReportKind.CONSUMER_CONTROL,
        primaryUsageCode = 0x009C,
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = true,
        webOsCompatibilityNote = "Standard Consumer Channel Increment (0x009C). Test on Live TV tuner; mark Unsupported (RED) if webOS 22 ignores 0x009C."
    ),
    CHANNEL_DOWN(
        displayName = "Channel Down",
        shortLabel = "CH −",
        category = CommandCategory.POWER_VOLUME,
        primaryReportKind = HidReportKind.CONSUMER_CONTROL,
        primaryUsageCode = 0x009D,
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = true,
        webOsCompatibilityNote = "Standard Consumer Channel Decrement (0x009D). Test on Live TV tuner; mark Unsupported (RED) if webOS 22 ignores 0x009D."
    ),

    // Priority 2: Keyboard Navigation
    UP(
        displayName = "Up",
        shortLabel = "UP",
        category = CommandCategory.NAVIGATION,
        primaryReportKind = HidReportKind.KEYBOARD,
        primaryUsageCode = 0x52,
        keyboardFallbackUsageCode = 0x52,
        supportsHoldRepeat = true,
        webOsCompatibilityNote = "Standard USB HID Keyboard Up Arrow (0x52). High compatibility on webOS 22."
    ),
    DOWN(
        displayName = "Down",
        shortLabel = "DOWN",
        category = CommandCategory.NAVIGATION,
        primaryReportKind = HidReportKind.KEYBOARD,
        primaryUsageCode = 0x51,
        keyboardFallbackUsageCode = 0x51,
        supportsHoldRepeat = true,
        webOsCompatibilityNote = "Standard USB HID Keyboard Down Arrow (0x51). High compatibility on webOS 22."
    ),
    LEFT(
        displayName = "Left",
        shortLabel = "LEFT",
        category = CommandCategory.NAVIGATION,
        primaryReportKind = HidReportKind.KEYBOARD,
        primaryUsageCode = 0x50,
        keyboardFallbackUsageCode = 0x50,
        supportsHoldRepeat = true,
        webOsCompatibilityNote = "Standard USB HID Keyboard Left Arrow (0x50). High compatibility on webOS 22."
    ),
    RIGHT(
        displayName = "Right",
        shortLabel = "RIGHT",
        category = CommandCategory.NAVIGATION,
        primaryReportKind = HidReportKind.KEYBOARD,
        primaryUsageCode = 0x4F,
        keyboardFallbackUsageCode = 0x4F,
        supportsHoldRepeat = true,
        webOsCompatibilityNote = "Standard USB HID Keyboard Right Arrow (0x4F). High compatibility on webOS 22."
    ),
    OK_ENTER(
        displayName = "OK / Enter",
        shortLabel = "OK",
        category = CommandCategory.NAVIGATION,
        primaryReportKind = HidReportKind.KEYBOARD,
        primaryUsageCode = 0x28,
        keyboardFallbackUsageCode = 0x28,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "Standard USB HID Keyboard Return/Enter (0x28). High compatibility on webOS 22."
    ),

    // Priority 3: Back, Escape, Home
    BACK(
        displayName = "Back",
        shortLabel = "BACK",
        category = CommandCategory.SYSTEM_NAV,
        primaryReportKind = HidReportKind.CONSUMER_CONTROL,
        primaryUsageCode = 0x0224,
        keyboardFallbackUsageCode = 0x29,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "Consumer AC Back (0x0224) with Keyboard Escape (0x29) fallback in Keyboard-Only mode."
    ),
    ESCAPE(
        displayName = "Escape",
        shortLabel = "ESC",
        category = CommandCategory.SYSTEM_NAV,
        primaryReportKind = HidReportKind.KEYBOARD,
        primaryUsageCode = 0x29,
        keyboardFallbackUsageCode = 0x29,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "Standard USB HID Keyboard Escape (0x29). Commonly acts as Back/Exit on LG webOS 22."
    ),
    HOME(
        displayName = "Home",
        shortLabel = "HOME",
        category = CommandCategory.SYSTEM_NAV,
        primaryReportKind = HidReportKind.CONSUMER_CONTROL,
        primaryUsageCode = 0x0223,
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "Consumer AC Home (0x0223). Opens webOS Home launcher for App Navigation when accepted by firmware."
    ),

    // Priority 4: Media Transport
    PLAY(
        displayName = "Play",
        shortLabel = "PLAY",
        category = CommandCategory.MEDIA,
        primaryReportKind = HidReportKind.CONSUMER_CONTROL,
        primaryUsageCode = 0x00B0,
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "Consumer Play (0x00B0). Unavailable in Keyboard-Only mode; test inside active media player."
    ),
    PAUSE(
        displayName = "Pause",
        shortLabel = "PAUSE",
        category = CommandCategory.MEDIA,
        primaryReportKind = HidReportKind.CONSUMER_CONTROL,
        primaryUsageCode = 0x00B1,
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "Consumer Pause (0x00B1). Unavailable in Keyboard-Only mode."
    ),
    PLAY_PAUSE(
        displayName = "Play / Pause",
        shortLabel = "PLAY/PAUSE",
        category = CommandCategory.MEDIA,
        primaryReportKind = HidReportKind.CONSUMER_CONTROL,
        primaryUsageCode = 0x00CD,
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "Consumer Play/Pause toggle (0x00CD). Unavailable in Keyboard-Only mode."
    ),
    STOP(
        displayName = "Stop",
        shortLabel = "STOP",
        category = CommandCategory.MEDIA,
        primaryReportKind = HidReportKind.CONSUMER_CONTROL,
        primaryUsageCode = 0x00B7,
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "Consumer Stop (0x00B7). Unavailable in Keyboard-Only mode."
    ),
    NEXT(
        displayName = "Next Track",
        shortLabel = "NEXT",
        category = CommandCategory.MEDIA,
        primaryReportKind = HidReportKind.CONSUMER_CONTROL,
        primaryUsageCode = 0x00B5,
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "Consumer Scan Next Track (0x00B5). Support depends on active webOS media app."
    ),
    PREVIOUS(
        displayName = "Previous Track",
        shortLabel = "PREV",
        category = CommandCategory.MEDIA,
        primaryReportKind = HidReportKind.CONSUMER_CONTROL,
        primaryUsageCode = 0x00B6,
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "Consumer Scan Previous Track (0x00B6). Support depends on active webOS media app."
    ),

    // Priority 5: Smart TV & System Controls
    APP_LIST(
        displayName = "App List",
        shortLabel = "APP LIST",
        category = CommandCategory.SMART_TV,
        primaryReportKind = HidReportKind.CONSUMER_CONTROL,
        primaryUsageCode = 0x01A2,
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "Consumer AL Select Task/Application (0x01A2). If webOS 22 ignores 0x01A2, use the Home + D-Pad App Navigation workflow."
    ),
    INPUT_SELECTION(
        displayName = "Input Selection",
        shortLabel = "INPUT",
        category = CommandCategory.SMART_TV,
        primaryReportKind = HidReportKind.CONSUMER_CONTROL,
        primaryUsageCode = 0x0080,
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "Consumer Selection (0x0080). LG Input Source picker often uses a Magic Remote vendor key — mark Unsupported if ignored."
    ),
    LIVE_TV(
        displayName = "Live TV",
        shortLabel = "LIVE TV",
        category = CommandCategory.SMART_TV,
        primaryReportKind = HidReportKind.CONSUMER_CONTROL,
        primaryUsageCode = 0x0089,
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "Consumer Media Select TV (0x0089). Switches to TV tuner if accepted by webOS 22 HID table."
    ),
    SETTINGS(
        displayName = "Settings",
        shortLabel = "SETTINGS",
        category = CommandCategory.SMART_TV,
        primaryReportKind = HidReportKind.CONSUMER_CONTROL,
        primaryUsageCode = 0x0183,
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "Consumer AL Configuration (0x0183). LG Quick Settings uses a vendor Magic Remote code; webOS 22 may ignore standard HID."
    ),
    TAB(
        displayName = "Tab",
        shortLabel = "TAB",
        category = CommandCategory.SMART_TV,
        primaryReportKind = HidReportKind.KEYBOARD,
        primaryUsageCode = 0x2B,
        keyboardFallbackUsageCode = 0x2B,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "Standard USB HID Keyboard Tab (0x2B) for moving focus across webOS inputs."
    ),
    MENU(
        displayName = "Menu",
        shortLabel = "MENU",
        category = CommandCategory.SMART_TV,
        primaryReportKind = HidReportKind.CONSUMER_CONTROL,
        primaryUsageCode = 0x0040,
        keyboardFallbackUsageCode = 0x65,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "Consumer Menu (0x0040) with Keyboard Application/Context key (0x65) fallback."
    ),
    APP_SWITCH(
        displayName = "App Switch",
        shortLabel = "SWITCH",
        category = CommandCategory.SMART_TV,
        primaryReportKind = HidReportKind.KEYBOARD,
        primaryUsageCode = 0x2B,
        primaryModifierMask = 0x04,
        keyboardFallbackUsageCode = 0x2B,
        keyboardFallbackModifierMask = 0x04,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "Keyboard Left Alt + Tab (mod 0x04, key 0x2B). webOS 22 may ignore Alt+Tab depending on firmware."
    ),

    // Priority 6: Gamepad HID Navigation Controls (Report ID 3)
    GAMEPAD_UP(
        displayName = "Gamepad Up",
        shortLabel = "GP UP",
        category = CommandCategory.GAMEPAD,
        primaryReportKind = HidReportKind.GAMEPAD,
        primaryUsageCode = 0x0000, // Hat = 0 (Up), Buttons = 0x00
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = true,
        webOsCompatibilityNote = "HID Gamepad Hat Switch Up (Report ID 3, 00 00). Requires Full Engine descriptor mode."
    ),
    GAMEPAD_DOWN(
        displayName = "Gamepad Down",
        shortLabel = "GP DOWN",
        category = CommandCategory.GAMEPAD,
        primaryReportKind = HidReportKind.GAMEPAD,
        primaryUsageCode = 0x0400, // Hat = 4 (Down), Buttons = 0x00
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = true,
        webOsCompatibilityNote = "HID Gamepad Hat Switch Down (Report ID 3, 04 00). Requires Full Engine descriptor mode."
    ),
    GAMEPAD_LEFT(
        displayName = "Gamepad Left",
        shortLabel = "GP LEFT",
        category = CommandCategory.GAMEPAD,
        primaryReportKind = HidReportKind.GAMEPAD,
        primaryUsageCode = 0x0600, // Hat = 6 (Left), Buttons = 0x00
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = true,
        webOsCompatibilityNote = "HID Gamepad Hat Switch Left (Report ID 3, 06 00). Requires Full Engine descriptor mode."
    ),
    GAMEPAD_RIGHT(
        displayName = "Gamepad Right",
        shortLabel = "GP RIGHT",
        category = CommandCategory.GAMEPAD,
        primaryReportKind = HidReportKind.GAMEPAD,
        primaryUsageCode = 0x0200, // Hat = 2 (Right), Buttons = 0x00
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = true,
        webOsCompatibilityNote = "HID Gamepad Hat Switch Right (Report ID 3, 02 00). Requires Full Engine descriptor mode."
    ),
    GAMEPAD_A_OK(
        displayName = "Gamepad A (Select)",
        shortLabel = "GP A",
        category = CommandCategory.GAMEPAD,
        primaryReportKind = HidReportKind.GAMEPAD,
        primaryUsageCode = 0x0801, // Hat = 8 (Center), Button 1 (0x01)
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "HID Gamepad Button 1 / A (Report ID 3, 08 01). Often acts as Confirm/Select on webOS 22."
    ),
    GAMEPAD_B_BACK(
        displayName = "Gamepad B (Back)",
        shortLabel = "GP B",
        category = CommandCategory.GAMEPAD,
        primaryReportKind = HidReportKind.GAMEPAD,
        primaryUsageCode = 0x0802, // Hat = 8 (Center), Button 2 (0x02)
        keyboardFallbackUsageCode = null,
        supportsHoldRepeat = false,
        webOsCompatibilityNote = "HID Gamepad Button 2 / B (Report ID 3, 08 02). Often acts as Back/Cancel on webOS 22."
    );

    fun isAvailableInMode(mode: HidDescriptorMode): Boolean {
        return when (mode) {
            HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD -> true
            HidDescriptorMode.COMPOSITE_KEYBOARD_CONSUMER -> primaryReportKind != HidReportKind.GAMEPAD
            HidDescriptorMode.KEYBOARD_ONLY_SAFE -> keyboardFallbackUsageCode != null
        }
    }

    fun resolveReportKind(mode: HidDescriptorMode): HidReportKind? {
        if (!isAvailableInMode(mode)) return null
        return when (mode) {
            HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD -> primaryReportKind
            HidDescriptorMode.COMPOSITE_KEYBOARD_CONSUMER -> primaryReportKind
            HidDescriptorMode.KEYBOARD_ONLY_SAFE -> HidReportKind.KEYBOARD
        }
    }

    fun resolveUsageCode(mode: HidDescriptorMode): Int? {
        if (!isAvailableInMode(mode)) return null
        return when (mode) {
            HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD -> primaryUsageCode
            HidDescriptorMode.COMPOSITE_KEYBOARD_CONSUMER -> primaryUsageCode
            HidDescriptorMode.KEYBOARD_ONLY_SAFE -> keyboardFallbackUsageCode
        }
    }

    fun resolveModifierMask(mode: HidDescriptorMode): Int {
        return when (mode) {
            HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD,
            HidDescriptorMode.COMPOSITE_KEYBOARD_CONSUMER -> primaryModifierMask
            HidDescriptorMode.KEYBOARD_ONLY_SAFE -> keyboardFallbackModifierMask
        }
    }
}

enum class VerificationStatus(val badgeLabel: String) {
    UNVERIFIED("NOT TESTED"),
    TRANSMITTED("TRANSMITTED (UNVERIFIED)"),
    VERIFIED_WORKING("TV VERIFIED"),
    UNSUPPORTED_OR_FAILED("UNSUPPORTED / FAILED")
}

enum class DiagnosticLevel(val label: String) {
    GREEN("VERIFIED WORKING"),
    YELLOW("TRANSMITTED / PENDING"),
    RED("UNSUPPORTED / FAILED")
}

enum class HidConnectionState(val label: String) {
    DISCONNECTED("Disconnected"),
    CONNECTING("Connecting…"),
    CONNECTED("Connected"),
    DISCONNECTING("Disconnecting…")
}

enum class HidRegistrationState(val label: String) {
    UNREGISTERED("Not Registered"),
    REGISTERING("Registering SDP…"),
    REGISTERED("Registered as HID Device"),
    FAILED("Registration Failed")
}

enum class HidProxyState(val label: String) {
    CHECKING("Probing HID Device Profile…"),
    AVAILABLE("HID Device Profile Available"),
    UNAVAILABLE("HID Device Profile Unavailable")
}

enum class DiscoverabilityState(val label: String) {
    NONE("Not Discoverable"),
    CONNECTABLE("Connectable (Paired Only)"),
    DISCOVERABLE("Discoverable to TVs")
}

data class PairedBluetoothDevice(
    val name: String,
    val address: String,
    val isLikelyLgTv: Boolean,
    val isConnected: Boolean,
    val bondStateLabel: String
)

data class DiscoveredBluetoothDevice(
    val name: String,
    val address: String,
    val rssiDbm: Int?,
    val isLikelyLgTv: Boolean,
    val isPaired: Boolean,
    val bondStateLabel: String
)

data class CommandTransmissionRecord(
    val id: Long,
    val timestampLabel: String,
    val commandName: String,
    val reportId: Int?,
    val payloadHex: String,
    val pressSent: Boolean,
    val releaseSent: Boolean,
    val status: VerificationStatus,
    val detail: String
)

data class CommandDatabaseEntry(
    val command: RemoteCommand,
    val availableInCurrentMode: Boolean,
    val hidUsageIdentifier: String,
    val reportDescriptorLabel: String,
    val pressReportHex: String,
    val releaseReportHex: String,
    val lastTransmissionSummary: String,
    val physicalTvResult: VerificationStatus
)

data class ProfileInvestigationItem(
    val profileName: String,
    val level: DiagnosticLevel,
    val statusSummary: String,
    val technicalLimitation: String
)

data class BluetoothProfileAudit(
    val inspectedDeviceName: String? = null,
    val inspectedDeviceAddress: String? = null,
    val isScanningSdp: Boolean = false,
    val rawSdpUuids: List<String> = emptyList(),
    val tvAdvertisesAvrcpTarget: Boolean = false,
    val tvAdvertisesA2dpAudio: Boolean = false,
    val tvAdvertisesHid: Boolean = false,
    val profiles: List<ProfileInvestigationItem> = emptyList()
)

data class AutoCompatibilitySuiteItem(
    val id: String,
    val title: String,
    val level: DiagnosticLevel,
    val detail: String
)

data class AppNavigationTarget(
    val id: String,
    val label: String,
    val defaultStepsRightFromHome: Int
)

data class AppNavigationUiState(
    val isRunning: Boolean = false,
    val activeStepMessage: String? = null,
    val lastResultMessage: String? = null
)

data class DiagnosticCheckItem(
    val stepNumber: Int,
    val title: String,
    val level: DiagnosticLevel,
    val summary: String,
    val technicalDetail: String
)

data class DeviceHardwareCapabilities(
    val androidApiLevel: Int,
    val androidVersionRelease: String,
    val deviceManufacturer: String,
    val deviceModel: String,
    val meetsMinApi28: Boolean,
    val hasBluetoothHardwareFeature: Boolean,
    val hasBluetoothAdapter: Boolean,
    val isBluetoothEnabled: Boolean,
    val hasRequiredPermissions: Boolean,
    val missingPermissions: List<String>,
    val hidProxyState: HidProxyState,
    val compatibilityWarning: String?
)

data class VoiceCaptureUiState(
    val hasMicrophoneHardware: Boolean = false,
    val hasRecordAudioPermission: Boolean = false,
    val isOnDeviceRecognizerAvailable: Boolean = false,
    val isRecognizerAvailable: Boolean = false,
    val isListening: Boolean = false,
    val usingOnDeviceEngine: Boolean = false,
    val rmsDb: Float = 0f,
    val partialTranscript: String = "",
    val lastTranscript: String? = null,
    val lastError: String? = null
)

data class RemoteUiState(
    val capabilities: DeviceHardwareCapabilities,
    val descriptorMode: HidDescriptorMode = HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD,
    val registrationState: HidRegistrationState = HidRegistrationState.UNREGISTERED,
    val connectionState: HidConnectionState = HidConnectionState.DISCONNECTED,
    val discoverabilityState: DiscoverabilityState = DiscoverabilityState.NONE,
    val connectedDeviceName: String? = null,
    val connectedDeviceAddress: String? = null,
    val lastKnownTvName: String? = null,
    val lastKnownTvAddress: String? = null,
    val pairedDevices: List<PairedBluetoothDevice> = emptyList(),
    val isScanningDevices: Boolean = false,
    val discoveredDevices: List<DiscoveredBluetoothDevice> = emptyList(),
    val commandStatuses: Map<RemoteCommand, VerificationStatus> = emptyMap(),
    val commandDatabase: List<CommandDatabaseEntry> = emptyList(),
    val profileAudit: BluetoothProfileAudit = BluetoothProfileAudit(),
    val autoCompatibilitySuite: List<AutoCompatibilitySuiteItem> = emptyList(),
    val isAutoSuiteRunning: Boolean = false,
    val appNavigationState: AppNavigationUiState = AppNavigationUiState(),
    val lastTransmission: CommandTransmissionRecord? = null,
    val transmissionLog: List<CommandTransmissionRecord> = emptyList(),
    val activeHeldCommand: RemoteCommand? = null,
    val diagnosticChecks: List<DiagnosticCheckItem> = emptyList(),
    val reconnectAttempted: Boolean = false,
    val reconnectSucceeded: Boolean = false,
    val statusBannerMessage: String? = null,
    val isTextSending: Boolean = false,
    val voiceState: VoiceCaptureUiState = VoiceCaptureUiState()
)
