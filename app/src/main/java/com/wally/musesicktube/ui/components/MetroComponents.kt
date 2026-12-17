package com.wally.musesicktube.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlinx.coroutines.launch
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.wally.musesicktube.model.MetroFontSizes
import com.wally.musesicktube.model.VideoItem
import com.wally.musesicktube.player.TubePlayerManager
import com.wally.musesicktube.player.TubePlayerState
import com.wally.musesicktube.ui.theme.GoogleSansFontFamily
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin

object MetroColors {
    val Black = Color(0xFF000000)
    val AppBar = Color(0xFF141414)
    val SubtleText = Color(0xFF9E9E9E)
    val TilePalette = listOf(
        Color(0xFF1BA1E2),
        Color(0xFF008A00),
        Color(0xFFE51400),
        Color(0xFFF0A30A),
        Color(0xFFD80073),
        Color(0xFF6A00FF),
        Color(0xFF00ABA9),
        Color(0xFF00A86B)
    )
}

val MetroExpoEase = CubicBezierEasing(0.1f, 0.9f, 0.2f, 1.0f)

data class MetroTileEntranceState(
    val revealEpoch: Int = 0,
    val isReady: Boolean = true
)

val LocalAnimationsEnabled = compositionLocalOf { true }
val LocalLiveTilesEnabled = compositionLocalOf { true }
val LocalLiveTileIntervalSec = compositionLocalOf { 5.0f }
val LocalHapticsEnabled = compositionLocalOf { true }
val LocalMetroFontSizes = compositionLocalOf { MetroFontSizes.Default }
val LocalMetroTileEntrance = compositionLocalOf { MetroTileEntranceState() }

object MetroHaptics {
    fun click(view: android.view.View, enabled: Boolean) {
        if (!enabled) return
        runCatching { view.performHapticFeedback(android.view.HapticFeedbackConstants.CONTEXT_CLICK) }
    }

    fun tick(view: android.view.View, enabled: Boolean) {
        if (!enabled) return
        runCatching { view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK) }
    }

    fun toggle(view: android.view.View, checked: Boolean, enabled: Boolean) {
        if (!enabled) return
        val constant = if (checked) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                android.view.HapticFeedbackConstants.TOGGLE_ON
            } else {
                android.view.HapticFeedbackConstants.CONTEXT_CLICK
            }
        } else {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                android.view.HapticFeedbackConstants.TOGGLE_OFF
            } else {
                android.view.HapticFeedbackConstants.CLOCK_TICK
            }
        }
        runCatching { view.performHapticFeedback(constant) }
    }

    fun segmentTick(view: android.view.View, enabled: Boolean) {
        if (!enabled) return
        val constant = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            android.view.HapticFeedbackConstants.SEGMENT_TICK
        } else {
            android.view.HapticFeedbackConstants.CLOCK_TICK
        }
        runCatching { view.performHapticFeedback(constant) }
    }

    fun heavy(view: android.view.View, enabled: Boolean) {
        if (!enabled) return
        runCatching { view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS) }
    }
}

@Composable
fun MetroPanoramaHeader(
    title: String,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 20.dp,
    parallaxProgress: Float? = null
) {
    val fontSizes = LocalMetroFontSizes.current
    val scrollState = rememberScrollState()
    val currentProgress by rememberUpdatedState(parallaxProgress)

    LaunchedEffect(scrollState) {
        snapshotFlow { currentProgress to scrollState.maxValue }
            .collect { (prog, maxVal) ->
                if (prog != null && maxVal > 0) {
                    scrollState.scrollTo((prog.coerceIn(0f, 1f) * maxVal).roundToInt())
                }
            }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState, enabled = false)
            .padding(horizontal = horizontalPadding)
    ) {
        Text(
            text = title.lowercase(),
            style = TextStyle(
                fontFamily = GoogleSansFontFamily,
                fontSize = fontSizes.panoramaSp.sp,
                fontWeight = FontWeight.Thin,
                letterSpacing = (-1.5).sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = Color.White,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible
        )
    }
}

