package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DoorDesignEntity
import com.example.model.DimensionUnit
import com.example.model.DoorConfig
import com.example.model.FoldCombination
import com.example.model.FoldType
import com.example.model.SectionConfig
import com.example.protocol.WelderProtocol
import com.example.ui.WelderUiState
import com.example.ui.components.DoorBlueprintCanvas
import com.example.ui.components.FoldProfileGlyph
import com.example.ui.components.IndustrialCard
import com.example.ui.components.SectionHeaderLabel
import com.example.ui.components.foldColor
import com.example.ui.theme.ArcAmber
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanDark
import com.example.ui.theme.BlueprintWell
import com.example.ui.theme.GunmetalElevated
import com.example.ui.theme.HazardRed
import com.example.ui.theme.HazardRedBright
import com.example.ui.theme.HazardRedContainer
import com.example.ui.theme.OnArcAmber
import com.example.ui.theme.OnArcCyan
import com.example.ui.theme.SignalGreenBright
import com.example.ui.theme.SteelDim
import com.example.ui.theme.SteelMuted
import com.example.ui.theme.SteelOutline
import com.example.ui.theme.SteelWhite

@Composable
fun DoorScreen(
    state: WelderUiState,
    onUnitChange: (DimensionUnit) -> Unit,
    onHeightMmChange: (Double) -> Unit,
    onWidthMmChange: (Double) -> Unit,
    onCombinationChange: (FoldCombination) -> Unit,
    onUpdateSection: (id: String, front: FoldType, reverse: FoldType, widthMm: Double) -> Unit,
    onCentreEnabledChange: (Boolean) -> Unit,
    onSaveDesign: (String) -> Unit,
    onLoadDesign: (DoorDesignEntity) -> Unit,
    onDeleteDesign: (Long) -> Unit,
    onSendJob: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cfg = state.doorConfig
    val unit = state.unit
    val validationError = cfg.validationError

    var showSaveDialog by rememberSaveable { mutableStateOf(false) }
    var saveName by rememberSaveable { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<DoorDesignEntity?>(null) }

    // Keep text input buffers synced with unit switches & loaded designs
    var heightText by remember(unit, cfg.heightMm) { mutableStateOf(unit.formatValue(cfg.heightMm)) }
    var widthText by remember(unit, cfg.widthMm) { mutableStateOf(unit.formatValue(cfg.widthMm)) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Scaled Door Blueprint Card
        item {
            IndustrialCard(contentPadding = PaddingValues(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionHeaderLabel(
                        title = "Door Seam Blueprint",
                        trailing = "${cfg.totalSeams} SEAMS (${if (cfg.centreEnabled) "4 CORNER + 2 CENTRE" else "4 CORNER 45°"})",
                        modifier = Modifier.weight(1f),
                    )
                }

                DoorBlueprintCanvas(
                    config = cfg,
                    unit = unit,
                    activeSeam = state.currentSeam,
                    completedSeams = state.completedSeams,
                    canvasHeight = 290.dp,
                )

                // Exact ASCII JOB command preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(BlueprintWell)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "TX: ${WelderProtocol.jobFromConfig(cfg).trim()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ArcCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (cfg.hasAsymmetricStiles || cfg.hasAsymmetricRails) {
                    Text(
                        text = "Note: Per-section widths differ. JOB command sends Left Stile (${WelderProtocol.formatNumber(cfg.effectiveStileMm)} mm) & Top Rail (${WelderProtocol.formatNumber(cfg.effectiveRailMm)} mm); all section profiles are saved locally.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ArcAmber,
                    )
                }
            }
        }

        // Dimensions & Unit Switch Card
        item {
            IndustrialCard {
                SectionHeaderLabel(
                    title = "Overall Door Dimensions",
                    trailing = "Always sent in mm",
                )

                // Unit Switch: mm / inch / ft
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DimensionUnit.entries.forEach { u ->
                        val selected = u == unit
                        Surface(
                            onClick = { onUnitChange(u) },
                            color = if (selected) ArcCyan else GunmetalElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.5.dp, if (selected) ArcCyan else SteelOutline),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("unit_${u.name.lowercase()}_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = u.shortLabel.uppercase(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) OnArcCyan else SteelWhite,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { raw ->
                            heightText = raw
                            val parsed = raw.toDoubleOrNull()
                            if (parsed != null && parsed > 0.0) {
                                onHeightMmChange(unit.toMm(parsed))
                            }
                        },
                        label = { Text("Height L (${unit.shortLabel})") },
                        supportingText = { Text("Max ${unit.formatWithUnit(DoorConfig.MAX_HEIGHT_MM)}") },
                        singleLine = true,
                        isError = cfg.heightMm <= 0.0 || cfg.heightMm > DoorConfig.MAX_HEIGHT_MM,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = fieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("door_height_input"),
                    )

                    OutlinedTextField(
                        value = widthText,
                        onValueChange = { raw ->
                            widthText = raw
                            val parsed = raw.toDoubleOrNull()
                            if (parsed != null && parsed > 0.0) {
                                onWidthMmChange(unit.toMm(parsed))
                            }
                        },
                        label = { Text("Width W (${unit.shortLabel})") },
                        supportingText = { Text("Max ${unit.formatWithUnit(DoorConfig.MAX_WIDTH_MM)}") },
                        singleLine = true,
                        isError = cfg.widthMm <= 0.0 || cfg.widthMm > DoorConfig.MAX_WIDTH_MM,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = fieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("door_width_input"),
                    )
                }

                if (validationError != null) {
                    Surface(
                        color = HazardRedContainer,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, HazardRed),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = validationError,
                            style = MaterialTheme.typography.bodySmall,
                            color = HazardRedBright,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }
        }

        // Fold Combination Quick Presets (L+T, Z+Z, T+Z)
        item {
            IndustrialCard {
                SectionHeaderLabel(
                    title = "Fold Combination",
                    trailing = "3 Fold Options",
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    listOf(FoldCombination.LT, FoldCombination.ZZ, FoldCombination.TZ).forEach { combo ->
                        val selected = cfg.combination == combo
                        Surface(
                            onClick = { onCombinationChange(combo) },
                            color = if (selected) ArcAmber else GunmetalElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, if (selected) ArcAmber else SteelOutline),
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp)
                                .testTag("combo_${combo.code.replace("+", "_")}_button"),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    FoldProfileGlyph(
                                        fold = combo.stileFold,
                                        color = if (selected) OnArcAmber else foldColor(combo.stileFold),
                                        sizeDp = 18.dp,
                                    )
                                    Text(
                                        text = "+",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) OnArcAmber else SteelMuted,
                                    )
                                    FoldProfileGlyph(
                                        fold = combo.railFold,
                                        color = if (selected) OnArcAmber else foldColor(combo.railFold),
                                        sizeDp = 18.dp,
                                    )
                                }
                                Text(
                                    text = combo.label,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) OnArcAmber else SteelWhite,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Per-Section Fold Pattern & Dimensions (including Opposite/Reverse Side pattern selection)
        item {
            SectionHeaderLabel(
                title = "Section Profiles & Reverse Side",
                trailing = "Reverse dims TBD",
            )
        }

        item {
            SectionProfileCard(
                section = cfg.leftStile,
                onUpdate = { front, rev, w -> onUpdateSection("left_stile", front, rev, w) },
            )
        }
        item {
            SectionProfileCard(
                section = cfg.rightStile,
                onUpdate = { front, rev, w -> onUpdateSection("right_stile", front, rev, w) },
            )
        }
        item {
            SectionProfileCard(
                section = cfg.topRail,
                onUpdate = { front, rev, w -> onUpdateSection("top_rail", front, rev, w) },
            )
        }
        item {
            SectionProfileCard(
                section = cfg.bottomRail,
                onUpdate = { front, rev, w -> onUpdateSection("bottom_rail", front, rev, w) },
            )
        }

        // Centre Member Card
        item {
            IndustrialCard(
                borderColor = if (cfg.centreEnabled) ArcAmber.copy(alpha = 0.65f) else SteelOutline,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CENTRE MEMBER",
                            style = MaterialTheme.typography.titleLarge,
                            color = SteelWhite,
                        )
                        Text(
                            text = "Adds seams 5 & 6 (default 150 mm)",
                            style = MaterialTheme.typography.bodySmall,
                            color = SteelMuted,
                        )
                    }
                    Switch(
                        checked = cfg.centreEnabled,
                        onCheckedChange = onCentreEnabledChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OnArcAmber,
                            checkedTrackColor = ArcAmber,
                        ),
                        modifier = Modifier.testTag("centre_member_switch"),
                    )
                }

                if (cfg.centreEnabled) {
                    SectionProfileControls(
                        section = cfg.centreSection,
                        onUpdate = { front, rev, w -> onUpdateSection("centre", front, rev, w) },
                    )
                }
            }
        }

        // Action Buttons: Send Job & Save Design
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onSendJob,
                    enabled = state.motionEnabled && validationError == null,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArcAmber,
                        contentColor = OnArcAmber,
                        disabledContainerColor = GunmetalElevated,
                        disabledContentColor = SteelDim,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .testTag("send_job_button"),
                ) {
                    Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.action_send_job),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }

                OutlinedButton(
                    onClick = {
                        saveName = "${WelderProtocol.formatNumber(cfg.heightMm)}x${WelderProtocol.formatNumber(cfg.widthMm)} ${cfg.combination.code}"
                        showSaveDialog = true
                    },
                    enabled = validationError == null,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ArcCyan),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_design_button"),
                ) {
                    Icon(Icons.Filled.BookmarkAdd, contentDescription = null, tint = ArcCyan, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_save_design),
                        style = MaterialTheme.typography.labelLarge,
                        color = ArcCyan,
                    )
                }
            }
        }

        // Saved Door Designs List
        item {
            SectionHeaderLabel(
                title = "Saved Door Designs",
                trailing = "${state.savedDesigns.size} saved",
            )
        }

        if (state.savedDesigns.isEmpty()) {
            item {
                IndustrialCard(borderColor = SteelOutline.copy(alpha = 0.5f)) {
                    Text(
                        text = "No saved door designs yet. Configure a door and tap Save Design to reuse it later.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SteelMuted,
                    )
                }
            }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.savedDesigns.forEach { design ->
                        SavedDesignRow(
                            design = design,
                            unit = unit,
                            onLoad = { onLoadDesign(design) },
                            onDelete = { pendingDelete = design },
                        )
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text("Save Door Design", style = MaterialTheme.typography.headlineSmall, color = SteelWhite)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Saves dimensions, all section fold patterns (front & reverse), centre member, speed, and stitch settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SteelMuted,
                    )
                    OutlinedTextField(
                        value = saveName,
                        onValueChange = { saveName = it },
                        label = { Text("Design Name") },
                        singleLine = true,
                        colors = fieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_design_name_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveDesign(saveName)
                        showSaveDialog = false
                    },
                    enabled = saveName.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = ArcAmber, contentColor = OnArcAmber),
                    modifier = Modifier.testTag("confirm_save_design_button"),
                ) {
                    Text("SAVE", style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("CANCEL", color = SteelMuted)
                }
            },
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text("Delete Design?", style = MaterialTheme.typography.headlineSmall, color = SteelWhite)
            },
            text = {
                Text(
                    text = "Remove \"${target.name}\" from saved door designs?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SteelMuted,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteDesign(target.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HazardRed, contentColor = SteelWhite),
                    modifier = Modifier.testTag("confirm_delete_design_button"),
                ) {
                    Text("DELETE", style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("CANCEL", color = SteelMuted)
                }
            },
        )
    }
}

