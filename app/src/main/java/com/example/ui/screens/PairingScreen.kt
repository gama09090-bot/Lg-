package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsBluetooth
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DiscoverabilityState
import com.example.model.DiscoveredBluetoothDevice
import com.example.model.HidConnectionState
import com.example.model.HidProxyState
import com.example.model.HidRegistrationState
import com.example.model.PairedBluetoothDevice
import com.example.model.RemoteUiState
import com.example.ui.components.CompatibilityWarningCard
import com.example.ui.components.StatusLedPill
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.BluetoothBlue
import com.example.ui.theme.BluetoothBlueContainer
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
fun PairingScreen(
    uiState: RemoteUiState,
    onRequestPermissions: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onToggleDeviceScan: () -> Unit,
    onPairDiscoveredDevice: (String) -> Unit,
    onRefreshDevices: () -> Unit,
    onRegisterHidApp: () -> Unit,
    onUnregisterHidApp: () -> Unit,
    onConnectDevice: (String) -> Unit,
    onDisconnectDevice: () -> Unit,
    onReconnectLastTv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val caps = uiState.capabilities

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "BLUETOOTH HID PAIRING",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TitaniumWhite
                    )
                    Text(
                        text = "Direct Bluetooth 5.0 HID Device link to LG 32LQ640BPTA (webOS 22). No Wi-Fi or internet used.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TitaniumSilver
                    )
                }
            }

            if (caps.compatibilityWarning != null) {
                item {
                    CompatibilityWarningCard(message = caps.compatibilityWarning)
                }
            }

            if (!uiState.statusBannerMessage.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = GraphiteMid,
                        border = BorderStroke(1.dp, MachinedBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.statusBannerMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = TitaniumWhite,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Live Bluetooth Stack Status Panel
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = GraphiteLow,
                    border = BorderStroke(1.dp, MachinedBorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pairing_status_panel")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "BLUETOOTH STACK TELEMETRY",
                            style = MaterialTheme.typography.labelMedium,
                            color = SlateMuted
                        )
                        StatusKeyValueRow(
                            label = "Adapter",
                            value = when {
                                !caps.hasBluetoothAdapter -> "Unavailable"
                                caps.isBluetoothEnabled -> "Enabled"
                                else -> "Turned Off"
                            },
                            isGood = caps.hasBluetoothAdapter && caps.isBluetoothEnabled,
                            isWarn = false
                        )
                        StatusKeyValueRow(
                            label = "HID Device Profile",
                            value = caps.hidProxyState.label,
                            isGood = caps.hidProxyState == HidProxyState.AVAILABLE,
                            isWarn = caps.hidProxyState == HidProxyState.CHECKING
                        )
                        StatusKeyValueRow(
                            label = "SDP Registration",
                            value = uiState.registrationState.label,
                            isGood = uiState.registrationState == HidRegistrationState.REGISTERED,
                            isWarn = uiState.registrationState == HidRegistrationState.REGISTERING
                        )
                        StatusKeyValueRow(
                            label = "Discoverability",
                            value = uiState.discoverabilityState.label,
                            isGood = uiState.discoverabilityState == DiscoverabilityState.DISCOVERABLE,
                            isWarn = uiState.discoverabilityState == DiscoverabilityState.CONNECTABLE
                        )
                        StatusKeyValueRow(
                            label = "TV Connection",
                            value = if (uiState.connectionState == HidConnectionState.CONNECTED) {
                                "Connected • ${uiState.connectedDeviceName ?: uiState.connectedDeviceAddress}"
                            } else {
                                uiState.connectionState.label
                            },
                            isGood = uiState.connectionState == HidConnectionState.CONNECTED,
                            isWarn = uiState.connectionState == HidConnectionState.CONNECTING
                        )
                        StatusKeyValueRow(
                            label = "Reconnection",
                            value = when {
                                uiState.reconnectAttempted && uiState.reconnectSucceeded -> "Verified Connected"
                                !uiState.lastKnownTvAddress.isNullOrBlank() -> "Saved: ${uiState.lastKnownTvName ?: uiState.lastKnownTvAddress}"
                                else -> "No Saved TV Yet"
                            },
                            isGood = uiState.reconnectAttempted && uiState.reconnectSucceeded,
                            isWarn = !uiState.lastKnownTvAddress.isNullOrBlank()
                        )
                    }
                }
            }

            // Action Controls
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!caps.hasRequiredPermissions) {
                        Button(
                            onClick = onRequestPermissions,
                            colors = ButtonDefaults.buttonColors(containerColor = PrecisionCrimson),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pairing_grant_permissions_btn")
                        ) {
                            Text("Grant Bluetooth Permissions", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    if (caps.hasBluetoothAdapter && !caps.isBluetoothEnabled) {
                        Button(
                            onClick = onEnableBluetooth,
                            colors = ButtonDefaults.buttonColors(containerColor = BluetoothBlue),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pairing_enable_bt_btn")
                        ) {
                            Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Turn On Bluetooth", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onMakeDiscoverable,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = GraphiteMid,
                                contentColor = TitaniumWhite
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pairing_discoverable_btn")
                        ) {
                            Icon(Icons.Rounded.BluetoothSearching, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Discoverable", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = onOpenBluetoothSettings,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = GraphiteMid,
                                contentColor = TitaniumWhite
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pairing_bt_settings_btn")
                        ) {
                            Icon(Icons.Rounded.SettingsBluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("BT Settings", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (uiState.registrationState == HidRegistrationState.REGISTERED) {
                            OutlinedButton(
                                onClick = onUnregisterHidApp,
                                border = BorderStroke(1.dp, MachinedBorder),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pairing_unregister_hid_btn")
                            ) {
                                Text("Unregister HID", color = TitaniumSilver)
                            }
                        } else {
                            Button(
                                onClick = onRegisterHidApp,
                                colors = ButtonDefaults.buttonColors(containerColor = PrecisionCrimson),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pairing_register_hid_btn")
                            ) {
                                Text("Register HID App")
                            }
                        }

                        if (uiState.connectionState == HidConnectionState.CONNECTED) {
                            OutlinedButton(
                                onClick = onDisconnectDevice,
                                border = BorderStroke(1.dp, StatusRedBorder),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pairing_disconnect_btn")
                            ) {
                                Icon(Icons.Rounded.LinkOff, contentDescription = null, tint = StatusRed, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Disconnect", color = StatusRed)
                            }
                        } else if (!uiState.lastKnownTvAddress.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = onReconnectLastTv,
                                border = BorderStroke(1.dp, PrecisionCrimsonBorder),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pairing_reconnect_btn")
                            ) {
                                Text("Reconnect TV", color = TitaniumWhite)
                            }
                        }
                    }
                    // Real Bluetooth Classic Device Scanning Control
                    Button(
                        onClick = onToggleDeviceScan,
                        enabled = caps.isBluetoothEnabled && caps.hasRequiredPermissions,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (uiState.isScanningDevices) GraphiteHigh else BluetoothBlue
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pairing_scan_devices_btn")
                    ) {
                        Icon(
                            imageVector = if (uiState.isScanningDevices) Icons.Rounded.Stop else Icons.Rounded.Radar,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (uiState.isScanningDevices) "Stop Bluetooth Scan" else "Scan Nearby Bluetooth TVs",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    if (uiState.isScanningDevices) {
                        LinearProgressIndicator(
                            color = BluetoothBlue,
                            trackColor = GraphiteMid,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .testTag("pairing_scan_progress")
                        )
                    }
                }
            }

            // Discovered Nearby Bluetooth Devices Section
            if (uiState.isScanningDevices || uiState.discoveredDevices.isNotEmpty()) {
                item {
                    Text(
                        text = "NEARBY DISCOVERED DEVICES (${uiState.discoveredDevices.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMuted
                    )
                }

                if (uiState.discoveredDevices.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = GraphiteLow,
                            border = BorderStroke(1.dp, MachinedBorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Listening for nearby Bluetooth broadcasts… Make sure your LG 32LQ640BPTA TV is powered on and in Bluetooth pairing mode.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TitaniumSilver,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(uiState.discoveredDevices, key = { "scan_${it.address}" }) { device ->
                        DiscoveredDeviceRow(
                            device = device,
                            onPair = { onPairDiscoveredDevice(device.address) },
                            onConnect = { onConnectDevice(device.address) }
                        )
                    }
                }
            }

            // Paired Devices Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PAIRED BLUETOOTH DEVICES (${uiState.pairedDevices.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMuted
                    )
                    IconButton(
                        onClick = onRefreshDevices,
                        modifier = Modifier.testTag("pairing_refresh_devices_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh paired Bluetooth devices",
                            tint = TitaniumWhite
                        )
                    }
                }
            }

            if (uiState.pairedDevices.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = GraphiteLow,
                        border = BorderStroke(1.dp, MachinedBorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No Paired Bluetooth Devices Found",
                                style = MaterialTheme.typography.titleMedium,
                                color = TitaniumWhite
                            )
                            Text(
                                text = "1. Tap 'Register HID App' and 'Discoverable' above.\n2. Open Android Bluetooth Settings OR on your LG 32LQ640BPTA go to Settings → General → Devices → External Devices → Bluetooth Controller / Keyboard.\n3. Accept the pairing PIN on both devices, then tap Refresh.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TitaniumSilver
                            )
                        }
                    }
                }
            } else {
                items(uiState.pairedDevices, key = { it.address }) { device ->
                    PairedDeviceRow(
                        device = device,
                        onConnect = { onConnectDevice(device.address) },
                        onDisconnect = onDisconnectDevice
                    )
                }
            }

            // Physical LG TV Pairing Instructions Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = GraphiteLow,
                    border = BorderStroke(1.dp, MachinedBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "LG 32LQ640BPTA (webOS 22) PAIRING NOTES",
                            style = MaterialTheme.typography.labelMedium,
                            color = TitaniumSilver
                        )
                        Text(
                            text = "• Pairing authorization is always handled by Android & LG webOS — never bypassed.\n• Keep this app in the foreground while pairing and controlling the TV, as Android unregisters HID apps when killed in the background.\n• If webOS 22 connects then drops volume keys, switch to Keyboard-Only Safe Mode in Diagnostics.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusKeyValueRow(
    label: String,
    value: String,
    isGood: Boolean,
    isWarn: Boolean
) {
    val (led, bg, border) = when {
        isGood -> Triple(StatusGreen, StatusGreenContainer, StatusGreenBorder)
        isWarn -> Triple(StatusYellow, StatusYellowContainer, StatusYellowBorder)
        else -> Triple(StatusRed, StatusRedContainer, StatusRedBorder)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TitaniumSilver
        )
        StatusLedPill(
            label = value,
            ledColor = led,
            containerColor = bg,
            borderColor = border
        )
    }
}

@Composable
private fun PairedDeviceRow(
    device: PairedBluetoothDevice,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (device.isConnected) StatusGreenContainer else GraphiteLow,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                device.isConnected -> StatusGreenBorder
                device.isLikelyLgTv -> PrecisionCrimsonBorder
                else -> MachinedBorderSubtle
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("paired_device_${device.address}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (device.isLikelyLgTv) PrecisionCrimsonDim else BluetoothBlueContainer,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (device.isConnected) {
                                Icons.Rounded.BluetoothConnected
                            } else if (device.isLikelyLgTv) {
                                Icons.Rounded.Tv
                            } else {
                                Icons.Rounded.Bluetooth
                            },
                            contentDescription = "Bluetooth device",
                            tint = if (device.isConnected) StatusGreen else if (device.isLikelyLgTv) PrecisionCrimson else BluetoothBlue,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = device.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = TitaniumWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (device.isLikelyLgTv) {
                            Text(
                                text = "TV",
                                style = MaterialTheme.typography.labelSmall,
                                color = PrecisionCrimson
                            )
                        }
                    }
                    Text(
                        text = "${device.address} • ${device.bondStateLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (device.isConnected) {
                OutlinedButton(
                    onClick = onDisconnect,
                    border = BorderStroke(1.dp, StatusRedBorder),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("disconnect_device_${device.address}")
                ) {
                    Text("Disconnect", color = StatusRed, style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Button(
                    onClick = onConnect,
                    colors = ButtonDefaults.buttonColors(containerColor = if (device.isLikelyLgTv) PrecisionCrimson else GraphiteHigh),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("connect_device_${device.address}")
                ) {
                    Text("Connect", color = TitaniumWhite, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun DiscoveredDeviceRow(
    device: DiscoveredBluetoothDevice,
    onPair: () -> Unit,
    onConnect: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = GraphiteLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (device.isLikelyLgTv) PrecisionCrimsonBorder else MachinedBorderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("discovered_device_${device.address}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (device.isLikelyLgTv) PrecisionCrimsonDim else BluetoothBlueContainer,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (device.isLikelyLgTv) Icons.Rounded.Tv else Icons.Rounded.BluetoothSearching,
                            contentDescription = "Discovered Bluetooth device",
                            tint = if (device.isLikelyLgTv) PrecisionCrimson else BluetoothBlue,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = device.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = TitaniumWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (device.isLikelyLgTv) {
                            Text(
                                text = "TV",
                                style = MaterialTheme.typography.labelSmall,
                                color = PrecisionCrimson
                            )
                        }
                    }
                    val rssiText = device.rssiDbm?.let { " • ${it} dBm" } ?: ""
                    Text(
                        text = "${device.address} • ${device.bondStateLabel}$rssiText",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (device.isPaired) {
                Button(
                    onClick = onConnect,
                    colors = ButtonDefaults.buttonColors(containerColor = if (device.isLikelyLgTv) PrecisionCrimson else GraphiteHigh),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("discovered_connect_${device.address}")
                ) {
                    Text("Connect", color = TitaniumWhite, style = MaterialTheme.typography.labelLarge)
                }
            } else {
                OutlinedButton(
                    onClick = onPair,
                    border = BorderStroke(1.dp, if (device.isLikelyLgTv) PrecisionCrimsonBorder else MachinedBorder),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("discovered_pair_${device.address}")
                ) {
                    Text("Pair", color = TitaniumWhite, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
