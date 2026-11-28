package com.example

import android.Manifest
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.SettingsRemote
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.KeyboardMediaScreen
import com.example.ui.screens.PairingScreen
import com.example.ui.screens.RemoteScreen
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.GraphiteLow
import com.example.ui.theme.LgBluetoothRemoteProTheme
import com.example.ui.theme.PrecisionCrimson
import com.example.ui.theme.PrecisionCrimsonDim
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.TitaniumWhite
import com.example.viewmodel.RemoteViewModel

private enum class RemoteDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    REMOTE(
        route = "remote_screen",
        label = "Remote",
        selectedIcon = Icons.Rounded.SettingsRemote,
        unselectedIcon = Icons.Outlined.SettingsRemote,
        testTag = "nav_tab_remote"
    ),
    PAIRING(
        route = "pairing_screen",
        label = "Pairing",
        selectedIcon = Icons.Rounded.Bluetooth,
        unselectedIcon = Icons.Outlined.Bluetooth,
        testTag = "nav_tab_pairing"
    ),
    KEYBOARD(
        route = "keyboard_media_screen",
        label = "Keyboard",
        selectedIcon = Icons.Rounded.Keyboard,
        unselectedIcon = Icons.Outlined.Keyboard,
        testTag = "nav_tab_keyboard"
    ),
    DIAGNOSTICS(
        route = "diagnostics_screen",
        label = "Diagnostics",
        selectedIcon = Icons.Rounded.Build,
        unselectedIcon = Icons.Outlined.Build,
        testTag = "nav_tab_diagnostics"
    )
}

class MainActivity : ComponentActivity() {

    private val viewModel: RemoteViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Keep foreground screen awake while actively operating the Bluetooth HID remote
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            LgBluetoothRemoteProTheme {
                LgBluetoothRemoteApp(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onForegroundResumed()
    }

    override fun onPause() {
        super.onPause()
        // Prevent any held HID key from sticking when leaving foreground
        viewModel.onForegroundPaused()
    }
}

@Composable
private fun LgBluetoothRemoteApp(viewModel: RemoteViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onPermissionsResult()
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onAudioPermissionResult(granted)
    }

