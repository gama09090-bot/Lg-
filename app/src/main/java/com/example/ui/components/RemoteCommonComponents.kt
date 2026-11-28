package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.DiagnosticLevel
import com.example.model.HidConnectionState
import com.example.model.HidProxyState
import com.example.model.RemoteUiState
import com.example.model.VerificationStatus
import com.example.ui.theme.GraphiteElevated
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
fun statusColorsFor(level: DiagnosticLevel): Triple<Color, Color, Color> = when (level) {
    DiagnosticLevel.GREEN -> Triple(StatusGreen, StatusGreenContainer, StatusGreenBorder)
    DiagnosticLevel.YELLOW -> Triple(StatusYellow, StatusYellowContainer, StatusYellowBorder)
    DiagnosticLevel.RED -> Triple(StatusRed, StatusRedContainer, StatusRedBorder)
}

@Composable
fun statusColorForVerification(status: VerificationStatus): Color = when (status) {
    VerificationStatus.VERIFIED_WORKING -> StatusGreen
    VerificationStatus.TRANSMITTED -> StatusYellow
    VerificationStatus.UNSUPPORTED_OR_FAILED -> StatusRed
    VerificationStatus.UNVERIFIED -> SlateMuted
}

@Composable
fun StatusLedPill(
    label: String,
    ledColor: Color,
    containerColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .border(1.dp, borderColor, CircleShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(ledColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = ledColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun RemoteConnectionHeader(
    uiState: RemoteUiState,
    onOpenPairing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (ledColor, containerColor, borderColor, statusText) = when {
        uiState.capabilities.hidProxyState == HidProxyState.UNAVAILABLE ->
            Quad(StatusRed, StatusRedContainer, StatusRedBorder, "HID UNSUPPORTED")
        !uiState.capabilities.hasRequiredPermissions ->
            Quad(StatusYellow, StatusYellowContainer, StatusYellowBorder, "PERMISSIONS")
        !uiState.capabilities.isBluetoothEnabled ->
            Quad(StatusRed, StatusRedContainer, StatusRedBorder, "BT OFF")
        uiState.connectionState == HidConnectionState.CONNECTED ->
            Quad(StatusGreen, StatusGreenContainer, StatusGreenBorder, "BT CONNECTED")
        uiState.connectionState == HidConnectionState.CONNECTING ->
            Quad(StatusYellow, StatusYellowContainer, StatusYellowBorder, "CONNECTING…")
        else ->
            Quad(StatusRed, StatusRedContainer, StatusRedBorder, "DISCONNECTED")
    }

    val btIcon = when {
        !uiState.capabilities.isBluetoothEnabled -> Icons.Rounded.BluetoothDisabled
        uiState.connectionState == HidConnectionState.CONNECTED -> Icons.Rounded.BluetoothConnected
        else -> Icons.Rounded.Bluetooth
    }

    Surface(
        onClick = onOpenPairing,
        shape = RoundedCornerShape(20.dp),
        color = GraphiteLow,
        border = BorderStroke(1.dp, MachinedBorderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("connection_header_card")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(PrecisionCrimsonDim, GraphiteHigh)
                                )
                            )
                            .border(1.dp, PrecisionCrimsonBorder, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = btIcon,
                            contentDescription = "Bluetooth status",
                            tint = if (uiState.connectionState == HidConnectionState.CONNECTED) StatusGreen else PrecisionCrimson,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "LG BLUETOOTH REMOTE PRO",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TitaniumWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = uiState.connectedDeviceName
                                ?: uiState.lastKnownTvName?.let { "Last TV: $it (Tap to connect)" }
                                ?: "LG 32LQ640BPTA • Tap to pair",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (uiState.connectionState == HidConnectionState.CONNECTED) StatusGreen else TitaniumSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusLedPill(
                    label = statusText,
                    ledColor = ledColor,
                    containerColor = containerColor,
                    borderColor = borderColor
                )
            }
        }
    }
}

@Composable
fun CompatibilityWarningCard(
    message: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = StatusRedContainer,
        border = BorderStroke(1.dp, StatusRedBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("compatibility_warning_card")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = "Hardware compatibility warning",
                tint = StatusRed,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = TitaniumWhite
            )
        }
    }
}

/**
 * Tactile hardware remote button supporting clean press/hold-repeat and guaranteed release
 * on pointer up, pointer cancel, or Composable disposal so HID keys never stick.
 */
@Composable
fun TactileRemoteKey(
    label: String,
    contentDescriptionText: String,
    testTagName: String,
    enabled: Boolean,
    isUnavailableInMode: Boolean,
    verificationStatus: VerificationStatus,
    icon: ImageVector? = null,
    accentPrimary: Boolean = false,
    minHeight: Dp = 56.dp,
    onPressStart: () -> Unit,
    onPressEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var isPressed by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            if (isPressed) {
                isPressed = false
                onPressEnd()
            }
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "keyScale"
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            isUnavailableInMode -> GraphiteLow.copy(alpha = 0.45f)
            isPressed && accentPrimary -> PrecisionCrimson
            isPressed -> GraphiteElevated
            accentPrimary -> PrecisionCrimsonDim
            else -> GraphiteMid
        },
        label = "keyContainer"
    )

    val borderColor = when {
        isUnavailableInMode -> StatusRedBorder.copy(alpha = 0.5f)
        isPressed -> PrecisionCrimson
        accentPrimary -> PrecisionCrimsonBorder
        else -> MachinedBorder
    }

    val dotColor = statusColorForVerification(verificationStatus)

    Box(
        modifier = modifier
            .scale(scale)
            .defaultMinSize(minWidth = 48.dp, minHeight = minHeight)
            .clip(RoundedCornerShape(16.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .testTag(testTagName)
            .semantics {
                contentDescription = contentDescriptionText
                role = Role.Button
            }
            .pointerInput(enabled, isUnavailableInMode) {
                if (!isUnavailableInMode) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isPressed = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPressStart()
                        waitForUpOrCancellation()
                        isPressed = false
                        onPressEnd()
                    }
                }
            }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        // Subtle semantic status dot in top-right corner
        if (verificationStatus != VerificationStatus.UNVERIFIED || isUnavailableInMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (isUnavailableInMode) StatusRed else dotColor)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = when {
                        isUnavailableInMode -> SlateMuted
                        !enabled -> TitaniumSilver.copy(alpha = 0.65f)
                        else -> TitaniumWhite
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = if (isUnavailableInMode) "$label (N/A)" else label,
                style = MaterialTheme.typography.labelLarge,
                color = when {
                    isUnavailableInMode -> SlateMuted
                    !enabled -> TitaniumSilver.copy(alpha = 0.65f)
                    else -> TitaniumWhite
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