@Composable
fun MetroCircleIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    borderWidth: Dp = 1.6.dp,
    borderColor: Color = Color.White,
    unpressedBackground: Color = Color.Black,
    pressedIconTint: Color = if (unpressedBackground.alpha >= 0.99f) unpressedBackground else Color.Black,
    useClickHaptic: Boolean = false
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val circleFill by animateColorAsState(
        targetValue = if (isPressed) Color.White else unpressedBackground,
        animationSpec = tween(durationMillis = 60),
        label = "circle_btn_fill"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isPressed) pressedIconTint else Color.White,
        animationSpec = tween(durationMillis = 60),
        label = "circle_btn_tint"
    )
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(circleFill, CircleShape)
            .then(if (borderWidth > 0.dp) Modifier.border(borderWidth, borderColor, CircleShape) else Modifier)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                if (useClickHaptic) MetroHaptics.click(view, hapticsEnabled)
                else MetroHaptics.tick(view, hapticsEnabled)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun MetroBackCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    MetroCircleIconButton(
        icon = Icons.AutoMirrored.Filled.ArrowBack,
        contentDescription = "Back",
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
fun MetroScreenHeaderBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MetroBackCircleButton(onClick = onBack)
        Spacer(modifier = Modifier.width(14.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title.lowercase(),
                style = TextStyle(
                    fontFamily = GoogleSansFontFamily,
                    fontSize = 31.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-0.8).sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle.lowercase(),
                    fontSize = 12.sp,
                    color = MetroColors.SubtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(10.dp))
            trailing()
        }
    }
}

@Composable
fun MetroPivotTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
    pagerState: PagerState? = null,
    onScrollProgressChanged: ((Float) -> Unit)? = null
) {
    val fontSizes = LocalMetroFontSizes.current
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val listState = rememberLazyListState()

    val targetIdx = pagerState?.targetPage ?: selectedIndex
    LaunchedEffect(targetIdx) {
        if (targetIdx in tabs.indices) {
            listState.animateScrollToItem(index = targetIdx, scrollOffset = -28)
        }
    }

    LaunchedEffect(listState, pagerState, tabs.size) {
        snapshotFlow {
            val totalItems = (tabs.size - 1).coerceAtLeast(1).toFloat()
            val pagerProg = if (pagerState != null) {
                ((pagerState.currentPage + pagerState.currentPageOffsetFraction) / totalItems).coerceIn(0f, 1f)
            } else null
            val first = listState.firstVisibleItemIndex
            val firstSize = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.size?.coerceAtLeast(1) ?: 1
            val scrollProg = ((first + (listState.firstVisibleItemScrollOffset / firstSize.toFloat())) / totalItems).coerceIn(0f, 1f)
            pagerProg ?: scrollProg
        }.collect { onScrollProgressChanged?.invoke(it) }
    }

    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 160.dp),
        horizontalArrangement = Arrangement.spacedBy(26.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        itemsIndexed(tabs) { idx, label ->
            val selected = idx == selectedIndex
            val textColor by animateColorAsState(
                targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.36f),
                animationSpec = tween(220, easing = MetroExpoEase),
                label = "pivot_$idx"
            )
            Text(
                text = label.lowercase(),
                fontFamily = GoogleSansFontFamily,
                fontSize = fontSizes.pivotSp.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-0.8).sp,
                color = textColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
                modifier = Modifier
                    .clickable {
                        MetroHaptics.tick(view, hapticsEnabled)
                        onSelectTab(idx)
                    }
                    .padding(vertical = 4.dp)
            )
        }
    }
}

@Composable
fun MetroCirclingDots(
    modifier: Modifier = Modifier,
    dotColor: Color = Color.White,
    ringSize: Dp = 36.dp,
    dotRadius: Dp = 2.6.dp
) {
    val transition = rememberInfiniteTransition(label = "metro_cdots")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "metro_cdots_p"
    )

    Canvas(modifier = modifier.size(ringSize)) {
        val radiusPx = (size.minDimension / 2f) - dotRadius.toPx() * 1.5f
        val center = Offset(size.width / 2f, size.height / 2f)
        for (i in 0 until 5) {
            val t = ((progress - i * 0.085f) + 1f) % 1f
            val eased = if (t < 0.5f) {
                val x = t * 2f
                0.5f * x * x * x
            } else {
                val x = (t - 0.5f) * 2f
                0.5f + 0.5f * (1f - (1f - x) * (1f - x) * (1f - x))
            }
            val angle = (eased * 2.0 * Math.PI) - (Math.PI / 2.0)
            val dx = center.x + (radiusPx * cos(angle)).toFloat()
            val dy = center.y + (radiusPx * sin(angle)).toFloat()
            drawCircle(
                color = dotColor.copy(alpha = (1f - i * 0.10f).coerceIn(0.45f, 1f)),
                radius = dotRadius.toPx(),
                center = Offset(dx, dy)
            )
        }
    }
}