@Composable
private fun SectionProfileCard(
    section: SectionConfig,
    onUpdate: (front: FoldType, reverse: FoldType, widthMm: Double) -> Unit,
) {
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
                FoldProfileGlyph(fold = section.frontFold, sizeDp = 22.dp)
                Text(
                    text = section.label.uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    color = SteelWhite,
                )
            }
            Text(
                text = "${WelderProtocol.formatNumber(section.widthMm)} mm",
                style = MaterialTheme.typography.labelMedium,
                color = foldColor(section.frontFold),
            )
        }
        SectionProfileControls(section = section, onUpdate = onUpdate)
    }
}

@Composable
private fun SectionProfileControls(
    section: SectionConfig,
    onUpdate: (front: FoldType, reverse: FoldType, widthMm: Double) -> Unit,
) {
    var widthText by remember(section.id, section.widthMm) {
        mutableStateOf(WelderProtocol.formatNumber(section.widthMm))
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Front side 3 fold options (L, T, Z)
        Text(
            text = "Front Fold Pattern",
            style = MaterialTheme.typography.bodySmall,
            color = SteelMuted,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FoldType.entries.forEach { fold ->
                val selected = section.frontFold == fold
                val tint = foldColor(fold)
                Surface(
                    onClick = {
                        val defaultWidth = if (section.id == "centre") section.widthMm else fold.defaultWidthMm
                        onUpdate(fold, section.reverseFold, defaultWidth)
                    },
                    color = if (selected) tint.copy(alpha = 0.22f) else GunmetalElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) tint else SteelOutline),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("${section.id}_front_${fold.code}"),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FoldProfileGlyph(fold = fold, color = if (selected) tint else SteelMuted, sizeDp = 18.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (section.id == "centre") fold.code else "${fold.code} (${fold.defaultWidthMm.toInt()})",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) SteelWhite else SteelMuted,
                        )
                    }
                }
            }
        }

        // Editable width in mm with quick +/- buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { onUpdate(section.frontFold, section.reverseFold, (section.widthMm - 1.0).coerceAtLeast(10.0)) },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(0.dp),
                border = BorderStroke(1.dp, SteelOutline),
                modifier = Modifier
                    .size(52.dp)
                    .testTag("${section.id}_width_minus"),
            ) {
                Icon(Icons.Filled.Remove, contentDescription = "Decrease width", tint = SteelWhite)
            }

            OutlinedTextField(
                value = widthText,
                onValueChange = { raw ->
                    widthText = raw
                    val parsed = raw.toDoubleOrNull()
                    if (parsed != null && parsed > 0.0) {
                        onUpdate(section.frontFold, section.reverseFold, parsed)
                    }
                },
                label = { Text("Width (mm)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = fieldColors(),
                modifier = Modifier
                    .weight(1f)
                    .testTag("${section.id}_width_input"),
            )

            OutlinedButton(
                onClick = { onUpdate(section.frontFold, section.reverseFold, (section.widthMm + 1.0).coerceAtMost(600.0)) },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(0.dp),
                border = BorderStroke(1.dp, SteelOutline),
                modifier = Modifier
                    .size(52.dp)
                    .testTag("${section.id}_width_plus"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Increase width", tint = SteelWhite)
            }
        }

        // Opposite / Reverse side fold pattern (dimensions to be added later)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Other side:",
                style = MaterialTheme.typography.bodySmall,
                color = SteelMuted,
            )
            FoldType.entries.forEach { fold ->
                val selected = section.reverseFold == fold
                val tint = foldColor(fold)
                Surface(
                    onClick = { onUpdate(section.frontFold, fold, section.widthMm) },
                    color = if (selected) ArcCyanDark else GunmetalElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (selected) tint else SteelOutline),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("${section.id}_rev_${fold.code}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FoldProfileGlyph(fold = fold, color = if (selected) tint else SteelDim, sizeDp = 14.dp)
                        Text(
                            text = fold.code,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) SteelWhite else SteelMuted,
                        )
                    }
                }
            }
            Surface(
                color = BlueprintWell,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, SteelOutline.copy(alpha = 0.6f)),
            ) {
                Text(
                    text = "Dims later",
                    style = MaterialTheme.typography.labelSmall,
                    color = SteelDim,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun SavedDesignRow(
    design: DoorDesignEntity,
    unit: DimensionUnit,
    onLoad: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, SteelOutline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = design.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = SteelWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${unit.formatValue(design.heightMm)} × ${unit.formatWithUnit(design.widthMm)}  •  " +
                        "${design.combinationCode}" +
                        if (design.centreEnabled) "  •  Centre ${WelderProtocol.formatNumber(design.centreWidthMm)} mm" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalGreenBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            OutlinedButton(
                onClick = onLoad,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, ArcCyan),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("load_design_${design.id}"),
            ) {
                Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = ArcCyan, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Load", color = ArcCyan, style = MaterialTheme.typography.labelLarge)
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_design_${design.id}"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Delete ${design.name}",
                    tint = HazardRedBright,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = ArcAmber,
    unfocusedBorderColor = SteelOutline,
    errorBorderColor = HazardRed,
    focusedLabelColor = ArcAmber,
    unfocusedLabelColor = SteelMuted,
    focusedTextColor = SteelWhite,
    unfocusedTextColor = SteelWhite,
)
