package com.example.model

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    WAITING_PAIRING_PROMPT,
    CONNECTED,
    ERROR
}

enum class SsapTransportMode(val label: String, val port: Int, val scheme: String) {
    WSS_3001("WSS :3001", 3001, "wss"),
    WS_3000("WS :3000", 3000, "ws")
}

data class TvVolumeState(
    val volume: Int = 0,
    val muted: Boolean = false,
    val synced: Boolean = false
)

data class TvAppLaunchPoint(
    val id: String,
    val title: String,
    val systemApp: Boolean = false
)

data class TvExternalInput(
    val id: String,
    val label: String,
    val appId: String = "",
    val connected: Boolean = false
)

enum class DiscoverySource(val label: String) {
    SSDP("SSDP"),
    HOTSPOT_SCAN("Hotspot Scan"),
    LAN_SCAN("Wi-Fi Scan"),
    SAVED("Saved TV")
}

data class DiscoveredTv(
    val ip: String,
    val name: String,
    val supportsWss3001: Boolean = true,
    val supportsWs3000: Boolean = false,
    val source: DiscoverySource = DiscoverySource.LAN_SCAN,
    val interfaceName: String = ""
)

data class LocalSubnetInfo(
    val interfaceName: String,
    val localIp: String,
    val prefix24: String,
    val isLikelyHotspot: Boolean
)

data class SavedTvProfile(
    val ip: String = "",
    val name: String = "LG 32LQ640BPTA",
    val clientKey: String = "",
    val macAddress: String = "",
    val touchpadSensitivity: Float = 1.6f
)

data class ConnectionLogEntry(
    val timestamp: String,
    val message: String,
    val isError: Boolean = false
)

data class TvRemoteUiState(
    val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    val transportMode: SsapTransportMode? = null,
    val pointerSocketConnected: Boolean = false,
    val statusMessage: String = "Ready to connect over local Wi-Fi or Hotspot",
    val savedProfile: SavedTvProfile = SavedTvProfile(),
    val activeTvIp: String = "",
    val activeTvName: String = "LG 32LQ640BPTA",
    val volumeState: TvVolumeState = TvVolumeState(),
    val installedApps: List<TvAppLaunchPoint> = emptyList(),
    val isLoadingApps: Boolean = false,
    val externalInputs: List<TvExternalInput> = emptyList(),
    val isLoadingInputs: Boolean = false,
    val isScanning: Boolean = false,
    val scanProgressText: String = "",
    val discoveredTvs: List<DiscoveredTv> = emptyList(),
    val activeSubnets: List<LocalSubnetInfo> = emptyList(),
    val lastActionBanner: String? = null,
    val logs: List<ConnectionLogEntry> = emptyList()
)