@Composable
fun MetroHorizontalDots(
    modifier: Modifier = Modifier,
    dotColor: Color = Color.White,
    dotRadius: Dp = 2.4.dp,
    barHeight: Dp = 10.dp
) {
    val transition = rememberInfiniteTransition(label = "metro_hdots")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2100, easing = LinearEasing), RepeatMode.Restart),
        label = "metro_hdots_p"
    )

    Canvas(modifier = modifier.fillMaxWidth().height(barHeight)) {
        val radiusPx = dotRadius.toPx()
        val cy = size.height / 2f
        val span = size.width + radiusPx * 4f
        val startX = -radiusPx * 2f
        for (i in 0 until 5) {
            val u = ((progress - i * 0.072f) + 1f) % 1f
            if (u <= 0.72f) {
                val s = (u / 0.72f).coerceIn(0f, 1f)
                val c = 2f * s - 1f
                val xNorm = (0.5f + 0.5f * (c * c * c * 0.78f + c * 0.22f)).coerceIn(0f, 1f)
                val edgeAlpha = when {
                    s < 0.08f -> s / 0.08f
                    s > 0.90f -> (1f - s) / 0.10f
                    else -> 1f
                }.coerceIn(0f, 1f)
                drawCircle(
                    color = dotColor.copy(alpha = edgeAlpha),
                    radius = radiusPx,
                    center = Offset(startX + xNorm * span, cy)
                )
            }
        }
    }
}

