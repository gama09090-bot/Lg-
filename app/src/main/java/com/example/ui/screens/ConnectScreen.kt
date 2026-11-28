package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ConnectionState
import com.example.model.DiscoveredTv
import com.example.model.TvRemoteUiState
import com.example.ui.components.SectionCard
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.MachinedBorder
import com.example.ui.theme.MachinedBorderSubtle
import com.example.ui.theme.PrecisionCrimson
import com.example.ui.theme.PrecisionCrimsonBorder
import com.example.ui.theme.PrecisionCrimsonDim
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBorder
import com.example.ui.theme.StatusGreenContainer
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TitaniumSilver
import com.example.ui.theme.TitaniumWhite
import com.example.viewmodel.RemoteViewModel

@Composable
fun ConnectScreen(
    uiState: TvRemoteUiState,
    viewModel: RemoteViewModel
) {
    val haptic = LocalHapticFeedback.current
    var manualIp by rememberSaveable { mutableStateOf(uiState.savedProfile.ip) }
    var macAddress by rememberSaveable { mutableStateOf(uiState.savedProfile.macAddress) }
    var showLogs by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.savedProfile.ip) {
        if (manualIp.isBlank() && uiState.savedProfile.ip.isNotBlank()) {
            manualIp = uiState.savedProfile.ip
        }
    }
    LaunchedEffect(uiState.savedProfile.macAddress) {
        if (macAddress.isBlank() && uiState.savedProfile.macAddress.isNotBlank()) {
            macAddress = uiState.savedProfile.macAddress
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Auto-Scan (SSDP + Hotspot/LAN Subnet Scanner)
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Radar,
                            contentDescription = null,
                            tint = PrecisionCrimson,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "AUTO-DISCOVER LG TV",
                            style = MaterialTheme.typography.labelLarge,
                            color = TitaniumWhite
                        )
                    }
                    Text(
                        text = "SSDP + /24 SCAN",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Runs SSDP M-SEARCH and scans local Wi-Fi & Android Mobile Hotspot subnets on webOS ports 3001 & 3000.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted
                )

                if (uiState.activeSubnets.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.activeSubnets.take(2).forEach { subnet ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = GraphiteSurface,
                                border = BorderStroke(1.dp, MachinedBorder)
                            ) {
                                Text(
                                    text = "${if (subnet.isLikelyHotspot) "Hotspot" else subnet.interfaceName}: ${subnet.prefix24}.x",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (subnet.isLikelyHotspot) StatusGreen else TitaniumSilver,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.startDiscoveryScan()
                    },
                    enabled = !uiState.isScanning,
                    colors = ButtonDefaults.buttonColors(containerColor = PrecisionCrimson),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("btn_auto_scan_tvs")
                ) {
                    if (uiState.isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = TitaniumWhite,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.action_scanning),
                            style = MaterialTheme.typography.labelLarge
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Radar,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_scan_tvs),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                if (uiState.scanProgressText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = uiState.scanProgressText,
                        style = MaterialTheme.typography.bodySmall,
                        color = TitaniumSilver
                    )
                }

                if (uiState.discoveredTvs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.discoveredTvs.forEach { tv ->
                            DiscoveredTvCard(
                                tv = tv,
                                isCurrentConnected = uiState.connectionState == ConnectionState.CONNECTED && uiState.activeTvIp == tv.ip,
                                onConnect = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    manualIp = tv.ip
                                    viewModel.connectToDiscoveredTv(tv)
                                }
                            )
                        }
                    }
                }
            }

            // 2. Manual IP Address Connect
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Lan,
                        contentDescription = null,
                        tint = PrecisionCrimson,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "MANUAL TV IP ADDRESS",
                        style = MaterialTheme.typography.labelLarge,
                        color = TitaniumWhite
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Enter your LG 32LQ640BPTA's local IP (e.g. 192.168.43.xxx on Mobile Hotspot or 192.168.1.xxx on Wi-Fi).",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = manualIp,
                    onValueChange = { manualIp = it },
                    placeholder = { Text("192.168.43.100", color = SlateMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { viewModel.connectToTv(manualIp) }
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
                        .testTag("input_manual_tv_ip")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.connectToTv(manualIp)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrecisionCrimson),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_manual_connect")
                    ) {
                        Text(stringResource(R.string.action_connect), style = MaterialTheme.typography.labelLarge)
                    }

                    if (uiState.connectionState == ConnectionState.CONNECTED ||
                        uiState.connectionState == ConnectionState.CONNECTING ||
                        uiState.connectionState == ConnectionState.WAITING_PAIRING_PROMPT
                    ) {
                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.disconnectTv()
                            },
                            border = BorderStroke(1.dp, MachinedBorder),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("btn_disconnect")
                        ) {
                            Text(
                                text = stringResource(R.string.action_disconnect),
                                style = MaterialTheme.typography.labelLarge,
                                color = TitaniumWhite
                            )
                        }
                    }
                }
            }

            // 3. Wake-on-LAN & TV Wireless MAC Address
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.PowerSettingsNew,
                        contentDescription = null,
                        tint = StatusGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "WAKE-ON-LAN (POWER TV ON)",
                        style = MaterialTheme.typography.labelLarge,
                        color = TitaniumWhite
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.wol_tv_instruction),
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusAmber
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = macAddress,
                    onValueChange = { macAddress = it },
                    label = { Text("TV Wireless MAC Address", color = SlateMuted) },
                    placeholder = { Text("AA:BB:CC:DD:EE:FF", color = SlateMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StatusGreen,
                        unfocusedBorderColor = MachinedBorder,
                        focusedContainerColor = AmoledBlack,
                        unfocusedContainerColor = AmoledBlack,
                        focusedTextColor = TitaniumWhite,
                        unfocusedTextColor = TitaniumWhite,
                        cursorColor = StatusGreen
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_tv_mac")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.saveMacAddress(macAddress)
                        },
                        border = BorderStroke(1.dp, MachinedBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_save_mac")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Save,
                            contentDescription = null,
                            tint = TitaniumWhite,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_save_mac),
                            style = MaterialTheme.typography.labelLarge,
                            color = TitaniumWhite
                        )
                    }

                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.wakeTvViaWol(macAddress)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StatusGreenContainer,
                            contentColor = StatusGreen
                        ),
                        border = BorderStroke(1.dp, StatusGreenBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_send_wol")
                    ) {
                        Text(
                            text = stringResource(R.string.action_send_wol),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // 4. Saved Pairing Key & Forget/Re-Pair
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Key,
                            contentDescription = null,
                            tint = TitaniumSilver,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "SSAP PAIRING CREDENTIAL",
                            style = MaterialTheme.typography.labelLarge,
                            color = TitaniumWhite
                        )
                    }
                    val hasKey = uiState.savedProfile.clientKey.isNotBlank()
                    Text(
                        text = if (hasKey) "SAVED" else "NOT PAIRED",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasKey) StatusGreen else SlateMuted
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (uiState.savedProfile.clientKey.isNotBlank()) {
                        "Client key stored locally on this phone. Future sessions auto-pair silently without prompting on TV."
                    } else {
                        "First connection shows an Accept/Deny pairing prompt on your LG TV screen."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.forgetAndRePair()
                    },
                    border = BorderStroke(1.dp, PrecisionCrimsonBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = PrecisionCrimsonDim.copy(alpha = 0.45f),
                        contentColor = PrecisionCrimson
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("btn_forget_repair")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteForever,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_forget_repair),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            // 5. Step-by-Step Offline Phone Hotspot Guide
            SectionCard(borderColor = MachinedBorder) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.WifiTethering,
                        contentDescription = null,
                        tint = StatusGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "OFFLINE PHONE HOTSPOT GUIDE (DATA OFF)",
                        style = MaterialTheme.typography.labelLarge,
                        color = TitaniumWhite
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                val steps = listOf(
                    "Turn OFF Mobile Data on your Android phone (zero internet required).",
                    "Turn ON your phone's Portable Wi-Fi Hotspot (2.4 GHz recommended for LG 32LQ640BPTA).",
                    "On your LG TV, go to Settings → General → Network → Wi-Fi Connection and connect to your phone's Hotspot.",
                    "On your LG TV, enable LG Connect Apps (Settings → General → Network → LG Connect Apps → ON).",
                    "Return here and tap Auto-Scan TVs (or enter the TV IP shown in your Hotspot Connected Devices list, e.g. 192.168.43.xxx).",
                    "Click Accept on the pairing pop-up on your LG TV screen. Your client-key saves automatically for instant offline reconnects."
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    steps.forEachIndexed { index, text ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(GraphiteElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = PrecisionCrimson
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodySmall,
                                color = TitaniumSilver,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 6. Collapsible Local Connection Log
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = GraphiteSurface,
                border = BorderStroke(1.dp, MachinedBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("btn_toggle_logs")
                            .clickable { showLogs = !showLogs }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Terminal,
                                contentDescription = null,
                                tint = SlateMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "LOCAL SSAP SESSION LOG (${uiState.logs.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = TitaniumSilver
                            )
                        }
                        Icon(
                            imageVector = if (showLogs) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = SlateMuted
                        )
                    }

                    AnimatedVisibility(visible = showLogs) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (uiState.logs.isEmpty()) {
                                Text(
                                    text = "No connection events yet.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMuted
                                )
                            } else {
                                uiState.logs.forEach { entry ->
                                    Text(
                                        text = "[${entry.timestamp}] ${entry.message}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (entry.isError) StatusRed else TitaniumSilver
                                    )
                                }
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
private fun DiscoveredTvCard(
    tv: DiscoveredTv,
    isCurrentConnected: Boolean,
    onConnect: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = GraphiteSurface,
        border = BorderStroke(
            1.dp,
            if (isCurrentConnected) StatusGreenBorder else MachinedBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("discovered_tv_${tv.ip}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isCurrentConnected) StatusGreenContainer else GraphiteElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (tv.source.name == "HOTSPOT_SCAN") Icons.Filled.Router else Icons.Filled.Tv,
                        contentDescription = null,
                        tint = if (isCurrentConnected) StatusGreen else PrecisionCrimson,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tv.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = TitaniumWhite
                    )
                    val ports = buildList {
                        if (tv.supportsWss3001) add("WSS:3001")
                        if (tv.supportsWs3000) add("WS:3000")
                    }.joinToString(" / ")
                    Text(
                        text = "${tv.ip} • ${tv.source.label} • $ports",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = onConnect,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isCurrentConnected) StatusGreenContainer else PrecisionCrimson,
                    contentColor = if (isCurrentConnected) StatusGreen else TitaniumWhite
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(44.dp)
                    .testTag("btn_connect_${tv.ip}")
            ) {
                Text(
                    text = if (isCurrentConnected) "Active" else "Connect",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
