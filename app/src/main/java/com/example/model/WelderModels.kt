package com.example.model

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class AppDestination(val route: String, val label: String) {
    CONNECT("connect", "Connect"),
    SETUP("setup", "Setup"),
    DOOR("door", "Door"),
    RUN("run", "Run"),
}

enum class DimensionUnit(val shortLabel: String, val mmPerUnit: Double, val decimals: Int) {
    MM("mm", 1.0, 0),
    INCH("in", 25.4, 2),
    FT("ft", 304.8, 3);

    fun fromMm(mm: Double): Double = mm / mmPerUnit

    fun toMm(value: Double): Double = value * mmPerUnit

    fun formatValue(mm: Double): String {
        val converted = fromMm(mm)
        return when (this) {
            MM -> if (abs(converted - converted.roundToInt()) < 0.05) {
                converted.roundToInt().toString()
            } else {
                String.format(Locale.US, "%.1f", converted)
            }
            INCH -> String.format(Locale.US, "%.2f", converted)
            FT -> String.format(Locale.US, "%.3f", converted)
        }
    }

    fun formatWithUnit(mm: Double): String = "${formatValue(mm)} $shortLabel"
}

enum class FoldType(
    val code: String,
    val displayName: String,
    val defaultWidthMm: Double,
) {
    L("L", "L-Fold", 67.0),
    T("T", "T-Fold", 67.0),
    Z("Z", "Z-Fold", 50.0);

    companion object {
        fun fromCode(code: String): FoldType =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: L
    }
}

enum class FoldCombination(
    val code: String,
    val label: String,
    val stileFold: FoldType,
    val railFold: FoldType,
) {
    LT("L+T", "L + T", FoldType.L, FoldType.T),
    ZZ("Z+Z", "Z + Z", FoldType.Z, FoldType.Z),
    TZ("T+Z", "T + Z", FoldType.T, FoldType.Z),
    CUSTOM("CUSTOM", "Custom", FoldType.L, FoldType.T);

    companion object {
        fun fromCode(code: String): FoldCombination =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: LT
    }
}

data class SectionConfig(
    val id: String,
    val label: String,
    val frontFold: FoldType,
    val reverseFold: FoldType,
    val widthMm: Double,
) {
    fun withFrontFold(newFold: FoldType, updateWidthToDefault: Boolean = true): SectionConfig =
        copy(
            frontFold = newFold,
            widthMm = if (updateWidthToDefault) newFold.defaultWidthMm else widthMm,
        )
}

