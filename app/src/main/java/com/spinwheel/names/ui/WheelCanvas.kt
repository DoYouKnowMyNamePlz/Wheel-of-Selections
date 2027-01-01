package com.spinwheel.names.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.drawText
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spinwheel.names.model.SpinSegment
import com.spinwheel.names.model.readableTextColor
import com.spinwheel.names.util.TickPlayer
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** Returns the index of the segment currently under the top pointer for the given rotation (degrees). */
fun segmentAtPointer(rotation: Float, segmentCount: Int): Int {
    if (segmentCount <= 0) return -1
    val sweep = 360f / segmentCount
    val localAngle = ((-rotation % 360f) + 360f) % 360f
    return (floor(localAngle / sweep).toInt() % segmentCount)
}

/** Target rotation that lands [winningIndex] under the pointer, after several full turns. */
fun computeTargetRotation(
    currentRotation: Float,
    winningIndex: Int,
    segmentCount: Int,
    turns: Int,
    jitterFraction: Float,
): Float {
    val sweep = 360f / segmentCount
    val jitter = jitterFraction * sweep
    val desired = 360f * turns - (winningIndex + 0.5f) * sweep + jitter
    val delta = ((desired - currentRotation) % 360f + 360f) % 360f
    return currentRotation + turns * 360f + delta
}

@Composable
fun WheelView(
    segments: List<SpinSegment>,
    rotation: Float,
    isSpinning: Boolean,
    soundEnabled: Boolean,
    darkTheme: Boolean = false,
    tickPlayer: TickPlayer,
    onSpin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    var lastTickIndex by remember { mutableIntStateOf(-1) }

    LaunchedEffect(Unit) {
        snapshotFlow { rotation }.collect { angle ->
            val idx = segmentAtPointer(angle, segments.size)
            if (isSpinning && soundEnabled && idx != lastTickIndex && idx >= 0) {
                tickPlayer.tick()
            }
            lastTickIndex = idx
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .pointerInput(segments.isNotEmpty(), isSpinning) {
                detectTapGestures {
                    if (segments.isNotEmpty() && !isSpinning) onSpin()
                }
            }
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f + 10.dp.toPx()
        val radius = minOf(size.width, size.height) * 0.41f

        drawWheelShadow(cx, cy, radius)
        if (segments.isEmpty()) {
            drawEmptyWheel(cx, cy, radius, textMeasurer)
        } else {
            drawWheel(cx, cy, radius, rotation, segments, textMeasurer, density)
        }
        drawPointer(cx, cy, radius, darkTheme)
        drawCenterButton(cx, cy, radius, isSpinning, textMeasurer, density)
    }
}

private fun DrawScope.drawWheelShadow(cx: Float, cy: Float, radius: Float) {
    val offsetY = 10.dp.toPx()
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x66000000), Color(0x33000000), Color(0x00000000)),
            center = Offset(cx, cy + offsetY),
            radius = radius * 1.16f,
        ),
        radius = radius * 1.16f,
        center = Offset(cx, cy + offsetY),
    )
}

