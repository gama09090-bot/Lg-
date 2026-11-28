package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TvPreferencesStore
import com.example.model.ConnectionLogEntry
import com.example.model.ConnectionState
import com.example.model.DiscoveredTv
import com.example.model.SsapTransportMode
import com.example.model.TvAppLaunchPoint
import com.example.model.TvExternalInput
import com.example.model.TvRemoteUiState
import com.example.model.TvVolumeState
import com.example.ssap.LanNetworkPolicy
import com.example.ssap.LgWebOsClient
import com.example.ssap.PointerButton
import com.example.ssap.TvDiscoveryManager
import com.example.ssap.WakeOnLanSender
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RemoteViewModel(application: Application) : AndroidViewModel(application) {

    private val preferencesStore = TvPreferencesStore(application)
    private val discoveryManager = TvDiscoveryManager(application)

    private val _uiState = MutableStateFlow(TvRemoteUiState())
    val uiState: StateFlow<TvRemoteUiState> = _uiState.asStateFlow()

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
    private var bannerClearJob: Job? = null
    private var scanJob: Job? = null
    private var initialAutoConnectDone = false

    private val clientCallbacks = object : LgWebOsClient.Callbacks {
        override fun onConnectionStateChanged(
            state: ConnectionState,
            transport: SsapTransportMode?,
            message: String
        ) {
            _uiState.update { current ->
                current.copy(
                    connectionState = state,
                    transportMode = transport,
                    statusMessage = message,
                    volumeState = if (state == ConnectionState.CONNECTED) current.volumeState else current.volumeState.copy(synced = false)
                )
            }
        }

        override fun onPointerSocketStateChanged(connected: Boolean) {
            _uiState.update { it.copy(pointerSocketConnected = connected) }
        }

        override fun onClientKeyRegistered(ip: String, clientKey: String) {
            viewModelScope.launch {
                val tvName = _uiState.value.activeTvName.ifBlank { "LG 32LQ640BPTA" }
                preferencesStore.savePairing(ip = ip, name = tvName, clientKey = clientKey)
                showActionBanner("Paired & saved client-key for $ip")
            }
        }

        override fun onVolumeUpdated(volumeState: TvVolumeState) {
            _uiState.update { it.copy(volumeState = volumeState) }
        }

        override fun onAppsUpdated(apps: List<TvAppLaunchPoint>) {
            _uiState.update { it.copy(installedApps = apps, isLoadingApps = false) }
        }

        override fun onInputsUpdated(inputs: List<TvExternalInput>) {
            _uiState.update { it.copy(externalInputs = inputs, isLoadingInputs = false) }
        }

        override fun onLog(message: String, isError: Boolean) {
            appendLog(message, isError)
        }
    }

    private val webOsClient = LgWebOsClient(
        scope = viewModelScope,
        callbacks = clientCallbacks
    )

    init {
        viewModelScope.launch {
            preferencesStore.profileFlow.collect { profile ->
                _uiState.update { current ->
                    current.copy(
                        savedProfile = profile,
                        activeTvIp = current.activeTvIp.ifBlank { profile.ip },
                        activeTvName = if (current.activeTvIp.isBlank() && profile.name.isNotBlank()) profile.name else current.activeTvName
                    )
                }
                if (!initialAutoConnectDone) {
                    initialAutoConnectDone = true
                    refreshActiveSubnets()
                    if (profile.ip.isNotBlank() && LanNetworkPolicy.isPrivateLanIpv4(profile.ip)) {
                        connectToTv(profile.ip, profile.name)
                    }
                }
            }
        }
    }

    fun onAppResumed() {
        refreshActiveSubnets()
        val state = _uiState.value
        val ip = state.activeTvIp.ifBlank { state.savedProfile.ip }
        if (ip.isNotBlank() &&
            LanNetworkPolicy.isPrivateLanIpv4(ip) &&
            state.connectionState == ConnectionState.DISCONNECTED
        ) {
            connectToTv(ip, state.activeTvName)
        }
    }

    fun refreshActiveSubnets() {
        viewModelScope.launch {
            val subnets = discoveryManager.getActivePrivateSubnets()
            _uiState.update { it.copy(activeSubnets = subnets) }
        }
    }

    fun startDiscoveryScan() {
        if (_uiState.value.isScanning) return
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isScanning = true,
                    scanProgressText = "Running SSDP + Hotspot/Wi-Fi Subnet Scan…"
                )
            }
            appendLog("Started triple-method discovery (SSDP + /24 subnet scan on ports 3001/3000)")
            val (subnets, foundTvs) = discoveryManager.discoverTvs { progress ->
                _uiState.update { it.copy(scanProgressText = progress) }
            }
            _uiState.update {
                it.copy(
                    isScanning = false,
                    activeSubnets = subnets,
                    discoveredTvs = foundTvs,
                    scanProgressText = if (foundTvs.isEmpty()) {
                        "No LG TV responded on ports 3001/3000. Verify TV is connected to this Wi-Fi or Hotspot, or enter TV IP manually."
                    } else {
                        "Found ${foundTvs.size} candidate LG TV(s)"
                    }
                )
            }
            appendLog("Discovery completed: ${foundTvs.size} TV(s) found across ${subnets.size} subnet(s)")
        }
    }

    fun connectToDiscoveredTv(tv: DiscoveredTv) {
        connectToTv(tv.ip, tv.name)
    }

    fun connectToTv(ip: String, name: String? = null) {
        val cleanIp = ip.trim()
        if (!LanNetworkPolicy.isPrivateLanIpv4(cleanIp)) {
            showActionBanner("Enter a valid private LAN IP (192.168.x.x, 10.x.x.x, or 172.16–31.x.x)")
            return
        }
        viewModelScope.launch {
            val saved = preferencesStore.profileFlow.first()
            val resolvedName = name?.takeIf { it.isNotBlank() } ?: saved.name.ifBlank { "LG 32LQ640BPTA" }
            val clientKey = if (saved.ip == cleanIp) saved.clientKey else saved.clientKey.takeIf { it.isNotBlank() }

            preferencesStore.saveTargetIpAndName(cleanIp, resolvedName)
            _uiState.update {
                it.copy(
                    activeTvIp = cleanIp,
                    activeTvName = resolvedName
                )
            }
            webOsClient.connect(cleanIp, clientKey)
        }
    }

    fun reconnectSavedTv() {
        val state = _uiState.value
        val ip = state.activeTvIp.ifBlank { state.savedProfile.ip }
        if (ip.isBlank()) {
            showActionBanner("No saved TV IP yet. Scan or enter TV IP in Connect tab.")
            return
        }
        connectToTv(ip, state.activeTvName)
    }

    fun disconnectTv() {
        webOsClient.disconnect()
        showActionBanner("Disconnected from TV")
    }

    fun forgetAndRePair() {
        viewModelScope.launch {
            preferencesStore.clearClientKey()
            val ip = _uiState.value.activeTvIp.ifBlank { _uiState.value.savedProfile.ip }
            val name = _uiState.value.activeTvName
            webOsClient.disconnect()
            appendLog("Cleared saved client-key for re-pairing")
            if (ip.isNotBlank() && LanNetworkPolicy.isPrivateLanIpv4(ip)) {
                webOsClient.connect(ip, savedClientKey = null)
                showActionBanner("Re-pairing with $name ($ip) — check your TV screen")
            } else {
                showActionBanner("Cleared saved pairing key")
            }
        }
    }

    fun saveMacAddress(macInput: String) {
        val normalized = WakeOnLanSender.normalizeMacAddress(macInput)
        if (normalized == null) {
            showActionBanner("Invalid MAC format. Use AA:BB:CC:DD:EE:FF")
            return
        }
        viewModelScope.launch {
            preferencesStore.saveMacAddress(normalized)
            showActionBanner("Saved TV Wireless MAC: $normalized")
            appendLog("Saved Wake-on-LAN MAC: $normalized")
        }
    }

    fun wakeTvViaWol(macOverride: String? = null) {
        val rawMac = macOverride?.takeIf { it.isNotBlank() } ?: _uiState.value.savedProfile.macAddress
        val normalized = WakeOnLanSender.normalizeMacAddress(rawMac)
        if (normalized == null) {
            showActionBanner("Set your LG TV Wireless MAC in the Connect tab first")
            return
        }
        val targetIp = _uiState.value.activeTvIp.ifBlank { _uiState.value.savedProfile.ip }
        viewModelScope.launch {
            val result = WakeOnLanSender.sendMagicPacket(normalized, targetIp)
            result.onSuccess { count ->
                appendLog("Wake-on-LAN Magic Packet sent ($count UDP broadcasts to ports 9 & 7) for $normalized")
                showActionBanner("Wake-on-LAN packet sent to $normalized")
            }.onFailure { err ->
                appendLog("Wake-on-LAN failed: ${err.message}", isError = true)
                showActionBanner("Wake-on-LAN failed: ${err.message}")
            }
        }
    }

    fun setTouchpadSensitivity(sensitivity: Float) {
        val clamped = sensitivity.coerceIn(0.6f, 3.0f)
        _uiState.update {
            it.copy(savedProfile = it.savedProfile.copy(touchpadSensitivity = clamped))
        }
        viewModelScope.launch {
            preferencesStore.saveTouchpadSensitivity(clamped)
        }
    }

    // --- Remote Button Actions ---

    fun pressPointerButton(button: PointerButton) {
        val ok = webOsClient.sendPointerButton(button)
        if (!ok) {
            handleNotConnectedFeedback("Pointer socket not ready — connect to TV first")
        }
    }

    fun powerOffTv() {
        if (webOsClient.turnOffTv()) {
            showActionBanner("Sent Power Off (ssap://system/turnOff)")
        } else {
            handleNotConnectedFeedback("Connect to TV before sending Power Off")
        }
    }

    fun volumeUp() {
        if (!webOsClient.volumeUp()) {
            webOsClient.sendPointerButton(PointerButton.VOLUMEUP)
        }
    }

    fun volumeDown() {
        if (!webOsClient.volumeDown()) {
            webOsClient.sendPointerButton(PointerButton.VOLUMEDOWN)
        }
    }

    fun setVolume(level: Int) {
        val clamped = level.coerceIn(0, 100)
        _uiState.update { it.copy(volumeState = it.volumeState.copy(volume = clamped)) }
        webOsClient.setVolume(clamped)
    }

    fun toggleMute() {
        val currentMuted = _uiState.value.volumeState.muted
        val sent = webOsClient.setMute(!currentMuted)
        if (!sent) {
            webOsClient.sendPointerButton(PointerButton.MUTE)
        }
    }

    fun channelUp() {
        if (!webOsClient.channelUp()) {
            webOsClient.sendPointerButton(PointerButton.CHANNELUP)
        }
    }

    fun channelDown() {
        if (!webOsClient.channelDown()) {
            webOsClient.sendPointerButton(PointerButton.CHANNELDOWN)
        }
    }

    fun mediaPlay() {
        if (!webOsClient.mediaPlay()) webOsClient.sendPointerButton(PointerButton.PLAY)
    }

    fun mediaPause() {
        if (!webOsClient.mediaPause()) webOsClient.sendPointerButton(PointerButton.PAUSE)
    }

    fun mediaStop() {
        if (!webOsClient.mediaStop()) webOsClient.sendPointerButton(PointerButton.STOP)
    }

    fun mediaRewind() {
        if (!webOsClient.mediaRewind()) webOsClient.sendPointerButton(PointerButton.REWIND)
    }

    fun mediaFastForward() {
        if (!webOsClient.mediaFastForward()) webOsClient.sendPointerButton(PointerButton.FASTFORWARD)
    }

    // --- Touchpad & Keyboard ---

    fun onTouchpadDrag(dx: Float, dy: Float) {
        val sensitivity = _uiState.value.savedProfile.touchpadSensitivity
        webOsClient.sendPointerMoveThrottled(dx * sensitivity, dy * sensitivity, down = 0)
    }

    fun onTouchpadDragEnd() {
        webOsClient.flushPendingPointerMove()
    }

    fun onTouchpadClick() {
        if (!webOsClient.sendPointerClick()) {
            handleNotConnectedFeedback("Connect to TV to use Magic Remote click")
        }
    }

    fun onTouchpadScroll(dy: Int) {
        webOsClient.sendPointerScroll(dy = dy)
    }

    fun sendImeText(text: String, replace: Int = 0) {
        if (text.isEmpty()) return
        if (webOsClient.insertText(text, replace)) {
            showActionBanner("Sent text to TV keyboard")
        } else {
            handleNotConnectedFeedback("Connect to TV to type text")
        }
    }

    fun sendImeBackspace(count: Int = 1) {
        if (!webOsClient.deleteCharacters(count)) {
            handleNotConnectedFeedback("Connect to TV to delete text")
        }
    }

    fun sendImeEnter() {
        if (!webOsClient.sendEnterKey()) {
            handleNotConnectedFeedback("Connect to TV to send Enter")
        }
    }

    // --- Apps & Inputs ---

    fun refreshAppsAndInputs() {
        if (!webOsClient.isConnected()) {
            handleNotConnectedFeedback("Connect to TV to load installed apps and inputs")
            return
        }
        _uiState.update { it.copy(isLoadingApps = true, isLoadingInputs = true) }
        webOsClient.refreshLaunchPoints()
        webOsClient.refreshExternalInputs()
    }

    fun launchApp(app: TvAppLaunchPoint) {
        if (webOsClient.launchApp(app.id)) {
            showActionBanner("Launching ${app.title}…")
            appendLog("Launched app: ${app.title} (${app.id})")
        } else {
            handleNotConnectedFeedback("Connect to TV to launch ${app.title}")
        }
    }

    fun launchLiveTv() {
        if (webOsClient.launchApp("com.webos.app.livetv")) {
            showActionBanner("Switching to Live TV…")
        } else {
            handleNotConnectedFeedback("Connect to TV first")
        }
    }

    fun openInputPickerOrSwitch(input: TvExternalInput? = null) {
        if (input != null) {
            if (webOsClient.switchInput(input.id)) {
                showActionBanner("Switched input to ${input.label}")
                appendLog("Switched input to ${input.label} (${input.id})")
            } else {
                handleNotConnectedFeedback("Connect to TV first")
            }
        } else {
            // Open LG webOS Home Dashboard / Input selector app
            if (!webOsClient.launchApp("com.webos.app.homeconnect")) {
                webOsClient.sendPointerButton(PointerButton.LIST)
            }
        }
    }

    private fun handleNotConnectedFeedback(msg: String) {
        showActionBanner(msg)
    }

    private fun showActionBanner(message: String) {
        _uiState.update { it.copy(lastActionBanner = message) }
        bannerClearJob?.cancel()
        bannerClearJob = viewModelScope.launch {
            delay(3200L)
            _uiState.update { current ->
                if (current.lastActionBanner == message) current.copy(lastActionBanner = null) else current
            }
        }
    }

    private fun appendLog(message: String, isError: Boolean = false) {
        val ts = synchronized(timeFormat) { timeFormat.format(Date()) }
        _uiState.update { current ->
            val updated = (listOf(ConnectionLogEntry(ts, message, isError)) + current.logs).take(25)
            current.copy(logs = updated)
        }
    }

    override fun onCleared() {
        super.onCleared()
        webOsClient.disconnect()
    }
}
