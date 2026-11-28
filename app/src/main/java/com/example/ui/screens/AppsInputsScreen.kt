package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Input
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsInputHdmi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ConnectionState
import com.example.model.TvAppLaunchPoint
import com.example.model.TvExternalInput
import com.example.model.TvRemoteUiState
import com.example.ui.components.SectionCard
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.GraphiteCard
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.KeyBlue
import com.example.ui.theme.KeyGreen
import com.example.ui.theme.KeyYellow
import com.example.ui.theme.MachinedBorder
import com.example.ui.theme.MachinedBorderSubtle
import com.example.ui.theme.PrecisionCrimson
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TitaniumSilver
import com.example.ui.theme.TitaniumWhite
import com.example.viewmodel.RemoteViewModel

@Composable
fun AppsInputsScreen(
    uiState: TvRemoteUiState,
    viewModel: RemoteViewModel,
    onNavigateToConnect: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val filteredApps = remember(uiState.installedApps, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            uiState.installedApps
        } else {
            uiState.installedApps.filter {
                it.title.lowercase().contains(q) || it.id.lowercase().contains(q)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header + Refresh
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "APPS & INPUTS",
                        style = MaterialTheme.typography.titleMedium,
                        color = TitaniumWhite
                    )
                    Text(
                        text = "${uiState.installedApps.size} apps • ${uiState.externalInputs.size} inputs",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.refreshAppsAndInputs()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GraphiteSurface),
                    border = BorderStroke(1.dp, MachinedBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("btn_refresh_apps_inputs")
                ) {
                    if (uiState.isLoadingApps || uiState.isLoadingInputs) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = PrecisionCrimson,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh apps and inputs",
                            tint = PrecisionCrimson,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Refresh", style = MaterialTheme.typography.labelLarge, color = TitaniumWhite)
                }
            }
        }

        // External Inputs Section (Live TV + HDMI)
        item {
            SectionCard(modifier = Modifier.widthIn(max = 600.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Input,
                        contentDescription = null,
                        tint = PrecisionCrimson,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "TV & HDMI INPUTS",
                        style = MaterialTheme.typography.labelLarge,
                        color = TitaniumWhite
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        InputTileCard(
                            label = "Live TV",
                            subtitle = "Antenna / Cable",
                            icon = Icons.Filled.LiveTv,
                            connected = true,
                            testTag = "input_tile_livetv",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.launchLiveTv()
                            }
                        )
                    }

                    items(uiState.externalInputs, key = { it.id }) { input ->
                        InputTileCard(
                            label = input.label,
                            subtitle = if (input.connected) "Active Signal" else input.id,
                            icon = Icons.Filled.SettingsInputHdmi,
                            connected = input.connected,
                            testTag = "input_tile_${input.id}",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.openInputPickerOrSwitch(input)
                            }
                        )
                    }
                }

                if (uiState.externalInputs.isEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (uiState.connectionState == ConnectionState.CONNECTED) {
                            "Tap Refresh to fetch HDMI inputs from your LG TV."
                        } else {
                            "Connect to your LG TV to load external HDMI inputs."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                }
            }
        }

        // Installed Apps Filter
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Filter installed TV apps…", color = SlateMuted) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = SlateMuted
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrecisionCrimson,
                    unfocusedBorderColor = MachinedBorder,
                    focusedContainerColor = GraphiteCard,
                    unfocusedContainerColor = GraphiteCard,
                    focusedTextColor = TitaniumWhite,
                    unfocusedTextColor = TitaniumWhite,
                    cursorColor = PrecisionCrimson
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .testTag("input_filter_apps")
            )
        }

        // Empty State or 2-Column App Grid
        if (filteredApps.isEmpty()) {
            item {
                SectionCard(modifier = Modifier.widthIn(max = 600.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Apps,
                            contentDescription = null,
                            tint = SlateMuted,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (uiState.connectionState == ConnectionState.CONNECTED) {
                                if (searchQuery.isNotBlank()) "No apps match \"$searchQuery\""
                                else "No installed apps loaded yet"
                            } else {
                                "Connect to your LG 32LQ640BPTA TV"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = TitaniumWhite
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (uiState.connectionState == ConnectionState.CONNECTED) {
                                "Tap Refresh above to query ssap://com.webos.applicationManager/listLaunchPoints."
                            } else {
                                "Once paired over local Wi-Fi or Hotspot, all installed webOS apps appear here for one-tap launch."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted
                        )
                        if (uiState.connectionState != ConnectionState.CONNECTED) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = onNavigateToConnect,
                                colors = ButtonDefaults.buttonColors(containerColor = PrecisionCrimson),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("btn_apps_go_connect")
                            ) {
                                Text("Go to Connect Tab", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        } else {
            val rows = filteredApps.chunked(2)
            items(rows) { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppLaunchCard(
                        app = pair[0],
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.launchApp(pair[0])
                        }
                    )
                    if (pair.size > 1) {
                        AppLaunchCard(
                            app = pair[1],
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.launchApp(pair[1])
                            }
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun InputTileCard(
    label: String,
    subtitle: String,
    icon: ImageVector,
    connected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = GraphiteSurface,
        border = BorderStroke(1.dp, if (connected) StatusGreen.copy(alpha = 0.55f) else MachinedBorder),
        modifier = Modifier
            .width(132.dp)
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (connected) StatusGreen else TitaniumSilver,
                    modifier = Modifier.size(20.dp)
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (connected) StatusGreen else SlateMuted.copy(alpha = 0.4f))
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = TitaniumWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = SlateMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AppLaunchCard(
    app: TvAppLaunchPoint,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val (accent, icon) = remember(app.id, app.title) { resolveAppVisual(app) }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = GraphiteCard,
        border = BorderStroke(1.dp, MachinedBorderSubtle),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("app_card_${app.id}")
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = app.title,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TitaniumWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.id.substringAfterLast('.').ifBlank { app.id },
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun resolveAppVisual(app: TvAppLaunchPoint): Pair<Color, ImageVector> {
    val key = "${app.id} ${app.title}".lowercase()
    return when {
        key.contains("youtube") -> PrecisionCrimson to Icons.Filled.PlayCircle
        key.contains("netflix") -> Color(0xFFE50914) to Icons.Filled.PlayCircle
        key.contains("amazon") || key.contains("prime") -> KeyBlue to Icons.Filled.PlayCircle
        key.contains("hotstar") || key.contains("jio") -> KeyYellow to Icons.Filled.PlayCircle
        key.contains("browser") -> KeyGreen to Icons.Filled.Public
        key.contains("livetv") || key.contains("live tv") -> StatusGreen to Icons.Filled.LiveTv
        else -> TitaniumSilver to Icons.Filled.Apps
    }
}
