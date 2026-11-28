package com.example.bluetooth

import com.example.model.AutoCompatibilitySuiteItem
import com.example.model.CommandCategory
import com.example.model.CommandDatabaseEntry
import com.example.model.CommandTransmissionRecord
import com.example.model.DiagnosticLevel
import com.example.model.HidConnectionState
import com.example.model.HidDescriptorMode
import com.example.model.HidReportKind
import com.example.model.RemoteCommand
import com.example.model.VerificationStatus

/**
 * Smart Command Compatibility Database & 7-Category Automatic Compatibility Evaluator.
 *
 * For every remote command, computes and exposes:
 * - HID usage identifier
 * - Report descriptor name & ID
 * - Exact press report bytes (hex)
 * - Exact release report bytes (hex)
 * - Live transmission result
 * - Physical TV verification result (GREEN / YELLOW / RED)
 */
object SmartCommandDatabase {

    data class ChannelProbeSnapshot(
        val keyboardChannelAccepted: Boolean? = null,
        val consumerChannelAccepted: Boolean? = null,
        val gamepadChannelAccepted: Boolean? = null
    )

    fun buildDatabase(
        descriptorMode: HidDescriptorMode,
        commandStatuses: Map<RemoteCommand, VerificationStatus>,
        lastTransmissionByCommand: Map<RemoteCommand, CommandTransmissionRecord>
    ): List<CommandDatabaseEntry> {
        return RemoteCommand.entries.map { cmd ->
            val available = cmd.isAvailableInMode(descriptorMode)
            val kind = cmd.resolveReportKind(descriptorMode)
            val usage = cmd.resolveUsageCode(descriptorMode)
            val mod = cmd.resolveModifierMask(descriptorMode)

            val reportId = when (kind) {
                HidReportKind.KEYBOARD -> HidReportDescriptor.REPORT_ID_KEYBOARD
                HidReportKind.CONSUMER_CONTROL -> HidReportDescriptor.REPORT_ID_CONSUMER
                HidReportKind.GAMEPAD -> HidReportDescriptor.REPORT_ID_GAMEPAD
                null -> null
            }

            val descriptorLabel = if (reportId != null) {
                HidReportDescriptor.descriptorLabelForReportId(reportId)
            } else {
                "Unavailable in ${descriptorMode.displayName}"
            }

            val usageLabel = when {
                kind == null || usage == null -> "UNAVAILABLE (Primary: ${cmd.primaryReportKind.name} 0x%04X)".format(cmd.primaryUsageCode)
                kind == HidReportKind.KEYBOARD && mod != 0 -> "Keyboard Page 0x07 • Mod 0x%02X + Key 0x%02X".format(mod, usage)
                kind == HidReportKind.KEYBOARD -> "Keyboard Page 0x07 • Usage 0x%02X".format(usage)
                kind == HidReportKind.CONSUMER_CONTROL -> "Consumer Page 0x0C • Usage 0x%04X".format(usage)
                kind == HidReportKind.GAMEPAD -> "Gamepad Hat 0x%X / Btn 0x%02X".format(
                    HidGamepadReport.unpackHat(usage),
                    HidGamepadReport.unpackButtons(usage)
                )
                else -> "N/A"
            }

            val pressHex = when {
                kind == null || usage == null -> "—"
                kind == HidReportKind.KEYBOARD -> HidKeyboardReport.formatHex(HidKeyboardReport.buildPressReport(usage, mod))
                kind == HidReportKind.CONSUMER_CONTROL -> HidConsumerControlReport.formatHex(HidConsumerControlReport.buildPressReport(usage))
                kind == HidReportKind.GAMEPAD -> HidGamepadReport.formatHex(HidGamepadReport.buildPressFromPackedUsage(usage))
                else -> "—"
            }

            val releaseHex = when (kind) {
                HidReportKind.KEYBOARD -> HidKeyboardReport.formatHex(HidKeyboardReport.buildReleaseReport())
                HidReportKind.CONSUMER_CONTROL -> HidConsumerControlReport.formatHex(HidConsumerControlReport.buildReleaseReport())
                HidReportKind.GAMEPAD -> HidGamepadReport.formatHex(HidGamepadReport.buildReleaseReport())
                null -> "—"
            }

            val lastRecord = lastTransmissionByCommand[cmd]
            val txSummary = when {
                !available -> "Blocked (not in active HID descriptor)"
                lastRecord == null -> "Not sent yet"
                lastRecord.pressSent && lastRecord.releaseSent -> "Press & Release OK (${lastRecord.timestampLabel})"
                lastRecord.pressSent -> "Press sent; release failed (${lastRecord.timestampLabel})"
                else -> "Transmission failed (${lastRecord.timestampLabel})"
            }

            CommandDatabaseEntry(
                command = cmd,
                availableInCurrentMode = available,
                hidUsageIdentifier = usageLabel,
                reportDescriptorLabel = descriptorLabel,
                pressReportHex = pressHex,
                releaseReportHex = releaseHex,
                lastTransmissionSummary = txSummary,
                physicalTvResult = commandStatuses[cmd] ?: VerificationStatus.UNVERIFIED
            )
        }
    }

