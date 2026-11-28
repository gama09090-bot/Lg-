package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AutoCompatibilitySuiteItem
import com.example.model.BluetoothProfileAudit
import com.example.model.CommandDatabaseEntry
import com.example.model.CommandTransmissionRecord
import com.example.model.DiagnosticCheckItem
import com.example.model.DiagnosticLevel
import com.example.model.HidDescriptorMode
import com.example.model.ProfileInvestigationItem
import com.example.model.RemoteCommand
import com.example.model.RemoteUiState
import com.example.ui.components.StatusLedPill
import com.example.ui.components.statusColorForVerification
import com.example.ui.components.statusColorsFor
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.GraphiteHigh
import com.example.ui.theme.GraphiteLow
import com.example.ui.theme.GraphiteMid
import com.example.ui.theme.MachinedBorder
import com.example.ui.theme.MachinedBorderSubtle
import com.example.ui.theme.PrecisionCrimson
import com.example.ui.theme.PrecisionCrimsonBorder
import com.example.ui.theme.PrecisionCrimsonDim
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBorder
import com.example.ui.theme.StatusGreenContainer
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedBorder
import com.example.ui.theme.StatusRedContainer
import com.example.ui.theme.StatusYellow
import com.example.ui.theme.StatusYellowBorder
import com.example.ui.theme.StatusYellowContainer
import com.example.ui.theme.TitaniumSilver
import com.example.ui.theme.TitaniumWhite

