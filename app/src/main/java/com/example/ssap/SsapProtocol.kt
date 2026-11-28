package com.example.ssap

import com.example.model.TvAppLaunchPoint
import com.example.model.TvExternalInput
import com.example.model.TvVolumeState

/**
 * Zero-dependency pure-Kotlin JSON AST + RFC-8259 parser & serializer so LG webOS SSAP
 * payloads run identically on Android and pure JVM unit tests with zero reflection overhead.
 */
sealed class SsapJsonValue {
    data class Obj(val entries: Map<String, SsapJsonValue>) : SsapJsonValue() {
        fun getObj(key: String): Obj? = entries[key] as? Obj
        fun getArr(key: String): Arr? = entries[key] as? Arr
        fun getString(key: String): String? = (entries[key] as? Str)?.value
        fun getInt(key: String): Int? = (entries[key] as? Num)?.value?.toInt()
        fun getBool(key: String): Boolean? = (entries[key] as? Bool)?.value
    }

    data class Arr(val items: List<SsapJsonValue>) : SsapJsonValue()
    data class Str(val value: String) : SsapJsonValue()
    data class Num(val value: Double) : SsapJsonValue()
    data class Bool(val value: Boolean) : SsapJsonValue()
    data object Null : SsapJsonValue()
}

object SsapJson {

    fun escape(raw: String): String {
        val sb = StringBuilder(raw.length + 8)
        for (ch in raw) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u%04x".format(ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }

    fun stringify(value: Any?): String = when (value) {
        null -> "null"
        is String -> "\"${escape(value)}\""
        is Boolean -> value.toString()
        is Int, is Long, is Short, is Byte -> value.toString()
        is Double -> if (value.isFinite()) value.toString() else "0"
        is Float -> if (value.isFinite()) value.toString() else "0"
        is Map<*, *> -> value.entries.joinToString(prefix = "{", postfix = "}") { (k, v) ->
            "\"${escape(k.toString())}\":${stringify(v)}"
        }
        is Iterable<*> -> value.joinToString(prefix = "[", postfix = "]") { stringify(it) }
        is Array<*> -> value.joinToString(prefix = "[", postfix = "]") { stringify(it) }
        else -> "\"${escape(value.toString())}\""
    }

    fun parseObject(json: String): SsapJsonValue.Obj? {
        return try {
            val parser = Parser(json)
            val parsed = parser.parseValue()
            parsed as? SsapJsonValue.Obj
        } catch (_: Exception) {
            null
        }
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun parseValue(): SsapJsonValue {
            skipWhitespace()
            if (pos >= src.length) throw IllegalArgumentException("Unexpected end of JSON")
            return when (src[pos]) {
                '{' -> parseObjectInternal()
                '[' -> parseArrayInternal()
                '"' -> SsapJsonValue.Str(parseStringInternal())
                't' -> {
                    expectLiteral("true")
                    SsapJsonValue.Bool(true)
                }
                'f' -> {
                    expectLiteral("false")
                    SsapJsonValue.Bool(false)
                }
                'n' -> {
                    expectLiteral("null")
                    SsapJsonValue.Null
                }
                '-', in '0'..'9' -> parseNumberInternal()
                else -> throw IllegalArgumentException("Unexpected char '${src[pos]}' at $pos")
            }
        }

        private fun parseObjectInternal(): SsapJsonValue.Obj {
            pos++ // '{'
            skipWhitespace()
            val map = LinkedHashMap<String, SsapJsonValue>()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return SsapJsonValue.Obj(map)
            }
            while (pos < src.length) {
                skipWhitespace()
                val key = parseStringInternal()
                skipWhitespace()
                if (pos >= src.length || src[pos] != ':') throw IllegalArgumentException("Expected ':'")
                pos++
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else if (pos < src.length && src[pos] == '}') {
                    pos++
                    return SsapJsonValue.Obj(map)
                } else {
                    throw IllegalArgumentException("Expected ',' or '}'")
                }
            }
            throw IllegalArgumentException("Unterminated JSON object")
        }

        private fun parseArrayInternal(): SsapJsonValue.Arr {
            pos++ // '['
            skipWhitespace()
            val list = ArrayList<SsapJsonValue>()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return SsapJsonValue.Arr(list)
            }
            while (pos < src.length) {
                list.add(parseValue())
                skipWhitespace()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else if (pos < src.length && src[pos] == ']') {
                    pos++
                    return SsapJsonValue.Arr(list)
                } else {
                    throw IllegalArgumentException("Expected ',' or ']'")
                }
            }
            throw IllegalArgumentException("Unterminated JSON array")
        }

