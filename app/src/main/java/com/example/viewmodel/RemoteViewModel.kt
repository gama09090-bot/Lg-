package com.example.viewmodel

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.bluetooth.AppNavigationEngine
import com.example.bluetooth.BluetoothProfileInspector
import com.example.bluetooth.CompatibilityChecker
import com.example.bluetooth.HidKeyboardReport
import com.example.bluetooth.LgBluetoothManager
import com.example.bluetooth.SmartCommandDatabase
import com.example.bluetooth.VoiceHidInputManager
import com.example.data.VerificationStore
import com.example.model.AppNavigationUiState
import com.example.model.CommandTransmissionRecord
import com.example.model.HidConnectionState
import com.example.model.HidDescriptorMode
import com.example.model.HidProxyState
import com.example.model.RemoteCommand
import com.example.model.RemoteUiState
import com.example.model.VerificationStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class RemoteViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val compatibilityChecker = CompatibilityChecker(appContext)
    private val verificationStore = VerificationStore(appContext)

    private val bluetoothManager: LgBluetoothManager = LgBluetoothManager(
        context = appContext,
        onAdapterStateChanged = { enabled ->
            if (enabled) {
                bluetoothManager.initializeHidProfile(_uiState.value.descriptorMode)
            }
            recomputeState()
        }
    )

    private val voiceInputManager = VoiceHidInputManager(
        context = appContext,
        onFinalTranscript = { transcript ->
            sendVoiceTranscriptToTv(transcript)
        }
    )
    private val profileInspector = BluetoothProfileInspector(appContext)
    private val appNavigationEngine = AppNavigationEngine(bluetoothManager.commandManager)

    private val activeVerificationMacFlow = MutableStateFlow("DEFAULT_TV")
    private var persistedVerifications: Map<RemoteCommand, VerificationStatus> = emptyMap()
    private val sessionCommandStatuses = mutableMapOf<RemoteCommand, VerificationStatus>()
    private val lastTransmissionByCommand = mutableMapOf<RemoteCommand, CommandTransmissionRecord>()
    private var lastChannelProbe = SmartCommandDatabase.ChannelProbeSnapshot()
    private var repeatJob: Job? = null
    private var appNavJob: Job? = null
    private var autoSuiteJob: Job? = null

    private val _uiState = MutableStateFlow(
        RemoteUiState(
            capabilities = compatibilityChecker.inspectHardwareCapabilities(bluetoothManager.hidProxyState.value)
        )
    )
    val uiState: StateFlow<RemoteUiState> = _uiState.asStateFlow()

    init {
        observeSavedPreferences()
        observeBluetoothStreams()
        profileInspector.startMonitoring()
        bluetoothManager.start()
        recomputeState()
    }

    private fun observeSavedPreferences() {
        verificationStore.descriptorModeFlow
            .onEach { savedMode ->
                if (_uiState.value.descriptorMode != savedMode) {
                    _uiState.update { it.copy(descriptorMode = savedMode) }
                    bluetoothManager.switchDescriptorMode(savedMode)
                    recomputeState()
                }
            }
            .launchIn(viewModelScope)

        verificationStore.lastConnectedTvFlow
            .onEach { (address, name) ->
                _uiState.update {
                    it.copy(lastKnownTvAddress = address, lastKnownTvName = name)
                }
                if (bluetoothManager.connectedDeviceAddress.value == null && !address.isNullOrBlank()) {
                    activeVerificationMacFlow.value = address
                }
                recomputeState()
            }
            .launchIn(viewModelScope)

        activeVerificationMacFlow
            .flatMapLatest { mac -> verificationStore.observeVerificationsForDevice(mac) }
            .onEach { storedMap ->
                persistedVerifications = storedMap
                recomputeState()
            }
            .launchIn(viewModelScope)
    }

    private fun observeBluetoothStreams() {
        bluetoothManager.hidProxyState
            .onEach { recomputeState() }
            .launchIn(viewModelScope)

        bluetoothManager.registrationState
            .onEach { recomputeState() }
            .launchIn(viewModelScope)

        bluetoothManager.connectionState
            .onEach { connState ->
                val connectedAddr = bluetoothManager.connectedDeviceAddress.value
                val connectedName = bluetoothManager.connectedDeviceName.value
                bluetoothManager.refreshPairedDevices(if (connState == HidConnectionState.CONNECTED) connectedAddr else null)

                if (connState == HidConnectionState.CONNECTED && !connectedAddr.isNullOrBlank()) {
                    activeVerificationMacFlow.value = connectedAddr
                    viewModelScope.launch {
                        verificationStore.saveLastConnectedTv(
                            address = connectedAddr,
                            name = connectedName ?: connectedAddr
                        )
                    }
                    if (_uiState.value.reconnectAttempted) {
                        _uiState.update { it.copy(reconnectSucceeded = true) }
                    }
                    // Automatic non-disruptive compatibility & SDP profile probe on TV connection
                    profileInspector.inspectDeviceSdp(connectedAddr, connectedName)
                    runAutomaticConnectionProbe()
                } else if (connState == HidConnectionState.DISCONNECTED) {
                    cancelHoldRepeat()
                    appNavJob?.cancel()
                    lastChannelProbe = SmartCommandDatabase.ChannelProbeSnapshot()
                }
                recomputeState()
            }
            .launchIn(viewModelScope)

        bluetoothManager.connectedDeviceName
            .onEach { recomputeState() }
            .launchIn(viewModelScope)

        bluetoothManager.hidError
            .onEach { err ->
                if (!err.isNullOrBlank()) {
                    _uiState.update { it.copy(statusBannerMessage = err) }
                }
                recomputeState()
            }
            .launchIn(viewModelScope)

        bluetoothManager.scanStatusMessage
            .onEach { msg ->
                if (!msg.isNullOrBlank()) {
                    _uiState.update { it.copy(statusBannerMessage = msg) }
                }
                recomputeState()
            }
            .launchIn(viewModelScope)

        bluetoothManager.isBluetoothEnabled
            .onEach { recomputeState() }
            .launchIn(viewModelScope)

        bluetoothManager.discoverabilityState
            .onEach { recomputeState() }
            .launchIn(viewModelScope)

        bluetoothManager.pairedDevices
            .onEach { recomputeState() }
            .launchIn(viewModelScope)

        bluetoothManager.isScanning
            .onEach { recomputeState() }
            .launchIn(viewModelScope)

        bluetoothManager.discoveredDevices
            .onEach { recomputeState() }
            .launchIn(viewModelScope)

        voiceInputManager.state
            .onEach { voice ->
                _uiState.update { it.copy(voiceState = voice) }
            }
            .launchIn(viewModelScope)

        profileInspector.discoveredUuids
            .onEach { recomputeState() }
            .launchIn(viewModelScope)

        profileInspector.isScanningSdp
            .onEach { recomputeState() }
            .launchIn(viewModelScope)
    }

    fun requiredBluetoothPermissions(): List<String> = compatibilityChecker.requiredBluetoothPermissions()

    fun onPermissionsResult() {
        bluetoothManager.refreshPairedDevices()
        bluetoothManager.initializeHidProfile(_uiState.value.descriptorMode)
        recomputeState()
    }

    fun onForegroundResumed() {
        bluetoothManager.refreshState()
        voiceInputManager.refreshAvailability()
        recomputeState()
    }

    fun onForegroundPaused() {
        cancelHoldRepeat()
        bluetoothManager.stopDeviceScan()
        voiceInputManager.cancelListening()
        viewModelScope.launch {
            bluetoothManager.releaseActiveKey()
            bluetoothManager.releaseAllReportsImmediate()
        }
    }

    // --- Bluetooth Device Scanning & Pairing ---

    fun startDeviceScan() {
        bluetoothManager.startDeviceScan()
        recomputeState()
    }

    fun stopDeviceScan() {
        bluetoothManager.stopDeviceScan()
        recomputeState()
    }

    fun toggleDeviceScan() {
        if (bluetoothManager.isScanning.value) {
            stopDeviceScan()
        } else {
            startDeviceScan()
        }
    }

    fun pairDiscoveredDevice(address: String) {
        bluetoothManager.pairDevice(address)
        recomputeState()
    }

    // --- Voice Input ---

    fun hasRecordAudioPermission(): Boolean = voiceInputManager.hasRecordAudioPermission()

    fun onAudioPermissionResult(granted: Boolean) {
        voiceInputManager.refreshAvailability()
        if (granted) {
            voiceInputManager.startListening()
        } else {
            _uiState.update {
                it.copy(
                    statusBannerMessage = "Microphone permission denied. Voice Command requires RECORD_AUDIO to capture speech."
                )
            }
        }
    }

    fun toggleVoiceCommand() {
        if (_uiState.value.voiceState.isListening) {
            voiceInputManager.stopListening()
        } else {
            voiceInputManager.startListening()
        }
    }

    private fun sendVoiceTranscriptToTv(transcript: String) {
        if (transcript.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isTextSending = true) }
            try {
                val record = bluetoothManager.sendText(transcript)
                appendTransmissionLog(
                    record.copy(commandName = "Voice: \"$transcript\"")
                )
            } finally {
                _uiState.update { it.copy(isTextSending = false) }
            }
        }
    }

    // --- SDP Profile Audit & Compatibility Probes ---

    fun inspectTargetTvProfiles() {
        val targetAddr = bluetoothManager.connectedDeviceAddress.value
            ?: _uiState.value.pairedDevices.firstOrNull { it.isLikelyLgTv }?.address
            ?: _uiState.value.lastKnownTvAddress
            ?: _uiState.value.pairedDevices.firstOrNull()?.address

        if (targetAddr.isNullOrBlank()) {
            _uiState.update {
                it.copy(statusBannerMessage = "Pair your LG 32LQ640BPTA TV first before running Bluetooth SDP profile inspection.")
            }
            return
        }

        val name = bluetoothManager.connectedDeviceName.value
            ?: _uiState.value.pairedDevices.firstOrNull { it.address == targetAddr }?.name
        profileInspector.inspectDeviceSdp(targetAddr, name)
        recomputeState()
    }

    fun runAutomaticConnectionProbe() {
        autoSuiteJob?.cancel()
        autoSuiteJob = viewModelScope.launch {
            _uiState.update { it.copy(isAutoSuiteRunning = true) }
            try {
                delay(350L)
                lastChannelProbe = bluetoothManager.probeActiveChannels()
                recomputeState()
            } finally {
                _uiState.update { it.copy(isAutoSuiteRunning = false) }
            }
        }
    }

    fun runActiveCompatibilityTestSuite() {
        autoSuiteJob?.cancel()
        autoSuiteJob = viewModelScope.launch {
            _uiState.update { it.copy(isAutoSuiteRunning = true) }
            try {
                lastChannelProbe = bluetoothManager.probeActiveChannels()
                val sampleCommands = listOf(
                    RemoteCommand.RIGHT,
                    RemoteCommand.GAMEPAD_RIGHT,
                    RemoteCommand.HOME,
                    RemoteCommand.VOLUME_UP,
                    RemoteCommand.PLAY_PAUSE,
                    RemoteCommand.CHANNEL_UP
                )
                for (cmd in sampleCommands) {
                    val rec = bluetoothManager.sendCommand(cmd)
                    recordCommandTransmission(cmd, rec)
                    delay(220L)
                }
                _uiState.update {
                    it.copy(
                        statusBannerMessage = "Active 7-category test transmitted. Observe TV response and mark each command GREEN or RED in Smart Command Database."
                    )
                }
            } finally {
                _uiState.update { it.copy(isAutoSuiteRunning = false) }
                recomputeState()
            }
        }
    }

    // --- webOS Application Navigation ---

    fun launchWebOsAppByNavigation(appLabel: String, stepsRight: Int, sendOk: Boolean = true) {
        appNavJob?.cancel()
        appNavJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    appNavigationState = AppNavigationUiState(
                        isRunning = true,
                        activeStepMessage = "Starting App Navigation for $appLabel…",
                        lastResultMessage = null
                    )
                )
            }
            try {
                val result = appNavigationEngine.launchAppByTileSteps(
                    appLabel = appLabel,
                    stepsRightFromHome = stepsRight,
                    sendEnterToLaunch = sendOk,
                    onStepProgress = { progress ->
                        _uiState.update {
                            it.copy(
                                appNavigationState = it.appNavigationState.copy(activeStepMessage = progress)
                            )
                        }
                    }
                )
                result.records.forEach { appendTransmissionLog(it) }
                _uiState.update {
                    it.copy(
                        appNavigationState = AppNavigationUiState(
                            isRunning = false,
                            activeStepMessage = null,
                            lastResultMessage = result.summary
                        )
                    )
                }
            } finally {
                _uiState.update {
                    it.copy(appNavigationState = it.appNavigationState.copy(isRunning = false, activeStepMessage = null))
                }
                recomputeState()
            }
        }
    }

    fun cancelAppNavigation() {
        appNavJob?.cancel()
        appNavJob = null
        _uiState.update {
            it.copy(
                appNavigationState = AppNavigationUiState(
                    isRunning = false,
                    activeStepMessage = null,
                    lastResultMessage = "App Navigation sequence cancelled."
                )
            )
        }
    }

    // --- Connection & HID Lifecycle ---

    fun refreshPairedDevices() {
        bluetoothManager.refreshPairedDevices()
        recomputeState()
    }

    fun registerHidApp() {
        if (bluetoothManager.hidProxyState.value != HidProxyState.AVAILABLE) {
            bluetoothManager.initializeHidProfile(_uiState.value.descriptorMode)
        } else {
            bluetoothManager.registerHidApp(_uiState.value.descriptorMode)
        }
        recomputeState()
    }

    fun unregisterHidApp() {
        cancelHoldRepeat()
        bluetoothManager.unregisterHidApp()
        recomputeState()
    }

    fun setDescriptorMode(mode: HidDescriptorMode) {
        cancelHoldRepeat()
        viewModelScope.launch {
            verificationStore.saveDescriptorMode(mode)
        }
        bluetoothManager.switchDescriptorMode(mode)
        _uiState.update {
            it.copy(
                descriptorMode = mode,
                statusBannerMessage = "Switched HID descriptor to ${mode.displayName}."
            )
        }
        recomputeState()
    }

    fun connectToDevice(address: String) {
        val isReconnect = address.equals(_uiState.value.lastKnownTvAddress, ignoreCase = true)
        if (isReconnect) {
            _uiState.update { it.copy(reconnectAttempted = true, reconnectSucceeded = false) }
        }
        bluetoothManager.connect(address)
        recomputeState()
    }

    fun reconnectLastTv() {
        val lastAddr = _uiState.value.lastKnownTvAddress
        if (lastAddr.isNullOrBlank()) {
            _uiState.update {
                it.copy(statusBannerMessage = "No previously connected TV found. Pair and connect a TV first.")
            }
            return
        }
        _uiState.update { it.copy(reconnectAttempted = true, reconnectSucceeded = false) }
        bluetoothManager.connect(lastAddr)
        recomputeState()
    }

    fun disconnectDevice() {
        cancelHoldRepeat()
        bluetoothManager.disconnect()
        recomputeState()
    }

    fun createEnableBluetoothIntent(): Intent = bluetoothManager.createEnableBluetoothIntent()

    fun createDiscoverableIntent(): Intent = bluetoothManager.createDiscoverableIntent(120)

    fun createBluetoothSettingsIntent(): Intent = bluetoothManager.createBluetoothSettingsIntent()

    // --- HID Command Transmission ---

    fun onCommandTap(command: RemoteCommand) {
        viewModelScope.launch {
            val record = bluetoothManager.sendCommand(command)
            recordCommandTransmission(command, record)
        }
    }

    fun onCommandHoldStart(command: RemoteCommand) {
        cancelHoldRepeat()
        _uiState.update { it.copy(activeHeldCommand = command) }
        repeatJob = viewModelScope.launch {
            val initialRecord = bluetoothManager.sendCommand(command)
            recordCommandTransmission(command, initialRecord)

            if (!command.supportsHoldRepeat || !initialRecord.pressSent) {
                return@launch
            }

            delay(HOLD_INITIAL_DELAY_MS)
            while (isActive && bluetoothManager.isHidConnected()) {
                val repeatRecord = bluetoothManager.sendCommand(command)
                recordCommandTransmission(command, repeatRecord)
                if (!repeatRecord.pressSent) break
                delay(HOLD_REPEAT_INTERVAL_MS)
            }
        }
    }

    fun onCommandHoldEnd() {
        cancelHoldRepeat()
        viewModelScope.launch {
            bluetoothManager.releaseActiveKey()
        }
    }

    fun sendBackspaceKey() {
        viewModelScope.launch {
            val record = bluetoothManager.sendRawKeyboardKey("Backspace", HidKeyboardReport.KEY_BACKSPACE)
            appendTransmissionLog(record)
        }
    }

    fun sendSpaceKey() {
        viewModelScope.launch {
            val record = bluetoothManager.sendRawKeyboardKey("Space", HidKeyboardReport.KEY_SPACE)
            appendTransmissionLog(record)
        }
    }

    fun sendTextToTv(text: String) {
        if (text.isEmpty() || _uiState.value.isTextSending) return
        viewModelScope.launch {
            _uiState.update { it.copy(isTextSending = true) }
            try {
                val record = bluetoothManager.sendText(text)
                appendTransmissionLog(record)
            } finally {
                _uiState.update { it.copy(isTextSending = false) }
            }
        }
    }

    fun emergencyReleaseAllKeys() {
        cancelHoldRepeat()
        viewModelScope.launch {
            val record = bluetoothManager.releaseAllKeys()
            appendTransmissionLog(record)
            _uiState.update { it.copy(statusBannerMessage = record.detail) }
        }
    }

    // --- Physical TV Verification Tracking ---

    fun markCommandPhysicallyVerified(command: RemoteCommand) {
        val targetMac = currentVerificationMac()
        sessionCommandStatuses[command] = VerificationStatus.VERIFIED_WORKING
        viewModelScope.launch {
            verificationStore.saveCommandVerification(targetMac, command, VerificationStatus.VERIFIED_WORKING)
        }
        recomputeState()
    }

    fun markCommandUnsupported(command: RemoteCommand) {
        val targetMac = currentVerificationMac()
        sessionCommandStatuses[command] = VerificationStatus.UNSUPPORTED_OR_FAILED
        viewModelScope.launch {
            verificationStore.saveCommandVerification(targetMac, command, VerificationStatus.UNSUPPORTED_OR_FAILED)
        }
        recomputeState()
    }

    fun resetVerificationsForCurrentTv() {
        val targetMac = currentVerificationMac()
        sessionCommandStatuses.clear()
        viewModelScope.launch {
            verificationStore.clearVerificationsForDevice(targetMac)
        }
        _uiState.update { it.copy(statusBannerMessage = "Cleared saved physical verifications for $targetMac.") }
        recomputeState()
    }

    fun clearTransmissionLog() {
        _uiState.update { it.copy(transmissionLog = emptyList(), lastTransmission = null) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    private fun currentVerificationMac(): String {
        return bluetoothManager.connectedDeviceAddress.value
            ?: _uiState.value.lastKnownTvAddress
            ?: "DEFAULT_TV"
    }

    private fun cancelHoldRepeat() {
        repeatJob?.cancel()
        repeatJob = null
        if (_uiState.value.activeHeldCommand != null) {
            _uiState.update { it.copy(activeHeldCommand = null) }
        }
    }

    private fun recordCommandTransmission(command: RemoteCommand, record: CommandTransmissionRecord) {
        val persisted = persistedVerifications[command]
        val resolvedStatus = when {
            record.status == VerificationStatus.UNSUPPORTED_OR_FAILED -> VerificationStatus.UNSUPPORTED_OR_FAILED
            persisted == VerificationStatus.VERIFIED_WORKING -> VerificationStatus.VERIFIED_WORKING
            else -> VerificationStatus.TRANSMITTED
        }
        val finalized = record.copy(status = resolvedStatus)
        sessionCommandStatuses[command] = resolvedStatus
        lastTransmissionByCommand[command] = finalized
        appendTransmissionLog(finalized)
        recomputeState()
    }

    private fun appendTransmissionLog(record: CommandTransmissionRecord) {
        _uiState.update { state ->
            val updatedLog = (listOf(record) + state.transmissionLog).take(MAX_LOG_ENTRIES)
            state.copy(
                lastTransmission = record,
                transmissionLog = updatedLog
            )
        }
    }

    private fun recomputeState() {
        val capabilities = compatibilityChecker.inspectHardwareCapabilities(bluetoothManager.hidProxyState.value)
        val regState = bluetoothManager.registrationState.value
        val connState = bluetoothManager.connectionState.value
        val connName = bluetoothManager.connectedDeviceName.value
        val connAddress = bluetoothManager.connectedDeviceAddress.value
        val descMode = bluetoothManager.descriptorMode.value
        val discState = bluetoothManager.discoverabilityState.value
        val paired = bluetoothManager.pairedDevices.value
        val scanning = bluetoothManager.isScanning.value
        val discovered = bluetoothManager.discoveredDevices.value

        val mergedStatuses = buildMap {
            RemoteCommand.entries.forEach { cmd ->
                val effective = when {
                    !cmd.isAvailableInMode(descMode) -> VerificationStatus.UNSUPPORTED_OR_FAILED
                    persistedVerifications[cmd] != null -> persistedVerifications[cmd]!!
                    sessionCommandStatuses[cmd] != null -> sessionCommandStatuses[cmd]!!
                    else -> VerificationStatus.UNVERIFIED
                }
                put(cmd, effective)
            }
        }

        val current = _uiState.value
        val diagnostics = compatibilityChecker.evaluateTenPointDiagnostics(
            capabilities = capabilities,
            registrationState = regState,
            discoverabilityState = discState,
            pairedDevices = paired,
            connectionState = connState,
            connectedDeviceName = connName,
            descriptorMode = descMode,
            commandStatuses = mergedStatuses,
            lastKnownTvAddress = current.lastKnownTvAddress,
            reconnectAttempted = current.reconnectAttempted,
            reconnectSucceeded = current.reconnectSucceeded
        )

        val commandDatabase = SmartCommandDatabase.buildDatabase(
            descriptorMode = descMode,
            commandStatuses = mergedStatuses,
            lastTransmissionByCommand = lastTransmissionByCommand
        )

        val profileAudit = profileInspector.buildAuditReport(
            hidProxyState = capabilities.hidProxyState,
            descriptorMode = descMode,
            isHidConnected = connState == HidConnectionState.CONNECTED
        )

        val autoSuite = SmartCommandDatabase.evaluateAutoCompatibilitySuite(
            connectionState = connState,
            connectedTvName = connName,
            descriptorMode = descMode,
            probe = lastChannelProbe,
            commandStatuses = mergedStatuses
        )

        _uiState.update { state ->
            state.copy(
                capabilities = capabilities,
                descriptorMode = descMode,
                registrationState = regState,
                connectionState = connState,
                discoverabilityState = discState,
                connectedDeviceName = connName,
                connectedDeviceAddress = connAddress,
                pairedDevices = paired,
                isScanningDevices = scanning,
                discoveredDevices = discovered,
                commandStatuses = mergedStatuses,
                commandDatabase = commandDatabase,
                profileAudit = profileAudit,
                autoCompatibilitySuite = autoSuite,
                diagnosticChecks = diagnostics
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        cancelHoldRepeat()
        appNavJob?.cancel()
        autoSuiteJob?.cancel()
        voiceInputManager.destroy()
        profileInspector.stopMonitoring()
        bluetoothManager.close()
    }

    companion object {
        private const val HOLD_INITIAL_DELAY_MS = 380L
        private const val HOLD_REPEAT_INTERVAL_MS = 125L
        private const val MAX_LOG_ENTRIES = 40
    }
}
