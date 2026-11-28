package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.HidConnectionState
import com.example.model.RemoteCommand
import com.example.model.RemoteUiState
import com.example.model.VerificationStatus
import com.example.model.VoiceCaptureUiState
import com.example.ui.components.CompatibilityWarningCard
import com.example.ui.components.RemoteConnectionHeader
import com.example.ui.components.TactileRemoteKey
import com.example.ui.components.statusColorForVerification
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteHigh
import com.example.ui.theme.GraphiteLow
import com.example.ui.theme.GraphiteMid
import com.example.ui.theme.MachinedBorder
import com.example.ui.theme.MachinedBorderSubtle
import com.example.ui.theme.PrecisionCrimson
import com.example.ui.theme.PrecisionCrimsonBorder
import com.example.ui.theme.PrecisionCrimsonBright
import com.example.ui.theme.PrecisionCrimsonDim
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedBorder
import com.example.ui.theme.StatusYellow
import com.example.ui.theme.TitaniumSilver
import com.example.ui.theme.TitaniumWhite

@Composable
fun RemoteScreen(
    uiState: RemoteUiState,
    onCommandTap: (RemoteCommand) -> Unit,
    onCommandHoldStart: (RemoteCommand) -> Unit,
    onCommandHoldEnd: () -> Unit,
    onVoiceCommandClick: () -> Unit,
    onResendVoiceTranscript: (String) -> Unit,
    onOpenPairing: () -> Unit,
    onRequestPermissions: () -> Unit,
    onReconnectLastTv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isConnected = uiState.connectionState == HidConnectionState.CONNECTED
    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // TOP: Header + Real Connection Indicator + TV Device Name
            RemoteConnectionHeader(
                uiState = uiState,
                onOpenPairing = onOpenPairing
            )

            // Real hardware or permission alerts (never hidden)
            if (!uiState.capabilities.hasRequiredPermissions) {
                Button(
                    onClick = onRequestPermissions,
                    colors = ButtonDefaults.buttonColors(containerColor = PrecisionCrimson),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("grant_bt_permissions_button")
                ) {
                    Text(
                        text = "Grant Bluetooth Permissions",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            } else if (uiState.capabilities.compatibilityWarning != null) {
                CompatibilityWarningCard(message = uiState.capabilities.compatibilityWarning)
            } else if (!isConnected && !uiState.lastKnownTvAddress.isNullOrBlank()) {
                Surface(
                    onClick = onReconnectLastTv,
                    shape = RoundedCornerShape(14.dp),
                    color = GraphiteLow,
                    border = BorderStroke(1.dp, PrecisionCrimsonBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_reconnect_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Reconnect to ${uiState.lastKnownTvName ?: "LG TV"}",
                                style = MaterialTheme.typography.titleSmall,
                                color = TitaniumWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Tap to initiate Bluetooth HID connection",
                                style = MaterialTheme.typography.bodySmall,
                                color = TitaniumSilver
                            )
                        }
                        Text(
                            text = "CONNECT",
                            style = MaterialTheme.typography.labelLarge,
                            color = PrecisionCrimsonBright
                        )
                    }
                }
            }

            // Live Command Telemetry Strip (Explicitly separates Transmitted vs TV Verified vs Failed)
            LiveCommandTelemetryBar(uiState = uiState)

            // TOP HARDWARE DECK: Signature Circular Power Button (0x0030) + Input / Live TV / Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularPowerButton(
                    enabled = isConnected,
                    isUnavailableInMode = !RemoteCommand.POWER.isAvailableInMode(uiState.descriptorMode),
                    verificationStatus = uiState.commandStatuses[RemoteCommand.POWER] ?: VerificationStatus.UNVERIFIED,
                    onTap = { onCommandTap(RemoteCommand.POWER) }
                )

                TactileRemoteKey(
                    label = "INPUT",
                    contentDescriptionText = "Input Selection (HID 0x0080)",
                    testTagName = "btn_input",
                    enabled = isConnected,
                    isUnavailableInMode = !RemoteCommand.INPUT_SELECTION.isAvailableInMode(uiState.descriptorMode),
                    verificationStatus = uiState.commandStatuses[RemoteCommand.INPUT_SELECTION] ?: VerificationStatus.UNVERIFIED,
                    icon = Icons.Rounded.Input,
                    minHeight = 58.dp,
                    onPressStart = { onCommandTap(RemoteCommand.INPUT_SELECTION) },
                    onPressEnd = {},
                    modifier = Modifier.weight(1f)
                )
                TactileRemoteKey(
                    label = "LIVE TV",
                    contentDescriptionText = "Live TV (HID 0x0089)",
                    testTagName = "btn_live_tv",
                    enabled = isConnected,
                    isUnavailableInMode = !RemoteCommand.LIVE_TV.isAvailableInMode(uiState.descriptorMode),
                    verificationStatus = uiState.commandStatuses[RemoteCommand.LIVE_TV] ?: VerificationStatus.UNVERIFIED,
                    icon = Icons.Rounded.LiveTv,
                    minHeight = 58.dp,
                    onPressStart = { onCommandTap(RemoteCommand.LIVE_TV) },
                    onPressEnd = {},
                    modifier = Modifier.weight(1f)
                )
                TactileRemoteKey(
                    label = "SETTINGS",
                    contentDescriptionText = "Settings (HID 0x0183)",
                    testTagName = "btn_settings",
                    enabled = isConnected,
                    isUnavailableInMode = !RemoteCommand.SETTINGS.isAvailableInMode(uiState.descriptorMode),
                    verificationStatus = uiState.commandStatuses[RemoteCommand.SETTINGS] ?: VerificationStatus.UNVERIFIED,
                    icon = Icons.Rounded.Settings,
                    minHeight = 58.dp,
                    onPressStart = { onCommandTap(RemoteCommand.SETTINGS) },
                    onPressEnd = {},
                    modifier = Modifier.weight(1f)
                )
            }

            // CENTER: Large Circular Precision Navigation Pad (UP / DOWN / LEFT / RIGHT + Central OK)
            CircularNavigationPad(
                isConnected = isConnected,
                uiState = uiState,
                onDirectionHoldStart = onCommandHoldStart,
                onDirectionHoldEnd = onCommandHoldEnd,
                onOkTap = { onCommandTap(RemoteCommand.OK_ENTER) }
            )

            // NAVIGATION ACTION STRIP: Back, Home, App List
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TactileRemoteKey(
                    label = "BACK",
                    contentDescriptionText = "Back (HID 0x0224)",
                    testTagName = "btn_back",
                    enabled = isConnected,
                    isUnavailableInMode = !RemoteCommand.BACK.isAvailableInMode(uiState.descriptorMode),
                    verificationStatus = uiState.commandStatuses[RemoteCommand.BACK] ?: VerificationStatus.UNVERIFIED,
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    onPressStart = { onCommandTap(RemoteCommand.BACK) },
                    onPressEnd = {},
                    modifier = Modifier.weight(1f)
                )
                TactileRemoteKey(
                    label = "HOME",
                    contentDescriptionText = "Home (HID 0x0223)",
                    testTagName = "btn_home",
                    enabled = isConnected,
                    isUnavailableInMode = !RemoteCommand.HOME.isAvailableInMode(uiState.descriptorMode),
                    verificationStatus = uiState.commandStatuses[RemoteCommand.HOME] ?: VerificationStatus.UNVERIFIED,
                    icon = Icons.Rounded.Home,
                    accentPrimary = true,
                    onPressStart = { onCommandTap(RemoteCommand.HOME) },
                    onPressEnd = {},
                    modifier = Modifier.weight(1f)
                )
                TactileRemoteKey(
                    label = "APP LIST",
                    contentDescriptionText = "App List (HID 0x01A2)",
                    testTagName = "btn_app_list",
                    enabled = isConnected,
                    isUnavailableInMode = !RemoteCommand.APP_LIST.isAvailableInMode(uiState.descriptorMode),
                    verificationStatus = uiState.commandStatuses[RemoteCommand.APP_LIST] ?: VerificationStatus.UNVERIFIED,
                    icon = Icons.Rounded.Apps,
                    onPressStart = { onCommandTap(RemoteCommand.APP_LIST) },
                    onPressEnd = {},
                    modifier = Modifier.weight(1f)
                )
            }

            // HARDWARE DUAL-ROCKER DECK: Volume Rocker (0x00E9/0x00EA) | Mute + Play/Pause + Voice | Channel Rocker (0x009C/0x009D)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // LEFT VERTICAL PILL ROCKER: VOLUME
                VerticalHardwareRocker(
                    title = "VOL",
                    hidTemplateTag = "0xE9 / 0xEA",
                    topIcon = Icons.Rounded.Add,
                    bottomIcon = Icons.Rounded.Remove,
                    topContentDescription = "Volume Up (HID 0x00E9)",
                    bottomContentDescription = "Volume Down (HID 0x00EA)",
                    topTestTag = "btn_volume_up",
                    bottomTestTag = "btn_volume_down",
                    enabled = isConnected,
                    topUnavailable = !RemoteCommand.VOLUME_UP.isAvailableInMode(uiState.descriptorMode),
                    bottomUnavailable = !RemoteCommand.VOLUME_DOWN.isAvailableInMode(uiState.descriptorMode),
                    topStatus = uiState.commandStatuses[RemoteCommand.VOLUME_UP] ?: VerificationStatus.UNVERIFIED,
                    bottomStatus = uiState.commandStatuses[RemoteCommand.VOLUME_DOWN] ?: VerificationStatus.UNVERIFIED,
                    onTopHoldStart = { onCommandHoldStart(RemoteCommand.VOLUME_UP) },
                    onTopHoldEnd = onCommandHoldEnd,
                    onBottomHoldStart = { onCommandHoldStart(RemoteCommand.VOLUME_DOWN) },
                    onBottomHoldEnd = onCommandHoldEnd,
                    modifier = Modifier.weight(1f)
                )

                // CENTER STACK: MUTE, PLAY/PAUSE, VOICE COMMAND
                Column(
                    modifier = Modifier.weight(1.1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TactileRemoteKey(
                        label = "MUTE",
                        contentDescriptionText = "Mute Audio (HID 0x00E2)",
                        testTagName = "btn_mute",
                        enabled = isConnected,
                        isUnavailableInMode = !RemoteCommand.MUTE.isAvailableInMode(uiState.descriptorMode),
                        verificationStatus = uiState.commandStatuses[RemoteCommand.MUTE] ?: VerificationStatus.UNVERIFIED,
                        icon = Icons.AutoMirrored.Rounded.VolumeOff,
                        minHeight = 60.dp,
                        onPressStart = { onCommandTap(RemoteCommand.MUTE) },
                        onPressEnd = {},
                        modifier = Modifier.fillMaxWidth()
                    )
                    TactileRemoteKey(
                        label = "PLAY / PAUSE",
                        contentDescriptionText = "Play or Pause (HID 0x00CD)",
                        testTagName = "btn_play_pause_main",
                        enabled = isConnected,
                        isUnavailableInMode = !RemoteCommand.PLAY_PAUSE.isAvailableInMode(uiState.descriptorMode),
                        verificationStatus = uiState.commandStatuses[RemoteCommand.PLAY_PAUSE] ?: VerificationStatus.UNVERIFIED,
                        icon = Icons.Rounded.PlayArrow,
                        minHeight = 60.dp,
                        onPressStart = { onCommandTap(RemoteCommand.PLAY_PAUSE) },
                        onPressEnd = {},
                        modifier = Modifier.fillMaxWidth()
                    )
                    VoiceCommandActionButton(
                        isListening = uiState.voiceState.isListening,
                        isSending = uiState.isTextSending,
                        onClick = onVoiceCommandClick,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // RIGHT VERTICAL PILL ROCKER: CHANNEL
                VerticalHardwareRocker(
                    title = "CH",
                    hidTemplateTag = "0x9C / 0x9D",
                    topIcon = Icons.Rounded.KeyboardArrowUp,
                    bottomIcon = Icons.Rounded.KeyboardArrowDown,
                    topContentDescription = "Channel Up (HID 0x009C)",
                    bottomContentDescription = "Channel Down (HID 0x009D)",
                    topTestTag = "btn_channel_up",
                    bottomTestTag = "btn_channel_down",
                    enabled = isConnected,
                    topUnavailable = !RemoteCommand.CHANNEL_UP.isAvailableInMode(uiState.descriptorMode),
                    bottomUnavailable = !RemoteCommand.CHANNEL_DOWN.isAvailableInMode(uiState.descriptorMode),
                    topStatus = uiState.commandStatuses[RemoteCommand.CHANNEL_UP] ?: VerificationStatus.UNVERIFIED,
                    bottomStatus = uiState.commandStatuses[RemoteCommand.CHANNEL_DOWN] ?: VerificationStatus.UNVERIFIED,
                    onTopHoldStart = { onCommandHoldStart(RemoteCommand.CHANNEL_UP) },
                    onTopHoldEnd = onCommandHoldEnd,
                    onBottomHoldStart = { onCommandHoldStart(RemoteCommand.CHANNEL_DOWN) },
                    onBottomHoldEnd = onCommandHoldEnd,
                    modifier = Modifier.weight(1f)
                )
            }

            // Live Voice Capture Status & Transcript Bar
            val voice = uiState.voiceState
            AnimatedVisibility(
                visible = voice.isListening || !voice.lastTranscript.isNullOrBlank() || !voice.lastError.isNullOrBlank()
            ) {
                VoiceCaptureFeedbackCard(
                    voiceState = voice,
                    isConnected = isConnected,
                    onResend = onResendVoiceTranscript
                )
            }

            Text(
                text = "Foreground Bluetooth HID • ${uiState.descriptorMode.displayName}",
                style = MaterialTheme.typography.labelSmall,
                color = SlateMuted,
                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
            )
        }
    }
}

