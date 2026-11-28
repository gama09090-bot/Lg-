package com.example.bluetooth

import com.example.model.CommandTransmissionRecord
import com.example.model.HidReportKind
import com.example.model.RemoteCommand
import com.example.model.VerificationStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Orchestrates HID report construction, connection validation, press/release ordering,
 * stuck-key prevention, and ASCII text-to-HID transmission.
 *
 * Strictly adheres to the hardware honesty policy: a successful sendReport() returns
 * VerificationStatus.TRANSMITTED (YELLOW), never VERIFIED_WORKING (GREEN).
 */
class RemoteCommandManager(
    private val transmitter: HidReportTransmitter,
    private val tapHoldDurationMs: Long = 35L,
    private val textInterKeyDelayMs: Long = 28L
) {

    private val mutex = Mutex()
    private val recordIdCounter = AtomicLong(1L)

    @Volatile
    private var activeHeldKind: HidReportKind? = null

    @Volatile
    private var activeHeldCommand: RemoteCommand? = null

    private fun nowLabel(): String =
        SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())

    /**
     * Sends an atomic button press followed by a guaranteed release report.
     */
    suspend fun sendTap(command: RemoteCommand): CommandTransmissionRecord = mutex.withLock {
        val mode = transmitter.activeDescriptorMode()
        val reportKind = command.resolveReportKind(mode)
        val usageCode = command.resolveUsageCode(mode)

        if (reportKind == null || usageCode == null) {
            return@withLock CommandTransmissionRecord(
                id = recordIdCounter.getAndIncrement(),
                timestampLabel = nowLabel(),
                commandName = command.displayName,
                reportId = null,
                payloadHex = "UNAVAILABLE",
                pressSent = false,
                releaseSent = false,
                status = VerificationStatus.UNSUPPORTED_OR_FAILED,
                detail = "${command.displayName} is unavailable in ${mode.displayName}."
            )
        }

        if (!transmitter.isHidConnected()) {
            return@withLock CommandTransmissionRecord(
                id = recordIdCounter.getAndIncrement(),
                timestampLabel = nowLabel(),
                commandName = command.displayName,
                reportId = reportIdFor(reportKind),
                payloadHex = "NOT CONNECTED",
                pressSent = false,
                releaseSent = false,
                status = VerificationStatus.UNSUPPORTED_OR_FAILED,
                detail = "No active Bluetooth HID connection to TV. Connect on the Pairing tab first."
            )
        }

        val modifier = command.resolveModifierMask(mode)
        val pressPayload = buildPressPayload(reportKind, usageCode, modifier)
        val releasePayload = buildReleasePayload(reportKind)
        val reportId = reportIdFor(reportKind)

        val pressOk = transmitter.sendHidReport(reportId, pressPayload)
        if (pressOk) {
            delay(tapHoldDurationMs)
        }
        // Always attempt release report if press succeeded to prevent stuck keys
        val releaseOk = if (pressOk) {
            transmitter.sendHidReport(reportId, releasePayload)
        } else {
            false
        }

        val status = if (pressOk && releaseOk) {
            VerificationStatus.TRANSMITTED
        } else {
            VerificationStatus.UNSUPPORTED_OR_FAILED
        }

        val detail = when {
            pressOk && releaseOk -> "Press & release transmitted over BT (Report ID $reportId). Confirm TV response physically."
            pressOk && !releaseOk -> "Press sent, but release report failed! Use Emergency Release All Keys if TV repeats input."
            else -> "Bluetooth sendReport() returned false. Check HID link stability."
        }

        CommandTransmissionRecord(
            id = recordIdCounter.getAndIncrement(),
            timestampLabel = nowLabel(),
            commandName = command.displayName,
            reportId = reportId,
            payloadHex = HidKeyboardReport.formatHex(pressPayload),
            pressSent = pressOk,
            releaseSent = releaseOk,
            status = status,
            detail = detail
        )
    }

    /**
     * Begins a held press (for D-pad or Volume hold). Must be paired with releaseActiveKey().
     */
    suspend fun sendPressDown(command: RemoteCommand): CommandTransmissionRecord = mutex.withLock {
        // Release any previously held key before pressing a new one
        forceReleaseLocked()

        val mode = transmitter.activeDescriptorMode()
        val reportKind = command.resolveReportKind(mode)
        val usageCode = command.resolveUsageCode(mode)

        if (reportKind == null || usageCode == null) {
            return@withLock CommandTransmissionRecord(
                id = recordIdCounter.getAndIncrement(),
                timestampLabel = nowLabel(),
                commandName = command.displayName,
                reportId = null,
                payloadHex = "UNAVAILABLE",
                pressSent = false,
                releaseSent = false,
                status = VerificationStatus.UNSUPPORTED_OR_FAILED,
                detail = "${command.displayName} is unavailable in ${mode.displayName}."
            )
        }

        if (!transmitter.isHidConnected()) {
            return@withLock CommandTransmissionRecord(
                id = recordIdCounter.getAndIncrement(),
                timestampLabel = nowLabel(),
                commandName = command.displayName,
                reportId = reportIdFor(reportKind),
                payloadHex = "NOT CONNECTED",
                pressSent = false,
                releaseSent = false,
                status = VerificationStatus.UNSUPPORTED_OR_FAILED,
                detail = "Cannot send ${command.displayName}: TV is not connected via HID."
            )
        }

        val modifier = command.resolveModifierMask(mode)
        val pressPayload = buildPressPayload(reportKind, usageCode, modifier)
        val reportId = reportIdFor(reportKind)
        val pressOk = transmitter.sendHidReport(reportId, pressPayload)

        if (pressOk) {
            activeHeldKind = reportKind
            activeHeldCommand = command
        }

        CommandTransmissionRecord(
            id = recordIdCounter.getAndIncrement(),
            timestampLabel = nowLabel(),
            commandName = "${command.displayName} (Hold)",
            reportId = reportId,
            payloadHex = HidKeyboardReport.formatHex(pressPayload),
            pressSent = pressOk,
            releaseSent = false,
            status = if (pressOk) VerificationStatus.TRANSMITTED else VerificationStatus.UNSUPPORTED_OR_FAILED,
            detail = if (pressOk) {
                "Key-down report transmitted (Report ID $reportId). Waiting for release…"
            } else {
                "Key-down sendReport() failed."
            }
        )
    }

    /**
     * Releases any currently held key cleanly so keys never remain stuck on webOS 22.
     */
    suspend fun releaseActiveKey(): Boolean = mutex.withLock {
        forceReleaseLocked()
    }

    /**
     * Emergency unstuck safeguard: transmits zeroed Keyboard + Consumer release reports.
     */
    suspend fun releaseAllKeys(): CommandTransmissionRecord = mutex.withLock {
        activeHeldKind = null
        activeHeldCommand = null

        if (!transmitter.isHidConnected()) {
            return@withLock CommandTransmissionRecord(
                id = recordIdCounter.getAndIncrement(),
                timestampLabel = nowLabel(),
                commandName = "Release All Keys",
                reportId = null,
                payloadHex = "NOT CONNECTED",
                pressSent = false,
                releaseSent = false,
                status = VerificationStatus.UNSUPPORTED_OR_FAILED,
                detail = "No active HID connection to send release reports."
            )
        }

        val mode = transmitter.activeDescriptorMode()
        val kbOk = transmitter.sendHidReport(
            HidReportDescriptor.REPORT_ID_KEYBOARD,
            HidKeyboardReport.buildReleaseReport()
        )
        val consumerOk = if (mode != com.example.model.HidDescriptorMode.KEYBOARD_ONLY_SAFE) {
            transmitter.sendHidReport(
                HidReportDescriptor.REPORT_ID_CONSUMER,
                HidConsumerControlReport.buildReleaseReport()
            )
        } else {
            true
        }
        val gamepadOk = if (mode == com.example.model.HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD) {
            transmitter.sendHidReport(
                HidReportDescriptor.REPORT_ID_GAMEPAD,
                HidGamepadReport.buildReleaseReport()
            )
        } else {
            true
        }

        val allOk = kbOk && consumerOk && gamepadOk
        CommandTransmissionRecord(
            id = recordIdCounter.getAndIncrement(),
            timestampLabel = nowLabel(),
            commandName = "Release All Keys",
            reportId = HidReportDescriptor.REPORT_ID_KEYBOARD,
            payloadHex = "00 00 00 00 00 00 00 00",
            pressSent = false,
            releaseSent = allOk,
            status = if (allOk) VerificationStatus.TRANSMITTED else VerificationStatus.UNSUPPORTED_OR_FAILED,
            detail = if (allOk) "Zeroed release reports transmitted across active HID channels to clear any stuck key." else "Failed to transmit release report."
        )
    }

    /**
     * Non-disruptive automatic channel probe executed upon HID connection:
     * sends neutral/idle release frames on Report ID 1 (Keyboard), ID 2 (Consumer),
     * and ID 3 (Gamepad) to check which report channels the Bluetooth HID stack accepts
     * without disrupting active TV viewing.
     */
    suspend fun probeActiveChannels(): SmartCommandDatabase.ChannelProbeSnapshot = mutex.withLock {
        if (!transmitter.isHidConnected()) {
            return@withLock SmartCommandDatabase.ChannelProbeSnapshot(
                keyboardChannelAccepted = false,
                consumerChannelAccepted = false,
                gamepadChannelAccepted = false
            )
        }
        val mode = transmitter.activeDescriptorMode()
        val kbAccepted = transmitter.sendHidReport(
            HidReportDescriptor.REPORT_ID_KEYBOARD,
            HidKeyboardReport.buildReleaseReport()
        )
        delay(20L)
        val consumerAccepted = if (mode != com.example.model.HidDescriptorMode.KEYBOARD_ONLY_SAFE) {
            transmitter.sendHidReport(
                HidReportDescriptor.REPORT_ID_CONSUMER,
                HidConsumerControlReport.buildReleaseReport()
            )
        } else {
            null
        }
        delay(20L)
        val gamepadAccepted = if (mode == com.example.model.HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD) {
            transmitter.sendHidReport(
                HidReportDescriptor.REPORT_ID_GAMEPAD,
                HidGamepadReport.buildReleaseReport()
            )
        } else {
            null
        }
        SmartCommandDatabase.ChannelProbeSnapshot(
            keyboardChannelAccepted = kbAccepted,
            consumerChannelAccepted = consumerAccepted,
            gamepadChannelAccepted = gamepadAccepted
        )
    }

    /**
     * Sends a single raw keyboard keycode (e.g. Backspace from the Keyboard typing view).
     */
    suspend fun sendRawKeyboardKey(
        label: String,
        usageCode: Int,
        modifierMask: Int = HidKeyboardReport.MOD_NONE
    ): CommandTransmissionRecord = mutex.withLock {
        if (!transmitter.isHidConnected()) {
            return@withLock CommandTransmissionRecord(
                id = recordIdCounter.getAndIncrement(),
                timestampLabel = nowLabel(),
                commandName = label,
                reportId = HidReportDescriptor.REPORT_ID_KEYBOARD,
                payloadHex = "NOT CONNECTED",
                pressSent = false,
                releaseSent = false,
                status = VerificationStatus.UNSUPPORTED_OR_FAILED,
                detail = "Connect to TV before sending keyboard input."
            )
        }

        val press = HidKeyboardReport.buildPressReport(usageCode, modifierMask)
        val release = HidKeyboardReport.buildReleaseReport()
        val pressOk = transmitter.sendHidReport(HidReportDescriptor.REPORT_ID_KEYBOARD, press)
        if (pressOk) {
            delay(tapHoldDurationMs)
        }
        val releaseOk = if (pressOk) {
            transmitter.sendHidReport(HidReportDescriptor.REPORT_ID_KEYBOARD, release)
        } else {
            false
        }

        CommandTransmissionRecord(
            id = recordIdCounter.getAndIncrement(),
            timestampLabel = nowLabel(),
            commandName = label,
            reportId = HidReportDescriptor.REPORT_ID_KEYBOARD,
            payloadHex = HidKeyboardReport.formatHex(press),
            pressSent = pressOk,
            releaseSent = releaseOk,
            status = if (pressOk && releaseOk) VerificationStatus.TRANSMITTED else VerificationStatus.UNSUPPORTED_OR_FAILED,
            detail = if (pressOk && releaseOk) "Keyboard key transmitted (Report ID 1)." else "Keyboard sendReport() failed."
        )
    }

    /**
     * Translates printable ASCII text into sequential USB HID Keyboard press+release pairs.
     */
    suspend fun sendText(text: String): CommandTransmissionRecord = mutex.withLock {
        if (!transmitter.isHidConnected()) {
            return@withLock CommandTransmissionRecord(
                id = recordIdCounter.getAndIncrement(),
                timestampLabel = nowLabel(),
                commandName = "Send Text",
                reportId = HidReportDescriptor.REPORT_ID_KEYBOARD,
                payloadHex = "NOT CONNECTED",
                pressSent = false,
                releaseSent = false,
                status = VerificationStatus.UNSUPPORTED_OR_FAILED,
                detail = "Connect to LG TV before sending keyboard text."
            )
        }

        var sentChars = 0
        var skippedChars = 0
        var failed = false
        val release = HidKeyboardReport.buildReleaseReport()

        for (ch in text) {
            val stroke = HidKeyboardReport.charToKeyStroke(ch)
            if (stroke == null) {
                skippedChars++
                continue
            }
            val press = HidKeyboardReport.buildPressReport(stroke.usageCode, stroke.modifierMask)
            val pressOk = transmitter.sendHidReport(HidReportDescriptor.REPORT_ID_KEYBOARD, press)
            if (!pressOk) {
                failed = true
                break
            }
            delay(tapHoldDurationMs)
            val releaseOk = transmitter.sendHidReport(HidReportDescriptor.REPORT_ID_KEYBOARD, release)
            if (!releaseOk) {
                failed = true
                break
            }
            sentChars++
            delay(textInterKeyDelayMs)
        }

        val ok = !failed && sentChars > 0
        CommandTransmissionRecord(
            id = recordIdCounter.getAndIncrement(),
            timestampLabel = nowLabel(),
            commandName = "Text ($sentChars chars)",
            reportId = HidReportDescriptor.REPORT_ID_KEYBOARD,
            payloadHex = "ASCII x$sentChars",
            pressSent = ok,
            releaseSent = ok,
            status = if (ok) VerificationStatus.TRANSMITTED else VerificationStatus.UNSUPPORTED_OR_FAILED,
            detail = when {
                failed -> "Transmission interrupted after $sentChars character(s)."
                sentChars == 0 -> "No supported ASCII characters in input (skipped $skippedChars)."
                skippedChars > 0 -> "Sent $sentChars ASCII chars; skipped $skippedChars unsupported non-ASCII chars."
                else -> "Transmitted $sentChars keyboard keystrokes (Report ID 1). Confirm text appeared on TV."
            }
        )
    }

    private fun forceReleaseLocked(): Boolean {
        val heldKind = activeHeldKind ?: return true
        activeHeldKind = null
        activeHeldCommand = null
        if (!transmitter.isHidConnected()) return false
        return transmitter.sendHidReport(reportIdFor(heldKind), buildReleasePayload(heldKind))
    }

    private fun reportIdFor(kind: HidReportKind): Int = when (kind) {
        HidReportKind.KEYBOARD -> HidReportDescriptor.REPORT_ID_KEYBOARD
        HidReportKind.CONSUMER_CONTROL -> HidReportDescriptor.REPORT_ID_CONSUMER
        HidReportKind.GAMEPAD -> HidReportDescriptor.REPORT_ID_GAMEPAD
    }

    private fun buildPressPayload(kind: HidReportKind, usageCode: Int, modifierMask: Int): ByteArray = when (kind) {
        HidReportKind.KEYBOARD -> HidKeyboardReport.buildPressReport(usageCode, modifierMask)
        HidReportKind.CONSUMER_CONTROL -> HidConsumerControlReport.buildPressReport(usageCode)
        HidReportKind.GAMEPAD -> HidGamepadReport.buildPressFromPackedUsage(usageCode)
    }

    private fun buildReleasePayload(kind: HidReportKind): ByteArray = when (kind) {
        HidReportKind.KEYBOARD -> HidKeyboardReport.buildReleaseReport()
        HidReportKind.CONSUMER_CONTROL -> HidConsumerControlReport.buildReleaseReport()
        HidReportKind.GAMEPAD -> HidGamepadReport.buildReleaseReport()
    }
}
