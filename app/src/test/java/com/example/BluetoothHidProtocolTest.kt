package com.example

import com.example.bluetooth.AppNavigationEngine
import com.example.bluetooth.HidConsumerControlReport
import com.example.bluetooth.HidGamepadReport
import com.example.bluetooth.HidKeyboardReport
import com.example.bluetooth.HidReportDescriptor
import com.example.bluetooth.HidReportTransmitter
import com.example.bluetooth.RemoteCommandManager
import com.example.bluetooth.SmartCommandDatabase
import com.example.model.DiagnosticLevel
import com.example.model.HidConnectionState
import com.example.model.HidDescriptorMode
import com.example.model.RemoteCommand
import com.example.model.VerificationStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BluetoothHidProtocolTest {

    private class FakeTransmitter(
        var connected: Boolean = true,
        var mode: HidDescriptorMode = HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD,
        var nextResult: Boolean = true
    ) : HidReportTransmitter {
        val sentReports = mutableListOf<Pair<Int, ByteArray>>()

        override fun isHidConnected(): Boolean = connected
        override fun activeDescriptorMode(): HidDescriptorMode = mode
        override fun sendHidReport(reportId: Int, data: ByteArray): Boolean {
            sentReports.add(reportId to data.copyOf())
            return nextResult
        }
    }

    @Test
    fun `full engine composite and keyboard-only descriptors expose exact report IDs`() {
        val fullEngine = HidReportDescriptor.descriptorFor(HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD)
        val composite = HidReportDescriptor.descriptorFor(HidDescriptorMode.COMPOSITE_KEYBOARD_CONSUMER)
        val kbOnly = HidReportDescriptor.descriptorFor(HidDescriptorMode.KEYBOARD_ONLY_SAFE)

        assertTrue("Full engine descriptor must be longer than composite", fullEngine.size > composite.size)
        assertTrue("Composite descriptor must be longer than keyboard-only", composite.size > kbOnly.size)

        // Report ID 1 (0x85, 0x01) is present in all modes
        assertTrue(containsSequence(kbOnly, byteArrayOf(0x85.toByte(), 0x01.toByte())))
        assertTrue(containsSequence(composite, byteArrayOf(0x85.toByte(), 0x01.toByte())))
        assertTrue(containsSequence(fullEngine, byteArrayOf(0x85.toByte(), 0x01.toByte())))

        // Report ID 2 (0x85, 0x02) is in composite and full engine only
        assertFalse(containsSequence(kbOnly, byteArrayOf(0x85.toByte(), 0x02.toByte())))
        assertTrue(containsSequence(composite, byteArrayOf(0x85.toByte(), 0x02.toByte())))
        assertTrue(containsSequence(fullEngine, byteArrayOf(0x85.toByte(), 0x02.toByte())))

        // Report ID 3 (0x85, 0x03) Gamepad is in full engine only
        assertFalse(containsSequence(kbOnly, byteArrayOf(0x85.toByte(), 0x03.toByte())))
        assertFalse(containsSequence(composite, byteArrayOf(0x85.toByte(), 0x03.toByte())))
        assertTrue(containsSequence(fullEngine, byteArrayOf(0x85.toByte(), 0x03.toByte())))

        // 2-byte Logical Max 0x26, 0xE7, 0x00 prevents signed 1-byte negative overflow
        assertTrue(containsSequence(kbOnly, byteArrayOf(0x26.toByte(), 0xE7.toByte(), 0x00.toByte())))
    }

    @Test
    fun `keyboard press and release reports follow 8-byte boot layout`() {
        val pressUp = HidKeyboardReport.buildPressReport(HidKeyboardReport.KEY_UP_ARROW)
        assertArrayEquals(
            byteArrayOf(0x00, 0x00, 0x52, 0x00, 0x00, 0x00, 0x00, 0x00),
            pressUp
        )

        val pressAltTab = HidKeyboardReport.buildPressReport(
            HidKeyboardReport.KEY_TAB,
            HidKeyboardReport.MOD_LEFT_ALT
        )
        assertArrayEquals(
            byteArrayOf(0x04, 0x00, 0x2B, 0x00, 0x00, 0x00, 0x00, 0x00),
            pressAltTab
        )

        val release = HidKeyboardReport.buildReleaseReport()
        assertArrayEquals(ByteArray(8) { 0x00 }, release)
    }

    @Test
    fun `consumer control report encodes standard TV channel power media and smart TV usages`() {
        assertArrayEquals(byteArrayOf(0xE9.toByte(), 0x00), HidConsumerControlReport.buildPressReport(HidConsumerControlReport.USAGE_VOLUME_INCREMENT))
        assertArrayEquals(byteArrayOf(0x24.toByte(), 0x02.toByte()), HidConsumerControlReport.buildPressReport(HidConsumerControlReport.USAGE_AC_BACK))
        assertArrayEquals(byteArrayOf(0x9C.toByte(), 0x00), HidConsumerControlReport.buildPressReport(HidConsumerControlReport.USAGE_CHANNEL_INCREMENT))
        assertArrayEquals(byteArrayOf(0x9D.toByte(), 0x00), HidConsumerControlReport.buildPressReport(HidConsumerControlReport.USAGE_CHANNEL_DECREMENT))
        assertArrayEquals(byteArrayOf(0x30.toByte(), 0x00), HidConsumerControlReport.buildPressReport(HidConsumerControlReport.USAGE_POWER))
        assertArrayEquals(byteArrayOf(0xB5.toByte(), 0x00), HidConsumerControlReport.buildPressReport(HidConsumerControlReport.USAGE_SCAN_NEXT_TRACK))
        assertArrayEquals(byteArrayOf(0xB6.toByte(), 0x00), HidConsumerControlReport.buildPressReport(HidConsumerControlReport.USAGE_SCAN_PREVIOUS_TRACK))
        assertArrayEquals(byteArrayOf(0x89.toByte(), 0x00), HidConsumerControlReport.buildPressReport(HidConsumerControlReport.USAGE_MEDIA_SELECT_TV))
        assertArrayEquals(byteArrayOf(0x80.toByte(), 0x00), HidConsumerControlReport.buildPressReport(HidConsumerControlReport.USAGE_SELECTION))
        assertArrayEquals(byteArrayOf(0xA2.toByte(), 0x01.toByte()), HidConsumerControlReport.buildPressReport(HidConsumerControlReport.USAGE_AL_SELECT_TASK_APP))
        assertArrayEquals(byteArrayOf(0x00, 0x00), HidConsumerControlReport.buildReleaseReport())
    }

    @Test
    fun `gamepad report ID 3 encodes hat switch buttons and neutral center release`() {
        val gpUp = HidGamepadReport.buildPressFromPackedUsage(RemoteCommand.GAMEPAD_UP.primaryUsageCode)
        assertArrayEquals(byteArrayOf(0x00, 0x00), gpUp)

        val gpRight = HidGamepadReport.buildPressFromPackedUsage(RemoteCommand.GAMEPAD_RIGHT.primaryUsageCode)
        assertArrayEquals(byteArrayOf(0x02, 0x00), gpRight)

        val gpA = HidGamepadReport.buildPressFromPackedUsage(RemoteCommand.GAMEPAD_A_OK.primaryUsageCode)
        assertArrayEquals(byteArrayOf(0x08, 0x01), gpA)

        val gpB = HidGamepadReport.buildPressFromPackedUsage(RemoteCommand.GAMEPAD_B_BACK.primaryUsageCode)
        assertArrayEquals(byteArrayOf(0x08, 0x02), gpB)

        val neutralRelease = HidGamepadReport.buildReleaseReport()
        assertArrayEquals(byteArrayOf(0x08, 0x00), neutralRelease)
    }

    @Test
    fun `ascii character encoder maps uppercase lowercase digits and rejects non-ascii`() {
        val lowerA = HidKeyboardReport.charToKeyStroke('a')
        assertEquals(0x04, lowerA?.usageCode)
        assertEquals(HidKeyboardReport.MOD_NONE, lowerA?.modifierMask)

        val upperZ = HidKeyboardReport.charToKeyStroke('Z')
        assertEquals(0x1D, upperZ?.usageCode)
        assertEquals(HidKeyboardReport.MOD_LEFT_SHIFT, upperZ?.modifierMask)

        assertNull(HidKeyboardReport.charToKeyStroke('€'))
    }

    @Test
    fun `sendTap transmits press then release and returns TRANSMITTED never auto-verified`() = runTest {
        val tx = FakeTransmitter(connected = true, mode = HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD)
        val manager = RemoteCommandManager(tx, tapHoldDurationMs = 1L)

        val record = manager.sendTap(RemoteCommand.CHANNEL_UP)

        assertEquals(VerificationStatus.TRANSMITTED, record.status)
        assertTrue(record.pressSent)
        assertTrue(record.releaseSent)
        assertEquals(2, tx.sentReports.size)
        assertEquals(HidReportDescriptor.REPORT_ID_CONSUMER, tx.sentReports[0].first)
        assertArrayEquals(byteArrayOf(0x9C.toByte(), 0x00), tx.sentReports[0].second)
        assertEquals(HidReportDescriptor.REPORT_ID_CONSUMER, tx.sentReports[1].first)
        assertArrayEquals(byteArrayOf(0x00, 0x00), tx.sentReports[1].second)
    }

    @Test
    fun `gamepad command transmits Report ID 3 press and neutral release in full engine mode`() = runTest {
        val tx = FakeTransmitter(connected = true, mode = HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD)
        val manager = RemoteCommandManager(tx, tapHoldDurationMs = 1L)

        val record = manager.sendTap(RemoteCommand.GAMEPAD_A_OK)
        assertEquals(VerificationStatus.TRANSMITTED, record.status)
        assertEquals(HidReportDescriptor.REPORT_ID_GAMEPAD, record.reportId)
        assertEquals(2, tx.sentReports.size)
        assertArrayEquals(byteArrayOf(0x08, 0x01), tx.sentReports[0].second)
        assertArrayEquals(byteArrayOf(0x08, 0x00), tx.sentReports[1].second)
    }

    @Test
    fun `composite mode blocks gamepad commands without transmitting`() = runTest {
        val tx = FakeTransmitter(connected = true, mode = HidDescriptorMode.COMPOSITE_KEYBOARD_CONSUMER)
        val manager = RemoteCommandManager(tx, tapHoldDurationMs = 1L)

        val gpResult = manager.sendTap(RemoteCommand.GAMEPAD_UP)
        assertEquals(VerificationStatus.UNSUPPORTED_OR_FAILED, gpResult.status)
        assertNull(gpResult.reportId)
        assertTrue(tx.sentReports.isEmpty())
    }

    @Test
    fun `disconnected transmitter never sends fake reports`() = runTest {
        val tx = FakeTransmitter(connected = false)
        val manager = RemoteCommandManager(tx, tapHoldDurationMs = 1L)

        val record = manager.sendTap(RemoteCommand.OK_ENTER)

        assertEquals(VerificationStatus.UNSUPPORTED_OR_FAILED, record.status)
        assertFalse(record.pressSent)
        assertTrue(tx.sentReports.isEmpty())
    }

    @Test
    fun `keyboard-only mode marks consumer-only commands unavailable without transmitting`() = runTest {
        val tx = FakeTransmitter(connected = true, mode = HidDescriptorMode.KEYBOARD_ONLY_SAFE)
        val manager = RemoteCommandManager(tx, tapHoldDurationMs = 1L)

        val homeResult = manager.sendTap(RemoteCommand.HOME)
        assertEquals(VerificationStatus.UNSUPPORTED_OR_FAILED, homeResult.status)
        assertNull(homeResult.reportId)
        assertTrue(tx.sentReports.isEmpty())

        val chResult = manager.sendTap(RemoteCommand.CHANNEL_UP)
        assertEquals(VerificationStatus.UNSUPPORTED_OR_FAILED, chResult.status)
        assertNull(chResult.reportId)

        // Navigation arrows remain functional in Keyboard-Only mode
        val upResult = manager.sendTap(RemoteCommand.UP)
        assertEquals(VerificationStatus.TRANSMITTED, upResult.status)
        assertEquals(HidReportDescriptor.REPORT_ID_KEYBOARD, upResult.reportId)
        assertEquals(2, tx.sentReports.size)
    }

    @Test
    fun `emergency releaseAllKeys transmits zeroed keyboard consumer and neutral gamepad reports`() = runTest {
        val tx = FakeTransmitter(connected = true, mode = HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD)
        val manager = RemoteCommandManager(tx, tapHoldDurationMs = 1L)

        val record = manager.releaseAllKeys()
        assertEquals(VerificationStatus.TRANSMITTED, record.status)
        assertEquals(3, tx.sentReports.size)
        assertArrayEquals(ByteArray(8) { 0x00 }, tx.sentReports[0].second)
        assertArrayEquals(ByteArray(2) { 0x00 }, tx.sentReports[1].second)
        assertArrayEquals(byteArrayOf(0x08, 0x00), tx.sentReports[2].second)
    }

    @Test
    fun `probeActiveChannels checks active descriptor channels non-disruptively`() = runTest {
        val tx = FakeTransmitter(connected = true, mode = HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD)
        val manager = RemoteCommandManager(tx, tapHoldDurationMs = 1L)

        val snapshot = manager.probeActiveChannels()
        assertEquals(true, snapshot.keyboardChannelAccepted)
        assertEquals(true, snapshot.consumerChannelAccepted)
        assertEquals(true, snapshot.gamepadChannelAccepted)
        assertEquals(3, tx.sentReports.size)
    }

    @Test
    fun `smart command database builds entries for every command and evaluates 7-category suite`() {
        val db = SmartCommandDatabase.buildDatabase(
            descriptorMode = HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD,
            commandStatuses = mapOf(
                RemoteCommand.VOLUME_UP to VerificationStatus.VERIFIED_WORKING,
                RemoteCommand.CHANNEL_UP to VerificationStatus.UNSUPPORTED_OR_FAILED,
                RemoteCommand.CHANNEL_DOWN to VerificationStatus.UNSUPPORTED_OR_FAILED
            ),
            lastTransmissionByCommand = emptyMap()
        )
        assertEquals(RemoteCommand.entries.size, db.size)
        val chUpEntry = db.first { it.command == RemoteCommand.CHANNEL_UP }
        assertEquals("9C 00", chUpEntry.pressReportHex)
        assertEquals("00 00", chUpEntry.releaseReportHex)

        val suite = SmartCommandDatabase.evaluateAutoCompatibilitySuite(
            connectionState = HidConnectionState.CONNECTED,
            connectedTvName = "LG 32LQ640BPTA",
            descriptorMode = HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD,
            probe = SmartCommandDatabase.ChannelProbeSnapshot(true, true, true),
            commandStatuses = mapOf(
                RemoteCommand.VOLUME_UP to VerificationStatus.VERIFIED_WORKING,
                RemoteCommand.CHANNEL_UP to VerificationStatus.UNSUPPORTED_OR_FAILED,
                RemoteCommand.CHANNEL_DOWN to VerificationStatus.UNSUPPORTED_OR_FAILED
            )
        )
        assertEquals(7, suite.size)
        assertEquals(DiagnosticLevel.GREEN, suite.first { it.id == "hid_connection" }.level)
        assertEquals(DiagnosticLevel.GREEN, suite.first { it.id == "volume_commands" }.level)
        assertEquals(DiagnosticLevel.YELLOW, suite.first { it.id == "keyboard_nav" }.level)
        assertEquals(DiagnosticLevel.RED, suite.first { it.id == "channel_commands" }.level)
    }

    @Test
    fun `app navigation engine transmits HOME then N RIGHT steps then OK_ENTER`() = runTest {
        val tx = FakeTransmitter(connected = true, mode = HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD)
        val manager = RemoteCommandManager(tx, tapHoldDurationMs = 1L)
        val engine = AppNavigationEngine(manager, homeOpenDelayMs = 1L, tileStepDelayMs = 1L)

        val progress = mutableListOf<String>()
        val result = engine.launchAppByTileSteps(
            appLabel = "Netflix",
            stepsRightFromHome = 2,
            sendEnterToLaunch = true,
            onStepProgress = { progress += it }
        )

        assertTrue(result.succeeded)
        // HOME (2) + RIGHT (2) + RIGHT (2) + OK_ENTER (2) = 8 HID reports
        assertEquals(8, tx.sentReports.size)
        assertEquals(HidReportDescriptor.REPORT_ID_CONSUMER, tx.sentReports[0].first)
        assertArrayEquals(byteArrayOf(0x23.toByte(), 0x02.toByte()), tx.sentReports[0].second)
        assertEquals(HidReportDescriptor.REPORT_ID_KEYBOARD, tx.sentReports[2].first)
        assertEquals(HidKeyboardReport.KEY_RIGHT_ARROW.toByte(), tx.sentReports[2].second[2])
        assertEquals(HidKeyboardReport.KEY_RIGHT_ARROW.toByte(), tx.sentReports[4].second[2])
        assertEquals(HidKeyboardReport.KEY_ENTER.toByte(), tx.sentReports[6].second[2])
        assertTrue(progress.isNotEmpty())
    }

    @Test
    fun `app navigation engine aborts cleanly when TV is disconnected`() = runTest {
        val tx = FakeTransmitter(connected = false, mode = HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD)
        val manager = RemoteCommandManager(tx, tapHoldDurationMs = 1L)
        val engine = AppNavigationEngine(manager, homeOpenDelayMs = 1L, tileStepDelayMs = 1L)

        val result = engine.launchAppByTileSteps(
            appLabel = "YouTube",
            stepsRightFromHome = 1,
            sendEnterToLaunch = true,
            onStepProgress = {}
        )

        assertFalse(result.succeeded)
        assertTrue(tx.sentReports.isEmpty())
    }

    @Test
    fun `sendText transmits press and release pairs for each ASCII character`() = runTest {
        val tx = FakeTransmitter(connected = true, mode = HidDescriptorMode.COMPOSITE_KEYBOARD_CONSUMER)
        val manager = RemoteCommandManager(tx, tapHoldDurationMs = 1L, textInterKeyDelayMs = 1L)

        val record = manager.sendText("Lg")
        assertEquals(VerificationStatus.TRANSMITTED, record.status)
        assertEquals(4, tx.sentReports.size)
        assertEquals(HidKeyboardReport.MOD_LEFT_SHIFT.toByte(), tx.sentReports[0].second[0])
        assertEquals(0x0F.toByte(), tx.sentReports[0].second[2])
        assertArrayEquals(ByteArray(8) { 0x00 }, tx.sentReports[1].second)
        assertEquals(0x00.toByte(), tx.sentReports[2].second[0])
        assertEquals(0x0A.toByte(), tx.sentReports[2].second[2])
        assertArrayEquals(ByteArray(8) { 0x00 }, tx.sentReports[3].second)
    }

    @Test
    fun `spoken voice transcript converts spaces digits and skips non-ascii cleanly`() = runTest {
        val tx = FakeTransmitter(connected = true, mode = HidDescriptorMode.COMPOSITE_KEYBOARD_CONSUMER)
        val manager = RemoteCommandManager(tx, tapHoldDurationMs = 1L, textInterKeyDelayMs = 1L)

        val record = manager.sendText("TV 4K!")
        assertEquals(VerificationStatus.TRANSMITTED, record.status)
        assertEquals(12, tx.sentReports.size)
        assertEquals(HidKeyboardReport.KEY_SPACE.toByte(), tx.sentReports[4].second[2])
        assertArrayEquals(ByteArray(8) { 0x00 }, tx.sentReports[5].second)
        assertEquals(HidKeyboardReport.MOD_LEFT_SHIFT.toByte(), tx.sentReports[10].second[0])
        assertEquals(0x1E.toByte(), tx.sentReports[10].second[2])
        assertArrayEquals(ByteArray(8) { 0x00 }, tx.sentReports[11].second)
    }

    @Test
    fun `bluetooth manager prioritizes likely LG TVs and stronger RSSI in discovered scan results`() {
        assertTrue(com.example.bluetooth.LgBluetoothManager.isLikelyLgTvName("LG webOS TV 32LQ640BPTA"))
        assertTrue(com.example.bluetooth.LgBluetoothManager.isLikelyLgTvName("[LG] webOS TV"))
        assertFalse(com.example.bluetooth.LgBluetoothManager.isLikelyLgTvName("Wireless Speaker"))

        val sorted = com.example.bluetooth.LgBluetoothManager.sortDiscoveredDevices(
            listOf(
                com.example.model.DiscoveredBluetoothDevice("Headphones", "AA:BB:CC:00:00:01", -40, false, true, "Paired"),
                com.example.model.DiscoveredBluetoothDevice("LG 32LQ640BPTA", "AA:BB:CC:00:00:02", -62, true, false, "Not Paired"),
                com.example.model.DiscoveredBluetoothDevice("Smart TV Bedroom", "AA:BB:CC:00:00:03", -50, true, true, "Paired")
            )
        )
        assertEquals("AA:BB:CC:00:00:03", sorted[0].address)
        assertEquals("AA:BB:CC:00:00:02", sorted[1].address)
        assertEquals("AA:BB:CC:00:00:01", sorted[2].address)
    }

    private fun containsSequence(haystack: ByteArray, needle: ByteArray): Boolean {
        if (needle.size > haystack.size) return false
        for (i in 0..(haystack.size - needle.size)) {
            var match = true
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) {
                    match = false
                    break
                }
            }
            if (match) return true
        }
        return false
    }
}
