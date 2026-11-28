package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.KeyboardTab
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.bluetooth.AppNavigationEngine
import com.example.model.HidConnectionState
import com.example.model.RemoteCommand
import com.example.model.RemoteUiState
import com.example.model.VerificationStatus
import com.example.ui.components.RemoteConnectionHeader
import com.example.ui.components.TactileRemoteKey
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
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusYellow
import com.example.ui.theme.TitaniumSilver
import com.example.ui.theme.TitaniumWhite

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeyboardMediaScreen(
    uiState: RemoteUiState,
    onCommandTap: (RemoteCommand) -> Unit,
    onCommandHoldStart: (RemoteCommand) -> Unit,
    onCommandHoldEnd: () -> Unit,
    onLaunchWebOsApp: (String, Int, Boolean) -> Unit,
    onCancelAppNav: () -> Unit,
    onSendText: (String) -> Unit,
    onVoiceCommandClick: () -> Unit,
    onSendBackspace: () -> Unit,
    onSendSpace: () -> Unit,
    onOpenPairing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isConnected = uiState.connectionState == HidConnectionState.CONNECTED
    var inputText by rememberSaveable { mutableStateOf("") }
    var selectedAppId by rememberSaveable { mutableStateOf(AppNavigationEngine.DEFAULT_WEBOS_APP_TARGETS.first().id) }
    var tileStepsRight by rememberSaveable { mutableIntStateOf(AppNavigationEngine.DEFAULT_WEBOS_APP_TARGETS.first().defaultStepsRightFromHome) }

    val selectedTarget = AppNavigationEngine.DEFAULT_WEBOS_APP_TARGETS.firstOrNull { it.id == selectedAppId }
        ?: AppNavigationEngine.DEFAULT_WEBOS_APP_TARGETS.first()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                RemoteConnectionHeader(
                    uiState = uiState,
                    onOpenPairing = onOpenPairing
                )
            }

            // LG webOS Application Navigation (Home -> Tiles -> OK)
            item {
                SectionCard(
                    title = "LG webOS APPLICATION NAVIGATION",
                    subtitle = "Standard Bluetooth HID has no direct app-launch API. This engine sends real HOME (0x0223) → RIGHT arrow tile steps → OK (0x28) to open installed webOS apps."
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppNavigationEngine.DEFAULT_WEBOS_APP_TARGETS.forEach { target ->
                            val selected = target.id == selectedAppId
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedAppId = target.id
                                    tileStepsRight = target.defaultStepsRightFromHome
                                },
                                label = {
                                    Text(
                                        text = target.label,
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
                                modifier = Modifier.testTag("app_nav_chip_${target.id}")
                            )
                        }
                    }

                    // Tile Offset Stepper
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GraphiteMid,
                        border = BorderStroke(1.dp, MachinedBorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Home Tile Offset (${selectedTarget.label})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TitaniumWhite
                                )
                                Text(
                                    text = "HOME → ${tileStepsRight}× RIGHT → OK",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TitaniumSilver
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilledTonalButton(
                                    onClick = { if (tileStepsRight > 0) tileStepsRight -= 1 },
                                    contentPadding = PaddingValues(0.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = GraphiteHigh,
                                        contentColor = TitaniumWhite
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("btn_app_nav_step_minus")
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease tile steps")
                                }
                                Text(
                                    text = "$tileStepsRight",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TitaniumWhite,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                                FilledTonalButton(
                                    onClick = { if (tileStepsRight < 15) tileStepsRight += 1 },
                                    contentPadding = PaddingValues(0.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = GraphiteHigh,
                                        contentColor = TitaniumWhite
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("btn_app_nav_step_plus")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Increase tile steps")
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onLaunchWebOsApp(selectedTarget.label, tileStepsRight, true)
                            },
                            enabled = isConnected &&
                                !uiState.appNavigationState.isRunning &&
                                RemoteCommand.HOME.isAvailableInMode(uiState.descriptorMode),
                            colors = ButtonDefaults.buttonColors(containerColor = PrecisionCrimson),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("btn_app_nav_launch")
                        ) {
                            Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (uiState.appNavigationState.isRunning) "Navigating…" else "Navigate & Open ${selectedTarget.label}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (uiState.appNavigationState.isRunning) {
                            OutlinedButton(
                                onClick = onCancelAppNav,
                                border = BorderStroke(1.dp, PrecisionCrimsonBorder),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("btn_app_nav_cancel")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Cancel navigation", tint = TitaniumWhite)
                            }
                        }
                    }

                    val navState = uiState.appNavigationState
                    if (!navState.activeStepMessage.isNullOrBlank()) {
                        Text(
                            text = navState.activeStepMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusYellow
                        )
                    } else if (!navState.lastResultMessage.isNullOrBlank()) {
                        Text(
                            text = navState.lastResultMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = TitaniumSilver
                        )
                    }
                }
            }

            // Priority 4: Complete Media Transport (Play, Pause, Play/Pause, Stop, Next, Previous)
            item {
                SectionCard(
                    title = "MEDIA TRANSPORT (PRIORITY 4)",
                    subtitle = "Standard Consumer Control usages (Report ID 2). Unavailable in Keyboard-Only Safe Mode."
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TactileRemoteKey(
                            label = "PREV",
                            contentDescriptionText = "Previous Track",
                            testTagName = "btn_media_prev",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.PREVIOUS.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.PREVIOUS] ?: VerificationStatus.UNVERIFIED,
                            icon = Icons.Rounded.SkipPrevious,
                            onPressStart = { onCommandTap(RemoteCommand.PREVIOUS) },
                            onPressEnd = {},
                            modifier = Modifier.weight(1f)
                        )
                        TactileRemoteKey(
                            label = "PLAY/PAUSE",
                            contentDescriptionText = "Play or Pause",
                            testTagName = "btn_media_play_pause",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.PLAY_PAUSE.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.PLAY_PAUSE] ?: VerificationStatus.UNVERIFIED,
                            icon = Icons.Rounded.PlayArrow,
                            accentPrimary = true,
                            onPressStart = { onCommandTap(RemoteCommand.PLAY_PAUSE) },
                            onPressEnd = {},
                            modifier = Modifier.weight(1.2f)
                        )
                        TactileRemoteKey(
                            label = "NEXT",
                            contentDescriptionText = "Next Track",
                            testTagName = "btn_media_next",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.NEXT.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.NEXT] ?: VerificationStatus.UNVERIFIED,
                            icon = Icons.Rounded.SkipNext,
                            onPressStart = { onCommandTap(RemoteCommand.NEXT) },
                            onPressEnd = {},
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TactileRemoteKey(
                            label = "PLAY",
                            contentDescriptionText = "Play",
                            testTagName = "btn_media_play",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.PLAY.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.PLAY] ?: VerificationStatus.UNVERIFIED,
                            icon = Icons.Rounded.PlayArrow,
                            onPressStart = { onCommandTap(RemoteCommand.PLAY) },
                            onPressEnd = {},
                            modifier = Modifier.weight(1f)
                        )
                        TactileRemoteKey(
                            label = "PAUSE",
                            contentDescriptionText = "Pause",
                            testTagName = "btn_media_pause",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.PAUSE.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.PAUSE] ?: VerificationStatus.UNVERIFIED,
                            icon = Icons.Rounded.Pause,
                            onPressStart = { onCommandTap(RemoteCommand.PAUSE) },
                            onPressEnd = {},
                            modifier = Modifier.weight(1f)
                        )
                        TactileRemoteKey(
                            label = "STOP",
                            contentDescriptionText = "Stop",
                            testTagName = "btn_media_stop",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.STOP.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.STOP] ?: VerificationStatus.UNVERIFIED,
                            icon = Icons.Rounded.Stop,
                            onPressStart = { onCommandTap(RemoteCommand.STOP) },
                            onPressEnd = {},
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Priority 6: Bluetooth HID Gamepad Navigation (Report ID 3)
            item {
                SectionCard(
                    title = "BLUETOOTH HID GAMEPAD (REPORT ID 3)",
                    subtitle = "Alternate HID Gamepad Hat Switch & Buttons A/B. Requires Full Engine descriptor mode; verify webOS 22 response in Diagnostics."
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TactileRemoteKey(
                            label = "GP UP",
                            contentDescriptionText = "Gamepad Up",
                            testTagName = "btn_gamepad_up",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.GAMEPAD_UP.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.GAMEPAD_UP] ?: VerificationStatus.UNVERIFIED,
                            icon = Icons.Rounded.KeyboardArrowUp,
                            onPressStart = { onCommandHoldStart(RemoteCommand.GAMEPAD_UP) },
                            onPressEnd = onCommandHoldEnd,
                            modifier = Modifier.weight(1f)
                        )
                        TactileRemoteKey(
                            label = "GP DOWN",
                            contentDescriptionText = "Gamepad Down",
                            testTagName = "btn_gamepad_down",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.GAMEPAD_DOWN.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.GAMEPAD_DOWN] ?: VerificationStatus.UNVERIFIED,
                            icon = Icons.Rounded.KeyboardArrowDown,
                            onPressStart = { onCommandHoldStart(RemoteCommand.GAMEPAD_DOWN) },
                            onPressEnd = onCommandHoldEnd,
                            modifier = Modifier.weight(1f)
                        )
                        TactileRemoteKey(
                            label = "GP LEFT",
                            contentDescriptionText = "Gamepad Left",
                            testTagName = "btn_gamepad_left",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.GAMEPAD_LEFT.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.GAMEPAD_LEFT] ?: VerificationStatus.UNVERIFIED,
                            icon = Icons.Rounded.KeyboardArrowLeft,
                            onPressStart = { onCommandHoldStart(RemoteCommand.GAMEPAD_LEFT) },
                            onPressEnd = onCommandHoldEnd,
                            modifier = Modifier.weight(1f)
                        )
                        TactileRemoteKey(
                            label = "GP RIGHT",
                            contentDescriptionText = "Gamepad Right",
                            testTagName = "btn_gamepad_right",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.GAMEPAD_RIGHT.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.GAMEPAD_RIGHT] ?: VerificationStatus.UNVERIFIED,
                            icon = Icons.Rounded.KeyboardArrowRight,
                            onPressStart = { onCommandHoldStart(RemoteCommand.GAMEPAD_RIGHT) },
                            onPressEnd = onCommandHoldEnd,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TactileRemoteKey(
                            label = "GP A (SELECT)",
                            contentDescriptionText = "Gamepad Button A Select",
                            testTagName = "btn_gamepad_a",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.GAMEPAD_A_OK.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.GAMEPAD_A_OK] ?: VerificationStatus.UNVERIFIED,
                            icon = Icons.Rounded.SportsEsports,
                            accentPrimary = true,
                            onPressStart = { onCommandTap(RemoteCommand.GAMEPAD_A_OK) },
                            onPressEnd = {},
                            modifier = Modifier.weight(1f)
                        )
                        TactileRemoteKey(
                            label = "GP B (BACK)",
                            contentDescriptionText = "Gamepad Button B Back",
                            testTagName = "btn_gamepad_b",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.GAMEPAD_B_BACK.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.GAMEPAD_B_BACK] ?: VerificationStatus.UNVERIFIED,
                            icon = Icons.Rounded.SportsEsports,
                            onPressStart = { onCommandTap(RemoteCommand.GAMEPAD_B_BACK) },
                            onPressEnd = {},
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Priority 5: Smart TV & System Keys
            item {
                SectionCard(
                    title = "SMART TV & SYSTEM KEYS (PRIORITY 5)",
                    subtitle = "LG webOS 22 acceptance for App List (0x01A2), Input (0x0080), Live TV (0x0089), and Settings (0x0183) varies by firmware. Verify physically in Diagnostics."
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TactileRemoteKey(
                            label = "APP LIST",
                            contentDescriptionText = "App List",
                            testTagName = "btn_key_app_list",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.APP_LIST.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.APP_LIST] ?: VerificationStatus.UNVERIFIED,
                            icon = Icons.Rounded.Apps,
                            onPressStart = { onCommandTap(RemoteCommand.APP_LIST) },
                            onPressEnd = {},
                            modifier = Modifier.weight(1f)
                        )
                        TactileRemoteKey(
                            label = "INPUT",
                            contentDescriptionText = "Input Selection",
                            testTagName = "btn_key_input",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.INPUT_SELECTION.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.INPUT_SELECTION] ?: VerificationStatus.UNVERIFIED,
                            icon = Icons.Rounded.Input,
                            onPressStart = { onCommandTap(RemoteCommand.INPUT_SELECTION) },
                            onPressEnd = {},
                            modifier = Modifier.weight(1f)
                        )
                        TactileRemoteKey(
                            label = "LIVE TV",
                            contentDescriptionText = "Live TV",
                            testTagName = "btn_key_live_tv",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.LIVE_TV.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.LIVE_TV] ?: VerificationStatus.UNVERIFIED,
                            icon = Icons.Rounded.LiveTv,
                            onPressStart = { onCommandTap(RemoteCommand.LIVE_TV) },
                            onPressEnd = {},
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TactileRemoteKey(
                            label = "SETTINGS",
                            contentDescriptionText = "Settings",
                            testTagName = "btn_key_settings",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.SETTINGS.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.SETTINGS] ?: VerificationStatus.UNVERIFIED,
                            icon = Icons.Rounded.Settings,
                            onPressStart = { onCommandTap(RemoteCommand.SETTINGS) },
                            onPressEnd = {},
                            modifier = Modifier.weight(1f)
                        )
                        TactileRemoteKey(
                            label = "MENU",
                            contentDescriptionText = "Menu",
                            testTagName = "btn_key_menu",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.MENU.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.MENU] ?: VerificationStatus.UNVERIFIED,
                            icon = Icons.Rounded.Menu,
                            onPressStart = { onCommandTap(RemoteCommand.MENU) },
                            onPressEnd = {},
                            modifier = Modifier.weight(1f)
                        )
                        TactileRemoteKey(
                            label = "ESC",
                            contentDescriptionText = "Escape",
                            testTagName = "btn_key_escape",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.ESCAPE.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.ESCAPE] ?: VerificationStatus.UNVERIFIED,
                            onPressStart = { onCommandTap(RemoteCommand.ESCAPE) },
                            onPressEnd = {},
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TactileRemoteKey(
                            label = "TAB",
                            contentDescriptionText = "Tab",
                            testTagName = "btn_key_tab",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.TAB.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.TAB] ?: VerificationStatus.UNVERIFIED,
                            icon = Icons.Rounded.KeyboardTab,
                            onPressStart = { onCommandTap(RemoteCommand.TAB) },
                            onPressEnd = {},
                            modifier = Modifier.weight(1f)
                        )
                        TactileRemoteKey(
                            label = "APP SWITCH",
                            contentDescriptionText = "App Switch",
                            testTagName = "btn_key_app_switch",
                            enabled = isConnected,
                            isUnavailableInMode = !RemoteCommand.APP_SWITCH.isAvailableInMode(uiState.descriptorMode),
                            verificationStatus = uiState.commandStatuses[RemoteCommand.APP_SWITCH] ?: VerificationStatus.UNVERIFIED,
                            icon = Icons.Rounded.Apps,
                            onPressStart = { onCommandTap(RemoteCommand.APP_SWITCH) },
                            onPressEnd = {},
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Live USB HID Keyboard Text Sender + Voice Command
            item {
                SectionCard(
                    title = "BLUETOOTH HID KEYBOARD INPUT",
                    subtitle = "Converts US-ASCII characters into real Report ID 1 USB HID Keyboard press & release sequences for LG webOS search bars."
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        label = { Text("Type text for LG TV search field") },
                        placeholder = { Text("e.g. YouTube 4K HDR") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrecisionCrimson,
                            unfocusedBorderColor = MachinedBorder,
                            focusedTextColor = TitaniumWhite,
                            unfocusedTextColor = TitaniumWhite,
                            focusedLabelColor = PrecisionCrimson,
                            unfocusedLabelColor = TitaniumSilver
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (inputText.isNotBlank() && !uiState.isTextSending) {
                                    onSendText(inputText)
                                    inputText = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hid_keyboard_text_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (inputText.isNotBlank()) {
                                    onSendText(inputText)
                                    inputText = ""
                                }
                            },
                            enabled = inputText.isNotBlank() && !uiState.isTextSending,
                            colors = ButtonDefaults.buttonColors(containerColor = PrecisionCrimson),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("hid_keyboard_send_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (uiState.isTextSending) "Sending…" else "Send to TV")
                        }

                        FilledTonalButton(
                            onClick = onVoiceCommandClick,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (uiState.voiceState.isListening) PrecisionCrimson else GraphiteMid,
                                contentColor = TitaniumWhite
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("hid_keyboard_voice_btn")
                        ) {
                            Icon(
                                imageVector = if (uiState.voiceState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = "Voice Command to HID text input",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (uiState.voiceState.isListening) "Stop" else "Voice")
                        }
                    }

                    if (uiState.voiceState.isListening) {
                        Text(
                            text = uiState.voiceState.partialTranscript.ifBlank { "Listening via microphone…" },
                            style = MaterialTheme.typography.bodySmall,
                            color = TitaniumWhite
                        )
                    } else if (!uiState.voiceState.lastError.isNullOrBlank()) {
                        Text(
                            text = uiState.voiceState.lastError,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusRed
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onSendSpace,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = GraphiteMid,
                                contentColor = TitaniumWhite
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("hid_key_space_btn")
                        ) {
                            Icon(Icons.Rounded.SpaceBar, contentDescription = "Space", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Space")
                        }
                        FilledTonalButton(
                            onClick = onSendBackspace,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = GraphiteMid,
                                contentColor = TitaniumWhite
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("hid_key_backspace_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Backspace", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Bksp")
                        }
                        FilledTonalButton(
                            onClick = { onCommandTap(RemoteCommand.OK_ENTER) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = GraphiteMid,
                                contentColor = TitaniumWhite
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("hid_key_enter_btn")
                        ) {
                            Icon(Icons.Rounded.KeyboardReturn, contentDescription = "Enter", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Enter")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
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
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = TitaniumWhite
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted
                )
            }
            content()
        }
    }
}
