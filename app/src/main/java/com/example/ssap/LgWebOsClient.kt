package com.example.ssap

import com.example.model.ConnectionState
import com.example.model.SsapTransportMode
import com.example.model.TvAppLaunchPoint
import com.example.model.TvExternalInput
import com.example.model.TvVolumeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Dual-WebSocket LG webOS 22 client:
 * - Primary SSAP socket (wss://<TV_IP>:3001 with automatic fallback to ws://<TV_IP>:3000)
 * - Secondary Pointer Input Socket (opened via ssap://com.webos.service.networkinput/getPointerInputSocket)
 *   with automatic reconnect if dropped while the main SSAP socket stays alive.
 */
class LgWebOsClient(
    private val scope: CoroutineScope,
    private val callbacks: Callbacks,
    private val okHttpClient: OkHttpClient = LanNetworkPolicy.buildLocalLanOkHttpClient()
) {

    interface Callbacks {
        fun onConnectionStateChanged(
            state: ConnectionState,
            transport: SsapTransportMode?,
            message: String
        )
        fun onPointerSocketStateChanged(connected: Boolean)
        fun onClientKeyRegistered(ip: String, clientKey: String)
        fun onVolumeUpdated(volumeState: TvVolumeState)
        fun onAppsUpdated(apps: List<TvAppLaunchPoint>)
        fun onInputsUpdated(inputs: List<TvExternalInput>)
        fun onLog(message: String, isError: Boolean = false)
    }

    private val requestIdCounter = AtomicInteger(1)
    private val sessionGeneration = AtomicInteger(0)
    private val isRegistered = AtomicBoolean(false)
    private val fallbackAttempted = AtomicBoolean(false)

    private val pendingRequestTypes = ConcurrentHashMap<String, String>()

    @Volatile
    private var mainSocket: WebSocket? = null

    @Volatile
    private var pointerSocket: WebSocket? = null

    @Volatile
    private var currentIp: String = ""

    @Volatile
    private var currentClientKey: String? = null

    @Volatile
    private var activeTransport: SsapTransportMode? = null

    private var pointerReconnectJob: Job? = null
    private var pointerRetryCount = 0

    // Smooth ~60fps touchpad move throttling state
    private val lastMoveSentMs = AtomicLong(0L)
    private val moveLock = Any()
    private var accumulatedDx = 0f
    private var accumulatedDy = 0f

    fun isConnected(): Boolean = mainSocket != null && isRegistered.get()

    fun isPointerConnected(): Boolean = pointerSocket != null

    fun connect(tvIp: String, savedClientKey: String?) {
        val cleanIp = tvIp.trim()
        if (!LanNetworkPolicy.isPrivateLanIpv4(cleanIp)) {
            val msg = "Invalid local LAN IP '$cleanIp'. Enter a private Wi-Fi or Hotspot IP (e.g. 192.168.x.x)."
            callbacks.onLog(msg, isError = true)
            callbacks.onConnectionStateChanged(ConnectionState.ERROR, null, msg)
            return
        }

        disconnectInternal(notifyDisconnected = false)

        val generation = sessionGeneration.incrementAndGet()
        currentIp = cleanIp
        currentClientKey = savedClientKey?.takeIf { it.isNotBlank() }
        fallbackAttempted.set(false)
        pointerRetryCount = 0

        openPrimarySocket(cleanIp, SsapTransportMode.WSS_3001, generation)
    }

    fun disconnect() {
        sessionGeneration.incrementAndGet()
        disconnectInternal(notifyDisconnected = true)
    }

    private fun disconnectInternal(notifyDisconnected: Boolean) {
        pointerReconnectJob?.cancel()
        pointerReconnectJob = null
        isRegistered.set(false)
        pendingRequestTypes.clear()

        val oldPointer = pointerSocket
        pointerSocket = null
        runCatching { oldPointer?.close(1000, "Client disconnect") }
        callbacks.onPointerSocketStateChanged(false)

        val oldMain = mainSocket
        mainSocket = null
        runCatching { oldMain?.close(1000, "Client disconnect") }

        activeTransport = null
        if (notifyDisconnected) {
            callbacks.onConnectionStateChanged(
                ConnectionState.DISCONNECTED,
                null,
                "Disconnected from TV"
            )
            callbacks.onLog("Disconnected from TV")
        }
    }

    private fun openPrimarySocket(ip: String, mode: SsapTransportMode, generation: Int) {
        val url = "${mode.scheme}://$ip:${mode.port}"
        activeTransport = mode
        callbacks.onConnectionStateChanged(
            ConnectionState.CONNECTING,
            mode,
            "Connecting to $ip (${mode.label})…"
        )
        callbacks.onLog("Opening SSAP socket: $url")

        val request = Request.Builder()
            .url(url)
            .build()

        mainSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {

            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (generation != sessionGeneration.get()) {
                    webSocket.close(1000, "Stale session")
                    return
                }
                callbacks.onLog("WebSocket connected via ${mode.label}; sending SSAP register handshake")
                val regId = nextId("reg")
                pendingRequestTypes[regId] = "register"
                val handshakeJson = SsapProtocol.buildRegisterHandshake(
                    requestId = regId,
                    clientKey = currentClientKey
                )
                webSocket.send(handshakeJson)
                if (currentClientKey.isNullOrBlank()) {
                    callbacks.onConnectionStateChanged(
                        ConnectionState.WAITING_PAIRING_PROMPT,
                        mode,
                        "Accept the pairing prompt on your LG TV screen."
                    )
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (generation != sessionGeneration.get()) return
                handleSsapMessage(text, mode, generation)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (generation != sessionGeneration.get()) return
                isRegistered.set(false)
                mainSocket = null
                closePointerSocketOnly()
                callbacks.onLog("SSAP socket closed ($code): ${reason.ifBlank { "TV closed connection" }}")
                callbacks.onConnectionStateChanged(
                    ConnectionState.DISCONNECTED,
                    null,
                    "TV connection closed"
                )
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (generation != sessionGeneration.get()) return
                val detail = t.message ?: t.javaClass.simpleName
                callbacks.onLog("SSAP ${mode.label} failed: $detail", isError = true)

                if (mode == SsapTransportMode.WSS_3001 && !isRegistered.get() && fallbackAttempted.compareAndSet(false, true)) {
                    callbacks.onLog("Falling back automatically to ws://$ip:3000")
                    openPrimarySocket(ip, SsapTransportMode.WS_3000, generation)
                    return
                }

                isRegistered.set(false)
                mainSocket = null
                closePointerSocketOnly()
                callbacks.onConnectionStateChanged(
                    ConnectionState.ERROR,
                    null,
                    "Could not reach LG TV at $ip ($detail)"
                )
            }
        })
    }

    private fun handleSsapMessage(rawJson: String, mode: SsapTransportMode, generation: Int) {
        val obj = SsapJson.parseObject(rawJson) ?: return
        val type = obj.getString("type").orEmpty()
        val id = obj.getString("id").orEmpty()
        val payload = obj.getObj("payload")

        when (type) {
            "registered" -> {
                val clientKey = payload?.getString("client-key").orEmpty()
                isRegistered.set(true)
                if (clientKey.isNotBlank()) {
                    currentClientKey = clientKey
                    callbacks.onClientKeyRegistered(currentIp, clientKey)
                }
                callbacks.onLog("SSAP registration succeeded (${mode.label})")
                callbacks.onConnectionStateChanged(
                    ConnectionState.CONNECTED,
                    mode,
                    "Connected to $currentIp (${mode.label})"
                )
                onPostRegisterBootstrap(generation)
            }

            "response" -> {
                val requestTag = pendingRequestTypes[id]
                val pairingType = payload?.getString("pairingType")
                if (pairingType == "PROMPT") {
                    callbacks.onConnectionStateChanged(
                        ConnectionState.WAITING_PAIRING_PROMPT,
                        mode,
                        "Accept the pairing prompt on your LG TV screen."
                    )
                    callbacks.onLog("Waiting for pairing confirmation on LG TV screen")
                    return
                }

                if (payload == null) return
                when (requestTag) {
                    "pointer_socket" -> {
                        pendingRequestTypes.remove(id)
                        val socketPath = payload.getString("socketPath")
                        if (!socketPath.isNullOrBlank()) {
                            openPointerSocket(socketPath, generation)
                        } else {
                            callbacks.onLog("TV did not return a pointer socketPath", isError = true)
                        }
                    }

                    "volume_sub" -> {
                        SsapProtocol.parseVolumeStatus(payload)?.let { callbacks.onVolumeUpdated(it) }
                    }

                    "list_apps" -> {
                        pendingRequestTypes.remove(id)
                        val apps = SsapProtocol.parseLaunchPoints(payload)
                        callbacks.onAppsUpdated(apps)
                        callbacks.onLog("Loaded ${apps.size} installed TV apps")
                    }

                    "list_inputs" -> {
                        pendingRequestTypes.remove(id)
                        val inputs = SsapProtocol.parseExternalInputs(payload)
                        callbacks.onInputsUpdated(inputs)
                        callbacks.onLog("Loaded ${inputs.size} external TV inputs")
                    }

                    else -> {
                        // Also catch volume updates even if sent without matching subscription tag
                        if (payload.getObj("volumeStatus") != null || payload.getInt("volume") != null) {
                            SsapProtocol.parseVolumeStatus(payload)?.let { callbacks.onVolumeUpdated(it) }
                        }
                    }
                }
            }

            "error" -> {
                val errorText = obj.getString("error") ?: payload?.getString("errorText") ?: "TV returned error"
                callbacks.onLog("TV error ($id): $errorText", isError = true)
                if (!isRegistered.get() && pendingRequestTypes[id] == "register") {
                    callbacks.onConnectionStateChanged(
                        ConnectionState.ERROR,
                        null,
                        "Pairing rejected or timed out: $errorText"
                    )
                }
            }
        }
    }

    private fun onPostRegisterBootstrap(generation: Int) {
        // 1. Visual confirmation toast on LG TV screen
        sendSsapRaw(SsapProtocol.buildCreateToast(nextId("toast"), "LG Remote Pro Connected"))
        // 2. Live Volume & Mute subscription
        val volSubId = nextId("vol")
        pendingRequestTypes[volSubId] = "volume_sub"
        sendSsapRaw(SsapProtocol.buildSubscribe(volSubId, SsapProtocol.URI_GET_VOLUME))
        // 3. Secondary Pointer Input Socket (required for D-Pad, Back, Home, Settings, Touchpad)
        requestPointerInputSocket()
        // 4. Installed Apps & External Inputs
        refreshLaunchPoints()
        refreshExternalInputs()
        // Suppress unused parameter warning while keeping explicit generation guard
        if (generation != sessionGeneration.get()) return
    }

    fun requestPointerInputSocket() {
        if (!isConnected()) return
        val reqId = nextId("ptr")
        pendingRequestTypes[reqId] = "pointer_socket"
        sendSsapRaw(SsapProtocol.buildRequest(reqId, SsapProtocol.URI_GET_POINTER_SOCKET))
    }

    private fun openPointerSocket(socketPath: String, generation: Int) {
        closePointerSocketOnly()
        callbacks.onLog("Opening Pointer Input Socket: $socketPath")

        val request = Request.Builder()
            .url(socketPath)
            .build()

        pointerSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {

            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (generation != sessionGeneration.get()) {
                    webSocket.close(1000, "Stale session")
                    return
                }
                pointerRetryCount = 0
                callbacks.onPointerSocketStateChanged(true)
                callbacks.onLog("Pointer Input Socket ready (D-Pad, Home, Back, Touchpad active)")
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (generation != sessionGeneration.get()) return
                if (pointerSocket === webSocket) {
                    pointerSocket = null
                }
                callbacks.onPointerSocketStateChanged(false)
                schedulePointerSocketRecovery(generation)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (generation != sessionGeneration.get()) return
                if (pointerSocket === webSocket) {
                    pointerSocket = null
                }
                callbacks.onPointerSocketStateChanged(false)
                callbacks.onLog("Pointer socket dropped: ${t.message ?: t.javaClass.simpleName}", isError = true)
                schedulePointerSocketRecovery(generation)
            }
        })
    }

    private fun schedulePointerSocketRecovery(generation: Int) {
        if (!isConnected() || generation != sessionGeneration.get()) return
        if (pointerRetryCount >= 5) return
        pointerReconnectJob?.cancel()
        val delayMs = (600L * (pointerRetryCount + 1)).coerceAtMost(3000L)
        pointerRetryCount++
        pointerReconnectJob = scope.launch(Dispatchers.IO) {
            delay(delayMs)
            if (isConnected() && pointerSocket == null && generation == sessionGeneration.get()) {
                callbacks.onLog("Re-opening Pointer Input Socket (attempt $pointerRetryCount)…")
                requestPointerInputSocket()
            }
        }
    }

    private fun closePointerSocketOnly() {
        pointerReconnectJob?.cancel()
        pointerReconnectJob = null
        val old = pointerSocket
        pointerSocket = null
        runCatching { old?.close(1000, "Pointer closed") }
        callbacks.onPointerSocketStateChanged(false)
    }

    // --- Pointer Socket Commands ---

    fun sendPointerButton(button: PointerButton): Boolean {
        val sock = pointerSocket
        if (sock != null) {
            return sock.send(PointerSocketProtocol.formatButton(button))
        }
        // Attempt recovery if SSAP is still alive
        if (isConnected()) {
            requestPointerInputSocket()
        }
        return false
    }

    fun sendPointerMoveThrottled(deltaX: Float, deltaY: Float, down: Int = 0) {
        val sock = pointerSocket ?: return
        val now = System.currentTimeMillis()
        var sendDx = 0
        var sendDy = 0
        synchronized(moveLock) {
            accumulatedDx += deltaX
            accumulatedDy += deltaY
            // ~60fps throttle (16ms interval)
            if (now - lastMoveSentMs.get() < 16L) {
                return
            }
            sendDx = accumulatedDx.toInt()
            sendDy = accumulatedDy.toInt()
            if (sendDx == 0 && sendDy == 0) {
                return
            }
            accumulatedDx -= sendDx
            accumulatedDy -= sendDy
            lastMoveSentMs.set(now)
        }
        sock.send(PointerSocketProtocol.formatMove(sendDx, sendDy, down))
    }

    fun flushPendingPointerMove() {
        val sock = pointerSocket ?: return
        var sendDx = 0
        var sendDy = 0
        synchronized(moveLock) {
            sendDx = accumulatedDx.toInt()
            sendDy = accumulatedDy.toInt()
            accumulatedDx = 0f
            accumulatedDy = 0f
        }
        if (sendDx != 0 || sendDy != 0) {
            sock.send(PointerSocketProtocol.formatMove(sendDx, sendDy, 0))
        }
    }

    fun sendPointerClick(): Boolean {
        val sock = pointerSocket
        if (sock != null) {
            return sock.send(PointerSocketProtocol.formatClick())
        }
        if (isConnected()) requestPointerInputSocket()
        return false
    }

    fun sendPointerScroll(dy: Int, dx: Int = 0): Boolean {
        val sock = pointerSocket ?: return false
        return sock.send(PointerSocketProtocol.formatScroll(dx = dx, dy = dy))
    }

    // --- Standard SSAP Commands ---

    fun volumeUp(): Boolean = sendSsapRequest(SsapProtocol.URI_VOLUME_UP)
    fun volumeDown(): Boolean = sendSsapRequest(SsapProtocol.URI_VOLUME_DOWN)
    fun setVolume(level: Int): Boolean = sendSsapRaw(SsapProtocol.buildSetVolume(nextId("setvol"), level))
    fun setMute(mute: Boolean): Boolean = sendSsapRaw(SsapProtocol.buildSetMute(nextId("mute"), mute))

    fun channelUp(): Boolean = sendSsapRequest(SsapProtocol.URI_CHANNEL_UP)
    fun channelDown(): Boolean = sendSsapRequest(SsapProtocol.URI_CHANNEL_DOWN)

    fun mediaPlay(): Boolean = sendSsapRequest(SsapProtocol.URI_MEDIA_PLAY)
    fun mediaPause(): Boolean = sendSsapRequest(SsapProtocol.URI_MEDIA_PAUSE)
    fun mediaStop(): Boolean = sendSsapRequest(SsapProtocol.URI_MEDIA_STOP)
    fun mediaRewind(): Boolean = sendSsapRequest(SsapProtocol.URI_MEDIA_REWIND)
    fun mediaFastForward(): Boolean = sendSsapRequest(SsapProtocol.URI_MEDIA_FAST_FORWARD)

    fun turnOffTv(): Boolean = sendSsapRequest(SsapProtocol.URI_TURN_OFF)

    fun refreshLaunchPoints(): Boolean {
        val reqId = nextId("apps")
        pendingRequestTypes[reqId] = "list_apps"
        return sendSsapRaw(SsapProtocol.buildRequest(reqId, SsapProtocol.URI_LIST_LAUNCH_POINTS))
    }

    fun launchApp(appId: String): Boolean {
        return sendSsapRaw(SsapProtocol.buildLaunchApp(nextId("launch"), appId))
    }

    fun refreshExternalInputs(): Boolean {
        val reqId = nextId("inputs")
        pendingRequestTypes[reqId] = "list_inputs"
        return sendSsapRaw(SsapProtocol.buildRequest(reqId, SsapProtocol.URI_GET_EXTERNAL_INPUTS))
    }

    fun switchInput(inputId: String): Boolean {
        return sendSsapRaw(SsapProtocol.buildSwitchInput(nextId("swinput"), inputId))
    }

    fun insertText(text: String, replace: Int = 0): Boolean {
        return sendSsapRaw(SsapProtocol.buildImeInsertText(nextId("ime_ins"), text, replace))
    }

    fun deleteCharacters(count: Int = 1): Boolean {
        return sendSsapRaw(SsapProtocol.buildImeDeleteCharacters(nextId("ime_del"), count))
    }

    fun sendEnterKey(): Boolean {
        return sendSsapRaw(SsapProtocol.buildImeSendEnter(nextId("ime_ent")))
    }

    fun sendToast(message: String): Boolean {
        return sendSsapRaw(SsapProtocol.buildCreateToast(nextId("toast"), message))
    }

    private fun sendSsapRequest(uri: String): Boolean {
        return sendSsapRaw(SsapProtocol.buildRequest(nextId("cmd"), uri))
    }

    private fun sendSsapRaw(json: String): Boolean {
        val sock = mainSocket ?: return false
        if (!isRegistered.get()) return false
        return sock.send(json)
    }

    private fun nextId(prefix: String): String = "${prefix}_${requestIdCounter.getAndIncrement()}"
}