@Composable
fun DiagnosticsScreen(
    uiState: RemoteUiState,
    onDescriptorModeChanged: (HidDescriptorMode) -> Unit,
    onInspectTvProfiles: () -> Unit,
    onRunAutoProbe: () -> Unit,
    onRunActiveSuite: () -> Unit,
    onTestCommand: (RemoteCommand) -> Unit,
    onMarkVerified: (RemoteCommand) -> Unit,
    onMarkUnsupported: (RemoteCommand) -> Unit,
    onEmergencyReleaseAll: () -> Unit,
    onResetVerifications: () -> Unit,
    onClearLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + Legend
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "BLUETOOTH ENGINE DIAGNOSTICS",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TitaniumWhite
                    )
                    Text(
                        text = "Hardware truth verification for LG 32LQ640BPTA. A successful sendReport() only confirms Bluetooth transmission (YELLOW) — confirm TV action physically to mark GREEN.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TitaniumSilver
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusLedPill("GREEN: Verified", StatusGreen, StatusGreenContainer, StatusGreenBorder)
                        StatusLedPill("YELLOW: Sent", StatusYellow, StatusYellowContainer, StatusYellowBorder)
                        StatusLedPill("RED: Failed/N/A", StatusRed, StatusRedContainer, StatusRedBorder)
                    }
                }
            }

            // HID Descriptor Compatibility Switcher (3 Modes) + Emergency Release
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = GraphiteLow,
                    border = BorderStroke(1.dp, MachinedBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "HID DESCRIPTOR COMPATIBILITY MODE",
                            style = MaterialTheme.typography.labelMedium,
                            color = TitaniumWhite
                        )
                        Text(
                            text = uiState.descriptorMode.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HidDescriptorMode.entries.forEach { mode ->
                                val selected = uiState.descriptorMode == mode
                                val shortName = when (mode) {
                                    HidDescriptorMode.FULL_ENGINE_KB_CONSUMER_GAMEPAD -> "Full Engine"
                                    HidDescriptorMode.COMPOSITE_KEYBOARD_CONSUMER -> "Composite"
                                    HidDescriptorMode.KEYBOARD_ONLY_SAFE -> "KB-Only"
                                }
                                FilterChip(
                                    selected = selected,
                                    onClick = { onDescriptorModeChanged(mode) },
                                    label = {
                                        Text(
                                            text = shortName,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PrecisionCrimsonDim,
                                        selectedLabelColor = TitaniumWhite,
                                        containerColor = GraphiteMid,
                                        labelColor = TitaniumSilver
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = MachinedBorder,
                                        selectedBorderColor = PrecisionCrimsonBorder
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("descriptor_mode_${mode.name}")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onEmergencyReleaseAll,
                                border = BorderStroke(1.dp, StatusYellowBorder),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("diag_emergency_release_btn")
                            ) {
                                Icon(Icons.Rounded.Security, contentDescription = null, tint = StatusYellow, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Release All Keys", color = StatusYellow, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onResetVerifications,
                                border = BorderStroke(1.dp, MachinedBorder),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("diag_reset_verifications_btn")
                            ) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = TitaniumSilver, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reset Verified", color = TitaniumSilver, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // Bluetooth Profiles Investigation Card (A: AVRCP, B: HID Keyboard, C: Consumer Control, D: Gamepad)
            item {
                BluetoothProfileInvestigationCard(
                    audit = uiState.profileAudit,
                    onInspectTvProfiles = onInspectTvProfiles
                )
            }

            // Automatic 7-Category Compatibility Test Suite
            item {
                AutoCompatibilitySuiteCard(
                    items = uiState.autoCompatibilitySuite,
                    isRunning = uiState.isAutoSuiteRunning,
                    onRunChannelProbe = onRunAutoProbe,
                    onRunActiveSuite = onRunActiveSuite
                )
            }

            // 10-Point Diagnostic Checklist
            item {
                Text(
                    text = "10-POINT HARDWARE & CONNECTION CHECKLIST",
                    style = MaterialTheme.typography.labelMedium,
                    color = SlateMuted,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(uiState.diagnosticChecks, key = { it.stepNumber }) { check ->
                DiagnosticCheckRow(check = check)
            }

            // Smart Command Compatibility Database (Individual Command Testing + Press/Release Hex)
            item {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "SMART COMMAND DATABASE (${uiState.commandDatabase.size} COMMANDS)",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMuted
                    )
                    Text(
                        text = "Stores HID usage identifier, report descriptor, exact press/release hex payloads, transmission result, and physical TV verification per TV MAC address.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TitaniumSilver
                    )
                }
            }

            items(uiState.commandDatabase, key = { it.command.name }) { entry ->
                SmartCommandDatabaseCard(
                    entry = entry,
                    onTest = { onTestCommand(entry.command) },
                    onVerify = { onMarkVerified(entry.command) },
                    onFail = { onMarkUnsupported(entry.command) }
                )
            }

            // Raw HID Transmission Log
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RAW HID REPORT LOG (${uiState.transmissionLog.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMuted
                    )
                    if (uiState.transmissionLog.isNotEmpty()) {
                        TextButton(
                            onClick = onClearLog,
                            modifier = Modifier.testTag("diag_clear_log_btn")
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = TitaniumSilver, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear", color = TitaniumSilver)
                        }
                    }
                }
            }

            if (uiState.transmissionLog.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = GraphiteLow,
                        border = BorderStroke(1.dp, MachinedBorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No HID reports transmitted yet in this session.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(uiState.transmissionLog, key = { it.id }) { entry ->
                    TransmissionLogRow(entry = entry)
                }
            }
        }
    }
}

@Composable
private fun BluetoothProfileInvestigationCard(
    audit: BluetoothProfileAudit,
    onInspectTvProfiles: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = GraphiteLow,
        border = BorderStroke(1.dp, MachinedBorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("diag_profile_investigation_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "BLUETOOTH PROFILES INVESTIGATION (A–D)",
                        style = MaterialTheme.typography.labelMedium,
                        color = TitaniumWhite
                    )
                    Text(
                        text = if (audit.inspectedDeviceName != null) {
                            "SDP Target: ${audit.inspectedDeviceName} • ${audit.rawSdpUuids.size} UUIDs cached"
                        } else {
                            "Inspect paired LG TV SDP UUIDs (AVRCP vs A2DP Audio vs HID)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusLedPill(
                    label = if (audit.tvAdvertisesAvrcpTarget) "AVRCP Target: Yes" else "AVRCP Target: No",
                    ledColor = if (audit.tvAdvertisesAvrcpTarget) StatusYellow else StatusRed,
                    containerColor = if (audit.tvAdvertisesAvrcpTarget) StatusYellowContainer else StatusRedContainer,
                    borderColor = if (audit.tvAdvertisesAvrcpTarget) StatusYellowBorder else StatusRedBorder
                )
                StatusLedPill(
                    label = if (audit.tvAdvertisesA2dpAudio) "A2DP Audio: Yes" else "A2DP Audio: No",
                    ledColor = if (audit.tvAdvertisesA2dpAudio) TitaniumSilver else SlateMuted,
                    containerColor = GraphiteMid,
                    borderColor = MachinedBorderSubtle
                )
            }

            audit.profiles.forEach { profile ->
                ProfileAuditItemRow(profile = profile)
            }

            Button(
                onClick = onInspectTvProfiles,
                enabled = !audit.isScanningSdp,
                colors = ButtonDefaults.buttonColors(containerColor = GraphiteHigh),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("diag_inspect_sdp_btn")
            ) {
                Icon(Icons.Rounded.BluetoothSearching, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (audit.isScanningSdp) "Scanning TV SDP UUIDs…" else "Inspect LG TV Profiles (SDP)")
            }
        }
    }
}

@Composable
private fun ProfileAuditItemRow(profile: ProfileInvestigationItem) {
    val (ledColor, _, borderColor) = statusColorsFor(profile.level)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = GraphiteMid,
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = profile.profileName,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = TitaniumWhite,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(ledColor)
                )
            }
            Text(
                text = profile.statusSummary,
                style = MaterialTheme.typography.bodySmall,
                color = ledColor
            )
            Text(
                text = profile.technicalLimitation,
                style = MaterialTheme.typography.bodySmall,
                color = SlateMuted
            )
        }
    }
}

