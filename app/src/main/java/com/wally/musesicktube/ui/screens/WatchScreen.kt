package com.wally.musesicktube.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueuePlayNext
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.wally.musesicktube.model.SubscribedChannel
import com.wally.musesicktube.model.VideoComment
import com.wally.musesicktube.model.VideoItem
import com.wally.musesicktube.model.VideoPlaylist
import com.wally.musesicktube.model.VideoQualityOption
import com.wally.musesicktube.model.VideoStreamDetails
import com.wally.musesicktube.player.TubePlayerManager
import com.wally.musesicktube.player.TubePlayerState
import com.wally.musesicktube.ui.components.LocalAnimationsEnabled
import com.wally.musesicktube.ui.components.LocalHapticsEnabled
import com.wally.musesicktube.ui.components.MetroCircleIconButton
import com.wally.musesicktube.ui.components.MetroCirclingDots
import com.wally.musesicktube.ui.components.MetroColors
import com.wally.musesicktube.ui.components.MetroExpoEase
import com.wally.musesicktube.ui.components.MetroHaptics
import com.wally.musesicktube.ui.components.MetroPhoneSlider
import com.wally.musesicktube.ui.theme.GoogleSansFontFamily
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun MetroWatchScreen(
    video: VideoItem,
    details: VideoStreamDetails?,
    isExtracting: Boolean,
    extractError: String?,
    playerManager: TubePlayerManager,
    playerState: TubePlayerState,
    likedVideos: List<VideoItem>,
    playlists: List<VideoPlaylist>,
    subscriptions: List<SubscribedChannel>,
    comments: List<VideoComment> = emptyList(),
    commentsCountText: String = "",
    isLoadingComments: Boolean = false,
    isLoadingMoreComments: Boolean = false,
    hasMoreComments: Boolean = false,
    onLoadMoreComments: () -> Unit = {},
    autoplayNextEnabled: Boolean = false,
    onToggleAutoplayNext: () -> Unit = {},
    onRetry: () -> Unit,
    onSelectQuality: (VideoQualityOption) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onToggleLike: (VideoItem) -> Unit,
    onToggleVideoInPlaylist: (playlistId: String, video: VideoItem) -> Unit,
    onCreatePlaylistAndAdd: (title: String, video: VideoItem) -> Unit,
    onToggleSubscribe: (String, String, String) -> Unit,
    onOpenChannel: (channelId: String, channelName: String) -> Unit,
    onSelectRelated: (VideoItem) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val accent = MaterialTheme.colorScheme.primary
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val animationsEnabled = LocalAnimationsEnabled.current

    var isFullscreen by remember { mutableStateOf(false) }
    var showCommentsSheet by remember(video.id) { mutableStateOf(false) }
    BackHandler(enabled = showCommentsSheet && !isFullscreen) {
        showCommentsSheet = false
    }
    var isZoomed by remember { mutableStateOf(false) }
    var showHud by remember { mutableStateOf(true) }
    var hudInteractionNonce by remember { mutableIntStateOf(0) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showPlaylistDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var showStats by remember { mutableStateOf(false) }
    var showDescription by remember { mutableStateOf(false) }

    var isDraggingSeek by remember { mutableStateOf(false) }
    var dragSeekFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(showHud, hudInteractionNonce, isDraggingSeek, showSpeedDialog, showQualityDialog, showLanguageDialog, showSubtitleDialog, isExtracting) {
        if (showHud && !isDraggingSeek && !showSpeedDialog && !showQualityDialog && !showLanguageDialog && !showSubtitleDialog && !isExtracting) {
            kotlinx.coroutines.delay(2000L)
            showHud = false
        }
    }

    androidx.activity.compose.BackHandler(enabled = showPlaylistDialog) {
        showPlaylistDialog = false
    }

    DisposableEffect(isFullscreen) {
        if (activity != null) {
            val window = activity.window
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (isFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (activity != null && isFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    if (showQualityDialog) {
        val qualities = details?.qualities.orEmpty()
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            shape = RectangleShape,
            containerColor = Color(0xFF0A0A0A),
            title = { Text("video quality", color = Color.White, fontWeight = FontWeight.Light) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    qualities.forEach { q ->
                        val active = playerState.activeQuality?.itag == q.itag
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (active) accent else Color(0xFF141414), RectangleShape)
                                .border(0.6.dp, Color.White.copy(alpha = 0.2f), RectangleShape)
                                .clickable {
                                    onSelectQuality(q)
                                    showQualityDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("${q.label}  (${q.codec})", color = Color.White, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, fontSize = 14.sp)
                                Text("${q.width}×${q.height} · ${(q.bitrateBps / 1000L)} kbps", color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(q.tag, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                if (active) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQualityDialog = false }) { Text("close", color = accent) }
            }
        )
    }

    if (showSpeedDialog) {
        var speedDraft by remember(showSpeedDialog) {
            mutableFloatStateOf(((playerState.playbackSpeed * 100f).roundToInt() / 100f).coerceIn(0.25f, 2.0f))
        }
        val formattedSpeed = remember(speedDraft) { String.format(Locale.US, "%.2fx", speedDraft) }

        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            shape = RectangleShape,
            containerColor = Color(0xFF0A0A0A),
            title = { Text("video speed", color = Color.White, fontWeight = FontWeight.Light) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("0.25x – 2.00x analog slider", fontSize = 12.sp, color = MetroColors.SubtleText)
                        Text(
                            text = formattedSpeed,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Light,
                            fontFamily = FontFamily.Monospace,
                            color = accent
                        )
                    }
                    MetroPhoneSlider(
                        value = speedDraft,
                        onValueChange = { raw ->
                            val snapped = ((raw * 100f).roundToInt() / 100f).coerceIn(0.25f, 2.0f)
                            speedDraft = snapped
                            onSelectSpeed(snapped)
                        },
                        valueRange = 0.25f..2.0f,
                        accentColor = accent,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("-0.05" to -0.05f, "1.00x" to 0f, "+0.05" to 0.05f).forEach { (lbl, delta) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(Color(0xFF161616), RectangleShape)
                                    .border(0.8.dp, Color.White.copy(alpha = 0.3f), RectangleShape)
                                    .clickable {
                                        val next = if (delta == 0f) 1.0f else ((speedDraft + delta) * 100f).roundToInt() / 100f
                                        speedDraft = next.coerceIn(0.25f, 2.0f)
                                        onSelectSpeed(speedDraft)
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeedDialog = false }) { Text("done", color = accent) }
            }
        )
    }

    if (showLanguageDialog) {
        val tracks = details?.audioTracks.orEmpty()
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            shape = RectangleShape,
            containerColor = Color(0xFF0A0A0A),
            title = { Text("audio language", color = Color.White, fontWeight = FontWeight.Light) },
            text = {
                if (tracks.isEmpty()) {
                    Text("Only default audio track is available for this video.", color = MetroColors.SubtleText, fontSize = 13.sp)
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(tracks, key = { it.id }) { track ->
                            val active = playerState.activeAudioTrack?.id == track.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (active) accent else Color(0xFF141414), RectangleShape)
                                    .border(0.6.dp, Color.White.copy(alpha = 0.2f), RectangleShape)
                                    .clickable {
                                        playerManager.selectAudioTrack(track)
                                        showLanguageDialog = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = track.displayName.lowercase(),
                                    color = Color.White,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 14.sp
                                )
                                if (active) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) { Text("close", color = accent) }
            }
        )
    }

    if (showSubtitleDialog) {
        val caps = details?.captionTracks.orEmpty()
        AlertDialog(
            onDismissRequest = { showSubtitleDialog = false },
            shape = RectangleShape,
            containerColor = Color(0xFF0A0A0A),
            title = { Text("subtitles", color = Color.White, fontWeight = FontWeight.Light) },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item {
                        val offActive = !playerState.subtitlesEnabled
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (offActive) accent else Color(0xFF141414), RectangleShape)
                                .border(0.6.dp, Color.White.copy(alpha = 0.2f), RectangleShape)
                                .clickable {
                                    playerManager.selectCaptionTrack(null)
                                    showSubtitleDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("off", color = Color.White, fontWeight = if (offActive) FontWeight.Bold else FontWeight.Normal, fontSize = 14.sp)
                            if (offActive) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (caps.isEmpty()) {
                        item {
                            Text(
                                text = "no subtitles available for this video",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp)
                            )
                        }
                    }
                    items(
                        caps,
                        key = { "${it.languageCode}::${it.isAutoGenerated}::${it.label}::${it.url.hashCode()}" }
                    ) { cap ->
                        val active = playerState.subtitlesEnabled &&
                            playerState.activeCaptionTrack?.url == cap.url
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (active) accent else Color(0xFF141414), RectangleShape)
                                .border(0.6.dp, Color.White.copy(alpha = 0.2f), RectangleShape)
                                .clickable {
                                    playerManager.selectCaptionTrack(cap)
                                    showSubtitleDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = cap.label.lowercase(),
                                color = Color.White,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 14.sp
                            )
                            if (active) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSubtitleDialog = false }) { Text("close", color = accent) }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MetroColors.Black)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isFullscreen) Modifier else Modifier.statusBarsPadding().navigationBarsPadding())
        ) {
        // 4K Media3 Video Viewport with Vertical Swipe Gestures + Fullscreen Pinch-to-Zoom:
        // Swipe Up (main player) -> Fullscreen | Swipe Down (fullscreen) -> Main player | Swipe Down (main player) -> Miniplayer
        val swipeThresholdPx = with(LocalDensity.current) { 58.dp.toPx() }
        var verticalDragAccum by remember { mutableFloatStateOf(0f) }
        var videoZoom by remember { mutableFloatStateOf(1f) }
        var videoPan by remember { mutableStateOf(Offset.Zero) }

        // Double-tap left/right skip state & animation
        var seekOverlaySide by remember { mutableIntStateOf(0) } // -1 = back, 1 = forward, 0 = hidden
        var lastSeekSide by remember { mutableIntStateOf(1) }
        var seekOverlaySeconds by remember { mutableIntStateOf(0) }
        var seekOverlayNonce by remember { mutableIntStateOf(0) }
        var seekTapOrigin by remember { mutableStateOf(Offset.Zero) }
        val seekRippleProgress = remember { Animatable(0f) }

        LaunchedEffect(seekOverlayNonce) {
            if (seekOverlayNonce > 0) {
                if (animationsEnabled) {
                    seekRippleProgress.snapTo(0f)
                    seekRippleProgress.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
                } else {
                    seekRippleProgress.snapTo(1f)
                }
            }
        }
        LaunchedEffect(seekOverlayNonce) {
            if (seekOverlayNonce > 0) {
                kotlinx.coroutines.delay(750L)
                seekOverlaySide = 0
            }
        }

        LaunchedEffect(isFullscreen) {
            if (!isFullscreen) {
                videoZoom = 1f
                videoPan = Offset.Zero
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isFullscreen) Modifier.fillMaxSize() else Modifier.aspectRatio(16f / 9f))
                .clipToBounds()
                .background(Color.Black)
                .pointerInput(isFullscreen) {
                    if (!isFullscreen) return@pointerInput
                    awaitEachGesture {
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount == 0) break
                            if (pressedCount >= 2 || videoZoom > 1.02f) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (pressedCount >= 2 || panChange != Offset.Zero) {
                                    val newZoom = (videoZoom * zoomChange).coerceIn(1f, 3.5f)
                                    videoZoom = newZoom
                                    if (newZoom <= 1.01f) {
                                        videoPan = Offset.Zero
                                    } else {
                                        val maxPanX = (size.width * (newZoom - 1f)) * 0.5f
                                        val maxPanY = (size.height * (newZoom - 1f)) * 0.5f
                                        videoPan = Offset(
                                            x = (videoPan.x + panChange.x).coerceIn(-maxPanX, maxPanX),
                                            y = (videoPan.y + panChange.y).coerceIn(-maxPanY, maxPanY)
                                        )
                                    }
                                    if (pressedCount >= 2) {
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            }
                        }
                    }
                }
                .pointerInput(isFullscreen) {
                    detectVerticalDragGestures(
                        onDragStart = { verticalDragAccum = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            if (!isFullscreen || videoZoom <= 1.02f) {
                                verticalDragAccum += dragAmount
                            }
                        },
                        onDragEnd = {
                            if (!isFullscreen || videoZoom <= 1.02f) {
                                when {
                                    verticalDragAccum < -swipeThresholdPx && !isFullscreen -> {
                                        isFullscreen = true
                                    }
                                    verticalDragAccum > swipeThresholdPx && isFullscreen -> {
                                        isFullscreen = false
                                    }
                                    verticalDragAccum > swipeThresholdPx && !isFullscreen -> {
                                        onBack()
                                    }
                                }
                            }
                            verticalDragAccum = 0f
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            showHud = !showHud
                            if (showHud) hudInteractionNonce++
                        },
                        onDoubleTap = { offset ->
                            when {
                                offset.x < size.width * 0.42f -> {
                                    seekOverlaySeconds = if (seekOverlaySide == -1) seekOverlaySeconds + 10 else 10
                                    seekOverlaySide = -1
                                    lastSeekSide = -1
                                    seekTapOrigin = offset
                                    seekOverlayNonce++
                                    MetroHaptics.tick(view, hapticsEnabled)
                                    playerManager.seekBy(-10_000L)
                                }
                                offset.x > size.width * 0.58f -> {
                                    seekOverlaySeconds = if (seekOverlaySide == 1) seekOverlaySeconds + 10 else 10
                                    seekOverlaySide = 1
                                    lastSeekSide = 1
                                    seekTapOrigin = offset
                                    seekOverlayNonce++
                                    MetroHaptics.tick(view, hapticsEnabled)
                                    playerManager.seekBy(10_000L)
                                }
                                else -> {
                                    MetroHaptics.click(view, hapticsEnabled)
                                    playerManager.togglePlayPause()
                                    showHud = true
                                    hudInteractionNonce++
                                }
                            }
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
                        player = playerManager.exoPlayer
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { pv ->
                    if (pv.player !== playerManager.exoPlayer) pv.player = playerManager.exoPlayer
                    pv.resizeMode = if (isZoomed) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = videoZoom
                        scaleY = videoZoom
                        translationX = videoPan.x
                        translationY = videoPan.y
                    }
            )

            if (extractError != null || playerState.error != null) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.78f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                        Text(extractError ?: playerState.error ?: "Stream error", color = Color.White, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "retry 4k extract",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .background(accent, RectangleShape)
                                .clickable(onClick = onRetry)
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            } else if (isExtracting || playerState.isBuffering) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.36f)),
                    contentAlignment = Alignment.Center
                ) {
                    MetroCirclingDots(dotColor = Color.White, ringSize = 42.dp, dotRadius = 3.2.dp)
                }
            }

            // Double-tap Left / Right Skip Overlay (works in both main player and fullscreen)
            androidx.compose.animation.AnimatedVisibility(
                visible = seekOverlaySide != 0,
                enter = if (animationsEnabled) fadeIn(tween(120)) else androidx.compose.animation.EnterTransition.None,
                exit = if (animationsEnabled) fadeOut(tween(240)) else androidx.compose.animation.ExitTransition.None,
                modifier = Modifier.fillMaxSize()
            ) {
                val isForward = lastSeekSide == 1
                val p = seekRippleProgress.value
                val chevIcon = if (isForward) Icons.Default.ChevronRight else Icons.Default.ChevronLeft
                val iconSz = if (isFullscreen) 32.dp else 24.dp
                val labelSp = if (isFullscreen) 15.sp else 12.5.sp
                Box(modifier = Modifier.fillMaxSize()) {
                    // Expanding translucent curved ripple arc on the tapped side
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val halfW = size.width * 0.48f
                        val centerX = if (isForward) size.width + size.width * 0.14f else -size.width * 0.14f
                        val centerY = seekTapOrigin.y.takeIf { it > 0f } ?: (size.height * 0.5f)
                        val maxR = kotlin.math.hypot(halfW, size.height * 0.65f) * 1.15f
                        drawCircle(
                            color = Color.White.copy(alpha = 0.14f),
                            radius = maxR,
                            center = Offset(centerX, centerY)
                        )
                        if (p < 0.999f) {
                            val rippleOrigin = Offset(
                                x = if (isForward) seekTapOrigin.x.coerceAtLeast(size.width * 0.55f) else seekTapOrigin.x.coerceAtMost(size.width * 0.45f),
                                y = centerY
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.24f * (1f - p)),
                                radius = (size.height * 0.9f) * (0.2f + 0.8f * p),
                                center = rippleOrigin
                            )
                        }
                    }

                    // Staggered triple-chevron pulse + cumulative seconds label
                    Column(
                        modifier = Modifier
                            .align(if (isForward) Alignment.CenterEnd else Alignment.CenterStart)
                            .fillMaxWidth(0.42f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy((-8).dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (i in 0..2) {
                                val order = if (isForward) i else (2 - i)
                                val wave = ((p * 2.2f) - order * 0.35f).coerceIn(0f, 1f)
                                val chevAlpha = if (animationsEnabled) {
                                    (0.32f + 0.68f * kotlin.math.sin(wave * Math.PI).toFloat()).coerceIn(0.32f, 1f)
                                } else 1f
                                Icon(
                                    imageVector = chevIcon,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = chevAlpha),
                                    modifier = Modifier.size(iconSz)
                                )
                            }
                        }
                        Text(
                            text = if (isForward) "+${seekOverlaySeconds}s" else "-${seekOverlaySeconds}s",
                            fontFamily = GoogleSansFontFamily,
                            fontSize = labelSp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }

            if (showStats) {
                val q = playerState.activeQuality
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 12.dp, top = 54.dp)
                        .background(Color.Black.copy(alpha = 0.84f), RectangleShape)
                        .border(0.8.dp, Color.White.copy(alpha = 0.35f), RectangleShape)
                        .padding(8.dp)
                ) {
                    Text("id: ${video.id}", color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    Text("output: ${playerState.videoWidth}×${playerState.videoHeight} @ ${q?.fps ?: 30}fps", color = accent, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    Text("codec: ${q?.codec ?: "-"} · itag ${q?.itag ?: 0}", color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    Text("bitrate: ${(q?.bitrateBps ?: 0L) / 1000L} kbps", color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
            }

            if (showHud) {
                val topPadH = if (isFullscreen) 20.dp else 12.dp
                val topPadV = if (isFullscreen) 14.dp else 8.dp
                val backBtnSize = if (isFullscreen) 44.dp else 34.dp
                val backIconSize = if (isFullscreen) 24.dp else 18.dp
                val topSpacing = if (isFullscreen) 14.dp else 8.dp
                val chipPadH = if (isFullscreen) 12.dp else 8.dp
                val chipPadV = if (isFullscreen) 6.dp else 4.dp
                val chipFontSize = if (isFullscreen) 13.sp else 11.sp

                // Top Overlay: Back + Fit to screen + Stats
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)))
                        .padding(horizontal = topPadH, vertical = topPadV)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    com.wally.musesicktube.ui.components.MetroCircleIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        onClick = { if (isFullscreen) isFullscreen = false else onBack() },
                        size = backBtnSize,
                        iconSize = backIconSize,
                        borderWidth = 1.4.dp,
                        unpressedBackground = Color.Black.copy(alpha = 0.65f)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(topSpacing), verticalAlignment = Alignment.CenterVertically) {
                        val hasCaptions = !details?.captionTracks.isNullOrEmpty()
                        val ccActive = playerState.subtitlesEnabled && hasCaptions
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (isFullscreen) 5.dp else 3.dp),
                            modifier = Modifier
                                .background(
                                    if (ccActive) accent else Color.Black.copy(alpha = 0.7f),
                                    RectangleShape
                                )
                                .border(
                                    0.8.dp,
                                    Color.White.copy(alpha = if (hasCaptions) 0.45f else 0.2f),
                                    RectangleShape
                                )
                                .clickable {
                                    MetroHaptics.click(view, hapticsEnabled)
                                    hudInteractionNonce++
                                    showSubtitleDialog = true
                                }
                                .padding(horizontal = chipPadH, vertical = chipPadV)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ClosedCaption,
                                contentDescription = "Subtitles",
                                tint = Color.White.copy(alpha = if (hasCaptions) 1f else 0.4f),
                                modifier = Modifier.size(if (isFullscreen) 18.dp else 14.dp)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (isFullscreen) 6.dp else 4.dp),
                            modifier = Modifier
                                .background(if (isZoomed) accent else Color.Black.copy(alpha = 0.7f), RectangleShape)
                                .border(0.8.dp, Color.White.copy(alpha = 0.45f), RectangleShape)
                                .clickable {
                                    MetroHaptics.click(view, hapticsEnabled)
                                    hudInteractionNonce++
                                    isZoomed = !isZoomed
                                }
                                .padding(horizontal = chipPadH, vertical = chipPadV)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CropFree,
                                contentDescription = "Fit to screen",
                                tint = Color.White,
                                modifier = Modifier.size(if (isFullscreen) 18.dp else 14.dp)
                            )
                            Text(
                                text = "fit to screen",
                                fontSize = chipFontSize,
                                fontWeight = FontWeight.Medium,
                                color = Color.White
                            )
                        }
                        Text(
                            text = if (showStats) "stats: on" else "stats",
                            fontSize = chipFontSize,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            modifier = Modifier
                                .background(if (showStats) accent else Color.Black.copy(alpha = 0.7f), RectangleShape)
                                .border(0.8.dp, Color.White.copy(alpha = 0.45f), RectangleShape)
                                .clickable {
                                    MetroHaptics.click(view, hapticsEnabled)
                                    hudInteractionNonce++
                                    showStats = !showStats
                                }
                                .padding(horizontal = chipPadH, vertical = chipPadV)
                        )
                    }
                }

                // Center Transport Buttons
                if (!isExtracting && !playerState.isBuffering) {
                    val transportSpacing = if (isFullscreen) 38.dp else 24.dp
                    val seekBtnSize = if (isFullscreen) 56.dp else 42.dp
                    val seekIconSize = if (isFullscreen) 30.dp else 22.dp
                    val playBtnSize = if (isFullscreen) 72.dp else 54.dp
                    val playIconSize = if (isFullscreen) 40.dp else 30.dp

                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(transportSpacing),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        com.wally.musesicktube.ui.components.MetroCircleIconButton(
                            icon = Icons.Default.FastRewind,
                            contentDescription = "-10s",
                            onClick = {
                                hudInteractionNonce++
                                playerManager.seekBy(-10_000L)
                            },
                            size = seekBtnSize,
                            iconSize = seekIconSize,
                            borderWidth = 1.2.dp,
                            unpressedBackground = Color.Black.copy(alpha = 0.55f),
                            useClickHaptic = true
                        )
                        com.wally.musesicktube.ui.components.MetroCircleIconButton(
                            icon = if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play Pause",
                            onClick = {
                                hudInteractionNonce++
                                playerManager.togglePlayPause()
                            },
                            size = playBtnSize,
                            iconSize = playIconSize,
                            borderWidth = 1.6.dp,
                            unpressedBackground = Color.Black.copy(alpha = 0.65f),
                            useClickHaptic = true
                        )
                        com.wally.musesicktube.ui.components.MetroCircleIconButton(
                            icon = Icons.Default.FastForward,
                            contentDescription = "+10s",
                            onClick = {
                                hudInteractionNonce++
                                playerManager.seekBy(10_000L)
                            },
                            size = seekBtnSize,
                            iconSize = seekIconSize,
                            borderWidth = 1.2.dp,
                            unpressedBackground = Color.Black.copy(alpha = 0.55f),
                            useClickHaptic = true
                        )
                    }
                }

                // Bottom Player Controls: Scrubber + [Timestamp (left) | Video Speed | Video Quality | Fullscreen]
                val bottomPadH = if (isFullscreen) 20.dp else 12.dp
                val bottomPadV = if (isFullscreen) 14.dp else 6.dp
                val bottomSpacing = if (isFullscreen) 14.dp else 8.dp
                val bottomChipPadH = if (isFullscreen) 11.dp else 8.dp
                val bottomChipPadV = if (isFullscreen) 6.dp else 3.dp
                val bottomFontSize = if (isFullscreen) 13.5.sp else 11.sp
                val fullscreenIconSize = if (isFullscreen) 30.dp else 22.dp

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))))
                        .padding(horizontal = bottomPadH, vertical = bottomPadV)
                        .align(Alignment.BottomCenter)
                ) {
                    val durMs = playerState.durationMs.coerceAtLeast(1L)
                    val curFraction = if (isDraggingSeek) dragSeekFraction else (playerState.currentPositionMs.toFloat() / durMs).coerceIn(0f, 1f)
                    MetroPhoneSlider(
                        value = curFraction,
                        onValueChange = { f ->
                            isDraggingSeek = true
                            dragSeekFraction = f
                        },
                        onValueChangeFinished = {
                            if (isDraggingSeek) {
                                playerManager.seekTo((dragSeekFraction * durMs).toLong())
                                isDraggingSeek = false
                                hudInteractionNonce++
                            }
                        },
                        valueRange = 0f..1f,
                        accentColor = accent,
                        modifier = Modifier.fillMaxWidth().height(if (isFullscreen) 34.dp else 26.dp)
                    )
                    if (isFullscreen) {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val displayPos = if (isDraggingSeek) (dragSeekFraction * durMs).toLong() else playerState.currentPositionMs
                        Text(
                            text = "${formatMs(displayPos)} / ${formatMs(playerState.durationMs)}",
                            fontSize = if (isFullscreen) 14.sp else 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color.White
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(bottomSpacing), verticalAlignment = Alignment.CenterVertically) {
                            val hasMultiAudio = (details?.audioTracks?.size ?: 0) > 1
                            val langText = (playerState.activeAudioTrack?.languageCode ?: "orig").uppercase()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .background(Color.Black.copy(alpha = 0.65f), RectangleShape)
                                    .border(
                                        0.8.dp,
                                        Color.White.copy(alpha = if (hasMultiAudio) 0.55f else 0.28f),
                                        RectangleShape
                                    )
                                    .clickable {
                                        MetroHaptics.click(view, hapticsEnabled)
                                        hudInteractionNonce++
                                        showLanguageDialog = true
                                    }
                                    .padding(horizontal = bottomChipPadH, vertical = bottomChipPadV)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Language,
                                    contentDescription = "Audio Language",
                                    tint = Color.White.copy(alpha = if (hasMultiAudio) 1f else 0.65f),
                                    modifier = Modifier.size(if (isFullscreen) 16.dp else 13.dp)
                                )
                                Text(
                                    text = langText,
                                    fontSize = bottomFontSize,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color.White.copy(alpha = if (hasMultiAudio) 1f else 0.72f)
                                )
                            }
                            Text(
                                text = String.format(Locale.US, "%.2fx", playerState.playbackSpeed),
                                fontSize = bottomFontSize,
                                fontFamily = FontFamily.Monospace,
                                color = Color.White,
                                modifier = Modifier
                                    .background(Color.Black.copy(alpha = 0.65f), RectangleShape)
                                    .border(0.8.dp, Color.White.copy(alpha = 0.45f), RectangleShape)
                                    .clickable {
                                        MetroHaptics.click(view, hapticsEnabled)
                                        hudInteractionNonce++
                                        showSpeedDialog = true
                                    }
                                    .padding(horizontal = bottomChipPadH, vertical = bottomChipPadV)
                            )
                            Text(
                                text = playerState.activeQuality?.let { "${it.label} ${it.tag}" } ?: "quality",
                                fontSize = bottomFontSize,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier
                                    .background(accent, RectangleShape)
                                    .clickable(enabled = (details?.qualities?.isNotEmpty() == true)) {
                                        MetroHaptics.click(view, hapticsEnabled)
                                        hudInteractionNonce++
                                        showQualityDialog = true
                                    }
                                    .padding(horizontal = bottomChipPadH, vertical = bottomChipPadV)
                            )
                            Icon(
                                imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = "Fullscreen",
                                tint = Color.White,
                                modifier = Modifier.size(fullscreenIconSize).clickable {
                                    MetroHaptics.click(view, hapticsEnabled)
                                    hudInteractionNonce++
                                    isFullscreen = !isFullscreen
                                }
                            )
                        }
                    }
                }
            }

            MetroSubtitleOverlay(
                playerManager = playerManager,
                isFullscreen = isFullscreen,
                showHud = showHud,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        if (!isFullscreen) {
            val isLiked = likedVideos.any { it.id == video.id }
            val inPlaylist = playlists.any { pl -> pl.videos.any { it.id == video.id } }
            val isSub = subscriptions.any { it.name.equals(video.channelName, ignoreCase = true) }
            val related = details?.relatedVideos.orEmpty()

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                item {
                    Text(
                        text = video.title.lowercase(),
                        fontFamily = GoogleSansFontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Light,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = video.channelName.lowercase(),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accent,
                            modifier = Modifier.clickable { onOpenChannel(video.channelId, video.channelName) }
                        )
                        val dateText = details?.uploadDate?.takeIf { it.isNotBlank() } ?: video.publishedText
                        val statsRest = listOf(video.viewCountText.lowercase(), dateText.lowercase())
                            .filter { it.isNotBlank() }
                            .joinToString(" • ")
                        if (statsRest.isNotBlank()) {
                            Text("• $statsRest", fontSize = 13.sp, color = MetroColors.SubtleText)
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetroActionButton(
                            label = if (isSub) "subscribed" else "subscribe",
                            active = isSub,
                            accent = accent,
                            onClick = { onToggleSubscribe(video.channelName, video.channelId, video.thumbnailUrl) },
                            modifier = Modifier.weight(1f)
                        )
                        MetroActionButton(
                            label = if (isLiked) "liked" else "like",
                            active = isLiked,
                            accent = accent,
                            onClick = { onToggleLike(video) },
                            icon = if (isLiked) Icons.Default.ThumbUp else Icons.Outlined.ThumbUp
                        )
                        MetroActionButton(
                            label = if (inPlaylist) "in playlist" else "add to playlist",
                            active = inPlaylist,
                            accent = accent,
                            onClick = { showPlaylistDialog = true },
                            icon = if (inPlaylist) Icons.AutoMirrored.Filled.PlaylistAddCheck else Icons.AutoMirrored.Filled.PlaylistAdd
                        )
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(if (autoplayNextEnabled) accent else Color.Black, RectangleShape)
                                .border(
                                    1.2.dp,
                                    if (autoplayNextEnabled) accent else Color.White.copy(alpha = 0.45f),
                                    RectangleShape
                                )
                                .clickable {
                                    MetroHaptics.click(view, hapticsEnabled)
                                    onToggleAutoplayNext()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.QueuePlayNext,
                                contentDescription = if (autoplayNextEnabled) "Autoplay next on" else "Autoplay next off",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (!details?.description.isNullOrBlank()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF0E0E0E), RectangleShape)
                                .border(0.8.dp, Color.White.copy(alpha = 0.2f), RectangleShape)
                                .clickable { showDescription = !showDescription }
                                .padding(12.dp)
                        ) {
                            Text(
                                text = if (showDescription) "hide description" else "description",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = details?.description.orEmpty(),
                                fontSize = 12.5.sp,
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = if (showDescription) Int.MAX_VALUE else 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Comments preview box below description
                item {
                    val topComment = comments.firstOrNull()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0E0E0E), RectangleShape)
                            .border(0.8.dp, Color.White.copy(alpha = 0.2f), RectangleShape)
                            .clickable {
                                MetroHaptics.click(view, hapticsEnabled)
                                showCommentsSheet = true
                            }
                            .padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "comments",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                            if (commentsCountText.isNotBlank()) {
                                Text(
                                    text = commentsCountText.lowercase(),
                                    fontSize = 11.5.sp,
                                    color = Color.White.copy(alpha = 0.56f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        when {
                            isLoadingComments && topComment == null -> {
                                Text(
                                    text = "loading comments...",
                                    fontSize = 12.5.sp,
                                    color = Color.White.copy(alpha = 0.6f)
                                )
                            }
                            topComment != null -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (topComment.authorAvatarUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = topComment.authorAvatarUrl,
                                                contentDescription = topComment.authorName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                                            )
                                        } else {
                                            Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = topComment.authorName,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White.copy(alpha = 0.72f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = topComment.text,
                                            fontSize = 12.5.sp,
                                            color = Color.White.copy(alpha = 0.88f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            else -> {
                                Text(
                                    text = "no comments yet",
                                    fontSize = 12.5.sp,
                                    color = Color.White.copy(alpha = 0.56f)
                                )
                            }
                        }
                    }
                }

                if (related.isNotEmpty()) {
                    item {
                        Text(
                            text = "up next",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Light,
                            color = Color.White,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(related, key = { it.id }) { rel ->
                        MetroVideoListRow(video = rel, onClick = { onSelectRelated(rel) })
                    }
                }
            }

                // Slide-up Comments Window (extends from bottom up to the bottom of the video player)
                androidx.compose.animation.AnimatedVisibility(
                    visible = showCommentsSheet,
                    enter = if (animationsEnabled) {
                        slideInVertically(tween(260, easing = MetroExpoEase)) { it } + fadeIn(tween(180))
                    } else androidx.compose.animation.EnterTransition.None,
                    exit = if (animationsEnabled) {
                        slideOutVertically(tween(220, easing = MetroExpoEase)) { it } + fadeOut(tween(150))
                    } else androidx.compose.animation.ExitTransition.None
                ) {
                    val commentsListState = rememberLazyListState()
                    LaunchedEffect(commentsListState.canScrollForward, comments.size, hasMoreComments, isLoadingMoreComments) {
                        if (!commentsListState.canScrollForward && comments.isNotEmpty() && hasMoreComments && !isLoadingMoreComments) {
                            onLoadMoreComments()
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MetroColors.Black)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.8.dp)
                                .background(Color.White.copy(alpha = 0.22f))
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "comments",
                                    fontFamily = GoogleSansFontFamily,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Light,
                                    color = Color.White
                                )
                                if (commentsCountText.isNotBlank()) {
                                    Text(
                                        text = commentsCountText.lowercase(),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = accent,
                                        modifier = Modifier.padding(bottom = 3.dp)
                                    )
                                }
                            }
                            MetroCircleIconButton(
                                icon = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Close comments",
                                onClick = { showCommentsSheet = false },
                                size = 34.dp,
                                iconSize = 20.dp,
                                borderWidth = 1.3.dp,
                                unpressedBackground = MetroColors.Black
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.6.dp)
                                .background(Color.White.copy(alpha = 0.14f))
                        )

                        when {
                            isLoadingComments && comments.isEmpty() -> {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    MetroCirclingDots(dotColor = Color.White, ringSize = 36.dp, dotRadius = 2.8.dp)
                                }
                            }
                            comments.isEmpty() -> {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "no comments found",
                                        fontSize = 14.sp,
                                        color = Color.White.copy(alpha = 0.6f)
                                    )
                                }
                            }
                            else -> {
                                LazyColumn(
                                    state = commentsListState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(comments, key = { it.id }) { comment ->
                                        CommentRow(comment = comment, accent = accent)
                                    }
                                    if (isLoadingMoreComments) {
                                        item(key = "comments_loading_more") {
                                            Box(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                MetroCirclingDots(dotColor = Color.White, ringSize = 24.dp, dotRadius = 2.2.dp)
                                            }
                                        }
                                    } else if (hasMoreComments) {
                                        item(key = "comments_load_more") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .border(0.8.dp, Color.White.copy(alpha = 0.3f), RectangleShape)
                                                    .clickable { onLoadMoreComments() }
                                                    .padding(vertical = 10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("load more comments", fontSize = 13.sp, color = Color.White)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // In-screen scrollable Metro sheet for "add to playlist" (no separate floating window)
    if (showPlaylistDialog) {
        var newPlaylistName by remember { mutableStateOf("") }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable { showPlaylistDialog = false },
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .background(Color(0xFF0A0A0A), RectangleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.28f), RectangleShape)
                    .clickable(enabled = false) {}
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "add to playlist",
                        fontFamily = GoogleSansFontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Light,
                        color = Color.White
                    )
                    Text(
                        text = "done",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier
                            .border(1.dp, accent, RectangleShape)
                            .clickable { showPlaylistDialog = false }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        singleLine = true,
                        placeholder = { Text("create new playlist...", fontSize = 13.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .height(52.dp)
                            .background(accent, RectangleShape)
                            .clickable {
                                val title = newPlaylistName.trim()
                                if (title.isNotEmpty()) {
                                    onCreatePlaylistAndAdd(title, video)
                                    newPlaylistName = ""
                                }
                            }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Create", tint = Color.White)
                    }
                }

                if (playlists.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                        Text("no playlists yet — create one above", fontSize = 13.5.sp, color = MetroColors.SubtleText)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(playlists, key = { it.id }) { pl ->
                            val contains = pl.videos.any { it.id == video.id }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (contains) accent.copy(alpha = 0.25f) else Color(0xFF141414), RectangleShape)
                                    .border(0.8.dp, if (contains) accent else Color.White.copy(alpha = 0.2f), RectangleShape)
                                    .clickable { onToggleVideoInPlaylist(pl.id, video) }
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pl.title.lowercase(), color = Color.White, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val sub = if (pl.isSyncedFromYouTube) "${pl.videos.size} videos · synced with youtube" else "${pl.videos.size} videos"
                                    Text(sub, color = MetroColors.SubtleText, fontSize = 11.sp)
                                }
                                if (contains) Icon(Icons.Default.Check, null, tint = accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun MetroSubtitleOverlay(
    playerManager: TubePlayerManager,
    isFullscreen: Boolean,
    showHud: Boolean,
    modifier: Modifier = Modifier
) {
    val cue by playerManager.activeSubtitleText.collectAsState()
    val text = cue?.takeIf { it.isNotBlank() } ?: return
    val bottomClearance = when {
        showHud && isFullscreen -> 112.dp
        showHud -> 78.dp
        isFullscreen -> 30.dp
        else -> 10.dp
    }
    Text(
        text = text,
        color = Color.White,
        fontSize = if (isFullscreen) 21.sp else 12.5.sp,
        lineHeight = if (isFullscreen) 27.sp else 16.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = GoogleSansFontFamily,
        textAlign = TextAlign.Center,
        modifier = modifier
            .padding(horizontal = if (isFullscreen) 28.dp else 14.dp)
            .padding(bottom = bottomClearance)
            .background(Color.Black.copy(alpha = 0.68f), RectangleShape)
            .padding(
                horizontal = if (isFullscreen) 12.dp else 7.dp,
                vertical = if (isFullscreen) 6.dp else 4.dp
            )
    )
}

@Composable
private fun MetroActionButton(
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    Row(
        modifier = modifier
            .height(38.dp)
            .background(if (active) accent else Color.Black, RectangleShape)
            .border(1.2.dp, if (active) accent else Color.White.copy(alpha = 0.45f), RectangleShape)
            .clickable {
                MetroHaptics.click(view, hapticsEnabled)
                onClick()
            }
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(5.dp))
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CommentRow(
    comment: VideoComment,
    accent: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0E0E0E), RectangleShape)
            .border(0.6.dp, Color.White.copy(alpha = 0.14f), RectangleShape)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            if (comment.authorAvatarUrl.isNotBlank()) {
                AsyncImage(
                    model = comment.authorAvatarUrl,
                    contentDescription = comment.authorName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                )
            } else {
                Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = comment.authorName,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (comment.isCreator) accent else Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (comment.isPinned) {
                    Text(
                        text = "pinned",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier
                            .border(0.6.dp, accent.copy(alpha = 0.7f), RectangleShape)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
                if (comment.publishedTimeText.isNotBlank()) {
                    Text(
                        text = comment.publishedTimeText.lowercase(),
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.5f),
                        maxLines = 1
                    )
                }
            }
            Text(
                text = comment.text,
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.9f),
                lineHeight = 18.sp
            )
            if (comment.likeCountText.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ThumbUp,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = comment.likeCountText,
                        fontSize = 11.5.sp,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val h = total / 3600L
    val m = (total % 3600L) / 60L
    val s = total % 60L
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
