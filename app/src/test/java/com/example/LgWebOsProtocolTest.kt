package com.example

import com.example.model.ConnectionState
import com.example.model.SsapTransportMode
import com.example.model.TvAppLaunchPoint
import com.example.model.TvExternalInput
import com.example.model.TvVolumeState
import com.example.ssap.LanNetworkPolicy
import com.example.ssap.LgWebOsClient
import com.example.ssap.PointerButton
import com.example.ssap.PointerSocketProtocol
import com.example.ssap.SsapJson
import com.example.ssap.SsapJsonValue
import com.example.ssap.SsapProtocol
import com.example.ssap.WakeOnLanSender
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import okhttp3.Request
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Pure-JVM unit test suite for LG webOS 22 SSAP, Pointer Input Socket, Wake-on-LAN,
 * and private LAN policy using deterministic dummy local network configurations.
 * Never opens live sockets or relies on runner network interfaces.
 */
class LgWebOsProtocolTest {

    private object DummyLanNetworkConfig {
        const val HOTSPOT_TV_IP = "192.168.43.101"
        const val WIFI_TV_IP = "192.168.1.50"
        const val CORPORATE_LAN_TV_IP = "10.0.0.15"
        const val PRIVATE_172_START_IP = "172.16.0.1"
        const val PRIVATE_172_END_IP = "172.31.255.254"
        const val PUBLIC_BLOCKED_IP = "8.8.8.8"
        const val DUMMY_TV_MAC = "AA:BB:CC:11:22:33"
        const val DUMMY_CLIENT_KEY = "dummy_webos22_client_key_0123456789"
    }

    @Test
    fun ssapRegisterHandshakeIncludesPromptAndAll24WebOsPermissions() {
        val jsonWithoutKey = SsapProtocol.buildRegisterHandshake(
            requestId = "reg_1",
            clientKey = null
        )
        val root = SsapJson.parseObject(jsonWithoutKey)
        assertNotNull(root)
        assertEquals("register", root?.getString("type"))
        assertEquals("reg_1", root?.getString("id"))

        val payload = root?.getObj("payload")
        assertNotNull(payload)
        assertEquals("PROMPT", payload?.getString("pairingType"))
        assertEquals(false, payload?.getBool("forcePairing"))
        assertNull(payload?.getString("client-key"))

        val manifest = payload?.getObj("manifest")
        assertEquals(1, manifest?.getInt("manifestVersion"))
        val perms = manifest?.getArr("permissions")?.items
            ?.mapNotNull { (it as? SsapJsonValue.Str)?.value }
            .orEmpty()

        assertEquals(24, perms.size)
        assertTrue(perms.contains("LAUNCH"))
        assertTrue(perms.contains("CONTROL_AUDIO"))
        assertTrue(perms.contains("CONTROL_POWER"))
        assertTrue(perms.contains("CONTROL_INPUT_TEXT"))
        assertTrue(perms.contains("CONTROL_MOUSE_AND_KEYBOARD"))
        assertTrue(perms.contains("READ_INSTALLED_APPS"))
        assertTrue(perms.contains("CONTROL_TV_SCREEN"))
        assertTrue(perms.contains("WRITE_NOTIFICATION_TOAST"))
    }

    @Test
    fun ssapRegisterHandshakeIncludesSavedDummyClientKey() {
        val jsonWithKey = SsapProtocol.buildRegisterHandshake(
            requestId = "reg_2",
            clientKey = DummyLanNetworkConfig.DUMMY_CLIENT_KEY
        )
        val root = SsapJson.parseObject(jsonWithKey)
        assertEquals(
            DummyLanNetworkConfig.DUMMY_CLIENT_KEY,
            root?.getObj("payload")?.getString("client-key")
        )
    }