@Composable
private fun AutoCompatibilitySuiteCard(
    items: List<AutoCompatibilitySuiteItem>,
    isRunning: Boolean,
    onRunChannelProbe: () -> Unit,
    onRunActiveSuite: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = GraphiteLow,
        border = BorderStroke(1.dp, MachinedBorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("diag_auto_compatibility_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "AUTOMATIC 7-CATEGORY COMPATIBILITY TEST",
                style = MaterialTheme.typography.labelMedium,
                color = TitaniumWhite
            )
            Text(
                text = "Automatically probes active HID channels on TV connect. Use Active 7-Suite to transmit real sample commands across Keyboard, Gamepad, Consumer, Volume, Media, and Channel.",
                style = MaterialTheme.typography.bodySmall,
                color = SlateMuted
            )

            items.forEach { suiteItem ->
                val (ledColor, _, borderColor) = statusColorsFor(suiteItem.level)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = GraphiteMid,
                    border = BorderStroke(1.dp, borderColor.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auto_suite_${suiteItem.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(ledColor)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = suiteItem.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = TitaniumWhite
                            )
                            Text(
                                text = suiteItem.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = TitaniumSilver
                            )
                        }
                        Text(
                            text = when (suiteItem.level) {
                                DiagnosticLevel.GREEN -> "GREEN"
                                DiagnosticLevel.YELLOW -> "YELLOW"
                                DiagnosticLevel.RED -> "RED"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ledColor
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onRunChannelProbe,
                    enabled = !isRunning,
                    border = BorderStroke(1.dp, MachinedBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("diag_run_channel_probe_btn")
                ) {
                    Icon(Icons.Rounded.Radar, contentDescription = null, tint = TitaniumWhite, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Channel Probe", color = TitaniumWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Button(
                    onClick = onRunActiveSuite,
                    enabled = !isRunning,
                    colors = ButtonDefaults.buttonColors(containerColor = PrecisionCrimson),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("diag_run_active_suite_btn")
                ) {
                    Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isRunning) "Running…" else "Run Active 7-Suite", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun DiagnosticCheckRow(check: DiagnosticCheckItem) {
    val (ledColor, containerColor, borderColor) = statusColorsFor(check.level)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = GraphiteLow,
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("diag_step_${check.stepNumber}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(containerColor)
                    .border(1.dp, borderColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${check.stepNumber}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = ledColor
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = check.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = TitaniumWhite,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = when (check.level) {
                            DiagnosticLevel.GREEN -> "GREEN"
                            DiagnosticLevel.YELLOW -> "YELLOW"
                            DiagnosticLevel.RED -> "RED"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ledColor
                    )
                }
                Text(
                    text = check.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = ledColor
                )
                Text(
                    text = check.technicalDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted
                )
            }
        }
    }
}

@Composable
private fun SmartCommandDatabaseCard(
    entry: CommandDatabaseEntry,
    onTest: () -> Unit,
    onVerify: () -> Unit,
    onFail: () -> Unit
) {
    val command = entry.command
    val statusColor = statusColorForVerification(entry.physicalTvResult)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = GraphiteLow,
        border = BorderStroke(1.dp, MachinedBorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("verify_card_${command.name}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "P${command.category.priority} • ${command.displayName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = TitaniumWhite
                    )
                    Text(
                        text = entry.hidUsageIdentifier,
                        style = MaterialTheme.typography.labelSmall,
                        color = TitaniumSilver
                    )
                }
                Text(
                    text = entry.physicalTvResult.badgeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = statusColor
                )
            }

            // Structured HID Database Telemetry Block
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = GraphiteMid,
                border = BorderStroke(1.dp, MachinedBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Descriptor: ${entry.reportDescriptorLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TitaniumSilver
                    )
                    Text(
                        text = "Press: ${entry.pressReportHex}   |   Release: ${entry.releaseReportHex}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TitaniumWhite
                    )
                    Text(
                        text = "Tx: ${entry.lastTransmissionSummary}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                }
            }

            Text(
                text = command.webOsCompatibilityNote,
                style = MaterialTheme.typography.bodySmall,
                color = SlateMuted
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onTest,
                    enabled = entry.availableInCurrentMode,
                    colors = ButtonDefaults.buttonColors(containerColor = GraphiteHigh),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("test_cmd_${command.name}")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Send", maxLines = 1)
                }

                OutlinedButton(
                    onClick = onVerify,
                    enabled = entry.availableInCurrentMode,
                    border = BorderStroke(1.dp, StatusGreenBorder),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("mark_verified_${command.name}")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusGreen, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Worked", color = StatusGreen, maxLines = 1)
                }

                OutlinedButton(
                    onClick = onFail,
                    border = BorderStroke(1.dp, StatusRedBorder),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("mark_unsupported_${command.name}")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = StatusRed, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("No Resp", color = StatusRed, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun TransmissionLogRow(entry: CommandTransmissionRecord) {
    val color = statusColorForVerification(entry.status)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = GraphiteLow,
        border = BorderStroke(1.dp, MachinedBorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${entry.timestampLabel} • ${entry.commandName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TitaniumWhite
                )
                Text(
                    text = "ID:${entry.reportId ?: "-"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = color
                )
            }
            Text(
                text = "HEX: ${entry.payloadHex} | Press:${entry.pressSent} Release:${entry.releaseSent}",
                style = MaterialTheme.typography.labelSmall,
                color = TitaniumSilver
            )
            Text(
                text = entry.detail,
                style = MaterialTheme.typography.bodySmall,
                color = SlateMuted
            )
        }
    }
}
