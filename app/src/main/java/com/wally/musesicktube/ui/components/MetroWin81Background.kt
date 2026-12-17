package com.wally.musesicktube.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.wally.musesicktube.model.MetroThemeVariant
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MetroWin81StartBackground(
    variant: MetroThemeVariant,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier,
    darkScrimAlpha: Float = 0.24f
) {
    val infiniteTransition = rememberInfiniteTransition(label = "win81_bg_drift")
    val drift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "win81_drift_phase"
    )
    val phase = if (animationsEnabled) drift else 0f

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            when (variant) {
                MetroThemeVariant.WIN81_ORBS -> drawWin81Orbs(phase)
                MetroThemeVariant.WIN81_FLORAL -> drawWin81Ribbons(phase, isFloral = true)
                MetroThemeVariant.WIN81_FACETS -> drawWin81Facets(phase)
                MetroThemeVariant.WIN81_STRIPES -> drawWin81Stripes(phase)
                MetroThemeVariant.WIN81_TEAL -> drawWin81Ribbons(phase, isTeal = true)
                else -> drawWin81Ribbons(phase)
            }
        }
        if (darkScrimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = darkScrimAlpha + 0.14f),
                            0.45f to Color.Black.copy(alpha = darkScrimAlpha),
                            1.0f to Color.Black.copy(alpha = darkScrimAlpha + 0.22f)
                        )
                    )
            )
        }
    }
}