        private fun parseStringInternal(): String {
            if (pos >= src.length || src[pos] != '"') throw IllegalArgumentException("Expected '\"'")
            pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                if (ch == '"') return sb.toString()
                if (ch == '\\') {
                    if (pos >= src.length) throw IllegalArgumentException("Truncated escape")
                    when (val esc = src[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 > src.length) throw IllegalArgumentException("Truncated unicode")
                            val hex = src.substring(pos, pos + 4)
                            sb.append(hex.toInt(16).toChar())
                            pos += 4
                        }
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated JSON string")
        }

        private fun parseNumberInternal(): SsapJsonValue.Num {
            val start = pos
            if (pos < src.length && src[pos] == '-') pos++
            while (pos < src.length && src[pos] in "0123456789.eE+-") pos++
            val num = src.substring(start, pos).toDouble()
            return SsapJsonValue.Num(num)
        }

        private fun expectLiteral(lit: String) {
            if (!src.startsWith(lit, pos)) throw IllegalArgumentException("Expected $lit")
            pos += lit.length
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos] <= ' ') pos++
        }
    }
}

/**
 * LG webOS 22 Second Screen Application Protocol (SSAP) message builder and response parser.
 */
object SsapProtocol {

    const val URI_CREATE_TOAST = "ssap://system.notifications/createToast"
    const val URI_GET_POINTER_SOCKET = "ssap://com.webos.service.networkinput/getPointerInputSocket"
    const val URI_GET_VOLUME = "ssap://audio/getVolume"
    const val URI_VOLUME_UP = "ssap://audio/volumeUp"
    const val URI_VOLUME_DOWN = "ssap://audio/volumeDown"
    const val URI_SET_VOLUME = "ssap://audio/setVolume"
    const val URI_SET_MUTE = "ssap://audio/setMute"
    const val URI_CHANNEL_UP = "ssap://tv/channelUp"
    const val URI_CHANNEL_DOWN = "ssap://tv/channelDown"
    const val URI_MEDIA_PLAY = "ssap://media.controls/play"
    const val URI_MEDIA_PAUSE = "ssap://media.controls/pause"
    const val URI_MEDIA_STOP = "ssap://media.controls/stop"
    const val URI_MEDIA_REWIND = "ssap://media.controls/rewind"
    const val URI_MEDIA_FAST_FORWARD = "ssap://media.controls/fastForward"
    const val URI_TURN_OFF = "ssap://system/turnOff"
    const val URI_LIST_LAUNCH_POINTS = "ssap://com.webos.applicationManager/listLaunchPoints"
    const val URI_LAUNCH_APP = "ssap://system.launcher/launch"
    const val URI_GET_EXTERNAL_INPUTS = "ssap://tv/getExternalInputList"
    const val URI_SWITCH_INPUT = "ssap://tv/switchInput"
    const val URI_IME_INSERT_TEXT = "ssap://com.webos.service.ime/insertText"
    const val URI_IME_DELETE_CHARS = "ssap://com.webos.service.ime/deleteCharacters"
    const val URI_IME_SEND_ENTER = "ssap://com.webos.service.ime/sendEnterKey"

    val STANDARD_WEBOS_PERMISSIONS: List<String> = listOf(
        "LAUNCH",
        "LAUNCH_WEBAPP",
        "APP_TO_APP",
        "CLOSE",
        "CONTROL_AUDIO",
        "CONTROL_DISPLAY",
        "CONTROL_INPUT_JOYSTICK",
        "CONTROL_INPUT_MEDIA_RECORDING",
        "CONTROL_INPUT_MEDIA_PLAYBACK",
        "CONTROL_INPUT_TV",
        "CONTROL_POWER",
        "READ_APP_STATUS",
        "READ_CURRENT_CHANNEL",
        "READ_INPUT_DEVICE_LIST",
        "READ_NETWORK_STATE",
        "READ_RUNNING_APPS",
        "READ_TV_CHANNEL_LIST",
        "WRITE_NOTIFICATION_TOAST",
        "READ_POWER_STATE",
        "READ_COUNTRY_INFO",
        "CONTROL_INPUT_TEXT",
        "CONTROL_MOUSE_AND_KEYBOARD",
        "READ_INSTALLED_APPS",
        "CONTROL_TV_SCREEN"
    )

    fun buildRegisterHandshake(
        requestId: String = "register_0",
        clientKey: String? = null
    ): String {
        val signedBlock = linkedMapOf<String, Any>(
            "created" to "20140509",
            "appId" to "com.lge.test",
            "vendorId" to "com.lge",
            "localizedAppNames" to linkedMapOf(
                "" to "LG Remote Pro",
                "en-US" to "LG Remote Pro"
            ),
            "localizedVendorNames" to linkedMapOf(
                "" to "LG Electronics"
            ),
            "permissions" to listOf(
                "TEST_SECURE",
                "CONTROL_INPUT_TEXT",
                "CONTROL_MOUSE_AND_KEYBOARD",
                "READ_INSTALLED_APPS",
                "READ_LGE_SDX",
                "READ_NOTIFICATIONS",
                "SEARCH",
                "WRITE_SETTINGS",
                "WRITE_NOTIFICATION_ALERT",
                "CONTROL_POWER",
                "READ_CURRENT_CHANNEL",
                "READ_RUNNING_APPS",
                "READ_UPDATE_INFO",
                "UPDATE_FROM_REMOTE_APP",
                "READ_LGE_TV_INPUT_EVENTS",
                "READ_TV_CURRENT_TIME"
            ),
            "serial" to "2f930e2d2cfe083771f68e4fe7bb07"
        )

        val manifest = linkedMapOf<String, Any>(
            "manifestVersion" to 1,
            "appVersion" to "1.1",
            "signed" to signedBlock,
            "permissions" to STANDARD_WEBOS_PERMISSIONS
        )

        val payload = linkedMapOf<String, Any>(
            "forcePairing" to false,
            "pairingType" to "PROMPT",
            "manifest" to manifest
        )
        if (!clientKey.isNullOrBlank()) {
            payload["client-key"] = clientKey.trim()
        }

        val root = linkedMapOf<String, Any>(
            "type" to "register",
            "id" to requestId,
            "payload" to payload
        )
        return SsapJson.stringify(root)
    }

