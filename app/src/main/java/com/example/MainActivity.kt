package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.SettingsRemote
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ConnectionState
import com.example.ui.components.TopTvStatusBar
import com.example.ui.screens.AppsInputsScreen
import com.example.ui.screens.ConnectScreen
import com.example.ui.screens.RemoteControlScreen
import com.example.ui.screens.TouchpadKeyboardScreen
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.GraphiteCard
import com.example.ui.theme.LgRemoteProTheme
import com.example.ui.theme.MachinedBorder
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.PrecisionCrimson
import com.example.ui.theme.PrecisionCrimsonDim
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.TitaniumWhite
import com.example.viewmodel.RemoteViewModel

enum class RemoteTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    REMOTE("remote", R.string.nav_remote, Icons.Filled.SettingsRemote, Icons.Outlined.SettingsRemote),
    TOUCHPAD("touchpad", R.string.nav_touchpad, Icons.Filled.Mouse, Icons.Outlined.Mouse),
    APPS("apps", R.string.nav_apps, Icons.Filled.Apps, Icons.Outlined.Apps),
    CONNECT("connect", R.string.nav_connect, Icons.Filled.Wifi, Icons.Outlined.Wifi)
}

class MainActivity : ComponentActivity() {

    private val viewModel: RemoteViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LgRemoteProTheme {
                LgRemoteProApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun LgRemoteProApp(viewModel: RemoteViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by rememberSaveable { mutableStateOf(RemoteTab.REMOTE) }

    // Auto-reconnect saved TV cleanly when returning to the app
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // System back returns from secondary tabs to the primary Remote tab
    BackHandler(enabled = currentTab != RemoteTab.REMOTE) {
        currentTab = RemoteTab.REMOTE
    }

    Scaffold(
        containerColor = AmoledBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopTvStatusBar(
                uiState = uiState,
                onStatusPillClick = {
                    if (uiState.connectionState == ConnectionState.DISCONNECTED ||
                        uiState.connectionState == ConnectionState.ERROR
                    ) {
                        if (uiState.activeTvIp.isNotBlank() || uiState.savedProfile.ip.isNotBlank()) {
                            viewModel.reconnectSavedTv()
                        } else {
                            currentTab = RemoteTab.CONNECT
                        }
                    } else {
                        currentTab = RemoteTab.CONNECT
                    }
                },
                onVolumeBadgeClick = { viewModel.toggleMute() }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = ObsidianBase,
                contentColor = TitaniumWhite,
                tonalElevation = 0.dp
            ) {
                RemoteTab.entries.forEach { tab ->
                    val selected = tab == currentTab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentTab = tab },
                        icon = {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = stringResource(tab.labelRes)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(tab.labelRes),
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = PrecisionCrimson,
                            selectedTextColor = TitaniumWhite,
                            indicatorColor = PrecisionCrimsonDim,
                            unselectedIconColor = SlateMuted,
                            unselectedTextColor = SlateMuted
                        ),
                        modifier = Modifier.testTag("nav_tab_${tab.route}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                RemoteTab.REMOTE -> RemoteControlScreen(uiState = uiState, viewModel = viewModel)
                RemoteTab.TOUCHPAD -> TouchpadKeyboardScreen(uiState = uiState, viewModel = viewModel)
                RemoteTab.APPS -> AppsInputsScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    onNavigateToConnect = { currentTab = RemoteTab.CONNECT }
                )
                RemoteTab.CONNECT -> ConnectScreen(uiState = uiState, viewModel = viewModel)
            }

            // Transient Feedback Toast Pill
            AnimatedVisibility(
                visible = !uiState.lastActionBanner.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = GraphiteCard,
                    border = BorderStroke(1.dp, MachinedBorder),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("action_feedback_banner")
                ) {
                    Text(
                        text = uiState.lastActionBanner.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = TitaniumWhite,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}