@Composable
fun MetroBootSplashOverlay(
    onHingeStart: () -> Unit,
    onFinished: () -> Unit
) {
    val density = LocalDensity.current.density
    val animationsEnabled = LocalAnimationsEnabled.current
    var bootOpening by remember { mutableStateOf(false) }

    LaunchedEffect(animationsEnabled) {
        if (!animationsEnabled) {
            onHingeStart()
            onFinished()
            return@LaunchedEffect
        }
        delay(560L)
        bootOpening = true
        onHingeStart()
        delay(440L)
        onFinished()
    }

    val hingeAngle by animateFloatAsState(
        targetValue = if (bootOpening) -84f else 0f,
        animationSpec = tween(if (animationsEnabled) 430 else 0, easing = MetroExpoEase),
        label = "boot_hinge_angle"
    )
    val hingeAlpha by animateFloatAsState(
        targetValue = if (bootOpening) 0f else 1f,
        animationSpec = tween(if (animationsEnabled) 380 else 0, easing = MetroExpoEase),
        label = "boot_hinge_alpha"
    )
    val hingeScale by animateFloatAsState(
        targetValue = if (bootOpening) 0.94f else 1f,
        animationSpec = tween(if (animationsEnabled) 430 else 0, easing = MetroExpoEase),
        label = "boot_hinge_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                cameraDistance = 16f * density
                transformOrigin = TransformOrigin(0f, 0.5f)
                rotationY = hingeAngle
                scaleX = hingeScale
                scaleY = hingeScale
                alpha = hingeAlpha
            }
            .background(MetroColors.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "tubesick",
                fontFamily = GoogleSansFontFamily,
                fontSize = 34.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-1.0).sp,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(22.dp))
            MetroCirclingDots(dotColor = Color.White, ringSize = 42.dp, dotRadius = 3.1.dp)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MetroVideoLiveTile(
    video: VideoItem,
    tileColor: Color,
    seed: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 152.dp,
    onLongClick: (() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val animationsEnabled = LocalAnimationsEnabled.current
    val liveTilesEnabled = LocalLiveTilesEnabled.current
    val intervalSec = LocalLiveTileIntervalSec.current
    val tileFontSp = LocalMetroFontSizes.current.tileSp
    val subSp = (tileFontSp - 3).coerceAtLeast(10)
    val density = LocalDensity.current.density

    val entranceState = LocalMetroTileEntrance.current
    val initialEntrance = if (entranceState.revealEpoch > 0 && !entranceState.isReady && animationsEnabled) 0f else 1f
    val entranceProgress = remember(entranceState.revealEpoch) { Animatable(initialEntrance) }
    LaunchedEffect(entranceState.revealEpoch, entranceState.isReady, animationsEnabled) {
        if (!animationsEnabled || entranceState.revealEpoch <= 0) {
            entranceProgress.snapTo(1f)
        } else if (!entranceState.isReady) {
            entranceProgress.snapTo(0f)
        } else {
            val wave = if (seed < 0) -seed else seed
            delay(((wave % 18) * 34L).coerceAtMost(480L))
            entranceProgress.animateTo(1f, tween(360, easing = MetroExpoEase))
        }
    }

    var liveTick by remember(video.id, seed, intervalSec) { mutableIntStateOf(0) }
    LaunchedEffect(animationsEnabled, liveTilesEnabled, video.id, seed, intervalSec) {
        if (!animationsEnabled || !liveTilesEnabled) {
            liveTick = 0
            return@LaunchedEffect
        }
        val absSeed = (if (seed < 0) -seed else seed) + video.id.hashCode().let { if (it < 0) -it else it }
        val baseMs = (intervalSec.coerceIn(1.0f, 15.0f) * 1000f).roundToLong()
        delay(900L + (absSeed % 6) * (baseMs / 5L).coerceAtLeast(220L))
        while (true) {
            liveTick++
            delay(baseMs + (absSeed % 4) * 350L)
        }
    }

    val isFlippedBack = animationsEnabled && liveTilesEnabled && (liveTick % 2 == 1)
    val flipDegrees by animateFloatAsState(
        targetValue = if (isFlippedBack) 180f else 0f,
        animationSpec = tween(if (animationsEnabled) 560 else 0, easing = MetroExpoEase),
        label = "tile_flip"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && animationsEnabled) 0.962f else 1f,
        animationSpec = tween(if (animationsEnabled) 140 else 0, easing = MetroExpoEase),
        label = "tile_press"
    )
    val accent = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                val p = entranceProgress.value
                if (p < 0.999f) {
                    cameraDistance = 14f * density
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    alpha = (p * 1.35f).coerceIn(0f, 1f)
                    translationX = (1f - p) * (36f * density)
                    rotationY = (1f - p) * 24f
                    val s = 0.88f + 0.12f * p
                    scaleX = s
                    scaleY = s
                }
            }
            .graphicsLayer {
                cameraDistance = 12f * density
                scaleX = pressScale
                scaleY = pressScale
                rotationX = flipDegrees
            }
            .clip(RectangleShape)
            .background(Color(0xFF0E0E0E))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    MetroHaptics.click(view, hapticsEnabled)
                    onClick()
                },
                onLongClick = onLongClick?.let { cb ->
                    {
                        MetroHaptics.heavy(view, hapticsEnabled)
                        cb()
                    }
                }
            )
    ) {
        if (flipDegrees > 90f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationX = 180f }
                    .background(tileColor)
                    .padding(12.dp)
            ) {
                Column(modifier = Modifier.align(Alignment.TopStart)) {
                    Text(
                        text = video.title.lowercase(),
                        fontFamily = GoogleSansFontFamily,
                        fontWeight = FontWeight.Light,
                        fontSize = (tileFontSp + 2).sp,
                        lineHeight = (tileFontSp + 6).sp,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaLine = listOf(video.viewCountText, video.publishedText)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                        .lowercase()
                    if (metaLine.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = metaLine,
                            fontSize = subSp.sp,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = video.channelName.lowercase(),
                        fontSize = (subSp + 1).sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.94f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (video.durationText.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = video.durationText,
                            fontSize = subSp.sp,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.14f),
                                0.45f to Color.Black.copy(alpha = 0.24f),
                                1.0f to Color.Black.copy(alpha = 0.88f)
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (video.is4kHint) {
                        Text(
                            text = "4K",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier
                                .background(accent, RectangleShape)
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                    if (video.durationText.isNotBlank()) {
                        Text(
                            text = video.durationText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier
                                .background(Color.Black.copy(alpha = 0.82f), RectangleShape)
                                .border(0.6.dp, Color.White.copy(alpha = 0.25f), RectangleShape)
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = video.title.lowercase(),
                        fontFamily = GoogleSansFontFamily,
                        fontSize = tileFontSp.sp,
                        lineHeight = (tileFontSp + 3).sp,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = video.channelName.lowercase(),
                        fontSize = subSp.sp,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetroPhoneSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null
) {
    Slider(
        value = value.coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        colors = SliderDefaults.colors(
            thumbColor = Color.White,
            activeTrackColor = accentColor,
            inactiveTrackColor = Color(0xFF3A3A3A)
        ),
        thumb = {
            Box(
                modifier = Modifier
                    .width(10.dp)
                    .height(22.dp)
                    .background(Color.White, RectangleShape)
                    .border(1.dp, Color.Black.copy(alpha = 0.45f), RectangleShape)
            )
        },
        track = { sliderState ->
            val span = sliderState.valueRange.endInclusive - sliderState.valueRange.start
            val fraction = if (span > 0f) {
                ((sliderState.value - sliderState.valueRange.start) / span).coerceIn(0f, 1f)
            } else 0f
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(Color.White.copy(alpha = 0.24f), RectangleShape)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(4.dp)
                        .background(accentColor, RectangleShape)
                )
            }
        },
        modifier = modifier
    )
}

@Composable
fun MetroToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val animationsEnabled = LocalAnimationsEnabled.current
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 24.dp else 0.dp,
        animationSpec = if (animationsEnabled) spring(0.85f, 500f) else tween(0),
        label = "switch_offset"
    )
    val fill by animateColorAsState(
        targetValue = if (checked) accent else Color.Black,
        animationSpec = tween(if (animationsEnabled) 160 else 0),
        label = "switch_fill"
    )

    Row(
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {
                MetroHaptics.toggle(view, !checked, hapticsEnabled)
                onCheckedChange(!checked)
            }
        ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(50.dp)
                .height(24.dp)
                .background(fill, RectangleShape)
                .border(1.5.dp, Color.White, RectangleShape)
                .padding(3.dp)
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .width(18.dp)
                    .height(18.dp)
                    .background(Color.White, RectangleShape)
            )
        }
    }
}

@Composable
fun MetroMiniVideoBar(
    video: VideoItem,
    playerState: TubePlayerState,
    onOpenPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val miniSizes = LocalMetroFontSizes.current
    val activeQ = playerState.activeQuality

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0D0D0D))
            .border(0.5.dp, Color.White.copy(alpha = 0.16f), RectangleShape)
            .clickable(onClick = onOpenPlayer)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(68.dp)
                .height(40.dp)
                .background(Color(0xFF1A1A1A))
        ) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            val tag = activeQ?.tag ?: if (video.is4kHint) "4K" else "HD"
            Text(
                text = tag,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .background(accent, RectangleShape)
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .clipToBounds()
                .padding(end = 8.dp)
        ) {
            Text(
                text = video.title.lowercase(),
                fontFamily = GoogleSansFontFamily,
                fontSize = (miniSizes.listTitleSp - 2).coerceIn(13, 28).sp,
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = video.channelName.lowercase(),
                fontFamily = GoogleSansFontFamily,
                fontSize = (miniSizes.listSubtitleSp - 1).coerceIn(11, 20).sp,
                color = accent,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .size(38.dp)
                .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center
        ) {
            if (playerState.isBuffering) {
                MetroCirclingDots(dotColor = Color.White, ringSize = 20.dp, dotRadius = 1.7.dp)
            } else {
                Icon(
                    imageVector = if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .size(34.dp)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close",
                tint = Color.White.copy(alpha = 0.78f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun MetroBottomAppBar(
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    onSettingsHold9Seconds: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MetroColors.AppBar)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(Color.White.copy(alpha = 0.14f))
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MetroAppBarAction(
                icon = Icons.Outlined.Search,
                label = "search",
                onClick = onSearchClick,
                modifier = Modifier.weight(1f)
            )
            MetroAppBarAction(
                icon = Icons.Outlined.Settings,
                label = "settings",
                onClick = onSettingsClick,
                onHold9Seconds = onSettingsHold9Seconds,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetroAppBarAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onHold9Seconds: (() -> Unit)? = null
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val latestOnHold by rememberUpdatedState(onHold9Seconds)
    var heldTriggered by remember { mutableStateOf(false) }

    LaunchedEffect(isPressed) {
        if (isPressed && latestOnHold != null) {
            delay(9000L)
            heldTriggered = true
            MetroHaptics.heavy(view, hapticsEnabled)
            latestOnHold?.invoke()
        }
    }

    val circleFill by animateColorAsState(
        targetValue = if (isPressed) Color.White else Color.Transparent,
        animationSpec = tween(durationMillis = 60),
        label = "appbar_circle_fill"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isPressed) MetroColors.AppBar else Color.White,
        animationSpec = tween(durationMillis = 60),
        label = "appbar_icon_tint"
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) {
                    if (heldTriggered) {
                        heldTriggered = false
                    } else {
                        MetroHaptics.click(view, hapticsEnabled)
                        onClick()
                    }
                }
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(circleFill, CircleShape)
                    .border(1.4.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Normal,
                color = Color.White.copy(alpha = 0.82f)
            )
        }
    }
}

/**
 * Draggable in-app Picture-in-Picture floating player.
 * Displays strictly the raw video (no border, no quality badge).
 * Tapping toggles center Play/Pause + top-right Expand/Fullscreen button.
 * Movement is restricted strictly below the top Panorama/Pivot header ('For You', 'Playlists', etc.) and above the Bottom Bar.
 * Glides smoothly with the finger and snaps to the nearest of the four corners on release.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun MetroFloatingPipPlayer(
    video: VideoItem,
    playerManager: TubePlayerManager,
    playerState: TubePlayerState,
    onOpenPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val fontSizes = LocalMetroFontSizes.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val statusTopPx = WindowInsets.statusBars.getTop(density).toFloat()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val pipWidth = 196.dp
        val pipHeight = 110.dp // Pure 16:9 video only
        val pipWidthPx = with(density) { pipWidth.toPx() }
        val pipHeightPx = with(density) { pipHeight.toPx() }
        val marginPx = with(density) { 12.dp.toPx() }
        // Restricted strictly below the top Panorama + Pivot sub-options ('for you / playlists / history...')
        // and above the Bottom Bar.
        val pivotClearancePx = with(density) {
            10.dp.toPx() + (fontSizes.panoramaSp * 1.15f).sp.toPx() + (fontSizes.pivotSp * 1.25f).sp.toPx() + 20.dp.toPx()
        }
        val minY = (statusTopPx + pivotClearancePx)
            .coerceAtMost((constraints.maxHeight - pipHeightPx - marginPx).coerceAtLeast(0f))
        val maxY = (constraints.maxHeight.toFloat() - pipHeightPx - marginPx)
            .coerceAtLeast(minY)
        val minX = marginPx
        val maxX = (constraints.maxWidth.toFloat() - pipWidthPx - marginPx).coerceAtLeast(minX)

        val latestMinX by rememberUpdatedState(minX)
        val latestMaxX by rememberUpdatedState(maxX)
        val latestMinY by rememberUpdatedState(minY)
        val latestMaxY by rememberUpdatedState(maxY)

        val offsetAnim = remember { Animatable(Offset(maxX, maxY), Offset.VectorConverter) }
        var initialized by remember { mutableStateOf(false) }
        var isDragging by remember { mutableStateOf(false) }
        var showControls by remember { mutableStateOf(false) }
        var pipInteractionNonce by remember { mutableIntStateOf(0) }

        LaunchedEffect(showControls, pipInteractionNonce) {
            if (showControls) {
                kotlinx.coroutines.delay(2000L)
                showControls = false
            }
        }

        val dragScale by animateFloatAsState(
            targetValue = if (isDragging) 1.04f else 1f,
            animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
            label = "pipDragScale"
        )

        LaunchedEffect(maxX, maxY, minY, minX) {
            if (!initialized) {
                offsetAnim.snapTo(Offset(maxX, maxY))
                initialized = true
            } else if (!isDragging) {
                val cur = offsetAnim.value
                val snapX = if (cur.x < (minX + maxX) * 0.5f) minX else maxX
                val snapY = if (cur.y < (minY + maxY) * 0.5f) minY else maxY
                offsetAnim.snapTo(Offset(snapX, snapY))
            }
        }

        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationX = offsetAnim.value.x
                    translationY = offsetAnim.value.y
                    scaleX = dragScale
                    scaleY = dragScale
                }
                .width(pipWidth)
                .height(pipHeight)
                .clipToBounds()
                .background(Color.Black, RectangleShape)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            MetroHaptics.tick(view, hapticsEnabled)
                            showControls = !showControls
                            if (showControls) pipInteractionNonce++
                        }
                    )
                }
                .pointerInput(Unit) {
                    val velocityTracker = VelocityTracker()
                    fun snapToNearestCorner() {
                        isDragging = false
                        MetroHaptics.tick(view, hapticsEnabled)
                        val v = velocityTracker.calculateVelocity()
                        val cur = offsetAnim.value
                        val projectedX = cur.x + v.x * 0.14f
                        val projectedY = cur.y + v.y * 0.14f
                        val targetX = if (projectedX < (latestMinX + latestMaxX) * 0.5f) latestMinX else latestMaxX
                        val targetY = if (projectedY < (latestMinY + latestMaxY) * 0.5f) latestMinY else latestMaxY
                        scope.launch {
                            offsetAnim.animateTo(
                                targetValue = Offset(targetX, targetY),
                                animationSpec = spring(
                                    dampingRatio = 0.84f,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                initialVelocity = Offset(
                                    v.x.coerceIn(-3500f, 3500f),
                                    v.y.coerceIn(-3500f, 3500f)
                                )
                            )
                        }
                    }
                    detectDragGestures(
                        onDragStart = {
                            isDragging = true
                            MetroHaptics.heavy(view, hapticsEnabled)
                            velocityTracker.resetTracking()
                            scope.launch { offsetAnim.stop() }
                        },
                        onDragEnd = { snapToNearestCorner() },
                        onDragCancel = { snapToNearestCorner() },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val nextX = (offsetAnim.value.x + dragAmount.x).coerceIn(latestMinX, latestMaxX)
                            val nextY = (offsetAnim.value.y + dragAmount.y).coerceIn(latestMinY, latestMaxY)
                            velocityTracker.addPosition(change.uptimeMillis, Offset(nextX, nextY))
                            scope.launch { offsetAnim.snapTo(Offset(nextX, nextY)) }
                        }
                    )
                }
        ) {
            AndroidView(
                factory = { ctx ->
                    (android.view.LayoutInflater.from(ctx).inflate(
                        com.wally.musesicktube.R.layout.view_pip_texture_player,
                        null,
                        false
                    ) as PlayerView).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        player = playerManager.exoPlayer
                    }
                },
                update = { pv ->
                    if (pv.player !== playerManager.exoPlayer) {
                        pv.player = playerManager.exoPlayer
                    }
                },
                modifier = Modifier.fillMaxSize().clipToBounds()
            )

            if (showControls || playerState.isBuffering) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = if (showControls) 0.42f else 0.25f))
                ) {
                    // Center Play / Pause button (or circling dots while buffering)
                    if (playerState.isBuffering) {
                        MetroCirclingDots(
                            dotColor = Color.White,
                            ringSize = 26.dp,
                            dotRadius = 2.2.dp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else if (showControls) {
                        MetroCircleIconButton(
                            icon = if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                            onClick = {
                                pipInteractionNonce++
                                onTogglePlayPause()
                            },
                            size = 40.dp,
                            iconSize = 22.dp,
                            borderWidth = 1.3.dp,
                            unpressedBackground = Color.Black.copy(alpha = 0.65f),
                            useClickHaptic = true,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    if (showControls) {
                        // Top-left subtle dismiss button
                        MetroCircleIconButton(
                            icon = Icons.Default.Close,
                            contentDescription = "Close",
                            onClick = onClose,
                            size = 24.dp,
                            iconSize = 14.dp,
                            borderWidth = 0.dp,
                            unpressedBackground = Color.Black.copy(alpha = 0.6f),
                            useClickHaptic = true,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                        )

                        // Top-right Fullscreen / Main Player button -> smooth transition to Watch page
                        MetroCircleIconButton(
                            icon = Icons.Default.Fullscreen,
                            contentDescription = "Open Main Player",
                            onClick = onOpenPlayer,
                            size = 28.dp,
                            iconSize = 18.dp,
                            borderWidth = 1.dp,
                            borderColor = Color.White.copy(alpha = 0.85f),
                            unpressedBackground = Color.Black.copy(alpha = 0.65f),
                            useClickHaptic = true,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                        )
                    }
                }
            }
        }
    }
}
