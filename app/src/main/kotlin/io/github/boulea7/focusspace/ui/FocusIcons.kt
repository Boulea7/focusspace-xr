package io.github.boulea7.focusspace.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.boulea7.focusspace.core.SoundChannel
import io.github.boulea7.focusspace.tokens.FocusTokens
import kotlin.math.sin

/**
 * Original monochrome line glyphs for the five soundscape channels and the
 * brand mark. All icons are drawn with Compose Canvas (no emoji, no third-party
 * icon pack); the tint is supplied by the caller so selected / enabled states
 * can recolor them.
 */
@Composable
fun ChannelGlyph(
    channel: SoundChannel,
    tint: Color,
    modifier: Modifier = Modifier,
    iconSize: Dp = 26.dp,
) {
    Canvas(modifier = modifier.size(iconSize)) {
        val stroke = Stroke(width = this.size.minDimension * 0.085f, cap = StrokeCap.Round)
        when (channel) {
            SoundChannel.RAIN -> drawRain(tint, stroke)
            SoundChannel.BIRDS -> drawBirds(tint, stroke)
            SoundChannel.WIND -> drawWind(tint, stroke)
            SoundChannel.WHITE -> drawWhiteNoise(tint)
            SoundChannel.BROWN -> drawBrownNoise(tint, stroke)
        }
    }
}

/** Compact original wooden-fish brand tile mark for the top bar. */
@Composable
fun BrandWoodfishMark(modifier: Modifier = Modifier, size: Dp = 34.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = size.toPx()
        val h = size.toPx()
        // Warm wood body.
        drawOval(
            brush = FocusTokens.WoodBrush,
            topLeft = Offset(w * 0.08f, h * 0.20f),
            size = Size(w * 0.84f, h * 0.66f),
        )
        // Top highlight.
        drawArc(
            color = Color.White.copy(alpha = 0.55f),
            startAngle = 200f,
            sweepAngle = 120f,
            useCenter = false,
            topLeft = Offset(w * 0.16f, h * 0.26f),
            size = Size(w * 0.68f, h * 0.52f),
            style = Stroke(width = w * 0.05f, cap = StrokeCap.Round),
        )
        // Carved mouth slit.
        drawLine(
            color = FocusTokens.WoodSlit,
            start = Offset(w * 0.24f, h * 0.62f),
            end = Offset(w * 0.78f, h * 0.58f),
            strokeWidth = w * 0.07f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawRain(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    // Cloud arc.
    val cloud = Path().apply {
        moveTo(w * 0.20f, h * 0.46f)
        cubicTo(w * 0.18f, h * 0.30f, w * 0.34f, h * 0.24f, w * 0.44f, h * 0.32f)
        cubicTo(w * 0.50f, h * 0.18f, w * 0.72f, h * 0.20f, w * 0.74f, h * 0.36f)
        cubicTo(w * 0.88f, h * 0.38f, w * 0.88f, h * 0.52f, w * 0.74f, h * 0.52f)
        lineTo(w * 0.26f, h * 0.52f)
        cubicTo(w * 0.20f, h * 0.52f, w * 0.18f, h * 0.50f, w * 0.20f, h * 0.46f)
        close()
    }
    drawPath(cloud, color, style = Stroke(width = stroke.width, cap = StrokeCap.Round))
    // Three rain drops.
    listOf(0.32f, 0.50f, 0.68f).forEachIndexed { i, x ->
        val y0 = h * (0.60f + (i % 2) * 0.05f)
        drawLine(
            color = color,
            start = Offset(w * x, y0),
            end = Offset(w * (x - 0.05f), y0 + h * 0.16f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawBirds(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    // Two simple flying-bird arcs (original glyph, not a brand asset).
    drawBirdArc(color, stroke, cx = w * 0.36f, cy = h * 0.42f, span = w * 0.26f)
    drawBirdArc(color, stroke, cx = w * 0.66f, cy = h * 0.60f, span = w * 0.22f)
}

private fun DrawScope.drawBirdArc(color: Color, stroke: Stroke, cx: Float, cy: Float, span: Float) {
    val path = Path().apply {
        moveTo(cx - span / 2, cy)
        cubicTo(cx - span * 0.25f, cy - span * 0.55f, cx - span * 0.08f, cy - span * 0.12f, cx, cy)
        cubicTo(cx + span * 0.08f, cy - span * 0.12f, cx + span * 0.25f, cy - span * 0.55f, cx + span / 2, cy)
    }
    drawPath(path, color, style = Stroke(width = stroke.width, cap = StrokeCap.Round))
}

private fun DrawScope.drawWind(color: Color, stroke: Stroke) {
    val w = size.width
    val h = size.height
    val lines = listOf(0.30f to 0.78f, 0.52f to 0.90f, 0.74f to 0.70f)
    lines.forEachIndexed { i, (yFrac, endFrac) ->
        val y = h * yFrac
        val path = Path().apply {
            moveTo(w * 0.12f, y)
            val mid = w * (0.12f + (endFrac - 0.12f) * 0.55f)
            cubicTo(mid, y - h * 0.10f * (if (i == 1) -1f else 1f), w * endFrac, y, w * endFrac, y)
        }
        drawPath(path, color, style = Stroke(width = stroke.width, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawWhiteNoise(color: Color) {
    // Dense irregular waveform bars (white noise = high energy across bands).
    val w = size.width
    val h = size.height
    val bars = 11
    val barW = w / bars * 0.42f
    val seed = floatArrayOf(0.30f, 0.72f, 0.45f, 0.90f, 0.55f, 0.80f, 0.38f, 0.88f, 0.62f, 0.48f, 0.78f)
    for (i in 0 until bars) {
        val bh = h * seed[i]
        val x = w * (i + 0.5f) / bars - barW / 2
        drawRoundRect(
            color = color,
            topLeft = Offset(x, h / 2 - bh / 2),
            size = Size(barW, bh),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(barW / 2, barW / 2),
        )
    }
}

private fun DrawScope.drawBrownNoise(color: Color, stroke: Stroke) {
    // Smooth low-frequency wave (brown noise = integrated, rumbling).
    // NOTE: the loop fraction must be computed in Float. `i / steps` with two
    // Int operands is integer division and was always 0 for i in 0..40, so all
    // 41 path points collapsed onto y = h/2 and the glyph rendered as a
    // round-capped horizontal dash (the store detail-7 source frame defect).
    val w = size.width
    val h = size.height
    val path = Path()
    val steps = 40
    for (i in 0..steps) {
        val t = i.toFloat() / steps
        val x = w * t
        val y = h / 2 + sin(t * Math.PI.toFloat() * 2f) * h * 0.28f +
            sin(t * Math.PI.toFloat() * 5f) * h * 0.07f
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, color, style = Stroke(width = stroke.width * 1.15f, cap = StrokeCap.Round))
}