@Composable
private fun CircularPowerButton(
    enabled: Boolean,
    isUnavailableInMode: Boolean,
    verificationStatus: VerificationStatus,
    onTap: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "powerScale"
    )
    val dotColor = statusColorForVerification(verificationStatus)

    Box(
        modifier = Modifier
            .size(58.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(
                if (isUnavailableInMode) {
                    Brush.radialGradient(listOf(GraphiteMid, GraphiteLow))
                } else if (pressed) {
                    Brush.radialGradient(listOf(PrecisionCrimsonBright, PrecisionCrimson))
                } else {
                    Brush.radialGradient(listOf(PrecisionCrimson, PrecisionCrimsonDim))
                }
            )
            .border(
                width = 1.5.dp,
                color = when {
                    isUnavailableInMode -> StatusRedBorder.copy(alpha = 0.5f)
                    enabled -> PrecisionCrimsonBright
                    else -> PrecisionCrimsonBorder
                },
                shape = CircleShape
            )
            .testTag("btn_power")
            .semantics {
                contentDescription = "Power (HID 0x0030)"
                role = Role.Button
            }
            .pointerInput(enabled, isUnavailableInMode) {
                if (!isUnavailableInMode) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        pressed = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onTap()
                        waitForUpOrCancellation()
                        pressed = false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.PowerSettingsNew,
            contentDescription = null,
            tint = if (isUnavailableInMode) SlateMuted else TitaniumWhite,
            modifier = Modifier.size(26.dp)
        )
        if (verificationStatus != VerificationStatus.UNVERIFIED || isUnavailableInMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(if (isUnavailableInMode) StatusRed else dotColor)
            )
        }
    }
}

