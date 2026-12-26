package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.DoorFront
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.DoorFront
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AppDestination
import com.example.ui.components.EmergencyStopButton
import com.example.ui.components.FeedbackBanners
import com.example.ui.components.WelderTopStatusBar
import com.example.ui.screens.ConnectScreen
import com.example.ui.screens.DoorScreen
import com.example.ui.screens.RunScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.theme.ArcAmber
import com.example.ui.theme.ArcAmberDark
import com.example.ui.theme.CarbonBackground
import com.example.ui.theme.GraphiteVoid
import com.example.ui.theme.SteelDim
import com.example.ui.theme.SteelWhite

private fun navIcon(destination: AppDestination, selected: Boolean): ImageVector =
    when (destination) {
        AppDestination.CONNECT -> if (selected) Icons.Filled.Bluetooth else Icons.Outlined.Bluetooth
        AppDestination.SETUP -> if (selected) Icons.Filled.Tune else Icons.Outlined.Tune
        AppDestination.DOOR -> if (selected) Icons.Filled.DoorFront else Icons.Outlined.DoorFront
        AppDestination.RUN -> if (selected) Icons.Filled.PlayArrow else Icons.Outlined.PlayArrow
    }

@Composable
fun DoorWelderApp(
    viewModel: WelderViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Return to Connect screen on Back from secondary tabs
    BackHandler(enabled = state.currentDestination != AppDestination.CONNECT) {
        viewModel.navigateTo(AppDestination.CONNECT)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CarbonBackground),
    ) {
        val useRail = maxWidth >= 700.dp

        if (useRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                NavigationRail(
                    containerColor = GraphiteVoid,
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    AppDestination.entries.forEach { dest ->
                        val selected = state.currentDestination == dest
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.navigateTo(dest) },
                            icon = {
                                Icon(
                                    imageVector = navIcon(dest, selected),
                                    contentDescription = dest.label,
                                )
                            },
                            label = {
                                Text(dest.label, style = MaterialTheme.typography.labelLarge)
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = ArcAmber,
                                selectedTextColor = ArcAmber,
                                indicatorColor = ArcAmberDark,
                                unselectedIconColor = SteelDim,
                                unselectedTextColor = SteelDim,
                            ),
                            modifier = Modifier.testTag("nav_${dest.route}"),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    WelderTopStatusBar(
                        screenTitle = state.currentDestination.label,
                        connectionState = state.connectionState,
                        connectedDeviceName = state.connectedDeviceName,
                        flags = state.machineFlags,
                        isBusy = state.isBusy,
                        activeCommandLabel = state.activeCommandLabel,
                        onConnectionChipClick = { viewModel.navigateTo(AppDestination.CONNECT) },
                    )

                    FeedbackBanners(
                        errorMessage = state.errorMessage,
                        infoBanner = state.infoBanner,
                        onDismissError = viewModel::clearError,
                        onDismissInfo = viewModel::clearInfo,
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxSize()) {
                            ActiveDestinationContent(state = state, viewModel = viewModel)
                        }
                    }

                    EmergencyStopButton(
                        isConnected = state.isConnectedReady,
                        onStopClick = viewModel::sendEmergencyStop,
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                WelderTopStatusBar(
                    screenTitle = state.currentDestination.label,
                    connectionState = state.connectionState,
                    connectedDeviceName = state.connectedDeviceName,
                    flags = state.machineFlags,
                    isBusy = state.isBusy,
                    activeCommandLabel = state.activeCommandLabel,
                    onConnectionChipClick = { viewModel.navigateTo(AppDestination.CONNECT) },
                )

                FeedbackBanners(
                    errorMessage = state.errorMessage,
                    infoBanner = state.infoBanner,
                    onDismissError = viewModel::clearError,
                    onDismissInfo = viewModel::clearInfo,
                )

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    ActiveDestinationContent(state = state, viewModel = viewModel)
                }

                // Always-visible emergency STOP button on every screen
                EmergencyStopButton(
                    isConnected = state.isConnectedReady,
                    onStopClick = viewModel::sendEmergencyStop,
                )

                NavigationBar(
                    containerColor = GraphiteVoid,
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    modifier = Modifier.navigationBarsPadding(),
                ) {
                    AppDestination.entries.forEach { dest ->
                        val selected = state.currentDestination == dest
                        NavigationBarItem(
                            selected = selected,
                            onClick = { viewModel.navigateTo(dest) },
                            icon = {
                                Icon(
                                    imageVector = navIcon(dest, selected),
                                    contentDescription = dest.label,
                                )
                            },
                            label = {
                                Text(dest.label, style = MaterialTheme.typography.labelLarge)
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ArcAmber,
                                selectedTextColor = SteelWhite,
                                indicatorColor = ArcAmberDark,
                                unselectedIconColor = SteelDim,
                                unselectedTextColor = SteelDim,
                            ),
                            modifier = Modifier.testTag("nav_${dest.route}"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveDestinationContent(
    state: WelderUiState,
    viewModel: WelderViewModel,
) {
    when (state.currentDestination) {
        AppDestination.CONNECT -> ConnectScreen(
            state = state,
            onRefreshEnvironment = viewModel::refreshBluetoothEnvironment,
            onStartScan = viewModel::startScan,
            onStopScan = viewModel::stopScan,
            onFilterChange = viewModel::setFilterTargetOnly,
            onConnectDevice = viewModel::connectToDevice,
            onDisconnect = viewModel::disconnect,
            onRefreshStatus = viewModel::sendStatus,
            onClearConsole = viewModel::clearConsole,
        )

        AppDestination.SETUP -> SetupScreen(
            state = state,
            onHome = viewModel::sendHome,
            onStepChange = viewModel::setJogStep,
            onJog = viewModel::sendJog,
            onSaveOrigin = viewModel::sendOrigin,
            onRefreshStatus = viewModel::sendStatus,
            onSendCalibrationX = viewModel::sendCalibrationX,
        )

        AppDestination.DOOR -> DoorScreen(
            state = state,
            onUnitChange = viewModel::setUnit,
            onHeightMmChange = viewModel::updateDoorHeightMm,
            onWidthMmChange = viewModel::updateDoorWidthMm,
            onCombinationChange = viewModel::selectFoldCombination,
            onUpdateSection = viewModel::updateSection,
            onCentreEnabledChange = viewModel::setCentreEnabled,
            onSaveDesign = viewModel::saveCurrentDesign,
            onLoadDesign = viewModel::loadDesign,
            onDeleteDesign = viewModel::deleteDesign,
            onSendJob = viewModel::sendJob,
        )

        AppDestination.RUN -> RunScreen(
            state = state,
            onDryRun = viewModel::sendDryRun,
            onStartWeld = viewModel::sendStartWeld,
            onSpeedChange = viewModel::setWeldSpeed,
            onApplySpeed = viewModel::sendSpeed,
            onStitchChange = viewModel::setStitch,
            onApplyStitch = viewModel::sendStitch,
        )
    }
}
