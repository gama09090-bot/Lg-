package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardReturn
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.TvRemoteUiState
import com.example.ssap.PointerButton
import com.example.ui.components.SectionCard
import com.example.ui.components.TactileRemoteKey
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.GraphiteCard
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.MachinedBorder
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.PrecisionCrimson
import com.example.ui.theme.PrecisionCrimsonBorder
import com.example.ui.theme.SlateDim
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TitaniumSilver
import com.example.ui.theme.TitaniumWhite
import com.example.viewmodel.RemoteViewModel
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TouchpadKeyboardScreen(
    uiState: TvRemoteUiState,
    viewModel: RemoteViewModel
) {
    val haptic = LocalHapticFeedback.current
    var textInput by rememberSaveable { mutableStateOf("") }
    val touchpadCd = stringResource(R.string.cd_touchpad)
    val scrollCd = stringResource(R.string.cd_scroll_strip)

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
                .widthIn(max = 580.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Magic Remote Trackpad + Side Scroll Strip
            SectionCard(
                borderColor = if (uiState.pointerSocketConnected) MachinedBorder else PrecisionCrimsonBorder
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Mouse,
                            contentDescription = null,
                            tint = PrecisionCrimson,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "MAGIC REMOTE TOUCHPAD",
                            style = MaterialTheme.typography.labelLarge,
                            color = TitaniumWhite
                        )
                    }
                    Text(
                        text = if (uiState.pointerSocketConnected) "POINTER LIVE" else "POINTER OFFLINE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.pointerSocketConnected) StatusGreen else SlateMuted
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(248.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Main Trackpad Surface
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(GraphiteSurface, ObsidianBase)
                                )
                            )
                            .border(1.dp, MachinedBorder, RoundedCornerShape(18.dp))
                            .semantics { contentDescription = touchpadCd }
                            .testTag("magic_touchpad_area")
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.onTouchpadClick()
                                    }
                                )
                            }
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragEnd = { viewModel.onTouchpadDragEnd() },
                                    onDragCancel = { viewModel.onTouchpadDragEnd() }
                                ) { change, dragAmount ->
                                    change.consume()
                                    viewModel.onTouchpadDrag(dragAmount.x, dragAmount.y)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        // Subtle hardware precision dot grid
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val step = 28.dp.toPx()
                            val dotColor = SlateDim.copy(alpha = 0.45f)
                            var x = step
                            while (x < size.width) {
                                var y = step
                                while (y < size.height) {
                                    drawCircle(
                                        color = dotColor,
                                        radius = 1.4.dp.toPx(),
                                        center = Offset(x, y)
                                    )
                                    y += step
                                }
                                x += step
                            }
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.TouchApp,
                                contentDescription = null,
                                tint = SlateMuted.copy(alpha = 0.55f),
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Drag to move cursor • Tap to click",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                        }
                    }

                    // Vertical Scroll Strip
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(18.dp))
                            .background(GraphiteSurface)
                            .border(1.dp, MachinedBorder, RoundedCornerShape(18.dp))
                            .semantics { contentDescription = scrollCd }
                            .testTag("touchpad_scroll_strip")
                            .pointerInput(Unit) {
                                var accY = 0f
                                detectDragGestures(
                                    onDragEnd = { accY = 0f },
                                    onDragCancel = { accY = 0f }
                                ) { change, dragAmount ->
                                    change.consume()
                                    accY += dragAmount.y
                                    if (kotlin.math.abs(accY) >= 18f) {
                                        val scrollDelta = (-accY / 4f).toInt().coerceIn(-40, 40)
                                        if (scrollDelta != 0) {
                                            viewModel.onTouchpadScroll(scrollDelta)
                                        }
                                        accY = 0f
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SwapVert,
                                contentDescription = null,
                                tint = TitaniumSilver,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "SCR",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateMuted
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Quick Pointer Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TactileRemoteKey(
                        label = "BACK",
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        testTag = "touchpad_btn_back",
                        height = 48.dp,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.pressPointerButton(PointerButton.BACK) }
                    )
                    TactileRemoteKey(
                        label = "CLICK",
                        icon = Icons.Filled.TouchApp,
                        testTag = "touchpad_btn_click",
                        accentColor = PrecisionCrimson,
                        height = 48.dp,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.onTouchpadClick() }
                    )
                    TactileRemoteKey(
                        label = "HOME",
                        icon = Icons.Filled.Home,
                        testTag = "touchpad_btn_home",
                        height = 48.dp,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.pressPointerButton(PointerButton.HOME) }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Sensitivity Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CURSOR SENSITIVITY",
                        style = MaterialTheme.typography.labelMedium,
                        color = TitaniumSilver
                    )
                    Text(
                        text = String.format(Locale.US, "%.1fx", uiState.savedProfile.touchpadSensitivity),
                        style = MaterialTheme.typography.labelMedium,
                        color = PrecisionCrimson
                    )
                }
                Slider(
                    value = uiState.savedProfile.touchpadSensitivity,
                    onValueChange = { viewModel.setTouchpadSensitivity(it) },
                    valueRange = 0.6f..3.0f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("slider_touchpad_sensitivity"),
                    colors = SliderDefaults.colors(
                        thumbColor = PrecisionCrimson,
                        activeTrackColor = PrecisionCrimson,
                        inactiveTrackColor = GraphiteElevated
                    )
                )
            }

            // TV Keyboard (IME) Card
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Keyboard,
                        contentDescription = null,
                        tint = PrecisionCrimson,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "TV KEYBOARD (WEBOS IME)",
                        style = MaterialTheme.typography.labelLarge,
                        color = TitaniumWhite
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Focus any search box on your LG TV (YouTube, Netflix, Browser) and send text instantly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    placeholder = { Text("Type search query or URL…", color = SlateMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (textInput.isNotBlank()) {
                                viewModel.sendImeText(textInput)
                                viewModel.sendImeEnter()
                                textInput = ""
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrecisionCrimson,
                        unfocusedBorderColor = MachinedBorder,
                        focusedContainerColor = AmoledBlack,
                        unfocusedContainerColor = AmoledBlack,
                        focusedTextColor = TitaniumWhite,
                        unfocusedTextColor = TitaniumWhite,
                        cursorColor = PrecisionCrimson
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_tv_keyboard")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (textInput.isNotEmpty()) {
                                viewModel.sendImeText(textInput)
                                textInput = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrecisionCrimson),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("btn_ime_send")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_send_text), style = MaterialTheme.typography.labelLarge)
                    }

                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.sendImeBackspace(1)
                        },
                        border = BorderStroke(1.dp, MachinedBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_ime_backspace")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = stringResource(R.string.cd_backspace),
                            tint = TitaniumWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.sendImeEnter()
                        },
                        border = BorderStroke(1.dp, MachinedBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_ime_enter")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardReturn,
                            contentDescription = stringResource(R.string.cd_enter_key),
                            tint = TitaniumWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            textInput = ""
                        },
                        border = BorderStroke(1.dp, MachinedBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(0.9f)
                            .height(48.dp)
                            .testTag("btn_ime_clear")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = stringResource(R.string.action_clear),
                            tint = SlateMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "QUICK SEARCH SHORTCUTS",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMuted
                )
                Spacer(modifier = Modifier.height(6.dp))

                val shortcuts = listOf("YouTube", "Cricket Live", "4K HDR", "News Live", "Music", "Movies")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    shortcuts.forEach { query ->
                        AssistChip(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.sendImeText(query)
                                viewModel.sendImeEnter()
                            },
                            label = {
                                Text(
                                    text = query,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TitaniumWhite
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = GraphiteSurface
                            ),
                            border = BorderStroke(1.dp, MachinedBorder),
                            modifier = Modifier.testTag("chip_shortcut_${query.lowercase().replace(" ", "_")}")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