@Composable
private fun VerticalHardwareRocker(
    title: String,
    hidTemplateTag: String,
    topIcon: ImageVector,
    bottomIcon: ImageVector,
    topContentDescription: String,
    bottomContentDescription: String,
    topTestTag: String,
    bottomTestTag: String,
    enabled: Boolean,
    topUnavailable: Boolean,
    bottomUnavailable: Boolean,
    topStatus: VerificationStatus,
    bottomStatus: VerificationStatus,
    onTopHoldStart: () -> Unit,
    onTopHoldEnd: () -> Unit,
    onBottomHoldStart: () -> Unit,
    onBottomHoldEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = GraphiteLow,
        border = BorderStroke(1.2.dp, MachinedBorder),
        modifier = modifier.height(200.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Rocker Half (+ / Up)
            RockerHalfZone(
                icon = topIcon,
                contentDescriptionText = topContentDescription,
                testTagName = topTestTag,
                enabled = enabled,
                isUnavailable = topUnavailable,
                verificationStatus = topStatus,
                onPressStart = onTopHoldStart,
                onPressEnd = onTopHoldEnd,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            // Center Engraved Hardware Label + HID Template Tag
            HorizontalDivider(thickness = 1.dp, color = MachinedBorderSubtle)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GraphiteLow)
                    .padding(vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = TitaniumSilver
                )
                Text(
                    text = hidTemplateTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HorizontalDivider(thickness = 1.dp, color = MachinedBorderSubtle)

            // Bottom Rocker Half (- / Down)
            RockerHalfZone(
                icon = bottomIcon,
                contentDescriptionText = bottomContentDescription,
                testTagName = bottomTestTag,
                enabled = enabled,
                isUnavailable = bottomUnavailable,
                verificationStatus = bottomStatus,
                onPressStart = onBottomHoldStart,
                onPressEnd = onBottomHoldEnd,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}

@Composable
private fun RockerHalfZone(
    icon: ImageVector,
    contentDescriptionText: String,
    testTagName: String,
    enabled: Boolean,
    isUnavailable: Boolean,
    verificationStatus: VerificationStatus,
    onPressStart: () -> Unit,
    onPressEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            if (pressed) {
                pressed = false
                onPressEnd()
            }
        }
    }

    val bgColor by animateColorAsState(
        targetValue = when {
            isUnavailable -> GraphiteLow
            pressed -> GraphiteElevated
            else -> GraphiteMid
        },
        label = "rockerHalfBg"
    )

    val dotColor = statusColorForVerification(verificationStatus)

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 56.dp)
            .background(bgColor)
            .testTag(testTagName)
            .semantics {
                contentDescription = contentDescriptionText
                role = Role.Button
            }
            .pointerInput(enabled, isUnavailable) {
                if (!isUnavailable) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        pressed = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPressStart()
                        waitForUpOrCancellation()
                        pressed = false
                        onPressEnd()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = when {
                isUnavailable -> SlateMuted
                pressed -> PrecisionCrimsonBright
                enabled -> TitaniumWhite
                else -> TitaniumSilver.copy(alpha = 0.65f)
            },
            modifier = Modifier.size(28.dp)
        )
        if (verificationStatus != VerificationStatus.UNVERIFIED || isUnavailable) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 10.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (isUnavailable) StatusRed else dotColor)
            )
        }
    }
}