    val intentResultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.onForegroundResumed()
    }

    val requestPermissions: () -> Unit = {
        val perms = viewModel.requiredBluetoothPermissions()
        if (perms.isNotEmpty()) {
            permissionLauncher.launch(perms.toTypedArray())
        } else {
            viewModel.onPermissionsResult()
        }
    }

    val onVoiceCommandClick: () -> Unit = {
        if (uiState.voiceState.isListening) {
            viewModel.toggleVoiceCommand()
        } else if (!viewModel.hasRecordAudioPermission()) {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            viewModel.toggleVoiceCommand()
        }
    }

    val navigateTo: (RemoteDestination) -> Unit = { dest ->
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
    ) {
        val useNavigationRail = maxWidth >= 600.dp

        if (useNavigationRail) {
            Scaffold(
                containerColor = AmoledBlack,
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = GraphiteLow,
                        contentColor = TitaniumWhite
                    ) {
                        RemoteDestination.entries.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = PrecisionCrimson,
                                    selectedTextColor = TitaniumWhite,
                                    indicatorColor = PrecisionCrimsonDim,
                                    unselectedIconColor = SlateMuted,
                                    unselectedTextColor = SlateMuted
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }

                    RemoteNavHost(
                        navController = navController,
                        uiState = uiState,
                        viewModel = viewModel,
                        onRequestPermissions = requestPermissions,
                        onVoiceCommandClick = onVoiceCommandClick,
                        onLaunchIntent = { intent -> intentResultLauncher.launch(intent) },
                        onNavigateToPairing = { navigateTo(RemoteDestination.PAIRING) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            Scaffold(
                containerColor = AmoledBlack,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = GraphiteLow,
                        tonalElevation = 0.dp
                    ) {
                        RemoteDestination.entries.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = PrecisionCrimson,
                                    selectedTextColor = TitaniumWhite,
                                    indicatorColor = PrecisionCrimsonDim,
                                    unselectedIconColor = SlateMuted,
                                    unselectedTextColor = SlateMuted
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                RemoteNavHost(
                    navController = navController,
                    uiState = uiState,
                    viewModel = viewModel,
                    onRequestPermissions = requestPermissions,
                    onVoiceCommandClick = onVoiceCommandClick,
                    onLaunchIntent = { intent -> intentResultLauncher.launch(intent) },
                    onNavigateToPairing = { navigateTo(RemoteDestination.PAIRING) },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
        }
    }
}

@Composable
private fun RemoteNavHost(
    navController: androidx.navigation.NavHostController,
    uiState: com.example.model.RemoteUiState,
    viewModel: RemoteViewModel,
    onRequestPermissions: () -> Unit,
    onVoiceCommandClick: () -> Unit,
    onLaunchIntent: (android.content.Intent) -> Unit,
    onNavigateToPairing: () -> Unit,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = RemoteDestination.REMOTE.route,
        modifier = modifier
    ) {
        composable(RemoteDestination.REMOTE.route) {
            RemoteScreen(
                uiState = uiState,
                onCommandTap = viewModel::onCommandTap,
                onCommandHoldStart = viewModel::onCommandHoldStart,
                onCommandHoldEnd = viewModel::onCommandHoldEnd,
                onVoiceCommandClick = onVoiceCommandClick,
                onResendVoiceTranscript = viewModel::sendTextToTv,
                onOpenPairing = onNavigateToPairing,
                onRequestPermissions = onRequestPermissions,
                onReconnectLastTv = viewModel::reconnectLastTv
            )
        }
        composable(RemoteDestination.PAIRING.route) {
            PairingScreen(
                uiState = uiState,
                onRequestPermissions = onRequestPermissions,
                onEnableBluetooth = { onLaunchIntent(viewModel.createEnableBluetoothIntent()) },
                onMakeDiscoverable = { onLaunchIntent(viewModel.createDiscoverableIntent()) },
                onOpenBluetoothSettings = { onLaunchIntent(viewModel.createBluetoothSettingsIntent()) },
                onToggleDeviceScan = viewModel::toggleDeviceScan,
                onPairDiscoveredDevice = viewModel::pairDiscoveredDevice,
                onRefreshDevices = viewModel::refreshPairedDevices,
                onRegisterHidApp = viewModel::registerHidApp,
                onUnregisterHidApp = viewModel::unregisterHidApp,
                onConnectDevice = viewModel::connectToDevice,
                onDisconnectDevice = viewModel::disconnectDevice,
                onReconnectLastTv = viewModel::reconnectLastTv
            )
        }
        composable(RemoteDestination.KEYBOARD.route) {
            KeyboardMediaScreen(
                uiState = uiState,
                onCommandTap = viewModel::onCommandTap,
                onCommandHoldStart = viewModel::onCommandHoldStart,
                onCommandHoldEnd = viewModel::onCommandHoldEnd,
                onLaunchWebOsApp = viewModel::launchWebOsAppByNavigation,
                onCancelAppNav = viewModel::cancelAppNavigation,
                onSendText = viewModel::sendTextToTv,
                onVoiceCommandClick = onVoiceCommandClick,
                onSendBackspace = viewModel::sendBackspaceKey,
                onSendSpace = viewModel::sendSpaceKey,
                onOpenPairing = onNavigateToPairing
            )
        }
        composable(RemoteDestination.DIAGNOSTICS.route) {
            DiagnosticsScreen(
                uiState = uiState,
                onDescriptorModeChanged = viewModel::setDescriptorMode,
                onInspectTvProfiles = viewModel::inspectTargetTvProfiles,
                onRunAutoProbe = viewModel::runAutomaticConnectionProbe,
                onRunActiveSuite = viewModel::runActiveCompatibilityTestSuite,
                onTestCommand = viewModel::onCommandTap,
                onMarkVerified = viewModel::markCommandPhysicallyVerified,
                onMarkUnsupported = viewModel::markCommandUnsupported,
                onEmergencyReleaseAll = viewModel::emergencyReleaseAllKeys,
                onResetVerifications = viewModel::resetVerificationsForCurrentTv,
                onClearLog = viewModel::clearTransmissionLog
            )
        }
    }
}