    @Test
    fun ssapCommandBuildersFormatAllControlPayloadsAccurately() {
        val toastObj = SsapJson.parseObject(SsapProtocol.buildCreateToast("t1", "LG Remote Pro Connected"))!!
        assertEquals("request", toastObj.getString("type"))
        assertEquals(SsapProtocol.URI_CREATE_TOAST, toastObj.getString("uri"))
        assertEquals("LG Remote Pro Connected", toastObj.getObj("payload")?.getString("message"))

        val volObj = SsapJson.parseObject(SsapProtocol.buildSetVolume("v1", 150))!!
        assertEquals(SsapProtocol.URI_SET_VOLUME, volObj.getString("uri"))
        assertEquals(100, volObj.getObj("payload")?.getInt("volume"))

        val muteObj = SsapJson.parseObject(SsapProtocol.buildSetMute("m1", true))!!
        assertEquals(true, muteObj.getObj("payload")?.getBool("mute"))

        val launchObj = SsapJson.parseObject(SsapProtocol.buildLaunchApp("l1", "youtube.leanback.v4"))!!
        assertEquals(SsapProtocol.URI_LAUNCH_APP, launchObj.getString("uri"))
        assertEquals("youtube.leanback.v4", launchObj.getObj("payload")?.getString("id"))

        val switchInputObj = SsapJson.parseObject(SsapProtocol.buildSwitchInput("in1", "HDMI_1"))!!
        assertEquals(SsapProtocol.URI_SWITCH_INPUT, switchInputObj.getString("uri"))
        assertEquals("HDMI_1", switchInputObj.getObj("payload")?.getString("inputId"))

        val imeObj = SsapJson.parseObject(SsapProtocol.buildImeInsertText("i1", "Hello \"LG\" TV", 0))!!
        assertEquals(SsapProtocol.URI_IME_INSERT_TEXT, imeObj.getString("uri"))
        assertEquals("Hello \"LG\" TV", imeObj.getObj("payload")?.getString("text"))
        assertEquals(0, imeObj.getObj("payload")?.getInt("replace"))

        val delObj = SsapJson.parseObject(SsapProtocol.buildImeDeleteCharacters("d1", 2))!!
        assertEquals(2, delObj.getObj("payload")?.getInt("count"))

        val subObj = SsapJson.parseObject(SsapProtocol.buildSubscribe("s1", SsapProtocol.URI_GET_VOLUME))!!
        assertEquals("subscribe", subObj.getString("type"))
        assertEquals(SsapProtocol.URI_GET_VOLUME, subObj.getString("uri"))
    }

    @Test
    fun ssapResponseParsersDecodeVolumeAppsAndExternalInputs() {
        val volPayload = SsapJson.parseObject("""{"volumeStatus":{"volume":28,"muteStatus":true}}""")!!
        val volState = SsapProtocol.parseVolumeStatus(volPayload)
        assertEquals(28, volState?.volume)
        assertEquals(true, volState?.muted)
        assertEquals(true, volState?.synced)

        val appsPayload = SsapJson.parseObject(
            """{"launchPoints":[{"id":"youtube.leanback.v4","title":"YouTube","systemApp":false},{"id":"netflix","title":"Netflix","systemApp":false}]}"""
        )!!
        val apps = SsapProtocol.parseLaunchPoints(appsPayload)
        assertEquals(2, apps.size)
        assertEquals("Netflix", apps[0].title)
        assertEquals("YouTube", apps[1].title)

        val inputsPayload = SsapJson.parseObject(
            """{"devices":[{"id":"HDMI_1","label":"HDMI 1","appId":"com.webos.app.hdmi1","connected":true}]}"""
        )!!
        val inputs = SsapProtocol.parseExternalInputs(inputsPayload)
        assertEquals(1, inputs.size)
        assertEquals("HDMI_1", inputs[0].id)
        assertTrue(inputs[0].connected)
    }

    @Test
    fun pointerInputSocketFormatsButtonMoveClickAndScrollWithDoubleNewline() {
        assertEquals("type:button\nname:HOME\n\n", PointerSocketProtocol.formatButton(PointerButton.HOME))
        assertEquals("type:button\nname:BACK\n\n", PointerSocketProtocol.formatButton(PointerButton.BACK))
        assertEquals("type:button\nname:ENTER\n\n", PointerSocketProtocol.formatButton(PointerButton.ENTER))
        assertEquals("type:button\nname:MENU\n\n", PointerSocketProtocol.formatButton(PointerButton.MENU))
        assertEquals("type:button\nname:0\n\n", PointerSocketProtocol.formatButton(PointerButton.NUM_0))
        assertEquals("type:button\nname:9\n\n", PointerSocketProtocol.formatButton(PointerButton.NUM_9))
        assertEquals("type:button\nname:RED\n\n", PointerSocketProtocol.formatButton(PointerButton.RED))

        assertEquals(
            "type:move\ndx:14\ndy:-8\ndown:0\n\n",
            PointerSocketProtocol.formatMove(dx = 14, dy = -8, down = 0)
        )
        assertEquals(
            "type:click\n\n",
            PointerSocketProtocol.formatClick()
        )
        assertEquals(
            "type:scroll\ndx:0\ndy:-20\n\n",
            PointerSocketProtocol.formatScroll(dx = 0, dy = -20)
        )
    }