    /**
     * Evaluates the 7-item Automatic Compatibility Test Suite when connected to LG 32LQ640BPTA.
     * GREEN = Physically verified working on TV (or confirmed live HID connection)
     * YELLOW = Transmitted over Bluetooth, awaiting physical TV confirmation
     * RED = Rejected, failed, or unsupported in active descriptor mode
     */
    fun evaluateAutoCompatibilitySuite(
        connectionState: HidConnectionState,
        connectedTvName: String?,
        descriptorMode: HidDescriptorMode,
        probe: ChannelProbeSnapshot,
        commandStatuses: Map<RemoteCommand, VerificationStatus>
    ): List<AutoCompatibilitySuiteItem> {
        val isConnected = connectionState == HidConnectionState.CONNECTED

        val hidConnItem = AutoCompatibilitySuiteItem(
            id = "hid_connection",
            title = "1. Bluetooth HID Connection",
            level = when (connectionState) {
                HidConnectionState.CONNECTED -> DiagnosticLevel.GREEN
                HidConnectionState.CONNECTING, HidConnectionState.DISCONNECTING -> DiagnosticLevel.YELLOW
                HidConnectionState.DISCONNECTED -> DiagnosticLevel.RED
            },
            detail = if (isConnected) {
                "Connected via BluetoothHidDevice to ${connectedTvName ?: "LG TV"}."
            } else {
                "Not connected — pair & connect LG 32LQ640BPTA to run live probes."
            }
        )

        val kbNavItem = evaluateGroup(
            id = "keyboard_nav",
            title = "2. Keyboard Navigation (Report ID 1)",
            commands = listOf(RemoteCommand.UP, RemoteCommand.DOWN, RemoteCommand.LEFT, RemoteCommand.RIGHT, RemoteCommand.OK_ENTER),
            isConnected = isConnected,
            channelAvailableInDescriptor = true,
            channelProbeAccepted = probe.keyboardChannelAccepted,
            statuses = commandStatuses,
            pendingHint = "Report ID 1 channel accepted by BT stack — confirm D-Pad/OK cursor moves on TV for GREEN."
        )

        val gamepadEnabled = descriptorMode == HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD
        val gamepadNavItem = evaluateGroup(
            id = "gamepad_nav",
            title = "3. Gamepad Navigation (Report ID 3)",
            commands = RemoteCommand.entries.filter { it.category == CommandCategory.GAMEPAD },
            isConnected = isConnected,
            channelAvailableInDescriptor = gamepadEnabled,
            channelProbeAccepted = probe.gamepadChannelAccepted,
            statuses = commandStatuses,
            pendingHint = "Report ID 3 Gamepad channel transmitted — confirm Hat/A/B navigation responds on TV for GREEN."
        )

        val consumerEnabled = descriptorMode != HidDescriptorMode.KEYBOARD_ONLY_SAFE
        val consumerItem = evaluateGroup(
            id = "consumer_control",
            title = "4. Consumer Control (Report ID 2)",
            commands = listOf(RemoteCommand.BACK, RemoteCommand.HOME, RemoteCommand.POWER, RemoteCommand.APP_LIST, RemoteCommand.LIVE_TV),
            isConnected = isConnected,
            channelAvailableInDescriptor = consumerEnabled,
            channelProbeAccepted = probe.consumerChannelAccepted,
            statuses = commandStatuses,
            pendingHint = "Report ID 2 Consumer Control channel transmitted — verify Home/Back/Power on TV for GREEN."
        )

        val volumeItem = evaluateGroup(
            id = "volume_commands",
            title = "5. Volume Commands (0x00E9 / 0x00EA / 0x00E2)",
            commands = listOf(RemoteCommand.VOLUME_UP, RemoteCommand.VOLUME_DOWN, RemoteCommand.MUTE),
            isConnected = isConnected,
            channelAvailableInDescriptor = true,
            channelProbeAccepted = if (consumerEnabled) probe.consumerChannelAccepted else probe.keyboardChannelAccepted,
            statuses = commandStatuses,
            pendingHint = "Test Vol+/Vol−/Mute and watch LG webOS volume OSD to confirm GREEN."
        )

        val mediaItem = evaluateGroup(
            id = "media_commands",
            title = "6. Media Commands (Play / Pause / Stop / Next / Prev)",
            commands = RemoteCommand.entries.filter { it.category == CommandCategory.MEDIA },
            isConnected = isConnected,
            channelAvailableInDescriptor = consumerEnabled,
            channelProbeAccepted = probe.consumerChannelAccepted,
            statuses = commandStatuses,
            pendingHint = "Open YouTube or a media player on TV, test playback keys, and mark GREEN/RED."
        )

        val channelItem = evaluateGroup(
            id = "channel_commands",
            title = "7. Channel Commands (0x009C / 0x009D)",
            commands = listOf(RemoteCommand.CHANNEL_UP, RemoteCommand.CHANNEL_DOWN),
            isConnected = isConnected,
            channelAvailableInDescriptor = consumerEnabled,
            channelProbeAccepted = probe.consumerChannelAccepted,
            statuses = commandStatuses,
            pendingHint = "Open Live TV tuner, transmit Channel +/− (0x009C/0x009D), and mark GREEN if accepted or RED if rejected."
        )

        return listOf(hidConnItem, kbNavItem, gamepadNavItem, consumerItem, volumeItem, mediaItem, channelItem)
    }

