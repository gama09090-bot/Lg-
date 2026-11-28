package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Input
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.TvRemoteUiState
import com.example.ssap.PointerButton
import com.example.ui.components.SectionCard
import com.example.ui.components.TactileRemoteKey
import com.example.ui.components.VerticalRockerPill
import com.example.ui.theme.GraphiteCard
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.KeyBlue
import com.example.ui.theme.KeyGreen
import com.example.ui.theme.KeyRed
import com.example.ui.theme.KeyYellow
import com.example.ui.theme.MachinedBorder
import com.example.ui.theme.MachinedBorderSubtle
import com.example.ui.theme.PrecisionCrimson
import com.example.ui.theme.PrecisionCrimsonBorder
import com.example.ui.theme.PrecisionCrimsonDim
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TitaniumSilver
import com.example.ui.theme.TitaniumWhite
import com.example.viewmodel.RemoteViewModel
import kotlin.math.roundToInt

@Composable
fun RemoteControlScreen(
    uiState: TvRemoteUiState,
    viewModel: RemoteViewModel
) {
    var showNumberAndColorDrawer by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Row 1: Power Off, Wake-on-LAN On, Input, Live TV, Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TactileRemoteKey(
                    label = "OFF",
                    icon = Icons.Filled.PowerSettingsNew,
                    contentDescription = stringResource(R.string.cd_power_off),
                    testTag = "btn_power_off",
                    accentColor = PrecisionCrimson,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.powerOffTv() }
                )
                TactileRemoteKey(
                    label = "ON WoL",
                    icon = Icons.Filled.WbSunny,
                    contentDescription = stringResource(R.string.cd_power_on_wol),
                    testTag = "btn_power_on_wol",
                    accentColor = StatusGreen,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.wakeTvViaWol() }
                )
                TactileRemoteKey(
                    label = "INPUT",
                    icon = Icons.Filled.Input,
                    contentDescription = stringResource(R.string.cd_input),
                    testTag = "btn_input",
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.openInputPickerOrSwitch() }
                )
                TactileRemoteKey(
                    label = "LIVE TV",
                    icon = Icons.Filled.LiveTv,
                    contentDescription = stringResource(R.string.cd_live_tv),
                    testTag = "btn_live_tv",
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.launchLiveTv() }
                )
                TactileRemoteKey(
                    label = "SET",
                    icon = Icons.Filled.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                    testTag = "btn_settings",
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.pressPointerButton(PointerButton.MENU) }
                )
            }

            // Centerpiece: Ergonomic Circular D-Pad with Central OK
            CircularDPad(
                onUp = { viewModel.pressPointerButton(PointerButton.UP) },
                onDown = { viewModel.pressPointerButton(PointerButton.DOWN) },
                onLeft = { viewModel.pressPointerButton(PointerButton.LEFT) },
                onRight = { viewModel.pressPointerButton(PointerButton.RIGHT) },
                onOk = { viewModel.pressPointerButton(PointerButton.ENTER) }
            )

            // Quick Navigation Row: Back, Home, Exit, Info
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TactileRemoteKey(
                    label = "BACK",
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    testTag = "btn_back",
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.pressPointerButton(PointerButton.BACK) }
                )
                TactileRemoteKey(
                    label = "HOME",
                    icon = Icons.Filled.Home,
                    contentDescription = stringResource(R.string.cd_home),
                    testTag = "btn_home",
                    accentColor = PrecisionCrimson,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.pressPointerButton(PointerButton.HOME) }
                )
                TactileRemoteKey(
                    label = "EXIT",
                    icon = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = stringResource(R.string.cd_exit),
                    testTag = "btn_exit",
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.pressPointerButton(PointerButton.EXIT) }
                )
                TactileRemoteKey(
                    label = "INFO",
                    icon = Icons.Filled.Info,
                    contentDescription = stringResource(R.string.cd_info),
                    testTag = "btn_info",
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.pressPointerButton(PointerButton.INFO) }
                )
            }

            // Dual Vertical Rockers (VOL & CH) + Center Utility Stack
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                VerticalRockerPill(
                    title = "VOL",
                    topTag = "btn_vol_up",
                    bottomTag = "btn_vol_down",
                    topContentDescription = stringResource(R.string.cd_volume_up),
                    bottomContentDescription = stringResource(R.string.cd_volume_down),
                    onIncrement = { viewModel.volumeUp() },
                    onDecrement = { viewModel.volumeDown() }
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TactileRemoteKey(
                        label = if (uiState.volumeState.muted) "MUTED" else "MUTE",
                        icon = Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = stringResource(R.string.cd_mute),
                        testTag = "btn_mute",
                        active = uiState.volumeState.muted,
                        height = 54.dp,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { viewModel.toggleMute() }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TactileRemoteKey(
                            label = "LIST",
                            icon = Icons.AutoMirrored.Filled.List,
                            contentDescription = stringResource(R.string.cd_list),
                            testTag = "btn_list",
                            height = 54.dp,
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.pressPointerButton(PointerButton.LIST) }
                        )
                        TactileRemoteKey(
                            label = "STOP",
                            icon = Icons.Filled.Stop,
                            contentDescription = stringResource(R.string.cd_stop),
                            testTag = "btn_stop",
                            height = 54.dp,
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.mediaStop() }
                        )
                    }
                }

                VerticalRockerPill(
                    title = "CH",
                    topTag = "btn_ch_up",
                    bottomTag = "btn_ch_down",
                    topContentDescription = stringResource(R.string.cd_channel_up),
                    bottomContentDescription = stringResource(R.string.cd_channel_down),
                    onIncrement = { viewModel.channelUp() },
                    onDecrement = { viewModel.channelDown() }
                )
            }

            // Live Volume Slider Card (ssap://audio/setVolume + getVolume sync)
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = PrecisionCrimson,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "TV VOLUME",
                            style = MaterialTheme.typography.labelLarge,
                            color = TitaniumWhite
                        )
                    }
                    Text(
                        text = if (uiState.volumeState.muted) {
                            "MUTED (${uiState.volumeState.volume}%)"
                        } else {
                            "${uiState.volumeState.volume}%"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (uiState.volumeState.muted) PrecisionCrimson else TitaniumSilver
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Slider(
                    value = uiState.volumeState.volume.toFloat(),
                    onValueChange = { viewModel.setVolume(it.roundToInt()) },
                    valueRange = 0f..100f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("slider_tv_volume"),
                    colors = SliderDefaults.colors(
                        thumbColor = PrecisionCrimson,
                        activeTrackColor = PrecisionCrimson,
                        inactiveTrackColor = GraphiteElevated
                    )
                )
            }

            // Media Transport Bar: Rewind, Play, Pause, Fast Forward
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TactileRemoteKey(
                    label = "REW",
                    icon = Icons.Filled.FastRewind,
                    contentDescription = stringResource(R.string.cd_rewind),
                    testTag = "btn_rewind",
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.mediaRewind() }
                )
                TactileRemoteKey(
                    label = "PLAY",
                    icon = Icons.Filled.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play),
                    testTag = "btn_play",
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.mediaPlay() }
                )
                TactileRemoteKey(
                    label = "PAUSE",
                    icon = Icons.Filled.Pause,
                    contentDescription = stringResource(R.string.cd_pause),
                    testTag = "btn_pause",
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.mediaPause() }
                )
                TactileRemoteKey(
                    label = "FWD",
                    icon = Icons.Filled.FastForward,
                    contentDescription = stringResource(R.string.cd_fast_forward),
                    testTag = "btn_fast_forward",
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.mediaFastForward() }
                )
            }

            // Expandable Number Pad (0-9) + Color Keys (R/G/Y/B)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = GraphiteCard,
                border = BorderStroke(1.dp, MachinedBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("btn_toggle_numpad")
                            .clickable { showNumberAndColorDrawer = !showNumberAndColorDrawer }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Dialpad,
                                contentDescription = null,
                                tint = TitaniumSilver,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "NUMBER PAD (0–9) & COLOR KEYS",
                                style = MaterialTheme.typography.labelLarge,
                                color = TitaniumWhite
                            )
                        }
                        Icon(
                            imageVector = if (showNumberAndColorDrawer) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = SlateMuted
                        )
                    }

                    AnimatedVisibility(
                        visible = showNumberAndColorDrawer,
                        enter = expandVertically(),
                        exit = shrinkVertically()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Color Keys (Red, Green, Yellow, Blue)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ColorKeyPill("RED", KeyRed, "btn_color_red", Modifier.weight(1f)) {
                                    viewModel.pressPointerButton(PointerButton.RED)
                                }
                                ColorKeyPill("GREEN", KeyGreen, "btn_color_green", Modifier.weight(1f)) {
                                    viewModel.pressPointerButton(PointerButton.GREEN)
                                }
                                ColorKeyPill("YELLOW", KeyYellow, "btn_color_yellow", Modifier.weight(1f)) {
                                    viewModel.pressPointerButton(PointerButton.YELLOW)
                                }
                                ColorKeyPill("BLUE", KeyBlue, "btn_color_blue", Modifier.weight(1f)) {
                                    viewModel.pressPointerButton(PointerButton.BLUE)
                                }
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            // Digits 1-9 + Dash / 0 / Guide
                            val digitRows = listOf(
                                listOf(PointerButton.NUM_1, PointerButton.NUM_2, PointerButton.NUM_3),
                                listOf(PointerButton.NUM_4, PointerButton.NUM_5, PointerButton.NUM_6),
                                listOf(PointerButton.NUM_7, PointerButton.NUM_8, PointerButton.NUM_9)
                            )
                            digitRows.forEach { rowButtons ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowButtons.forEach { btn ->
                                        TactileRemoteKey(
                                            label = btn.wireName,
                                            testTag = "btn_num_${btn.wireName}",
                                            height = 48.dp,
                                            modifier = Modifier.weight(1f),
                                            onClick = { viewModel.pressPointerButton(btn) }
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TactileRemoteKey(
                                    label = "DASH -",
                                    testTag = "btn_dash",
                                    height = 48.dp,
                                    modifier = Modifier.weight(1f),
                                    onClick = { viewModel.pressPointerButton(PointerButton.DASH) }
                                )
                                TactileRemoteKey(
                                    label = "0",
                                    testTag = "btn_num_0",
                                    height = 48.dp,
                                    modifier = Modifier.weight(1f),
                                    onClick = { viewModel.pressPointerButton(PointerButton.NUM_0) }
                                )
                                TactileRemoteKey(
                                    label = "BACK",
                                    testTag = "btn_num_back",
                                    height = 48.dp,
                                    modifier = Modifier.weight(1f),
                                    onClick = { viewModel.pressPointerButton(PointerButton.BACK) }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun CircularDPad(
    onUp: () -> Unit,
    onDown: () -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onOk: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val outerSize = 220.dp

    Box(
        modifier = Modifier
            .size(outerSize)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(GraphiteElevated, GraphiteCard)
                )
            )
            .border(1.5.dp, MachinedBorder, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        // UP
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp)
                .size(64.dp)
                .clip(CircleShape)
                .testTag("btn_dpad_up")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = PrecisionCrimson),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onUp()
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowUp,
                contentDescription = stringResource(R.string.cd_nav_up),
                tint = TitaniumWhite,
                modifier = Modifier.size(32.dp)
            )
        }

        // DOWN
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
                .size(64.dp)
                .clip(CircleShape)
                .testTag("btn_dpad_down")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = PrecisionCrimson),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDown()
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = stringResource(R.string.cd_nav_down),
                tint = TitaniumWhite,
                modifier = Modifier.size(32.dp)
            )
        }

        // LEFT
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 8.dp)
                .size(64.dp)
                .clip(CircleShape)
                .testTag("btn_dpad_left")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = PrecisionCrimson),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onLeft()
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.cd_nav_left),
                tint = TitaniumWhite,
                modifier = Modifier.size(32.dp)
            )
        }

        // RIGHT
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp)
                .size(64.dp)
                .clip(CircleShape)
                .testTag("btn_dpad_right")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = PrecisionCrimson),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRight()
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.cd_nav_right),
                tint = TitaniumWhite,
                modifier = Modifier.size(32.dp)
            )
        }

        // Central OK Button
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(PrecisionCrimsonDim, GraphiteSurface)
                    )
                )
                .border(2.dp, PrecisionCrimsonBorder, CircleShape)
                .testTag("btn_dpad_ok")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = PrecisionCrimson),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onOk()
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "OK",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = TitaniumWhite
            )
        }
    }
}

@Composable
private fun ColorKeyPill(
    label: String,
    dotColor: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = GraphiteSurface,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.45f)),
        modifier = modifier
            .height(48.dp)
            .testTag(testTag)
            .clip(RoundedCornerShape(12.dp))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label.take(3),
                style = MaterialTheme.typography.labelSmall,
                color = TitaniumWhite
            )
        }
    }
}
