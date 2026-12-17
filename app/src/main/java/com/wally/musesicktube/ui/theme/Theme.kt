package com.wally.musesicktube.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.wally.musesicktube.R
import com.wally.musesicktube.model.MetroThemeVariant
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

val GoogleSansFontFamily = FontFamily(
    Font(R.font.google_sans_regular, FontWeight.Normal),
    Font(R.font.google_sans_medium, FontWeight.Medium),
    Font(R.font.google_sans_semibold, FontWeight.SemiBold),
    Font(R.font.google_sans_bold, FontWeight.Bold)
)

private val defaultTypography = Typography()

val MetroTypography = Typography(
    displayLarge = TextStyle(fontFamily = GoogleSansFontFamily, fontWeight = FontWeight.Light, fontSize = 36.sp),
    titleLarge = TextStyle(fontFamily = GoogleSansFontFamily, fontWeight = FontWeight.Light, fontSize = 24.sp),
    titleMedium = TextStyle(fontFamily = GoogleSansFontFamily, fontWeight = FontWeight.Medium, fontSize = 18.sp),
    bodyLarge = TextStyle(fontFamily = GoogleSansFontFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp),
    bodyMedium = defaultTypography.bodyMedium.copy(fontFamily = GoogleSansFontFamily),
    bodySmall = defaultTypography.bodySmall.copy(fontFamily = GoogleSansFontFamily),
    labelMedium = defaultTypography.labelMedium.copy(fontFamily = GoogleSansFontFamily),
    labelSmall = defaultTypography.labelSmall.copy(fontFamily = GoogleSansFontFamily)
)

private fun Color.isLightLuma(): Boolean =
    (0.299f * red + 0.587f * green + 0.114f * blue) >= 0.55f

private fun metroColorScheme(accent: Color, background: Color): ColorScheme {
    val onAccent = if (accent.isLightLuma()) Color.Black else Color.White
    return darkColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accent.copy(alpha = 0.25f),
        onPrimaryContainer = Color.White,
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = Color(0xFF1A1A1A),
        onSecondaryContainer = Color.White,
        background = background,
        onBackground = Color.White,
        surface = Color(0xFF111111),
        onSurface = Color.White,
        surfaceVariant = Color(0xFF1B1B1B),
        onSurfaceVariant = Color(0xFF9E9E9E),
        outline = Color(0x4DFFFFFF),
        outlineVariant = Color(0x26FFFFFF),
        error = Color(0xFFE51400),
        onError = Color.White
    )
}

object MetroPressIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode {
        return MetroPressIndicationNode(interactionSource)
    }

    override fun hashCode(): Int = -1
    override fun equals(other: Any?): Boolean = other === this

    private class MetroPressIndicationNode(
        private val interactionSource: InteractionSource
    ) : Modifier.Node(), DrawModifierNode {
        private val pressScale = Animatable(1f)
        private var animJob: Job? = null

        override fun onAttach() {
            coroutineScope.launch {
                snapshotFlow { pressScale.value }.collect {
                    invalidateDraw()
                }
            }
            coroutineScope.launch {
                interactionSource.interactions.collect { interaction ->
                    when (interaction) {
                        is PressInteraction.Press -> {
                            animJob?.cancel()
                            animJob = coroutineScope.launch {
                                pressScale.animateTo(0.975f, tween(80))
                                pressScale.animateTo(0.935f, tween(700, easing = FastOutSlowInEasing))
                            }
                        }
                        is PressInteraction.Release,
                        is PressInteraction.Cancel -> {
                            animJob?.cancel()
                            animJob = coroutineScope.launch {
                                pressScale.animateTo(1f, tween(140, easing = FastOutSlowInEasing))
                            }
                        }
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            val s = pressScale.value
            if (s < 0.999f) {
                scale(scaleX = s, scaleY = s) {
                    this@draw.drawContent()
                }
            } else {
                drawContent()
            }
        }
    }
}

@Composable
fun MusesickTubeTheme(
    variant: MetroThemeVariant,
    customAccentColor: Color,
    content: @Composable () -> Unit
) {
    val targetScheme = remember(variant, customAccentColor) {
        val accent = variant.defaultAccent ?: customAccentColor
        val bg = if (variant == MetroThemeVariant.CUSTOM_COLOR) Color(0xFF000000) else Color.Transparent
        metroColorScheme(accent = accent, background = bg)
    }

    val spec = tween<Color>(durationMillis = 320, easing = FastOutSlowInEasing)
    val scheme = targetScheme.copy(
        primary = animateColorAsState(targetScheme.primary, spec, label = "primary").value,
        onPrimary = animateColorAsState(targetScheme.onPrimary, spec, label = "onPrimary").value,
        primaryContainer = animateColorAsState(targetScheme.primaryContainer, spec, label = "primaryContainer").value,
        secondary = animateColorAsState(targetScheme.secondary, spec, label = "secondary").value
    )

    MaterialTheme(
        colorScheme = scheme,
        typography = MetroTypography
    ) {
        CompositionLocalProvider(LocalIndication provides MetroPressIndication) {
            content()
        }
    }
}