    @Test
    fun wakeOnLanBuildsExact102ByteMagicPacketFromDummyMacConfig() {
        val packet = WakeOnLanSender.buildMagicPacket(DummyLanNetworkConfig.DUMMY_TV_MAC)
        assertEquals(102, packet.size)

        for (i in 0 until 6) {
            assertEquals(0xFF.toByte(), packet[i])
        }

        val expectedMac = byteArrayOf(
            0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte(),
            0x11.toByte(), 0x22.toByte(), 0x33.toByte()
        )
        for (rep in 0 until 16) {
            val slice = packet.copyOfRange(6 + rep * 6, 6 + (rep + 1) * 6)
            assertArrayEquals(expectedMac, slice)
        }

        assertEquals(DummyLanNetworkConfig.DUMMY_TV_MAC, WakeOnLanSender.normalizeMacAddress("aa-bb-cc-11-22-33"))
        assertEquals(DummyLanNetworkConfig.DUMMY_TV_MAC, WakeOnLanSender.normalizeMacAddress("aabbcc112233"))
        assertNull(WakeOnLanSender.normalizeMacAddress("ZZ:BB:CC:11:22:33"))
        assertNull(WakeOnLanSender.normalizeMacAddress("AA:BB:CC"))
    }

    @Test
    fun privateLanIpv4ValidatorAcceptsDummyPrivateRangesAndRejectsPublicHosts() {
        assertTrue(LanNetworkPolicy.isPrivateLanIpv4(DummyLanNetworkConfig.HOTSPOT_TV_IP))
        assertTrue(LanNetworkPolicy.isPrivateLanIpv4(DummyLanNetworkConfig.WIFI_TV_IP))
        assertTrue(LanNetworkPolicy.isPrivateLanIpv4(DummyLanNetworkConfig.CORPORATE_LAN_TV_IP))
        assertTrue(LanNetworkPolicy.isPrivateLanIpv4(DummyLanNetworkConfig.PRIVATE_172_START_IP))
        assertTrue(LanNetworkPolicy.isPrivateLanIpv4(DummyLanNetworkConfig.PRIVATE_172_END_IP))

        assertFalse(LanNetworkPolicy.isPrivateLanIpv4("172.15.0.1"))
        assertFalse(LanNetworkPolicy.isPrivateLanIpv4("172.32.0.1"))
        assertFalse(LanNetworkPolicy.isPrivateLanIpv4("127.0.0.1"))
        assertFalse(LanNetworkPolicy.isPrivateLanIpv4("169.254.1.1"))
        assertFalse(LanNetworkPolicy.isPrivateLanIpv4(DummyLanNetworkConfig.PUBLIC_BLOCKED_IP))
        assertFalse(LanNetworkPolicy.isPrivateLanIpv4("192.168.1.256"))
        assertFalse(LanNetworkPolicy.isPrivateLanIpv4("192.168.01.10"))
        assertFalse(LanNetworkPolicy.isPrivateLanIpv4("example.com"))
        assertFalse(LanNetworkPolicy.isPrivateLanIpv4(""))
    }

    @Test
    fun localLanOkHttpClientBlocksNonPrivateHostsWithoutOpeningSockets() {
        val client = LanNetworkPolicy.buildLocalLanOkHttpClient()
        val blockedRequest = Request.Builder()
            .url("https://${DummyLanNetworkConfig.PUBLIC_BLOCKED_IP}:3001/")
            .build()

        var thrown: IOException? = null
        try {
            client.newCall(blockedRequest).execute()
        } catch (e: IOException) {
            thrown = e
        }
        assertNotNull("Expected LAN guard interceptor to block public IP", thrown)
        assertTrue(thrown!!.message.orEmpty().contains("Blocked non-LAN host"))
    }

    @Test
    fun webOsClientRejectsNonPrivateIpLocallyViaCallbackWithoutNetworkIo() {
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var lastState: ConnectionState? = null
        var lastErrorMsg = ""

        val client = LgWebOsClient(
            scope = testScope,
            callbacks = object : LgWebOsClient.Callbacks {
                override fun onConnectionStateChanged(
                    state: ConnectionState,
                    transport: SsapTransportMode?,
                    message: String
                ) {
                    lastState = state
                    lastErrorMsg = message
                }

                override fun onPointerSocketStateChanged(connected: Boolean) = Unit
                override fun onClientKeyRegistered(ip: String, clientKey: String) = Unit
                override fun onVolumeUpdated(volumeState: TvVolumeState) = Unit
                override fun onAppsUpdated(apps: List<TvAppLaunchPoint>) = Unit
                override fun onInputsUpdated(inputs: List<TvExternalInput>) = Unit
                override fun onLog(message: String, isError: Boolean) = Unit
            }
        )

        client.connect(DummyLanNetworkConfig.PUBLIC_BLOCKED_IP, DummyLanNetworkConfig.DUMMY_CLIENT_KEY)
        assertEquals(ConnectionState.ERROR, lastState)
        assertTrue(lastErrorMsg.contains("Invalid local LAN IP"))
        assertFalse(client.isConnected())

        testScope.cancel()
    }
}