    private fun evaluateGroup(
        id: String,
        title: String,
        commands: List<RemoteCommand>,
        isConnected: Boolean,
        channelAvailableInDescriptor: Boolean,
        channelProbeAccepted: Boolean?,
        statuses: Map<RemoteCommand, VerificationStatus>,
        pendingHint: String
    ): AutoCompatibilitySuiteItem {
        if (!channelAvailableInDescriptor) {
            return AutoCompatibilitySuiteItem(
                id = id,
                title = title,
                level = DiagnosticLevel.RED,
                detail = "Disabled in active HID descriptor mode. Switch descriptor mode above to test."
            )
        }

        val verified = commands.count { statuses[it] == VerificationStatus.VERIFIED_WORKING }
        val transmitted = commands.count { statuses[it] == VerificationStatus.TRANSMITTED }
        val failed = commands.count { statuses[it] == VerificationStatus.UNSUPPORTED_OR_FAILED }

        return when {
            verified > 0 -> AutoCompatibilitySuiteItem(
                id = id,
                title = title,
                level = DiagnosticLevel.GREEN,
                detail = "$verified/${commands.size} commands physically verified working on LG TV."
            )
            failed == commands.size && commands.isNotEmpty() -> AutoCompatibilitySuiteItem(
                id = id,
                title = title,
                level = DiagnosticLevel.RED,
                detail = "All commands in this group marked unsupported/rejected on TV."
            )
            channelProbeAccepted == false -> AutoCompatibilitySuiteItem(
                id = id,
                title = title,
                level = DiagnosticLevel.RED,
                detail = "Bluetooth stack rejected HID report transmission on this channel."
            )
            transmitted > 0 || (isConnected && channelProbeAccepted == true) -> AutoCompatibilitySuiteItem(
                id = id,
                title = title,
                level = DiagnosticLevel.YELLOW,
                detail = pendingHint
            )
            !isConnected -> AutoCompatibilitySuiteItem(
                id = id,
                title = title,
                level = DiagnosticLevel.RED,
                detail = "Waiting for live Bluetooth HID connection."
            )
            else -> AutoCompatibilitySuiteItem(
                id = id,
                title = title,
                level = DiagnosticLevel.YELLOW,
                detail = "Connected — run compatibility probe or test individual commands."
            )
        }
    }
}