data class DoorConfig(
    val heightMm: Double = 2032.0,
    val widthMm: Double = 711.0,
    val combination: FoldCombination = FoldCombination.LT,
    val leftStile: SectionConfig = SectionConfig("left_stile", "Left Stile", FoldType.L, FoldType.T, FoldType.L.defaultWidthMm),
    val rightStile: SectionConfig = SectionConfig("right_stile", "Right Stile", FoldType.L, FoldType.T, FoldType.L.defaultWidthMm),
    val topRail: SectionConfig = SectionConfig("top_rail", "Top Rail", FoldType.T, FoldType.L, FoldType.T.defaultWidthMm),
    val bottomRail: SectionConfig = SectionConfig("bottom_rail", "Bottom Rail", FoldType.T, FoldType.L, FoldType.T.defaultWidthMm),
    val centreEnabled: Boolean = false,
    val centreSection: SectionConfig = SectionConfig("centre", "Centre Member", FoldType.T, FoldType.Z, DEFAULT_CENTRE_MM),
    val weldSpeedMmPerS: Double = 8.0,
    val stitchWeldMm: Double = 0.0,
    val stitchGapMm: Double = 0.0,
) {
    val totalSeams: Int get() = if (centreEnabled) 6 else 4

    val isContinuousWeld: Boolean get() = stitchWeldMm <= 0.0 && stitchGapMm <= 0.0

    val effectiveStileMm: Double get() = leftStile.widthMm
    val effectiveRailMm: Double get() = topRail.widthMm
    val effectiveCentreMm: Double get() = if (centreEnabled) centreSection.widthMm else 0.0

    val hasAsymmetricStiles: Boolean
        get() = abs(leftStile.widthMm - rightStile.widthMm) > 0.05 || leftStile.frontFold != rightStile.frontFold

    val hasAsymmetricRails: Boolean
        get() = abs(topRail.widthMm - bottomRail.widthMm) > 0.05 || topRail.frontFold != bottomRail.frontFold

    val validationError: String?
        get() = when {
            heightMm <= 0.0 -> "Door height L must be greater than 0."
            heightMm > MAX_HEIGHT_MM -> "Door height L exceeds the machine limit of 2286 mm (90 in / 7.5 ft)."
            widthMm <= 0.0 -> "Door width W must be greater than 0."
            widthMm > MAX_WIDTH_MM -> "Door width W exceeds the machine limit of 762 mm (30 in / 2.5 ft)."
            leftStile.widthMm <= 0.0 || rightStile.widthMm <= 0.0 -> "Stile widths must be greater than 0 mm."
            topRail.widthMm <= 0.0 || bottomRail.widthMm <= 0.0 -> "Rail widths must be greater than 0 mm."
            leftStile.widthMm + rightStile.widthMm >= widthMm ->
                "Combined left and right stile widths must be smaller than door width W."
            topRail.widthMm + bottomRail.widthMm >= heightMm ->
                "Combined top and bottom rail widths must be smaller than door height L."
            centreEnabled && centreSection.widthMm <= 0.0 ->
                "Centre member width must be greater than 0 mm when enabled."
            centreEnabled && topRail.widthMm + bottomRail.widthMm + centreSection.widthMm >= heightMm ->
                "Top rail, bottom rail, and centre member exceed door height L."
            else -> null
        }

    fun applyCombination(combo: FoldCombination): DoorConfig {
        if (combo == FoldCombination.CUSTOM) return copy(combination = combo)
        return copy(
            combination = combo,
            leftStile = leftStile.withFrontFold(combo.stileFold, true).copy(reverseFold = combo.railFold),
            rightStile = rightStile.withFrontFold(combo.stileFold, true).copy(reverseFold = combo.railFold),
            topRail = topRail.withFrontFold(combo.railFold, true).copy(reverseFold = combo.stileFold),
            bottomRail = bottomRail.withFrontFold(combo.railFold, true).copy(reverseFold = combo.stileFold),
        )
    }

    /** Creates a stable fingerprint of geometry sent in JOB command so edits reset Dry Run safely. */
    fun jobSignature(): String = listOf(
        heightMm.roundToInt(),
        widthMm.roundToInt(),
        effectiveStileMm.roundToInt(),
        effectiveRailMm.roundToInt(),
        effectiveCentreMm.roundToInt(),
    ).joinToString(",")

    companion object {
        const val MAX_HEIGHT_MM = 2286.0
        const val MAX_WIDTH_MM = 762.0
        const val DEFAULT_CENTRE_MM = 150.0
        const val MIN_SPEED_MM_S = 2.0
        const val MAX_SPEED_MM_S = 20.0
    }
}

data class MachineStatusFlags(
    val homed: Boolean = false,
    val originSet: Boolean = false,
    val jobLoaded: Boolean = false,
    val dryRunDone: Boolean = false,
)

enum class BleConnectionState(val label: String) {
    DISCONNECTED("Disconnected"),
    SCANNING("Scanning"),
    CONNECTING("Connecting"),
    DISCOVERING("Finding UART Service"),
    NEGOTIATING_MTU("Negotiating MTU"),
    READY("Connected & Ready"),
    ERROR("Connection Error"),
}

enum class RunPhase(val label: String) {
    IDLE("Ready"),
    HOMING("Homing Axes"),
    JOGGING("Jogging"),
    SETTING_ORIGIN("Saving Origin"),
    SENDING_JOB("Sending Job"),
    DRY_RUNNING("Dry Run Active"),
    WELDING("Welding Active"),
    CONFIGURING("Updating Settings"),
    STOPPED("Stopped"),
    COMPLETED("Complete"),
    ERROR("Error"),
}

data class ScannedBleDevice(
    val address: String,
    val name: String,
    val rssi: Int,
    val isTargetDevice: Boolean,
    val hasNusService: Boolean,
)

enum class LogDirection { TX, RX, SYS, ERR }

data class ConsoleLogEntry(
    val id: Long,
    val timestampLabel: String,
    val direction: LogDirection,
    val message: String,
)

data class SeamDescriptor(
    val number: Int,
    val shortLabel: String,
    val description: String,
)

object DoorSeamInfo {
    val fourCornerSeams = listOf(
        SeamDescriptor(1, "S1", "Top-Left 45° Miter"),
        SeamDescriptor(2, "S2", "Top-Right 45° Miter"),
        SeamDescriptor(3, "S3", "Bottom-Right 45° Miter"),
        SeamDescriptor(4, "S4", "Bottom-Left 45° Miter"),
    )

    val centreSeams = listOf(
        SeamDescriptor(5, "S5", "Centre Left Seam"),
        SeamDescriptor(6, "S6", "Centre Right Seam"),
    )

    fun activeSeams(centreEnabled: Boolean): List<SeamDescriptor> =
        if (centreEnabled) fourCornerSeams + centreSeams else fourCornerSeams
}
