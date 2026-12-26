package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DimensionUnit
import com.example.model.DoorConfig
import com.example.model.FoldType
import com.example.ui.theme.ArcAmber
import com.example.ui.theme.ArcAmberBright
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.BlueprintGridLine
import com.example.ui.theme.BlueprintGridMajor
import com.example.ui.theme.BlueprintWell
import com.example.ui.theme.FoldLColor
import com.example.ui.theme.FoldTColor
import com.example.ui.theme.FoldZColor
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalGreenBright
import com.example.ui.theme.SteelOutline
import com.example.ui.theme.SteelWhite
import kotlin.math.min

fun foldColor(fold: FoldType): Color = when (fold) {
    FoldType.L -> FoldLColor
    FoldType.T -> FoldTColor
    FoldType.Z -> FoldZColor
}

/**
 * Scaled blueprint rendering of the steel door frame with four numbered 45° corner seams (1-4)
 * and optional two numbered centre member seams (5-6).
 */
@Composable
fun DoorBlueprintCanvas(
    config: DoorConfig,
    unit: DimensionUnit,
    activeSeam: Int = 0,
    completedSeams: Set<Int> = emptySet(),
    isWeldingOrDryRun: Boolean = false,
    canvasHeight: Dp = 300.dp,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val pulseTransition = rememberInfiniteTransition(label = "seam_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )

    val cdText = "Scaled door blueprint: ${unit.formatWithUnit(config.heightMm)} tall by " +
        "${unit.formatWithUnit(config.widthMm)} wide with ${config.totalSeams} numbered weld seams."

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(canvasHeight)
            .clip(RoundedCornerShape(12.dp))
            .background(BlueprintWell)
            .border(1.dp, SteelOutline, RoundedCornerShape(12.dp))
            .semantics { contentDescription = cdText },
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
        ) {
            drawBlueprintGrid()

            val safeL = config.heightMm.coerceAtLeast(100.0)
            val safeW = config.widthMm.coerceAtLeast(100.0)

            val labelPadLeft = 64f
            val labelPadRight = 32f
            val labelPadTop = 44f
            val labelPadBottom = 38f

            val availW = (size.width - labelPadLeft - labelPadRight).coerceAtLeast(60f)
            val availH = (size.height - labelPadTop - labelPadBottom).coerceAtLeast(60f)

            val scale = min(availW / safeW.toFloat(), availH / safeL.toFloat())
            val doorW = safeW.toFloat() * scale
            val doorH = safeL.toFloat() * scale
            val originX = labelPadLeft + (availW - doorW) / 2f
            val originY = labelPadTop + (availH - doorH) / 2f

            // Member thicknesses scaled proportionally, clamped for crisp visibility on small screens
            val minThick = 12f
            val maxThickH = (doorW * 0.34f).coerceAtLeast(minThick)
            val maxThickV = (doorH * 0.25f).coerceAtLeast(minThick)

            val leftStilePx = (config.leftStile.widthMm.toFloat() * scale).coerceIn(minThick, maxThickH)
            val rightStilePx = (config.rightStile.widthMm.toFloat() * scale).coerceIn(minThick, maxThickH)
            val topRailPx = (config.topRail.widthMm.toFloat() * scale).coerceIn(minThick, maxThickV)
            val bottomRailPx = (config.bottomRail.widthMm.toFloat() * scale).coerceIn(minThick, maxThickV)

            // Draw inner recessed door panel cavity
            drawRect(
                color = Color(0xFF0E1A26),
                topLeft = Offset(originX, originY),
                size = Size(doorW, doorH),
            )

            // Left Stile mitered polygon
            drawFrameMember(
                path = Path().apply {
                    moveTo(originX, originY)
                    lineTo(originX + leftStilePx, originY + topRailPx)
                    lineTo(originX + leftStilePx, originY + doorH - bottomRailPx)
                    lineTo(originX, originY + doorH)
                    close()
                },
                fold = config.leftStile.frontFold,
            )

            // Right Stile mitered polygon
            drawFrameMember(
                path = Path().apply {
                    moveTo(originX + doorW, originY)
                    lineTo(originX + doorW - rightStilePx, originY + topRailPx)
                    lineTo(originX + doorW - rightStilePx, originY + doorH - bottomRailPx)
                    lineTo(originX + doorW, originY + doorH)
                    close()
                },
                fold = config.rightStile.frontFold,
            )

            // Top Rail mitered polygon
            drawFrameMember(
                path = Path().apply {
                    moveTo(originX, originY)
                    lineTo(originX + doorW, originY)
                    lineTo(originX + doorW - rightStilePx, originY + topRailPx)
                    lineTo(originX + leftStilePx, originY + topRailPx)
                    close()
                },
                fold = config.topRail.frontFold,
            )

            // Bottom Rail mitered polygon
            drawFrameMember(
                path = Path().apply {
                    moveTo(originX, originY + doorH)
                    lineTo(originX + leftStilePx, originY + doorH - bottomRailPx)
                    lineTo(originX + doorW - rightStilePx, originY + doorH - bottomRailPx)
                    lineTo(originX + doorW, originY + doorH)
                    close()
                },
                fold = config.bottomRail.frontFold,
            )

            // Outer frame crisp perimeter
            drawRect(
                color = SteelWhite.copy(alpha = 0.85f),
                topLeft = Offset(originX, originY),
                size = Size(doorW, doorH),
                style = Stroke(width = 2.4f),
            )

            // Inner frame opening perimeter
            val innerW = (doorW - leftStilePx - rightStilePx).coerceAtLeast(1f)
            val innerH = (doorH - topRailPx - bottomRailPx).coerceAtLeast(1f)
            drawRect(
                color = ArcCyan.copy(alpha = 0.55f),
                topLeft = Offset(originX + leftStilePx, originY + topRailPx),
                size = Size(innerW, innerH),
                style = Stroke(width = 1.6f),
            )

            // Optional Centre Member + Seams 5 & 6
            val centrePx = (config.centreSection.widthMm.toFloat() * scale)
                .coerceIn(10f, (innerH * 0.45f).coerceAtLeast(10f))
            val centreTopY = originY + topRailPx + (innerH - centrePx) / 2f
            val centreBotY = centreTopY + centrePx

            if (config.centreEnabled) {
                val centreColor = foldColor(config.centreSection.frontFold)
                drawRect(
                    color = centreColor.copy(alpha = 0.24f),
                    topLeft = Offset(originX + leftStilePx, centreTopY),
                    size = Size(innerW, centrePx),
                )
                drawRect(
                    color = centreColor.copy(alpha = 0.9f),
                    topLeft = Offset(originX + leftStilePx, centreTopY),
                    size = Size(innerW, centrePx),
                    style = Stroke(width = 1.8f),
                )
                // Dashed centerline cue inside centre member
                drawLine(
                    color = centreColor.copy(alpha = 0.55f),
                    start = Offset(originX + leftStilePx, (centreTopY + centreBotY) / 2f),
                    end = Offset(originX + doorW - rightStilePx, (centreTopY + centreBotY) / 2f),
                    strokeWidth = 1.2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                )
            }

            // Draw seam lines and numbered badges
            // Seam 1: Top-Left 45° corner
            drawSeamLineAndBadge(
                number = 1,
                start = Offset(originX, originY),
                end = Offset(originX + leftStilePx, originY + topRailPx),
                badgeCenter = Offset(originX - 18f, originY - 12f),
                activeSeam = activeSeam,
                completedSeams = completedSeams,
                isRunning = isWeldingOrDryRun,
                pulseAlpha = pulseAlpha,
                textMeasurer = textMeasurer,
            )

            // Seam 2: Top-Right 45° corner
            drawSeamLineAndBadge(
                number = 2,
                start = Offset(originX + doorW, originY),
                end = Offset(originX + doorW - rightStilePx, originY + topRailPx),
                badgeCenter = Offset(originX + doorW + 18f, originY - 12f),
                activeSeam = activeSeam,
                completedSeams = completedSeams,
                isRunning = isWeldingOrDryRun,
                pulseAlpha = pulseAlpha,
                textMeasurer = textMeasurer,
            )

            // Seam 3: Bottom-Right 45° corner
            drawSeamLineAndBadge(
                number = 3,
                start = Offset(originX + doorW, originY + doorH),
                end = Offset(originX + doorW - rightStilePx, originY + doorH - bottomRailPx),
                badgeCenter = Offset(originX + doorW + 18f, originY + doorH + 12f),
                activeSeam = activeSeam,
                completedSeams = completedSeams,
                isRunning = isWeldingOrDryRun,
                pulseAlpha = pulseAlpha,
                textMeasurer = textMeasurer,
            )

            // Seam 4: Bottom-Left 45° corner
            drawSeamLineAndBadge(
                number = 4,
                start = Offset(originX, originY + doorH),
                end = Offset(originX + leftStilePx, originY + doorH - bottomRailPx),
                badgeCenter = Offset(originX - 18f, originY + doorH + 12f),
                activeSeam = activeSeam,
                completedSeams = completedSeams,
                isRunning = isWeldingOrDryRun,
                pulseAlpha = pulseAlpha,
                textMeasurer = textMeasurer,
            )

            if (config.centreEnabled) {
                // Seam 5: Centre Left vertical butt seam
                drawSeamLineAndBadge(
                    number = 5,
                    start = Offset(originX + leftStilePx, centreTopY),
                    end = Offset(originX + leftStilePx, centreBotY),
                    badgeCenter = Offset(originX + leftStilePx + 24f, (centreTopY + centreBotY) / 2f),
                    activeSeam = activeSeam,
                    completedSeams = completedSeams,
                    isRunning = isWeldingOrDryRun,
                    pulseAlpha = pulseAlpha,
                    textMeasurer = textMeasurer,
                )

                // Seam 6: Centre Right vertical butt seam
                drawSeamLineAndBadge(
                    number = 6,
                    start = Offset(originX + doorW - rightStilePx, centreTopY),
                    end = Offset(originX + doorW - rightStilePx, centreBotY),
                    badgeCenter = Offset(originX + doorW - rightStilePx - 24f, (centreTopY + centreBotY) / 2f),
                    activeSeam = activeSeam,
                    completedSeams = completedSeams,
                    isRunning = isWeldingOrDryRun,
                    pulseAlpha = pulseAlpha,
                    textMeasurer = textMeasurer,
                )
            }

            // Dimension callout: Width W (top)
            drawHorizontalDimension(
                x1 = originX,
                x2 = originX + doorW,
                y = originY - 22f,
                label = "W ${unit.formatWithUnit(config.widthMm)}",
                textMeasurer = textMeasurer,
            )

            // Dimension callout: Height L (left)
            drawVerticalDimension(
                x = originX - 28f,
                y1 = originY,
                y2 = originY + doorH,
                label = "L ${unit.formatValue(config.heightMm)}",
                subLabel = unit.shortLabel,
                textMeasurer = textMeasurer,
            )

            // Section fold code labels inside frame cavity
            val badgeStyle = TextStyle(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = SteelWhite.copy(alpha = 0.85f),
            )
            val topText = textMeasurer.measure("T:${config.topRail.frontFold.code}", badgeStyle)
            drawText(
                topText,
                topLeft = Offset(originX + doorW / 2f - topText.size.width / 2f, originY + topRailPx + 4f),
            )
            val botText = textMeasurer.measure("B:${config.bottomRail.frontFold.code}", badgeStyle)
            drawText(
                botText,
                topLeft = Offset(originX + doorW / 2f - botText.size.width / 2f, originY + doorH - bottomRailPx - botText.size.height - 4f),
            )
            val leftText = textMeasurer.measure("L:${config.leftStile.frontFold.code}", badgeStyle)
            drawText(
                leftText,
                topLeft = Offset(originX + leftStilePx + 4f, originY + doorH * 0.25f - leftText.size.height / 2f),
            )
            val rightText = textMeasurer.measure("R:${config.rightStile.frontFold.code}", badgeStyle)
            drawText(
                rightText,
                topLeft = Offset(originX + doorW - rightStilePx - rightText.size.width - 4f, originY + doorH * 0.25f - rightText.size.height / 2f),
            )
            if (config.centreEnabled) {
                val cText = textMeasurer.measure("C:${config.centreSection.frontFold.code} ${unit.formatValue(config.centreSection.widthMm)}", badgeStyle)
                drawText(
                    cText,
                    topLeft = Offset(
                        originX + doorW / 2f - cText.size.width / 2f,
                        centreTopY - cText.size.height - 4f,
                    ),
                )
            }
        }
    }
}

