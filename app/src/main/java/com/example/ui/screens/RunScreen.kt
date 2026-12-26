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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DoorConfig
import com.example.model.DoorSeamInfo
import com.example.model.RunPhase
import com.example.protocol.WelderProtocol
import com.example.ui.WelderUiState
import com.example.ui.components.DoorBlueprintCanvas
import com.example.ui.components.IndustrialCard
import com.example.ui.components.SectionHeaderLabel
import com.example.ui.theme.ArcAmber
import com.example.ui.theme.ArcAmberBright
import com.example.ui.theme.ArcAmberDark
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.GunmetalElevated
import com.example.ui.theme.HazardRed
import com.example.ui.theme.OnArcAmber
import com.example.ui.theme.OnArcCyan
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalGreenBright
import com.example.ui.theme.SignalGreenDark
import com.example.ui.theme.SteelDim
import com.example.ui.theme.SteelMuted
import com.example.ui.theme.SteelOutline
import com.example.ui.theme.SteelWhite
import kotlin.math.roundToInt

@Composable
fun RunScreen(
    state: WelderUiState,
    onDryRun: () -> Unit,
    onStartWeld: () -> Unit,
    onSpeedChange: (Double) -> Unit,
    onApplySpeed: () -> Unit,
    onStitchChange: (weldMm: Double, gapMm: Double) -> Unit,
    onApplyStitch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cfg = state.doorConfig
    val activeSeams = remember(cfg.centreEnabled) { DoorSeamInfo.activeSeams(cfg.centreEnabled) }
    val totalSeams = state.totalSeams.coerceAtLeast(cfg.totalSeams)
    val progress = if (totalSeams > 0) {
        (state.completedSeams.size.toFloat() / totalSeams.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    var showStartConfirm by rememberSaveable { mutableStateOf(false) }
    var stitchWeldText by remember(cfg.stitchWeldMm) {
        mutableStateOf(WelderProtocol.formatNumber(if (cfg.stitchWeldMm > 0.0) cfg.stitchWeldMm else 25.0))
    }
    var stitchGapText by remember(cfg.stitchGapMm) {
        mutableStateOf(WelderProtocol.formatNumber(if (cfg.stitchGapMm > 0.0) cfg.stitchGapMm else 50.0))
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Live Seam Progress & Phase Card
        item {
            IndustrialCard(
                borderColor = when (state.runPhase) {
                    RunPhase.WELDING -> ArcAmber
                    RunPhase.DRY_RUNNING -> ArcCyan
                    RunPhase.COMPLETED -> SignalGreen
                    RunPhase.STOPPED, RunPhase.ERROR -> HazardRed
                    else -> SteelOutline
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = state.runPhase.label.uppercase(),
                            style = MaterialTheme.typography.headlineSmall,
                            color = when (state.runPhase) {
                                RunPhase.WELDING -> ArcAmberBright
                                RunPhase.DRY_RUNNING -> ArcCyan
                                RunPhase.COMPLETED -> SignalGreenBright
                                RunPhase.STOPPED, RunPhase.ERROR -> HazardRed
                                else -> SteelWhite
                            },
                        )
                        Text(
                            text = "${state.unit.formatValue(cfg.heightMm)} × ${state.unit.formatWithUnit(cfg.widthMm)}  •  ${cfg.combination.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SteelMuted,
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${state.currentSeam} / $totalSeams",
                            style = MaterialTheme.typography.displaySmall,
                            color = if (state.runPhase == RunPhase.WELDING) ArcAmberBright else ArcCyan,
                        )
                        Text(
                            text = "SEAMS",
                            style = MaterialTheme.typography.labelSmall,
                            color = SteelMuted,
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { progress },
                    color = if (state.runPhase == RunPhase.WELDING) ArcAmber else SignalGreenBright,
                    trackColor = GunmetalElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp)),
                )

                DoorBlueprintCanvas(
                    config = cfg,
                    unit = state.unit,
                    activeSeam = state.currentSeam,
                    completedSeams = state.completedSeams,
                    isWeldingOrDryRun = state.runPhase == RunPhase.DRY_RUNNING || state.runPhase == RunPhase.WELDING,
                    canvasHeight = 230.dp,
                )
            }
        }

        // Two-Stage Safety Interlocked Controls: DRY RUN -> START WELD
        item {
            IndustrialCard {
                SectionHeaderLabel(
                    title = "Cycle Controls",
                    trailing = if (state.isDryRunVerified) "DRY RUN VERIFIED" else "DRY RUN REQUIRED",
                )

                // Step 1: Dry Run
                Button(
                    onClick = onDryRun,
                    enabled = state.canDryRun,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArcCyan,
                        contentColor = OnArcCyan,
                        disabledContainerColor = GunmetalElevated,
                        disabledContentColor = SteelDim,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .testTag("dry_run_button"),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.action_dry_run),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }

                // Step 2: Start Weld (Unlocked ONLY after successful Dry Run)
                Button(
                    onClick = { showStartConfirm = true },
                    enabled = state.canStartWeld,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArcAmber,
                        contentColor = OnArcAmber,
                        disabledContainerColor = GunmetalElevated,
                        disabledContentColor = SteelDim,
                    ),
                    border = if (state.canStartWeld) BorderStroke(2.dp, ArcAmberBright) else BorderStroke(1.dp, SteelOutline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .testTag("start_weld_button"),
                ) {
                    Icon(
                        imageVector = if (state.isDryRunVerified) Icons.Filled.Whatshot else Icons.Filled.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.action_start_weld),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (state.isDryRunVerified) Icons.Filled.VerifiedUser else Icons.Filled.Lock,
                        contentDescription = null,
                        tint = if (state.isDryRunVerified) SignalGreenBright else SteelDim,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = when {
                            !state.isConnectedReady -> "Connect to DoorWelder to run a cycle."
                            state.isBusy -> "Motion controls are locked while machine is busy."
                            state.isDryRunVerified -> "Dry run passed for current door dimensions. Tap START WELD to confirm."
                            else -> "START WELD unlocks automatically after a successful DRY RUN."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.isDryRunVerified) SignalGreenBright else SteelMuted,
                    )
                }
            }
        }

        // Weld Speed Settings (2 to 20 mm/s)
        item {
            IndustrialCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Speed, contentDescription = null, tint = ArcAmber, modifier = Modifier.size(20.dp))
                        Text(
                            text = "WELD SPEED",
                            style = MaterialTheme.typography.labelLarge,
                            color = SteelMuted,
                        )
                    }
                    Text(
                        text = "${WelderProtocol.formatNumber(cfg.weldSpeedMmPerS)} mm/s",
                        style = MaterialTheme.typography.headlineSmall,
                        color = ArcAmberBright,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { onSpeedChange(cfg.weldSpeedMmPerS - 1.0) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(0.dp),
                        border = BorderStroke(1.dp, SteelOutline),
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("speed_minus_button"),
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease speed", tint = SteelWhite)
                    }

                    Slider(
                        value = cfg.weldSpeedMmPerS.toFloat(),
                        onValueChange = { onSpeedChange(it.roundToInt().toDouble()) },
                        valueRange = DoorConfig.MIN_SPEED_MM_S.toFloat()..DoorConfig.MAX_SPEED_MM_S.toFloat(),
                        steps = 17,
                        colors = SliderDefaults.colors(
                            thumbColor = ArcAmber,
                            activeTrackColor = ArcAmber,
                            inactiveTrackColor = GunmetalElevated,
                        ),
                        modifier = Modifier.weight(1f),
                    )

                    OutlinedButton(
                        onClick = { onSpeedChange(cfg.weldSpeedMmPerS + 1.0) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(0.dp),
                        border = BorderStroke(1.dp, SteelOutline),
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("speed_plus_button"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase speed", tint = SteelWhite)
                    }
                }

                OutlinedButton(
                    onClick = onApplySpeed,
                    enabled = state.motionEnabled,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (state.motionEnabled) ArcAmber else SteelOutline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("apply_speed_button"),
                ) {
                    Text(
                        text = "SEND SPEED,${WelderProtocol.formatNumber(cfg.weldSpeedMmPerS)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (state.motionEnabled) ArcAmberBright else SteelDim,
                    )
                }
            }
        }

        // Stitch Settings (STITCH,weld_mm,gap_mm; 0,0 = Continuous)
        item {
            IndustrialCard {
                SectionHeaderLabel(
                    title = "Stitch Mode",
                    trailing = if (cfg.isContinuousWeld) "CONTINUOUS (0,0)" else "STITCH",
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Continuous Weld",
                            style = MaterialTheme.typography.titleMedium,
                            color = SteelWhite,
                        )
                        Text(
                            text = "Sends STITCH,0,0 for solid full-length seams",
                            style = MaterialTheme.typography.bodySmall,
                            color = SteelMuted,
                        )
                    }
                    Switch(
                        checked = cfg.isContinuousWeld,
                        onCheckedChange = { continuous ->
                            if (continuous) {
                                onStitchChange(0.0, 0.0)
                            } else {
                                val w = stitchWeldText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 25.0
                                val g = stitchGapText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 50.0
                                onStitchChange(w, g)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OnArcAmber,
                            checkedTrackColor = ArcAmber,
                        ),
                        modifier = Modifier.testTag("continuous_stitch_switch"),
                    )
                }

                if (!cfg.isContinuousWeld) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = stitchWeldText,
                            onValueChange = { raw ->
                                stitchWeldText = raw
                                val w = raw.toDoubleOrNull()
                                if (w != null && w >= 0.0) {
                                    onStitchChange(w, cfg.stitchGapMm)
                                }
                            },
                            label = { Text("Weld (mm)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ArcAmber,
                                unfocusedBorderColor = SteelOutline,
                                focusedTextColor = SteelWhite,
                                unfocusedTextColor = SteelWhite,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stitch_weld_input"),
                        )

                        OutlinedTextField(
                            value = stitchGapText,
                            onValueChange = { raw ->
                                stitchGapText = raw
                                val g = raw.toDoubleOrNull()
                                if (g != null && g >= 0.0) {
                                    onStitchChange(cfg.stitchWeldMm, g)
                                }
                            },
                            label = { Text("Gap (mm)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ArcAmber,
                                unfocusedBorderColor = SteelOutline,
                                focusedTextColor = SteelWhite,
                                unfocusedTextColor = SteelWhite,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stitch_gap_input"),
                        )
                    }
                }

                OutlinedButton(
                    onClick = onApplyStitch,
                    enabled = state.motionEnabled,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (state.motionEnabled) ArcCyan else SteelOutline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("apply_stitch_button"),
                ) {
                    Text(
                        text = "SEND ${WelderProtocol.stitch(cfg.stitchWeldMm, cfg.stitchGapMm).trim()}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (state.motionEnabled) ArcCyan else SteelDim,
                    )
                }
            }
        }

        // Numbered Seam Checklist
        item {
            IndustrialCard {
                SectionHeaderLabel(
                    title = "Seam Sequence",
                    trailing = "${state.completedSeams.size} / $totalSeams done",
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    activeSeams.forEach { seam ->
                        val isActive = state.currentSeam == seam.number &&
                            (state.runPhase == RunPhase.DRY_RUNNING || state.runPhase == RunPhase.WELDING)
                        val isDone = state.completedSeams.contains(seam.number)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    when {
                                        isActive -> ArcAmberDark
                                        isDone -> SignalGreenDark
                                        else -> GunmetalElevated
                                    },
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isActive -> ArcAmber
                                            isDone -> SignalGreen
                                            else -> SteelOutline
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isDone) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Complete",
                                        tint = SignalGreenDark,
                                        modifier = Modifier.size(18.dp),
                                    )
                                } else {
                                    Text(
                                        text = seam.number.toString(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isActive) OnArcAmber else SteelWhite,
                                    )
                                }
                            }
                            Text(
                                text = seam.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = when {
                                    isActive -> ArcAmberBright
                                    isDone -> SignalGreenBright
                                    else -> SteelWhite
                                },
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = when {
                                    isActive -> "ACTIVE"
                                    isDone -> "DONE"
                                    else -> "WAIT"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    isActive -> ArcAmberBright
                                    isDone -> SignalGreenBright
                                    else -> SteelDim
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showStartConfirm) {
        AlertDialog(
            onDismissRequest = { showStartConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = "Confirm live weld",
                    tint = ArcAmber,
                    modifier = Modifier.size(36.dp),
                )
            },
            title = {
                Text(
                    text = "Confirm Live Weld",
                    style = MaterialTheme.typography.headlineMedium,
                    color = SteelWhite,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Ensure clamps are locked, shielding gas is open, and all personnel are wearing eye protection.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SteelWhite,
                    )
                    Surface(
                        color = GunmetalElevated,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Door: ${WelderProtocol.formatNumber(cfg.heightMm)} × ${WelderProtocol.formatNumber(cfg.widthMm)} mm",
                                style = MaterialTheme.typography.labelMedium,
                                color = ArcCyan,
                            )
                            Text(
                                text = "Seams: ${cfg.totalSeams} (${cfg.combination.label})",
                                style = MaterialTheme.typography.labelMedium,
                                color = SteelWhite,
                            )
                            Text(
                                text = "Speed: ${WelderProtocol.formatNumber(cfg.weldSpeedMmPerS)} mm/s",
                                style = MaterialTheme.typography.labelMedium,
                                color = SteelWhite,
                            )
                            Text(
                                text = if (cfg.isContinuousWeld) {
                                    "Mode: Continuous (0,0)"
                                } else {
                                    "Mode: Stitch ${WelderProtocol.formatNumber(cfg.stitchWeldMm)} / ${WelderProtocol.formatNumber(cfg.stitchGapMm)} mm"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = SteelWhite,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showStartConfirm = false
                        onStartWeld()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ArcAmber, contentColor = OnArcAmber),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("confirm_start_weld_button"),
                ) {
                    Icon(Icons.Filled.Whatshot, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("START WELD", style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showStartConfirm = false },
                    modifier = Modifier.height(52.dp),
                ) {
                    Text("CANCEL", color = SteelMuted, style = MaterialTheme.typography.labelLarge)
                }
            },
        )
    }
}