@Composable
private fun VoiceCommandActionButton(
    isListening: Boolean,
    isSending: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        shape = RoundedCornerShape(16.dp),
        color = if (isListening) PrecisionCrimson else PrecisionCrimsonDim,
        border = BorderStroke(
            width = 1.5.dp,
            color = if (isListening) PrecisionCrimsonBright else PrecisionCrimsonBorder
        ),
        modifier = modifier
            .height(60.dp)
            .testTag("btn_voice_command")
            .semantics {
                contentDescription = if (isListening) {
                    "Stop Voice Command listening"
                } else {
                    "Voice Command to HID text input"
                }
                role = Role.Button
            }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                contentDescription = null,
                tint = TitaniumWhite,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = when {
                    isListening -> "STOP MIC"
                    isSending -> "TYPING…"
                    else -> "VOICE CMD"
                },
                style = MaterialTheme.typography.labelLarge,
                color = TitaniumWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VoiceCaptureFeedbackCard(
    voiceState: VoiceCaptureUiState,
    isConnected: Boolean,
    onResend: (String) -> Unit
) {
    val borderColor = when {
        voiceState.isListening -> PrecisionCrimson
        !voiceState.lastError.isNullOrBlank() -> StatusRed
        else -> MachinedBorderSubtle
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = GraphiteLow,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_capture_feedback_card")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        voiceState.isListening -> if (voiceState.usingOnDeviceEngine) {
                            "MIC ACTIVE (ON-DEVICE OFFLINE)"
                        } else {
                            "MIC ACTIVE (PREFER OFFLINE)"
                        }
                        !voiceState.lastError.isNullOrBlank() -> "VOICE CAPTURE STATUS"
                        else -> "VOICE → HID KEYBOARD READY"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (voiceState.isListening) PrecisionCrimsonBright else TitaniumSilver
                )
                if (!voiceState.isListening && !voiceState.lastTranscript.isNullOrBlank() && isConnected) {
                    Surface(
                        onClick = { onResend(voiceState.lastTranscript) },
                        shape = RoundedCornerShape(8.dp),
                        color = GraphiteMid,
                        modifier = Modifier.testTag("btn_voice_resend")
                    ) {
                        Text(
                            text = "RE-SEND",
                            style = MaterialTheme.typography.labelSmall,
                            color = TitaniumWhite,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (voiceState.isListening) {
                LinearProgressIndicator(
                    progress = { (voiceState.rmsDb / 10f).coerceIn(0.08f, 1f) },
                    color = PrecisionCrimson,
                    trackColor = GraphiteMid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                )
                Text(
                    text = voiceState.partialTranscript.ifBlank { "Speak now to type into the focused webOS text field…" },
                    style = MaterialTheme.typography.bodySmall,
                    color = TitaniumWhite
                )
            } else if (!voiceState.lastError.isNullOrBlank()) {
                Text(
                    text = voiceState.lastError,
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusRed
                )
            } else if (!voiceState.lastTranscript.isNullOrBlank()) {
                Text(
                    text = "Captured: \"${voiceState.lastTranscript}\"" + if (!isConnected) {
                        " (Connect to LG TV to transmit HID reports)"
                    } else {
                        " (Sent as Report ID 1 keystrokes)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isConnected) StatusYellow else TitaniumSilver
                )
            }
        }
    }
}

@Composable
private fun LiveCommandTelemetryBar(uiState: RemoteUiState) {
    val last = uiState.lastTransmission
    val ledColor = when (last?.status) {
        VerificationStatus.VERIFIED_WORKING -> StatusGreen
        VerificationStatus.TRANSMITTED -> StatusYellow
        VerificationStatus.UNSUPPORTED_OR_FAILED -> StatusRed
        else -> SlateMuted
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = GraphiteLow,
        border = BorderStroke(1.dp, MachinedBorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_telemetry_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(ledColor)
                )
                Column {
                    Text(
                        text = if (last != null) {
                            "${last.commandName} • ${last.status.badgeLabel}"
                        } else {
                            "HID TELEMETRY READY"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (last != null) ledColor else TitaniumSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = last?.detail
                            ?: "Press any button when connected. Yellow = transmitted; verify on TV in Diagnostics for Green.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (last != null && last.reportId != null) {
                Text(
                    text = "ID:${last.reportId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TitaniumSilver,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun CircularNavigationPad(
    isConnected: Boolean,
    uiState: RemoteUiState,
    onDirectionHoldStart: (RemoteCommand) -> Unit,
    onDirectionHoldEnd: () -> Unit,
    onOkTap: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(258.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(GraphiteHigh, GraphiteLow)
                )
            )
            .border(1.5.dp, MachinedBorder, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        // Inner machined bezel ring
        Box(
            modifier = Modifier
                .size(242.dp)
                .clip(CircleShape)
                .border(1.dp, MachinedBorderSubtle, CircleShape)
        )

        // UP
        DPadDirectionZone(
            icon = Icons.Rounded.KeyboardArrowUp,
            contentDescriptionText = "Navigate Up",
            testTagName = "dpad_up",
            enabled = isConnected,
            verificationStatus = uiState.commandStatuses[RemoteCommand.UP] ?: VerificationStatus.UNVERIFIED,
            onPressStart = { onDirectionHoldStart(RemoteCommand.UP) },
            onPressEnd = onDirectionHoldEnd,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
        )

        // DOWN
        DPadDirectionZone(
            icon = Icons.Rounded.KeyboardArrowDown,
            contentDescriptionText = "Navigate Down",
            testTagName = "dpad_down",
            enabled = isConnected,
            verificationStatus = uiState.commandStatuses[RemoteCommand.DOWN] ?: VerificationStatus.UNVERIFIED,
            onPressStart = { onDirectionHoldStart(RemoteCommand.DOWN) },
            onPressEnd = onDirectionHoldEnd,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        )

        // LEFT
        DPadDirectionZone(
            icon = Icons.Rounded.KeyboardArrowLeft,
            contentDescriptionText = "Navigate Left",
            testTagName = "dpad_left",
            enabled = isConnected,
            verificationStatus = uiState.commandStatuses[RemoteCommand.LEFT] ?: VerificationStatus.UNVERIFIED,
            onPressStart = { onDirectionHoldStart(RemoteCommand.LEFT) },
            onPressEnd = onDirectionHoldEnd,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 12.dp)
        )

        // RIGHT
        DPadDirectionZone(
            icon = Icons.Rounded.KeyboardArrowRight,
            contentDescriptionText = "Navigate Right",
            testTagName = "dpad_right",
            enabled = isConnected,
            verificationStatus = uiState.commandStatuses[RemoteCommand.RIGHT] ?: VerificationStatus.UNVERIFIED,
            onPressStart = { onDirectionHoldStart(RemoteCommand.RIGHT) },
            onPressEnd = onDirectionHoldEnd,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp)
        )

        // CENTRAL OK / ENTER HUB
        CentralOkHub(
            enabled = isConnected,
            verificationStatus = uiState.commandStatuses[RemoteCommand.OK_ENTER] ?: VerificationStatus.UNVERIFIED,
            onTap = onOkTap
        )
    }
}

@Composable
private fun DPadDirectionZone(
    icon: ImageVector,
    contentDescriptionText: String,
    testTagName: String,
    enabled: Boolean,
    verificationStatus: VerificationStatus,
    onPressStart: () -> Unit,
    onPressEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            if (pressed) {
                pressed = false
                onPressEnd()
            }
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "dpadDirScale"
    )

    Box(
        modifier = modifier
            .size(62.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(if (pressed) GraphiteElevated else GraphiteMid.copy(alpha = 0.65f))
            .border(
                width = 1.dp,
                color = if (pressed) PrecisionCrimson else MachinedBorderSubtle,
                shape = CircleShape
            )
            .testTag(testTagName)
            .semantics {
                contentDescription = contentDescriptionText
                role = Role.Button
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onPressStart()
                    waitForUpOrCancellation()
                    pressed = false
                    onPressEnd()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (pressed) PrecisionCrimsonBright else if (enabled) TitaniumWhite else TitaniumSilver.copy(alpha = 0.65f),
            modifier = Modifier.size(34.dp)
        )
        if (verificationStatus != VerificationStatus.UNVERIFIED) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 5.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(statusColorForVerification(verificationStatus))
            )
        }
    }
}

@Composable
private fun CentralOkHub(
    enabled: Boolean,
    verificationStatus: VerificationStatus,
    onTap: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "okScale"
    )

    Box(
        modifier = Modifier
            .size(94.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = if (pressed) {
                        listOf(PrecisionCrimsonBright, PrecisionCrimson)
                    } else {
                        listOf(PrecisionCrimson, PrecisionCrimsonDim)
                    }
                )
            )
            .border(2.dp, if (enabled) PrecisionCrimsonBright else PrecisionCrimsonBorder, CircleShape)
            .testTag("dpad_ok_button")
            .semantics {
                contentDescription = "OK or Enter"
                role = Role.Button
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onTap()
                    waitForUpOrCancellation()
                    pressed = false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "OK",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = TitaniumWhite
            )
            Text(
                text = "ENTER",
                style = MaterialTheme.typography.labelSmall,
                color = TitaniumWhite.copy(alpha = 0.85f)
            )
            if (verificationStatus != VerificationStatus.UNVERIFIED) {
                Spacer(modifier = Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(statusColorForVerification(verificationStatus))
                )
            }
        }
    }
}
