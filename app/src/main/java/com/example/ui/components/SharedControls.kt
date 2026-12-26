package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BleConnectionState
import com.example.model.MachineStatusFlags
import com.example.ui.theme.ArcAmber
import com.example.ui.theme.ArcAmberBright
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.GraphiteVoid
import com.example.ui.theme.GunmetalElevated
import com.example.ui.theme.GunmetalSurface
import com.example.ui.theme.HazardRed
import com.example.ui.theme.HazardRedBright
import com.example.ui.theme.HazardRedContainer
import com.example.ui.theme.HazardRedDeep
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalGreenBright
import com.example.ui.theme.SignalGreenDark
import com.example.ui.theme.SteelDim
import com.example.ui.theme.SteelMuted
import com.example.ui.theme.SteelOutline
import com.example.ui.theme.SteelOutlineSubtle
import com.example.ui.theme.SteelWhite

@Composable
fun WelderTopStatusBar(
    screenTitle: String,
    connectionState: BleConnectionState,
    connectedDeviceName: String?,
    flags: MachineStatusFlags,
    isBusy: Boolean,
    activeCommandLabel: String?,
    onConnectionChipClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = GraphiteVoid,
        tonalElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(width = 1.dp, color = SteelOutlineSubtle),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(24.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(ArcAmber),
                    )
                    Text(
                        text = screenTitle.uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = SteelWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                ConnectionStatusChip(
                    state = connectionState,
                    deviceName = connectedDeviceName,
                    onClick = onConnectionChipClick,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MachineFlagBadge("H", "Homed", flags.homed)
                    MachineFlagBadge("O", "Origin", flags.originSet)
                    MachineFlagBadge("J", "Job", flags.jobLoaded)
                    MachineFlagBadge("D", "Dry", flags.dryRunDone)
                }

                if (isBusy) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = ArcAmber,
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = activeCommandLabel ?: "Busy",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcAmberBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectionStatusChip(
    state: BleConnectionState,
    deviceName: String?,
    onClick: () -> Unit,
) {
    val (bg, fg, icon) = when (state) {
        BleConnectionState.READY -> Triple(SignalGreenDark, SignalGreenBright, Icons.Filled.BluetoothConnected)
        BleConnectionState.CONNECTING,
        BleConnectionState.DISCOVERING,
        BleConnectionState.NEGOTIATING_MTU,
        BleConnectionState.SCANNING,
        -> Triple(GunmetalElevated, ArcCyan, Icons.Filled.Bluetooth)
        BleConnectionState.ERROR -> Triple(HazardRedContainer, HazardRedBright, Icons.Filled.BluetoothDisabled)
        BleConnectionState.DISCONNECTED -> Triple(GunmetalElevated, SteelMuted, Icons.Filled.BluetoothDisabled)
    }

    val label = when (state) {
        BleConnectionState.READY -> deviceName ?: "DoorWelder"
        else -> state.label
    }

    Surface(
        onClick = onClick,
        color = bg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.45f)),
        modifier = Modifier.testTag("header_connection_chip"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "Bluetooth connection status",
                tint = fg,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun MachineFlagBadge(
    code: String,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg = if (active) SignalGreenDark else GunmetalSurface
    val borderColor = if (active) SignalGreen.copy(alpha = 0.6f) else SteelOutlineSubtle
    val textColor = if (active) SignalGreenBright else SteelDim

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (active) SignalGreenBright else SteelDim),
        )
        Text(
            text = "$code${if (active) "1" else "0"} $label",
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 1,
        )
    }
}

@Composable
fun EmergencyStopButton(
    isConnected: Boolean,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stopCd = stringResource(R.string.emergency_stop_cd)
    Surface(
        color = GraphiteVoid,
        modifier = modifier
            .fillMaxWidth()
            .border(width = 1.dp, color = SteelOutlineSubtle),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Button(
                onClick = onStopClick,
                enabled = true,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isConnected) HazardRed else HazardRedDeep.copy(alpha = 0.72f),
                    contentColor = Color.White,
                ),
                border = BorderStroke(
                    width = 2.dp,
                    color = if (isConnected) HazardRedBright else HazardRed.copy(alpha = 0.55f),
                ),
                contentPadding = PaddingValues(vertical = 12.dp, horizontal = 20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .semantics { contentDescription = stopCd }
                    .testTag("emergency_stop_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Stop,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (isConnected) "EMERGENCY STOP" else "STOP (OFFLINE)",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                    ),
                )
            }
        }
    }
}

@Composable
fun FeedbackBanners(
    errorMessage: String?,
    infoBanner: String?,
    onDismissError: () -> Unit,
    onDismissInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        AnimatedVisibility(
            visible = errorMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            if (errorMessage != null) {
                Surface(
                    color = HazardRedContainer,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, HazardRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("error_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = "Error",
                            tint = HazardRedBright,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SteelWhite,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onDismissError) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss error",
                                tint = HazardRedBright,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = infoBanner != null && errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            if (infoBanner != null) {
                Surface(
                    color = SignalGreenDark,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SignalGreen.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("info_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Status",
                            tint = SignalGreenBright,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = infoBanner,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SteelWhite,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onDismissInfo) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss message",
                                tint = SignalGreenBright,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IndustrialCard(
    modifier: Modifier = Modifier,
    borderColor: Color = SteelOutline,
    backgroundColor: Color = GunmetalSurface,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun SectionHeaderLabel(
    title: String,
    trailing: String? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = SteelMuted,
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = ArcCyan,
            )
        }
    }
}
