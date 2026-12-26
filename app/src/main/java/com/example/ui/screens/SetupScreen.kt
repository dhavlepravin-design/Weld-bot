package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.protocol.WelderProtocol
import com.example.ui.WelderUiState
import com.example.ui.components.IndustrialCard
import com.example.ui.components.SectionHeaderLabel
import com.example.ui.theme.ArcAmber
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.BlueprintWell
import com.example.ui.theme.GunmetalElevated
import com.example.ui.theme.OnArcAmber
import com.example.ui.theme.OnArcCyan
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalGreenBright
import com.example.ui.theme.SignalGreenDark
import com.example.ui.theme.SteelDim
import com.example.ui.theme.SteelMuted
import com.example.ui.theme.SteelOutline
import com.example.ui.theme.SteelWhite

@Composable
fun SetupScreen(
    state: WelderUiState,
    onHome: () -> Unit,
    onStepChange: (Int) -> Unit,
    onJog: (axis: Char, deltaMm: Double) -> Unit,
    onSaveOrigin: () -> Unit,
    onRefreshStatus: () -> Unit,
    onSendCalibrationX: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val enabled = state.motionEnabled
    var showCalibration by rememberSaveable { mutableStateOf(false) }
    var calInput by remember(state.calXStepsPerMm) {
        mutableStateOf(WelderProtocol.formatNumber(state.calXStepsPerMm))
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (!state.isConnectedReady) {
            item {
                IndustrialCard(borderColor = ArcAmber.copy(alpha = 0.6f)) {
                    Text(
                        text = "Connect to DoorWelder first to enable Home, Jog, and Origin controls.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ArcAmber,
                    )
                }
            }
        }

        // Homing & Machine Status Card
        item {
            IndustrialCard {
                SectionHeaderLabel(
                    title = "Machine Homing",
                    trailing = if (state.machineFlags.homed) "HOMED" else "NOT HOMED",
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(
                        onClick = onHome,
                        enabled = enabled,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ArcAmber,
                            contentColor = OnArcAmber,
                            disabledContainerColor = GunmetalElevated,
                            disabledContentColor = SteelDim,
                        ),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(64.dp)
                            .testTag("home_button"),
                    ) {
                        Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.action_home),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        )
                    }

                    OutlinedButton(
                        onClick = onRefreshStatus,
                        enabled = state.isConnectedReady && !state.isBusy,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (state.isConnectedReady && !state.isBusy) ArcCyan else SteelOutline),
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .testTag("setup_status_button"),
                    ) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = "Check machine status",
                            tint = if (state.isConnectedReady && !state.isBusy) ArcCyan else SteelDim,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "STATUS",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (state.isConnectedReady && !state.isBusy) ArcCyan else SteelDim,
                        )
                    }
                }
            }
        }

        // Glove-Friendly X/Y Jog Pad
        item {
            IndustrialCard {
                SectionHeaderLabel(
                    title = "X / Y Jog Pad",
                    trailing = "Step ${state.jogStepMm} mm",
                )

                // Step Selector: 1 / 10 / 100 mm
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    listOf(1, 10, 100).forEach { step ->
                        val selected = state.jogStepMm == step
                        Surface(
                            onClick = { onStepChange(step) },
                            color = if (selected) ArcCyan else GunmetalElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.5.dp, if (selected) ArcCyan else SteelOutline),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("jog_step_${step}_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$step mm",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) OnArcCyan else SteelWhite,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                // 3x3 directional pad
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        JogDirectionButton(
                            label = "+Y",
                            icon = Icons.Filled.ArrowUpward,
                            enabled = enabled,
                            onClick = { onJog('Y', state.jogStepMm.toDouble()) },
                            testTag = "jog_y_plus_button",
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        JogDirectionButton(
                            label = "-X",
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            enabled = enabled,
                            onClick = { onJog('X', -state.jogStepMm.toDouble()) },
                            testTag = "jog_x_minus_button",
                            modifier = Modifier.weight(1f),
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(74.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(BlueprintWell),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${state.jogStepMm}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = ArcCyan,
                                )
                                Text(
                                    text = "MM STEP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SteelMuted,
                                )
                            }
                        }

                        JogDirectionButton(
                            label = "+X",
                            icon = Icons.AutoMirrored.Filled.ArrowForward,
                            enabled = enabled,
                            onClick = { onJog('X', state.jogStepMm.toDouble()) },
                            testTag = "jog_x_plus_button",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        JogDirectionButton(
                            label = "-Y",
                            icon = Icons.Filled.ArrowDownward,
                            enabled = enabled,
                            onClick = { onJog('Y', -state.jogStepMm.toDouble()) },
                            testTag = "jog_y_minus_button",
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Save Origin Card
        item {
            IndustrialCard(
                borderColor = if (state.machineFlags.originSet) SignalGreen.copy(alpha = 0.7f) else SteelOutline,
            ) {
                SectionHeaderLabel(
                    title = "Workpiece Zero Point",
                    trailing = if (state.machineFlags.originSet) "ORIGIN SAVED" else "UNSET",
                )
                Text(
                    text = "Jog the torch directly over the door corner datum point, then save origin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SteelMuted,
                )
                Button(
                    onClick = onSaveOrigin,
                    enabled = enabled,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SignalGreenDark,
                        contentColor = SignalGreenBright,
                        disabledContainerColor = GunmetalElevated,
                        disabledContentColor = SteelDim,
                    ),
                    border = BorderStroke(
                        width = 1.5.dp,
                        color = if (enabled) SignalGreen else SteelOutline,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .testTag("save_origin_button"),
                ) {
                    Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(26.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.action_save_origin),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }

        // Expandable X-Axis Calibration Card (CAL,X,steps_per_mm)
        item {
            IndustrialCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { showCalibration = !showCalibration }
                        .testTag("toggle_calibration_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = ArcAmber,
                            modifier = Modifier.size(22.dp),
                        )
                        Column {
                            Text(
                                text = "X-AXIS CALIBRATION",
                                style = MaterialTheme.typography.labelLarge,
                                color = SteelWhite,
                            )
                            Text(
                                text = "CAL,X,${calInput.ifBlank { "?" }} steps/mm",
                                style = MaterialTheme.typography.labelSmall,
                                color = SteelMuted,
                            )
                        }
                    }
                    Icon(
                        imageVector = if (showCalibration) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (showCalibration) "Collapse calibration" else "Expand calibration",
                        tint = SteelMuted,
                    )
                }

                AnimatedVisibility(visible = showCalibration) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = calInput,
                            onValueChange = { calInput = it },
                            label = { Text("X steps per mm") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ArcAmber,
                                unfocusedBorderColor = SteelOutline,
                                focusedTextColor = SteelWhite,
                                unfocusedTextColor = SteelWhite,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calibration_x_input"),
                        )

                        Button(
                            onClick = {
                                val parsed = calInput.toDoubleOrNull()
                                if (parsed != null) onSendCalibrationX(parsed)
                            },
                            enabled = enabled && calInput.toDoubleOrNull()?.let { it > 0.0 } == true,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ArcAmber,
                                contentColor = OnArcAmber,
                                disabledContainerColor = GunmetalElevated,
                                disabledContentColor = SteelDim,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("send_calibration_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.action_save_calibration),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JogDirectionButton(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = GunmetalElevated,
            contentColor = SteelWhite,
            disabledContainerColor = GunmetalElevated.copy(alpha = 0.45f),
            disabledContentColor = SteelDim,
        ),
        border = BorderStroke(1.5.dp, if (enabled) SteelOutline else SteelOutline.copy(alpha = 0.3f)),
        contentPadding = PaddingValues(6.dp),
        modifier = modifier
            .height(74.dp)
            .testTag(testTag),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "Jog $label",
                tint = if (enabled) ArcAmber else SteelDim,
                modifier = Modifier.size(28.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) SteelWhite else SteelDim,
            )
        }
    }
}