private fun DrawScope.drawBlueprintGrid() {
    val minorStep = 28f
    var x = 0f
    var col = 0
    while (x <= size.width) {
        drawLine(
            color = if (col % 4 == 0) BlueprintGridMajor else BlueprintGridLine,
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = if (col % 4 == 0) 1.2f else 0.7f,
        )
        x += minorStep
        col++
    }
    var y = 0f
    var row = 0
    while (y <= size.height) {
        drawLine(
            color = if (row % 4 == 0) BlueprintGridMajor else BlueprintGridLine,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = if (row % 4 == 0) 1.2f else 0.7f,
        )
        y += minorStep
        row++
    }
}

private fun DrawScope.drawFrameMember(path: Path, fold: FoldType) {
    val tint = foldColor(fold)
    drawPath(path = path, color = tint.copy(alpha = 0.20f))
    drawPath(path = path, color = tint.copy(alpha = 0.72f), style = Stroke(width = 1.2f))
}

private fun DrawScope.drawSeamLineAndBadge(
    number: Int,
    start: Offset,
    end: Offset,
    badgeCenter: Offset,
    activeSeam: Int,
    completedSeams: Set<Int>,
    isRunning: Boolean,
    pulseAlpha: Float,
    textMeasurer: TextMeasurer,
) {
    val isActive = number == activeSeam
    val isCompleted = completedSeams.contains(number)

    val lineColor = when {
        isActive -> ArcAmberBright
        isCompleted -> SignalGreenBright
        else -> ArcAmber
    }
    val strokeW = when {
        isActive -> 7f
        isCompleted -> 4.5f
        else -> 3.6f
    }

    if (isActive && isRunning) {
        drawLine(
            color = ArcAmber.copy(alpha = 0.45f * pulseAlpha),
            start = start,
            end = end,
            strokeWidth = 14f,
            cap = StrokeCap.Round,
        )
    }

    drawLine(
        color = lineColor,
        start = start,
        end = end,
        strokeWidth = strokeW,
        cap = StrokeCap.Round,
    )

    val clampedBadge = Offset(
        x = badgeCenter.x.coerceIn(16f, size.width - 16f),
        y = badgeCenter.y.coerceIn(16f, size.height - 16f),
    )

    val badgeRadius = if (isActive) 13f else 11.5f
    if (isActive && isRunning) {
        drawCircle(
            color = ArcAmber.copy(alpha = 0.35f * pulseAlpha),
            radius = badgeRadius + 5f,
            center = clampedBadge,
        )
    }
    drawCircle(
        color = when {
            isActive -> ArcAmber
            isCompleted -> SignalGreen
            else -> Color(0xFF152230)
        },
        radius = badgeRadius,
        center = clampedBadge,
    )
    drawCircle(
        color = when {
            isActive -> ArcAmberBright
            isCompleted -> SignalGreenBright
            else -> ArcAmber
        },
        radius = badgeRadius,
        center = clampedBadge,
        style = Stroke(width = 1.8f),
    )

    val numText = textMeasurer.measure(
        text = number.toString(),
        style = TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = if (isActive || isCompleted) Color(0xFF0A0F14) else SteelWhite,
        ),
    )
    drawText(
        numText,
        topLeft = Offset(
            clampedBadge.x - numText.size.width / 2f,
            clampedBadge.y - numText.size.height / 2f,
        ),
    )
}

