package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ConnectionState
import com.example.model.TvRemoteUiState
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.GraphiteCard
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.MachinedBorder
import com.example.ui.theme.MachinedBorderSubtle
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.PrecisionCrimson
import com.example.ui.theme.PrecisionCrimsonBorder
import com.example.ui.theme.PrecisionCrimsonDim
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBorder
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBorder
import com.example.ui.theme.StatusGreenContainer
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedBorder
import com.example.ui.theme.StatusRedContainer
import com.example.ui.theme.TitaniumSilver
import com.example.ui.theme.TitaniumWhite

@Composable
fun TopTvStatusBar(
    uiState: TvRemoteUiState,
    onStatusPillClick: () -> Unit,
    onVolumeBadgeClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val (pillBg, pillBorder, dotColor, statusText) = when (uiState.connectionState) {
        ConnectionState.CONNECTED -> Quad(
            StatusGreenContainer,
            StatusGreenBorder,
            StatusGreen,
            uiState.transportMode?.label ?: stringResource(R.string.status_connected)
        )
        ConnectionState.CONNECTING -> Quad(
            StatusAmberContainer,
            StatusAmberBorder,
            StatusAmber,
            stringResource(R.string.status_connecting)
        )
        ConnectionState.WAITING_PAIRING_PROMPT -> Quad(
            StatusAmberContainer,
            StatusAmberBorder,
            StatusAmber,
            stringResource(R.string.status_waiting_approval)
        )
        ConnectionState.DISCONNECTED, ConnectionState.ERROR -> Quad(
            StatusRedContainer,
            StatusRedBorder,
            StatusRed,
            stringResource(R.string.status_disconnected)
        )
    }

    val animatedDotColor by animateColorAsState(targetValue = dotColor, label = "status_dot")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianBase, AmoledBlack)
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PrecisionCrimsonDim)
                        .border(1.dp, PrecisionCrimsonBorder, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tv,
                        contentDescription = null,
                        tint = PrecisionCrimson,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.activeTvName.ifBlank { "LG 32LQ640BPTA" },
                        style = MaterialTheme.typography.titleMedium,
                        color = TitaniumWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val ipLabel = if (uiState.activeTvIp.isNotBlank()) {
                        val ptrLabel = if (uiState.pointerSocketConnected) " • PTR OK" else ""
                        "${uiState.activeTvIp}$ptrLabel"
                    } else {
                        "No TV IP configured"
                    }
                    Text(
                        text = ipLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Live Volume Badge
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (uiState.volumeState.muted) PrecisionCrimsonDim else GraphiteCard,
                border = BorderStroke(
                    1.dp,
                    if (uiState.volumeState.muted) PrecisionCrimsonBorder else MachinedBorder
                ),
                modifier = Modifier
                    .testTag("top_volume_badge")
                    .clip(RoundedCornerShape(20.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onVolumeBadgeClick()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (uiState.volumeState.muted) {
                            Icons.AutoMirrored.Filled.VolumeOff
                        } else {
                            Icons.AutoMirrored.Filled.VolumeUp
                        },
                        contentDescription = stringResource(R.string.cd_mute),
                        tint = if (uiState.volumeState.muted) PrecisionCrimson else TitaniumSilver,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = when {
                            uiState.volumeState.muted -> "MUTE"
                            uiState.volumeState.synced -> "${uiState.volumeState.volume}"
                            else -> "--"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (uiState.volumeState.muted) PrecisionCrimson else TitaniumWhite
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Live Connection Status Pill
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = pillBg,
                border = BorderStroke(1.dp, pillBorder),
                modifier = Modifier
                    .testTag("top_connection_status_pill")
                    .clip(RoundedCornerShape(20.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onStatusPillClick()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(animatedDotColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = animatedDotColor,
                        maxLines = 1
                    )
                }
            }
        }

        // Pairing Prompt Alert Banner
        AnimatedVisibility(
            visible = uiState.connectionState == ConnectionState.WAITING_PAIRING_PROMPT,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StatusAmberContainer,
                border = BorderStroke(1.dp, StatusAmberBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .testTag("pairing_prompt_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = StatusAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.pairing_prompt_banner),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = StatusAmber
                    )
                }
            }
        }
    }
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    borderColor: Color = MachinedBorderSubtle,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = GraphiteCard,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun TactileRemoteKey(
    label: String,
    icon: ImageVector? = null,
    contentDescription: String = label,
    testTag: String,
    modifier: Modifier = Modifier,
    height: Dp = 54.dp,
    accentColor: Color? = null,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "key_scale"
    )

    val containerBg = when {
        active -> PrecisionCrimsonDim
        accentColor != null -> accentColor.copy(alpha = 0.16f)
        else -> GraphiteSurface
    }
    val borderCol = when {
        active -> PrecisionCrimsonBorder
        accentColor != null -> accentColor.copy(alpha = 0.55f)
        else -> MachinedBorder
    }
    val contentCol = when {
        active -> PrecisionCrimson
        accentColor != null -> accentColor
        else -> TitaniumWhite
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerBg,
        border = BorderStroke(1.dp, borderCol),
        modifier = modifier
            .scale(scale)
            .height(height)
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = accentColor ?: PrecisionCrimson),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = contentCol,
                    modifier = Modifier.size(20.dp)
                )
                if (label.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                }
            }
            if (label.isNotBlank()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (icon != null) TitaniumSilver else contentCol,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun VerticalRockerPill(
    title: String,
    topTag: String,
    bottomTag: String,
    topContentDescription: String,
    bottomContentDescription: String,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = GraphiteCard,
        border = BorderStroke(1.dp, MachinedBorder),
        modifier = modifier.width(80.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .minimumInteractiveComponentSize()
                    .testTag(topTag)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = PrecisionCrimson),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onIncrement()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = topContentDescription,
                    tint = TitaniumWhite,
                    modifier = Modifier.size(24.dp)
                )
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = 10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(GraphiteElevated)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = TitaniumSilver
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .minimumInteractiveComponentSize()
                    .testTag(bottomTag)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = PrecisionCrimson),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDecrement()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Remove,
                    contentDescription = bottomContentDescription,
                    tint = TitaniumWhite,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