private fun DrawScope.drawWheel(
    cx: Float,
    cy: Float,
    radius: Float,
    rotation: Float,
    segments: List<SpinSegment>,
    textMeasurer: TextMeasurer,
    density: Density,
) {
    val count = segments.size
    val sweep = 360f / count
    val baseAngle = -90f + rotation
    val bounds = Size(radius * 2f, radius * 2f)
    val topLeft = Offset(cx - radius, cy - radius)
    val dividerWidth = 2.dp.toPx()
    val textRadius = radius * 0.70f
    val maxTextLength = radius * 0.54f
    val maxTextHeight = (2f * textRadius * kotlin.math.sin(Math.toRadians((sweep / 2f).toDouble()))).toFloat() * 0.78f

    for (i in 0 until count) {
        val start = baseAngle + i * sweep
        val segment = segments[i]
        drawArc(
            color = Color(segment.color),
            startAngle = start,
            sweepAngle = sweep,
            useCenter = true,
            topLeft = topLeft,
            size = bounds,
        )
    }

    // White radial dividers, matching the reference wheel
    for (i in 0 until count) {
        val angle = Math.toRadians((baseAngle + i * sweep).toDouble())
        drawLine(
            color = Color.White,
            start = Offset(cx, cy),
            end = Offset(cx + radius * cos(angle).toFloat(), cy + radius * sin(angle).toFloat()),
            strokeWidth = dividerWidth,
        )
    }

    // Subtle white rim around the whole wheel
    drawCircle(
        color = Color.White,
        radius = radius,
        center = Offset(cx, cy),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()),
    )

    // Labels oriented radially, reading from center outward
    for (i in 0 until count) {
        val mid = baseAngle + (i + 0.5f) * sweep
        val segment = segments[i]
        var fontSize = (radius * 0.085f / density.density).sp
        var textStyle = TextStyle(
            color = readableTextColor(segment.color),
            fontSize = fontSize,
            fontWeight = FontWeight.SemiBold,
        )
        var layout = textMeasurer.measure(segment.name, textStyle)
        if (layout.size.width > maxTextLength) {
            fontSize = (fontSize.value * (maxTextLength / layout.size.width)).coerceAtLeast(9f).sp
            textStyle = textStyle.copy(fontSize = fontSize)
            layout = textMeasurer.measure(segment.name, textStyle)
        }
        if (layout.size.height > maxTextHeight) {
            fontSize = (fontSize.value * (maxTextHeight / layout.size.height)).coerceAtLeast(8f).sp
            textStyle = textStyle.copy(fontSize = fontSize)
            layout = textMeasurer.measure(segment.name, textStyle)
        }
        val angle = Math.toRadians(mid.toDouble())
        val tx = cx + textRadius * cos(angle).toFloat()
        val ty = cy + textRadius * sin(angle).toFloat()
        // Rotate around the label's center (save/restore handled by rotate) to avoid transform drift.
        rotate(degrees = mid, pivot = Offset(tx, ty)) {
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(tx - layout.size.width / 2f, ty - layout.size.height / 2f),
            )
        }
    }
}

private fun DrawScope.drawEmptyWheel(
    cx: Float,
    cy: Float,
    radius: Float,
    textMeasurer: TextMeasurer,
) {
    drawCircle(
        color = Color(0xFF3B8FC4),
        radius = radius,
        center = Offset(cx, cy),
    )
    drawCircle(
        color = Color.White,
        radius = radius,
        center = Offset(cx, cy),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()),
    )
    val style = TextStyle(color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    val layout = textMeasurer.measure("Add names to spin", style)
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(cx - layout.size.width / 2f, cy + radius * 0.26f),
    )
}

private fun DrawScope.drawPointer(cx: Float, cy: Float, radius: Float, darkTheme: Boolean) {
    val pinRadius = radius * 0.075f
    val pinCy = cy - radius - pinRadius * 1.35f
    val tipY = cy - radius + 6.dp.toPx()

    val path = Path().apply {
        moveTo(cx - pinRadius * 0.85f, pinCy + pinRadius * 0.4f)
        lineTo(cx + pinRadius * 0.85f, pinCy + pinRadius * 0.4f)
        lineTo(cx, tipY)
        close()
    }
    val pointerFill = if (darkTheme) Color(0xFF1A1A1A) else Color(0xFF0D0D0D)
    val stroke = if (darkTheme) androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()) else null
    drawPath(path, color = pointerFill)
    drawCircle(color = pointerFill, radius = pinRadius, center = Offset(cx, pinCy))
    if (stroke != null) {
        drawPath(path, color = Color.White, style = stroke)
        drawCircle(color = Color.White, radius = pinRadius, center = Offset(cx, pinCy), style = stroke)
    }
    // Small hole, like the pin in the reference image
    drawCircle(
        color = if (darkTheme) Color(0xFF2E8BC0) else Color(0xFF287FB6),
        radius = pinRadius * 0.32f,
        center = Offset(cx, pinCy),
    )
}

private fun DrawScope.drawCenterButton(
    cx: Float,
    cy: Float,
    radius: Float,
    isSpinning: Boolean,
    textMeasurer: TextMeasurer,
    density: Density,
) {
    val side = radius * 0.28f
    val half = side / 2f
    val topLeft = Offset(cx - half, cy - half)
    drawRect(
        color = Color(0xFF232F3E),
        topLeft = topLeft,
        size = Size(side, side),
    )
    drawRect(
        color = Color.White,
        topLeft = topLeft,
        size = Size(side, side),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()),
    )
    val dotRadius = (side * 0.065f).coerceAtLeast(3.dp.toPx())
    drawCircle(
        color = Color.White,
        radius = dotRadius,
        center = Offset(cx, cy - side * 0.22f),
    )
    val label = if (isSpinning) "..." else "SPIN"
    val style = TextStyle(
        color = Color.White,
        fontSize = (side * 0.22f / density.density).sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.sp,
    )
    val layout = textMeasurer.measure(label, style)
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(cx - layout.size.width / 2f, cy + side * 0.06f),
    )
}
