package com.example.ui.screens

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.BleConnectionState
import com.example.model.LogDirection
import com.example.model.ScannedBleDevice
import com.example.protocol.WelderProtocol
import com.example.ui.WelderUiState
import com.example.ui.components.IndustrialCard
import com.example.ui.components.SectionHeaderLabel
import com.example.ui.theme.ArcAmber
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.BlueprintWell
import com.example.ui.theme.GunmetalElevated
import com.example.ui.theme.HazardRed
import com.example.ui.theme.HazardRedBright
import com.example.ui.theme.HazardRedContainer
import com.example.ui.theme.OnArcAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalGreenBright
import com.example.ui.theme.SignalGreenDark
import com.example.ui.theme.SteelDim
import com.example.ui.theme.SteelMuted
import com.example.ui.theme.SteelOutline
import com.example.ui.theme.SteelWhite

@Composable
fun ConnectScreen(
    state: WelderUiState,
    onRefreshEnvironment: (permissionsGranted: Boolean) -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onFilterChange: (Boolean) -> Unit,
    onConnectDevice: (ScannedBleDevice) -> Unit,
    onDisconnect: () -> Unit,
    onRefreshStatus: () -> Unit,
    onClearConsole: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showConsole by rememberSaveable { mutableStateOf(false) }

    val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
        )
    } else {
        arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
        )
    }

    fun hasAllPermissions(): Boolean = requiredPermissions.all { perm ->
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val granted = results.values.all { it }
        onRefreshEnvironment(granted)
        if (granted) {
            onStartScan()
        }
    }

    val enableBtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        onRefreshEnvironment(hasAllPermissions())
    }

    DisposableEffect(context) {
        onRefreshEnvironment(hasAllPermissions())
        onDispose { }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Active Connection Summary Card
        item {
            val isReady = state.isConnectedReady
            IndustrialCard(
                borderColor = when {
                    isReady -> SignalGreen.copy(alpha = 0.7f)
                    state.connectionState == BleConnectionState.ERROR -> HazardRed
                    else -> SteelOutline
                },
                backgroundColor = if (isReady) SignalGreenDark.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                when {
                                    isReady -> SignalGreenDark
                                    state.connectionState == BleConnectionState.ERROR -> HazardRedContainer
                                    else -> GunmetalElevated
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (state.connectionState) {
                            BleConnectionState.CONNECTING,
                            BleConnectionState.DISCOVERING,
                            BleConnectionState.NEGOTIATING_MTU,
                            -> CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                color = ArcCyan,
                                strokeWidth = 3.dp,
                            )
                            BleConnectionState.READY -> Icon(
                                imageVector = Icons.Filled.BluetoothConnected,
                                contentDescription = "Connected",
                                tint = SignalGreenBright,
                                modifier = Modifier.size(32.dp),
                            )
                            BleConnectionState.SCANNING -> Icon(
                                imageVector = Icons.Filled.BluetoothSearching,
                                contentDescription = "Scanning",
                                tint = ArcCyan,
                                modifier = Modifier.size(32.dp),
                            )
                            else -> Icon(
                                imageVector = Icons.Filled.BluetoothDisabled,
                                contentDescription = "Disconnected",
                                tint = if (state.connectionState == BleConnectionState.ERROR) HazardRedBright else SteelMuted,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = state.connectionState.label.uppercase(),
                            style = MaterialTheme.typography.headlineSmall,
                            color = when {
                                isReady -> SignalGreenBright
                                state.connectionState == BleConnectionState.ERROR -> HazardRedBright
                                state.isScanning -> ArcCyan
                                else -> SteelWhite
                            },
                        )
                        Text(
                            text = if (state.connectedDeviceName != null) {
                                "${state.connectedDeviceName}  •  MTU ${state.negotiatedMtu}"
                            } else {
                                "Target: ${WelderProtocol.TARGET_DEVICE_NAME} (Nordic UART)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = SteelMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (state.lastReplyText != null) {
                            Text(
                                text = "Last reply: ${state.lastReplyText}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ArcCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (state.connectedAddress != null || state.isConnectedReady) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onRefreshStatus,
                            enabled = state.isConnectedReady,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("refresh_status_button"),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(20.dp), tint = ArcCyan)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.refresh_status), color = ArcCyan, style = MaterialTheme.typography.labelLarge)
                        }

                        Button(
                            onClick = onDisconnect,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HazardRedContainer,
                                contentColor = HazardRedBright,
                            ),
                            border = BorderStroke(1.dp, HazardRed),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("disconnect_button"),
                        ) {
                            Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.disconnect), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Bluetooth Unavailable / Off / Permission Warning Cards
        if (!state.bluetoothAvailable) {
            item {
                IndustrialCard(borderColor = HazardRed) {
                    Text(
                        text = "Bluetooth Low Energy is not supported on this device.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = HazardRedBright,
                    )
                    Text(
                        text = "You can still design doors, preview weld seams, and save door presets locally.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SteelMuted,
                    )
                }
            }
        } else if (!state.bluetoothEnabled) {
            item {
                IndustrialCard(borderColor = ArcAmber) {
                    Text(
                        text = stringResource(R.string.bt_disabled_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = SteelWhite,
                    )
                    Button(
                        onClick = {
                            runCatching {
                                enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ArcAmber, contentColor = OnArcAmber),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("enable_bluetooth_button"),
                    ) {
                        Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.bt_enable_action), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Scan Controls Card
        item {
            IndustrialCard {
                SectionHeaderLabel(
                    title = "Bluetooth Scanner",
                    trailing = "NUS 6E400001",
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Filter DoorWelder only",
                            style = MaterialTheme.typography.titleSmall,
                            color = SteelWhite,
                        )
                        Text(
                            text = "Turn off to show all nearby BLE devices",
                            style = MaterialTheme.typography.bodySmall,
                            color = SteelMuted,
                        )
                    }
                    Switch(
                        checked = state.filterTargetOnly,
                        onCheckedChange = onFilterChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OnArcAmber,
                            checkedTrackColor = ArcAmber,
                        ),
                        modifier = Modifier.testTag("filter_target_switch"),
                    )
                }

                Button(
                    onClick = {
                        if (state.isScanning) {
                            onStopScan()
                        } else if (!hasAllPermissions()) {
                            permissionLauncher.launch(requiredPermissions)
                        } else {
                            onStartScan()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isScanning) GunmetalElevated else ArcAmber,
                        contentColor = if (state.isScanning) ArcCyan else OnArcAmber,
                    ),
                    border = if (state.isScanning) BorderStroke(1.dp, ArcCyan) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .testTag("scan_toggle_button"),
                ) {
                    if (state.isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = ArcCyan,
                            strokeWidth = 2.5.dp,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(stringResource(R.string.scan_stop), style = MaterialTheme.typography.titleLarge)
                    } else {
                        Icon(Icons.Filled.BluetoothSearching, contentDescription = null, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(stringResource(R.string.scan_start), style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }

        // Discovered Devices List
        item {
            SectionHeaderLabel(
                title = "Discovered Devices",
                trailing = "${state.discoveredDevices.size} found",
            )
        }

        if (state.discoveredDevices.isEmpty()) {
            item {
                IndustrialCard(borderColor = SteelOutline.copy(alpha = 0.6f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BluetoothSearching,
                            contentDescription = null,
                            tint = SteelDim,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = if (state.isScanning) {
                                "Listening for DoorWelder advertising Nordic UART..."
                            } else {
                                "Power on your ESP32 DoorWelder and tap Scan."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SteelMuted,
                        )
                    }
                }
            }
        } else {
            items(state.discoveredDevices, key = { it.address }) { device ->
                DeviceListRow(
                    device = device,
                    isActiveConnection = device.address == state.connectedAddress && state.isConnectedReady,
                    onConnect = { onConnectDevice(device) },
                )
            }
        }

        // Expandable Live BLE ASCII Console
        item {
            IndustrialCard(
                contentPadding = PaddingValues(14.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { showConsole = !showConsole }
                        .testTag("toggle_console_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Terminal,
                            contentDescription = null,
                            tint = ArcCyan,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "LIVE BLE CONSOLE (${state.consoleLog.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = SteelWhite,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (showConsole && state.consoleLog.isNotEmpty()) {
                            IconButton(onClick = onClearConsole) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteSweep,
                                    contentDescription = "Clear console log",
                                    tint = SteelMuted,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Icon(
                            imageVector = if (showConsole) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (showConsole) "Collapse console" else "Expand console",
                            tint = SteelMuted,
                        )
                    }
                }

                AnimatedVisibility(visible = showConsole) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(BlueprintWell)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (state.consoleLog.isEmpty()) {
                            Text(
                                text = "No UART traffic yet.",
                                style = MaterialTheme.typography.labelSmall,
                                color = SteelDim,
                            )
                        } else {
                            state.consoleLog.takeLast(30).forEach { entry ->
                                val tagColor = when (entry.direction) {
                                    LogDirection.TX -> ArcAmber
                                    LogDirection.RX -> SignalGreenBright
                                    LogDirection.ERR -> HazardRedBright
                                    LogDirection.SYS -> ArcCyan
                                }
                                Text(
                                    text = "${entry.timestampLabel} [${entry.direction}] ${entry.message}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tagColor,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceListRow(
    device: ScannedBleDevice,
    isActiveConnection: Boolean,
    onConnect: () -> Unit,
) {
    Surface(
        color = if (device.isTargetDevice) GunmetalElevated else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (device.isTargetDevice) 1.5.dp else 1.dp,
            color = when {
                isActiveConnection -> SignalGreen
                device.isTargetDevice -> ArcAmber.copy(alpha = 0.7f)
                else -> SteelOutline
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.SignalCellularAlt,
                contentDescription = "Signal ${device.rssi} dBm",
                tint = when {
                    device.rssi > -65 -> SignalGreenBright
                    device.rssi > -80 -> ArcAmber
                    else -> SteelMuted
                },
                modifier = Modifier.size(24.dp),
            )

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = SteelWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${device.address}  •  ${device.rssi} dBm" +
                        if (device.hasNusService) "  •  UART" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (device.isTargetDevice) ArcCyan else SteelMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Button(
                onClick = onConnect,
                enabled = !isActiveConnection,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (device.isTargetDevice) ArcAmber else GunmetalElevated,
                    contentColor = if (device.isTargetDevice) OnArcAmber else SteelWhite,
                    disabledContainerColor = SignalGreenDark,
                    disabledContentColor = SignalGreenBright,
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("connect_device_${device.address}"),
            ) {
                Text(
                    text = if (isActiveConnection) "Active" else stringResource(R.string.connect_action),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
