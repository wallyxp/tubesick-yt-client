package com.wally.musesicktube.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.wally.musesicktube.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class AquaBubbleSpec(
    val xFrac: Float,
    val yOffsetFrac: Float,
    val radiusDp: Float,
    val speedMult: Float,
    val swayAmplitude: Float,
    val isGold: Boolean,
    val maxAlpha: Float
)

private val AQUA_BUBBLES = listOf(
    AquaBubbleSpec(0.12f, 0.08f, 3.0f, 0.65f, 12f, false, 0.42f),
    AquaBubbleSpec(0.24f, 0.45f, 4.4f, 0.55f, 15f, true, 0.36f),
    AquaBubbleSpec(0.41f, 0.22f, 2.6f, 0.85f, 10f, false, 0.48f),
    AquaBubbleSpec(0.60f, 0.68f, 3.8f, 0.62f, 14f, true, 0.38f),
    AquaBubbleSpec(0.76f, 0.30f, 5.2f, 0.50f, 16f, false, 0.35f),
    AquaBubbleSpec(0.88f, 0.82f, 2.8f, 0.90f, 10f, false, 0.44f)
)

@Composable
fun AnimatedAquaBackground(
    animationsEnabled: Boolean,
    wallpaperOpacity: Float = 0.42f,
    modifier: Modifier = Modifier
) {
    val clamped = wallpaperOpacity.coerceIn(0f, 1f)
    if (!animationsEnabled) {
        Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
            Image(
                painter = painterResource(id = R.drawable.darugami),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.03f
                        scaleY = 1.03f
                        alpha = clamped
                    }
                    .clipToBounds(),
                contentScale = ContentScale.Crop
            )
        }
        return
    }

    val infiniteTransition = rememberInfiniteTransition(label = "aqua_underwater")
    val motionPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(10000, easing = LinearEasing), RepeatMode.Restart),
        label = "aqua_phase"
    )
    val bubbleProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(15000, easing = LinearEasing), RepeatMode.Restart),
        label = "aqua_bubble"
    )
    val sunbeamPulse by infiniteTransition.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.26f,
        animationSpec = infiniteRepeatable(tween(5200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "aqua_ray"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .clipToBounds()
    ) {
        val fullWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val fullHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val fgAspect = 1335f / 995f
        val fgFrac = 0.96f
        val fgWidthPx = fullWidthPx * fgFrac
        val fgHeightPx = fgWidthPx / fgAspect
        val verticalLiftPx = -16.dp.value * LocalDensity.current.density

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = clamped }
        ) {
            Image(
                painter = painterResource(id = R.drawable.darugami_forest_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = 1.07f + 0.02f * sin(motionPhase)
                        scaleX = s
                        scaleY = s
                        translationX = -10f * cos(motionPhase)
                        translationY = -8f * sin(motionPhase * 0.5f)
                    }
            )

            val aquaTx = 9f * cos(motionPhase)
            val aquaTy = -14f * sin(motionPhase)

            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val rayDrift = 18f * sin(motionPhase)
                val ray1 = Path().apply {
                    moveTo(w * 0.62f + rayDrift, 0f)
                    lineTo(w * 0.92f + rayDrift, 0f)
                    lineTo(w * 0.54f - rayDrift * 0.5f, h * 0.72f)
                    lineTo(w * 0.22f - rayDrift * 0.5f, h * 0.72f)
                    close()
                }
                drawPath(
                    path = ray1,
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF81D4FA).copy(alpha = sunbeamPulse), Color.Transparent),
                        startY = 0f,
                        endY = h * 0.72f
                    )
                )

                val fgTopLeftX = (fullWidthPx - fgWidthPx) * 0.5f + aquaTx
                val fgTopLeftY = (fullHeightPx - fgHeightPx) * 0.5f + verticalLiftPx + aquaTy
                val hookX = fgTopLeftX + fgWidthPx * 0.669f
                val hookY = fgTopLeftY + fgHeightPx * 0.038f
                drawLine(
                    color = Color(0xFFB3E5FC).copy(alpha = 0.55f),
                    start = Offset(hookX + 18f, 0f),
                    end = Offset(hookX, hookY),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )

                val twoPi = (2.0 * PI).toFloat()
                AQUA_BUBBLES.forEach { b ->
                    val t = (bubbleProgress * b.speedMult + b.yOffsetFrac) % 1f
                    val y = h * (1.06f - t * 1.12f)
                    val x = w * b.xFrac + sin(t * twoPi + b.xFrac * 12f) * b.swayAmplitude
                    val fade = sin(t * PI.toFloat()).coerceIn(0f, 1f)
                    val rPx = b.radiusDp * density
                    val ringCol = if (b.isGold) Color(0xFFE5A93B) else Color(0xFF80E5FF)
                    drawCircle(color = ringCol.copy(alpha = b.maxAlpha * fade), radius = rPx, center = Offset(x, y), style = Stroke(1.3f * density))
                }
            }

            Image(
                painter = painterResource(id = R.drawable.darugami_aqua_fg),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(fgFrac)
                    .aspectRatio(fgAspect)
                    .align(Alignment.Center)
                    .offset(y = (-16).dp)
                    .graphicsLayer {
                        val s = 1.015f + 0.015f * cos(motionPhase)
                        scaleX = s
                        scaleY = s
                        translationX = aquaTx
                        translationY = aquaTy
                        rotationZ = 1.25f * sin(motionPhase)
                    }
            )
        }
    }
}