    fun buildRequest(
        requestId: String,
        uri: String,
        payload: Map<String, Any>? = null
    ): String {
        val root = linkedMapOf<String, Any>(
            "type" to "request",
            "id" to requestId,
            "uri" to uri
        )
        if (payload != null) {
            root["payload"] = payload
        }
        return SsapJson.stringify(root)
    }

    fun buildSubscribe(requestId: String, uri: String): String {
        val root = linkedMapOf<String, Any>(
            "type" to "subscribe",
            "id" to requestId,
            "uri" to uri
        )
        return SsapJson.stringify(root)
    }

    fun buildCreateToast(requestId: String, message: String = "LG Remote Pro Connected"): String =
        buildRequest(requestId, URI_CREATE_TOAST, linkedMapOf("message" to message))

    fun buildSetVolume(requestId: String, volume: Int): String =
        buildRequest(requestId, URI_SET_VOLUME, linkedMapOf("volume" to volume.coerceIn(0, 100)))

    fun buildSetMute(requestId: String, mute: Boolean): String =
        buildRequest(requestId, URI_SET_MUTE, linkedMapOf("mute" to mute))

    fun buildLaunchApp(requestId: String, appId: String): String =
        buildRequest(requestId, URI_LAUNCH_APP, linkedMapOf("id" to appId))

    fun buildSwitchInput(requestId: String, inputId: String): String =
        buildRequest(requestId, URI_SWITCH_INPUT, linkedMapOf("inputId" to inputId))

    fun buildImeInsertText(requestId: String, text: String, replace: Int = 0): String =
        buildRequest(requestId, URI_IME_INSERT_TEXT, linkedMapOf("text" to text, "replace" to replace))

    fun buildImeDeleteCharacters(requestId: String, count: Int = 1): String =
        buildRequest(requestId, URI_IME_DELETE_CHARS, linkedMapOf("count" to count.coerceAtLeast(1)))

    fun buildImeSendEnter(requestId: String): String =
        buildRequest(requestId, URI_IME_SEND_ENTER)

    fun parseVolumeStatus(payload: SsapJsonValue.Obj): TvVolumeState? {
        val nested = payload.getObj("volumeStatus")
        val vol = nested?.getInt("volume")
            ?: payload.getInt("volume")
            ?: return null
        val muted = nested?.getBool("muteStatus")
            ?: nested?.getBool("muted")
            ?: payload.getBool("muted")
            ?: payload.getBool("mute")
            ?: false
        return TvVolumeState(volume = vol.coerceIn(0, 100), muted = muted, synced = true)
    }

    fun parseLaunchPoints(payload: SsapJsonValue.Obj): List<TvAppLaunchPoint> {
        val arr = payload.getArr("launchPoints") ?: return emptyList()
        val seen = HashSet<String>()
        val result = ArrayList<TvAppLaunchPoint>()
        for (item in arr.items) {
            val obj = item as? SsapJsonValue.Obj ?: continue
            val id = obj.getString("id")?.takeIf { it.isNotBlank() } ?: continue
            if (!seen.add(id)) continue
            val title = obj.getString("title")?.takeIf { it.isNotBlank() } ?: id
            val systemApp = obj.getBool("systemApp") ?: false
            result.add(TvAppLaunchPoint(id = id, title = title, systemApp = systemApp))
        }
        return result.sortedWith(compareBy<TvAppLaunchPoint> { it.systemApp }.thenBy { it.title.lowercase() })
    }

    fun parseExternalInputs(payload: SsapJsonValue.Obj): List<TvExternalInput> {
        val arr = payload.getArr("devices") ?: return emptyList()
        val result = ArrayList<TvExternalInput>()
        for (item in arr.items) {
            val obj = item as? SsapJsonValue.Obj ?: continue
            val id = obj.getString("id")?.takeIf { it.isNotBlank() } ?: continue
            val label = obj.getString("label")?.takeIf { it.isNotBlank() } ?: id
            val appId = obj.getString("appId").orEmpty()
            val connected = obj.getBool("connected") ?: false
            result.add(TvExternalInput(id = id, label = label, appId = appId, connected = connected))
        }
        return result
    }
}