private fun DrawScope.drawHorizontalDimension(
    x1: Float,
    x2: Float,
    y: Float,
    label: String,
    textMeasurer: TextMeasurer,
) {
    drawLine(ArcCyan.copy(alpha = 0.8f), Offset(x1, y), Offset(x2, y), strokeWidth = 1.4f)
    drawLine(ArcCyan.copy(alpha = 0.8f), Offset(x1, y - 5f), Offset(x1, y + 6f), strokeWidth = 1.4f)
    drawLine(ArcCyan.copy(alpha = 0.8f), Offset(x2, y - 5f), Offset(x2, y + 6f), strokeWidth = 1.4f)

    val measured = textMeasurer.measure(
        text = label,
        style = TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            color = ArcCyan,
        ),
    )
    val tx = ((x1 + x2) / 2f - measured.size.width / 2f).coerceIn(4f, size.width - measured.size.width - 4f)
    val ty = (y - measured.size.height - 2f).coerceAtLeast(0f)
    drawRect(
        color = BlueprintWell.copy(alpha = 0.88f),
        topLeft = Offset(tx - 4f, ty - 1f),
        size = Size(measured.size.width + 8f, measured.size.height + 2f),
    )
    drawText(measured, topLeft = Offset(tx, ty))
}

private fun DrawScope.drawVerticalDimension(
    x: Float,
    y1: Float,
    y2: Float,
    label: String,
    subLabel: String,
    textMeasurer: TextMeasurer,
) {
    drawLine(ArcCyan.copy(alpha = 0.8f), Offset(x, y1), Offset(x, y2), strokeWidth = 1.4f)
    drawLine(ArcCyan.copy(alpha = 0.8f), Offset(x - 5f, y1), Offset(x + 6f, y1), strokeWidth = 1.4f)
    drawLine(ArcCyan.copy(alpha = 0.8f), Offset(x - 5f, y2), Offset(x + 6f, y2), strokeWidth = 1.4f)

    val measured = textMeasurer.measure(
        text = "$label\n$subLabel",
        style = TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 9.5.sp,
            lineHeight = 11.sp,
            color = ArcCyan,
        ),
    )
    val ty = ((y1 + y2) / 2f - measured.size.height / 2f).coerceIn(4f, size.height - measured.size.height - 4f)
    drawRect(
        color = BlueprintWell.copy(alpha = 0.9f),
        topLeft = Offset((x - measured.size.width / 2f - 4f).coerceAtLeast(0f), ty - 2f),
        size = Size(measured.size.width + 8f, measured.size.height + 4f),
    )
    drawText(measured, topLeft = Offset((x - measured.size.width / 2f).coerceAtLeast(2f), ty))
}

/** Crisp cross-section steel profile glyph for L, T, and Z folds. */
@Composable
fun FoldProfileGlyph(
    fold: FoldType,
    color: Color = foldColor(fold),
    sizeDp: Dp = 24.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(sizeDp)) {
        val stroke = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Square, join = StrokeJoin.Miter)
        val w = size.width
        val h = size.height
        val pad = w * 0.18f
        val path = when (fold) {
            FoldType.L -> Path().apply {
                moveTo(pad, pad)
                lineTo(pad, h - pad)
                lineTo(w - pad, h - pad)
            }
            FoldType.T -> Path().apply {
                moveTo(pad, pad + 2f)
                lineTo(w - pad, pad + 2f)
                moveTo(w / 2f, pad + 2f)
                lineTo(w / 2f, h - pad)
            }
            FoldType.Z -> Path().apply {
                moveTo(pad, pad + 1f)
                lineTo(w / 2f, pad + 1f)
                lineTo(w / 2f, h - pad - 1f)
                lineTo(w - pad, h - pad - 1f)
            }
        }
        drawPath(path = path, color = color, style = stroke)
    }
}