private fun DrawScope.drawWin81Ribbons(
    phase: Float,
    isFloral: Boolean = false,
    isTeal: Boolean = false
) {
    val w = size.width
    val h = size.height
    val dx = sin(phase) * w * 0.018f
    val dy = cos(phase) * h * 0.015f

    val bgCols = when {
        isTeal -> listOf(Color(0xFF042126), Color(0xFF084852), Color(0xFF0B6674), Color(0xFF04252B))
        isFloral -> listOf(Color(0xFF21052D), Color(0xFF4A0E58), Color(0xFF6B1478), Color(0xFF260535))
        else -> listOf(Color(0xFF1E0536), Color(0xFF421072), Color(0xFF5D1796), Color(0xFF280646))
    }
    drawRect(brush = Brush.linearGradient(colors = bgCols, start = Offset.Zero, end = Offset(w, h)))

    val c1 = when {
        isTeal -> Color(0xFF00B7C3).copy(alpha = 0.36f)
        isFloral -> Color(0xFFE040FB).copy(alpha = 0.30f)
        else -> Color(0xFF8B2FC9).copy(alpha = 0.42f)
    }
    val c2 = when {
        isTeal -> Color(0xFF4DE0EB).copy(alpha = 0.22f)
        isFloral -> Color(0xFFF48FB1).copy(alpha = 0.22f)
        else -> Color(0xFFB54CFF).copy(alpha = 0.24f)
    }

    listOf(Triple(0.18f, c1, 0.22f), Triple(0.36f, c2, 0.16f), Triple(0.56f, c1, 0.24f)).forEachIndexed { idx, (startYFrac, col, bandFrac) ->
        val shift = (if (idx % 2 == 0) 1f else -1f) * dx
        val bandH = h * bandFrac
        val path = Path().apply {
            moveTo(-w * 0.15f, h * startYFrac + dy)
            cubicTo(w * 0.25f + shift, h * (startYFrac - 0.14f) - dy, w * 0.62f - shift, h * (startYFrac + 0.16f) + dy, w * 1.15f, h * (startYFrac - 0.26f) - dy)
            lineTo(w * 1.15f, h * (startYFrac - 0.26f) + bandH - dy)
            cubicTo(w * 0.62f - shift, h * (startYFrac + 0.16f) + bandH * 1.15f + dy, w * 0.25f + shift, h * (startYFrac - 0.14f) + bandH * 0.88f - dy, -w * 0.15f, h * startYFrac + bandH + dy)
            close()
        }
        drawPath(path = path, brush = Brush.horizontalGradient(listOf(col.copy(alpha = col.alpha * 0.35f), col, col.copy(alpha = col.alpha * 0.25f))))
    }

    for (i in 0..2) {
        val yFrac = 0.24f + i * 0.25f
        val linePath = Path().apply {
            moveTo(-w * 0.1f, h * yFrac + dy * 0.6f)
            cubicTo(w * 0.30f + dx, h * (yFrac - 0.13f), w * 0.68f - dx, h * (yFrac + 0.14f), w * 1.1f, h * (yFrac - 0.24f))
        }
        drawPath(path = linePath, color = Color.White.copy(alpha = 0.14f - i * 0.03f), style = Stroke(width = 2.4f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawWin81Orbs(phase: Float) {
    val w = size.width
    val h = size.height
    drawRect(brush = Brush.linearGradient(listOf(Color(0xFF18052F), Color(0xFF320C5D), Color(0xFF4A1480), Color(0xFF1D0636)), Offset.Zero, Offset(w, h)))
    val dx = sin(phase) * w * 0.025f
    val dy = cos(phase) * h * 0.02f
    listOf(
        Triple(Offset(w * 0.22f + dx, h * 0.28f + dy), w * 0.34f, Color(0xFFB366FF).copy(alpha = 0.24f)),
        Triple(Offset(w * 0.78f - dx, h * 0.40f - dy), w * 0.38f, Color(0xFF8258FF).copy(alpha = 0.22f)),
        Triple(Offset(w * 0.45f + dx * 0.7f, h * 0.80f), w * 0.36f, Color(0xFFD56BFF).copy(alpha = 0.18f))
    ).forEach { (center, radius, color) ->
        drawCircle(brush = Brush.radialGradient(listOf(color, Color.Transparent), center = center, radius = radius), radius = radius, center = center)
    }
}

private fun DrawScope.drawWin81Facets(phase: Float) {
    val w = size.width
    val h = size.height
    val dx = sin(phase) * w * 0.012f
    drawRect(brush = Brush.linearGradient(listOf(Color(0xFF1B0635), Color(0xFF3B116B), Color(0xFF581B94)), Offset.Zero, Offset(w, h)))
    val polys = listOf(
        Triple(Offset(0f, 0f), Offset(w * 0.55f + dx, 0f), Offset(w * 0.22f, h * 0.45f)) to Color(0xFFAB47BC).copy(alpha = 0.24f),
        Triple(Offset(w * 0.55f + dx, 0f), Offset(w, 0f), Offset(w * 0.72f, h * 0.42f)) to Color(0xFF8E24AA).copy(alpha = 0.20f),
        Triple(Offset(w * 0.22f, h * 0.45f), Offset(w * 0.72f, h * 0.42f), Offset(w * 0.48f - dx, h * 0.88f)) to Color(0xFFCE93D8).copy(alpha = 0.16f)
    )
    polys.forEach { (pts, color) ->
        val p = Path().apply {
            moveTo(pts.first.x, pts.first.y)
            lineTo(pts.second.x, pts.second.y)
            lineTo(pts.third.x, pts.third.y)
            close()
        }
        drawPath(p, color)
    }
}

private fun DrawScope.drawWin81Stripes(phase: Float) {
    val w = size.width
    val h = size.height
    val shift = sin(phase) * w * 0.02f
    drawRect(brush = Brush.linearGradient(listOf(Color(0xFF130A36), Color(0xFF281A6E), Color(0xFF3A2898)), Offset.Zero, Offset(w, h)))
    for (i in -3..12) {
        val x = i * (w / 7f) + shift
        drawLine(
            color = Color(0xFFA594FF).copy(alpha = if (i % 2 == 0) 0.14f else 0.08f),
            start = Offset(x, -h * 0.1f),
            end = Offset(x + w * 0.45f, h * 1.1f),
            strokeWidth = if (i % 3 == 0) 42f else 18f
        )
    }
}
