package com.wally.musesicktube.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.wally.musesicktube.model.RelatedCreatorSuggestion
import com.wally.musesicktube.model.SubscribedChannel
import com.wally.musesicktube.model.VideoItem
import com.wally.musesicktube.model.VideoPlaylist
import com.wally.musesicktube.repository.HomeFeeds
import com.wally.musesicktube.ui.components.LocalHapticsEnabled
import com.wally.musesicktube.ui.components.LocalMetroFontSizes
import com.wally.musesicktube.ui.components.MetroCirclingDots
import com.wally.musesicktube.ui.components.MetroColors
import com.wally.musesicktube.ui.components.MetroExpoEase
import com.wally.musesicktube.ui.components.MetroHaptics
import com.wally.musesicktube.ui.components.MetroPanoramaHeader
import com.wally.musesicktube.ui.components.MetroPivotTabs
import com.wally.musesicktube.ui.components.MetroVideoLiveTile
import com.wally.musesicktube.ui.theme.GoogleSansFontFamily
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun MetroHomeScreen(
    panoramaTitle: String,
    selectedPageIndex: Int,
    onPageSelected: (Int) -> Unit,
    homeFeeds: HomeFeeds,
    isFeedLoading: Boolean,
    loadingHomeSections: Set<String> = emptySet(),
    history: List<VideoItem>,
    playlists: List<VideoPlaylist>,
    likedVideos: List<VideoItem>,
    subscriptions: List<SubscribedChannel>,
    hasMiniPlayer: Boolean,
    mixedFeedMode: Boolean = false,
    onRefreshFeeds: () -> Unit,
    onLoadMoreSection: (String) -> Unit = {},
    onVideoClick: (VideoItem) -> Unit,
    onClearHistory: () -> Unit,
    onClearSubscriptions: () -> Unit = {},
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onRemoveFromPlaylist: (playlistId: String, videoId: String) -> Unit,
    onOpenChannel: (channelId: String, channelName: String, channelAvatar: String) -> Unit,
    onLoadChannelLogos: (List<String>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Single "for you" section + playlists (saved) + history + liked + channels
    val tabs = remember { listOf("for you", "playlists", "history", "liked", "channels") }
    val pagerState = rememberPagerState(initialPage = selectedPageIndex.coerceIn(0, tabs.lastIndex), pageCount = { tabs.size })
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    var parallaxProgress by remember { mutableFloatStateOf(0f) }
    var headerHeightPx by remember { mutableFloatStateOf(0f) }
    var headerOffsetPx by remember { mutableFloatStateOf(0f) }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val maxCollapse = headerHeightPx
                if (maxCollapse <= 0f || available.y == 0f) return Offset.Zero
                val prev = headerOffsetPx
                val next = (prev + available.y).coerceIn(-maxCollapse, 0f)
                val consumed = next - prev
                headerOffsetPx = next
                return Offset(0f, consumed)
            }
        }
    }

    LaunchedEffect(selectedPageIndex) {
        if (pagerState.currentPage != selectedPageIndex && selectedPageIndex in tabs.indices) {
            pagerState.animateScrollToPage(
                selectedPageIndex,
                animationSpec = androidx.compose.animation.core.tween(240, easing = MetroExpoEase)
            )
        }
    }
    var lastSettledPage by remember { mutableIntStateOf(pagerState.settledPage) }
    LaunchedEffect(pagerState.settledPage) {
        val page = pagerState.settledPage
        if (page != lastSettledPage) {
            lastSettledPage = page
            MetroHaptics.tick(view, hapticsEnabled)
        }
        onPageSelected(page)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .nestedScroll(nestedScrollConnection)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clipToBounds()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val fullH = placeable.height.toFloat()
                    if (headerHeightPx != fullH) {
                        headerHeightPx = fullH
                        if (headerOffsetPx < -fullH) headerOffsetPx = -fullH
                    }
                    val visibleH = (fullH + headerOffsetPx).roundToInt().coerceIn(0, placeable.height)
                    layout(placeable.width, visibleH) {
                        placeable.placeRelative(0, headerOffsetPx.roundToInt())
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            ) {
                MetroPanoramaHeader(
                    title = panoramaTitle,
                    parallaxProgress = parallaxProgress,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        MetroPivotTabs(
            tabs = tabs,
            selectedIndex = pagerState.targetPage,
            onSelectTab = { idx ->
                scope.launch {
                    pagerState.animateScrollToPage(
                        idx,
                        animationSpec = androidx.compose.animation.core.tween(240, easing = MetroExpoEase)
                    )
                }
            },
            pagerState = pagerState,
            onScrollProgressChanged = { parallaxProgress = it },
            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp)
        )

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 2,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { page ->
            when (page) {
                0 -> MetroForYouFeedPage(
                    feeds = homeFeeds,
                    isLoading = isFeedLoading,
                    loadingSections = loadingHomeSections,
                    history = history,
                    hasMiniPlayer = hasMiniPlayer,
                    mixedFeedMode = mixedFeedMode,
                    isHeaderExpanded = headerOffsetPx >= -1f,
                    onRefresh = onRefreshFeeds,
                    onLoadMoreSection = onLoadMoreSection,
                    onVideoClick = onVideoClick,
                    onCreatorClick = { creatorName ->
                        val known = subscriptions.firstOrNull { it.name.equals(creatorName, ignoreCase = true) }
                        onOpenChannel(known?.channelId.orEmpty(), creatorName, known?.sampleThumbnail.orEmpty())
                    }
                )
                1 -> MetroPlaylistsPage(
                    playlists = playlists,
                    hasMiniPlayer = hasMiniPlayer,
                    onVideoClick = onVideoClick,
                    onCreatePlaylist = onCreatePlaylist,
                    onDeletePlaylist = onDeletePlaylist,
                    onRemoveVideo = onRemoveFromPlaylist
                )
                2 -> MetroVideoListPage(
                    title = "watch history",
                    videos = history,
                    emptyText = "videos you watch will appear here",
                    hasMiniPlayer = hasMiniPlayer,
                    actionLabel = if (history.isNotEmpty()) "clear all" else null,
                    onAction = onClearHistory,
                    onVideoClick = onVideoClick
                )
                3 -> MetroVideoListPage(
                    title = "liked videos",
                    videos = likedVideos,
                    emptyText = "like any video while watching to see it here",
                    hasMiniPlayer = hasMiniPlayer,
                    onVideoClick = onVideoClick
                )
                else -> MetroChannelsPage(
                    channels = subscriptions,
                    onLoadChannelLogos = onLoadChannelLogos,
                    onClearSubscriptions = onClearSubscriptions,
                    onChannelClick = { ch -> onOpenChannel(ch.channelId, ch.name, ch.sampleThumbnail) }
                )
            }
        }
    }
}

@Composable
private fun MetroForYouFeedPage(
    feeds: HomeFeeds,
    isLoading: Boolean,
    loadingSections: Set<String>,
    history: List<VideoItem>,
    hasMiniPlayer: Boolean,
    mixedFeedMode: Boolean = false,
    isHeaderExpanded: Boolean = true,
    onRefresh: () -> Unit,
    onLoadMoreSection: (String) -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onCreatorClick: (String) -> Unit
) {
    val fontSizes = LocalMetroFontSizes.current
    val accent = MaterialTheme.colorScheme.primary
    val hasAnyVideos = feeds.fromChosenCreators.isNotEmpty() ||
        feeds.fromRelatedCreators.isNotEmpty() ||
        feeds.genreHighlights.isNotEmpty()
    val hasAny = if (mixedFeedMode) {
        hasAnyVideos
    } else {
        hasAnyVideos || feeds.relatedCreators.isNotEmpty()
    }

    if (isLoading && !hasAny) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                MetroCirclingDots(dotColor = Color.White, ringSize = 44.dp, dotRadius = 3.2.dp)
                Spacer(modifier = Modifier.height(14.dp))
                Text("building your for you feed...", color = Color.White.copy(alpha = 0.72f), fontWeight = FontWeight.Light)
            }
        }
        return
    }

    val mixedVideos = remember(feeds, mixedFeedMode) {
        if (!mixedFeedMode) emptyList()
        else {
            val buckets = buildList {
                if (feeds.fromChosenCreators.isNotEmpty()) add(feeds.fromChosenCreators)
                if (feeds.fromRelatedCreators.isNotEmpty()) add(feeds.fromRelatedCreators)
                feeds.genreHighlights.forEach { (_, list) ->
                    if (list.isNotEmpty()) add(list)
                }
            }
            val maxLen = buckets.maxOfOrNull { it.size } ?: 0
            val interleaved = ArrayList<VideoItem>()
            for (i in 0 until maxLen) {
                for (bucket in buckets) {
                    if (i < bucket.size) interleaved.add(bucket[i])
                }
            }
            interleaved.distinctBy { it.id }
        }
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val density = LocalDensity.current
    val isRefreshing = isLoading && hasAny
    val triggerThresholdPx = with(density) { 68.dp.toPx() }
    val maxPullPx = with(density) { 116.dp.toPx() }
    val refreshHoldPx = with(density) { 54.dp.toPx() }
    val ringSizePx = with(density) { 26.dp.toPx() }

    val pullOffsetPx = remember { Animatable(0f) }
    var rawDragPx by remember { mutableFloatStateOf(0f) }
    var thresholdHapticFired by remember { mutableStateOf(false) }

    // Smooth rubber-band mapping: 1:1 responsive feel near top, gentle resistance past threshold
    fun rubberBand(raw: Float): Float {
        if (raw <= 0f) return 0f
        val d = raw * 0.62f
        return (maxPullPx * d) / (maxPullPx + d * 0.85f)
    }

    val settleSpring = remember {
        spring<Float>(
            dampingRatio = 0.84f,
            stiffness = 380f
        )
    }

    LaunchedEffect(isRefreshing) {
        if (!isRefreshing && (pullOffsetPx.value > 0f || rawDragPx > 0f)) {
            rawDragPx = 0f
            thresholdHapticFired = false
            pullOffsetPx.animateTo(0f, settleSpring)
        }
    }

    LaunchedEffect(isHeaderExpanded) {
        if (!isHeaderExpanded && !isRefreshing && (pullOffsetPx.value > 0f || rawDragPx > 0f)) {
            rawDragPx = 0f
            thresholdHapticFired = false
            pullOffsetPx.animateTo(0f, settleSpring)
        }
    }

    val pullNestedScroll = remember(isRefreshing, isHeaderExpanded, triggerThresholdPx, maxPullPx, refreshHoldPx, hapticsEnabled) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && !isRefreshing && rawDragPx > 0f && available.y < 0f) {
                    val prevOffset = pullOffsetPx.value
                    val nextRaw = (rawDragPx + available.y).coerceAtLeast(0f)
                    rawDragPx = nextRaw
                    val nextOffset = rubberBand(nextRaw)
                    if (nextOffset < triggerThresholdPx) thresholdHapticFired = false
                    scope.launch { pullOffsetPx.snapTo(nextOffset) }
                    val consumed = (nextOffset - prevOffset).coerceIn(available.y, 0f)
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                val atTop = listState.firstVisibleItemIndex == 0 &&
                    listState.firstVisibleItemScrollOffset == 0 &&
                    isHeaderExpanded
                if (source == NestedScrollSource.UserInput && !isRefreshing && atTop && available.y > 0f) {
                    val nextRaw = (rawDragPx + available.y).coerceAtLeast(0f)
                    rawDragPx = nextRaw
                    val nextOffset = rubberBand(nextRaw)
                    if (nextOffset >= triggerThresholdPx && !thresholdHapticFired) {
                        thresholdHapticFired = true
                        MetroHaptics.tick(view, hapticsEnabled)
                    }
                    scope.launch { pullOffsetPx.snapTo(nextOffset) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (!isRefreshing && (rawDragPx > 0f || pullOffsetPx.value > 0f)) {
                    val shouldRefresh = pullOffsetPx.value >= triggerThresholdPx
                    rawDragPx = 0f
                    thresholdHapticFired = false
                    if (shouldRefresh) {
                        pullOffsetPx.animateTo(refreshHoldPx, settleSpring)
                        onRefresh()
                    } else {
                        pullOffsetPx.animateTo(0f, settleSpring)
                    }
                }
                return Velocity.Zero
            }
        }
    }

    val showPullIndicator by remember {
        derivedStateOf { pullOffsetPx.value > 0.5f }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .nestedScroll(pullNestedScroll)
    ) {
        // Dots sit directly behind the feed with no background box and reveal smoothly in the gap
        if (isRefreshing || showPullIndicator) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        val currentOffset = pullOffsetPx.value
                        val p = if (isRefreshing) 1f else (currentOffset / triggerThresholdPx).coerceIn(0f, 1f)
                        translationY = ((currentOffset - ringSizePx) * 0.5f).coerceAtLeast(-ringSizePx * 0.4f)
                        alpha = (p * 1.15f).coerceIn(0f, 1f)
                        val s = 0.62f + 0.38f * p
                        scaleX = s
                        scaleY = s
                    }
            ) {
                MetroCirclingDots(
                    dotColor = accent,
                    ringSize = 26.dp,
                    dotRadius = 2.4.dp
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = pullOffsetPx.value },
            contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
        // 1. Continue Watching
        if (history.isNotEmpty()) {
            item {
                VideoTileSection(
                    sectionTitle = "continue watching",
                    videos = history.take(10),
                    seedOffset = 0,
                    wideFirst = false,
                    onVideoClick = onVideoClick
                )
            }
        }

        if (mixedFeedMode) {
            itemsIndexed(mixedVideos, key = { idx, v -> "mixed_${v.id}_$idx" }) { idx, vid ->
                val tileColor = MetroColors.TilePalette[(idx + 12) % MetroColors.TilePalette.size]
                MetroVideoLiveTile(
                    video = vid,
                    tileColor = tileColor,
                    seed = idx + 12,
                    height = 196.dp,
                    onClick = { onVideoClick(vid) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                )
            }

            if (feeds.relatedContinuationTokens.isNotEmpty()) {
                item(key = "mixed_load_more") {
                    LaunchedEffect(mixedVideos.size) {
                        if ("related_creators" !in loadingSections) {
                            onLoadMoreSection("related_creators")
                        }
                    }
                    if ("related_creators" in loadingSections) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            MetroCirclingDots(dotColor = Color.White, ringSize = 24.dp, dotRadius = 2.2.dp)
                        }
                    }
                }
            }
        } else {
            // 2. Suggested Related Creators
            if (feeds.relatedCreators.isNotEmpty()) {
                item {
                    RelatedCreatorsSection(
                        creators = feeds.relatedCreators,
                        onCreatorClick = onCreatorClick
                    )
                }
            }

            // 3. Videos from Chosen Creators
            if (feeds.fromChosenCreators.isNotEmpty()) {
                item {
                    VideoTileSection(
                        sectionTitle = "from your chosen creators",
                        actionLabel = "refresh",
                        onActionClick = onRefresh,
                        videos = feeds.fromChosenCreators,
                        seedOffset = 6,
                        wideFirst = true,
                        onVideoClick = onVideoClick
                    )
                }
            }

            // 4. Recent & Suggested Videos from Related Creators (with horizontal load-more)
            if (feeds.fromRelatedCreators.isNotEmpty()) {
                item {
                    VideoTileSection(
                        sectionTitle = "suggested from related creators",
                        videos = feeds.fromRelatedCreators,
                        seedOffset = 14,
                        wideFirst = false,
                        hasMore = feeds.relatedContinuationTokens.isNotEmpty(),
                        isLoadingMore = "related_creators" in loadingSections,
                        onLoadMore = { onLoadMoreSection("related_creators") },
                        onVideoClick = onVideoClick
                    )
                }
            }

            // 5. Tailored Genres (each with horizontal load-more)
            feeds.genreHighlights.forEachIndexed { idx, (genre, list) ->
                val key = "genre_$genre"
                item(key = key) {
                    VideoTileSection(
                        sectionTitle = genre.lowercase(),
                        videos = list,
                        seedOffset = 22 + idx * 7,
                        wideFirst = idx % 2 == 0,
                        hasMore = feeds.genreContinuations.containsKey(genre),
                        isLoadingMore = key in loadingSections,
                        onLoadMore = { onLoadMoreSection(key) },
                        onVideoClick = onVideoClick
                    )
                }
            }
        }

        if (!hasAny) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "tap to retry loading streams",
                        color = accent,
                        fontSize = fontSizes.sectionSp.sp,
                        fontWeight = FontWeight.Light,
                        modifier = Modifier.clickable(onClick = onRefresh)
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun RelatedCreatorsSection(
    creators: List<RelatedCreatorSuggestion>,
    onCreatorClick: (String) -> Unit
) {
    val fontSizes = LocalMetroFontSizes.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "suggested related creators",
            fontFamily = GoogleSansFontFamily,
            fontSize = fontSizes.sectionSp.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = (-0.5).sp,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(creators, key = { idx, c -> "${c.name}_$idx" }) { idx, creator ->
                val tileColor = MetroColors.TilePalette[(idx * 3) % MetroColors.TilePalette.size]
                Box(
                    modifier = Modifier
                        .size(width = 144.dp, height = 132.dp)
                        .background(tileColor, RectangleShape)
                        .border(0.6.dp, Color.White.copy(alpha = 0.22f), RectangleShape)
                        .clickable { onCreatorClick(creator.name) }
                ) {
                    if (creator.thumbnailUrl.isNotBlank()) {
                        AsyncImage(
                            model = creator.thumbnailUrl,
                            contentDescription = creator.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))))
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = creator.name.lowercase(),
                            fontFamily = GoogleSansFontFamily,
                            fontSize = fontSizes.tileSp.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = creator.reason,
                            fontSize = 10.5.sp,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoTileSection(
    sectionTitle: String,
    videos: List<VideoItem>,
    seedOffset: Int,
    wideFirst: Boolean,
    onVideoClick: (VideoItem) -> Unit,
    hasMore: Boolean = false,
    isLoadingMore: Boolean = false,
    onLoadMore: (() -> Unit)? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val fontSizes = LocalMetroFontSizes.current
    val accent = MaterialTheme.colorScheme.primary
    val rowState = rememberLazyListState()

    if (hasMore && onLoadMore != null) {
        LaunchedEffect(rowState, videos.size, hasMore, isLoadingMore) {
            snapshotFlow {
                val info = rowState.layoutInfo
                val total = info.totalItemsCount
                val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                total > 0 && lastVisible >= total - 2
            }
                .distinctUntilChanged()
                .collect { nearEnd ->
                    if (nearEnd && hasMore && !isLoadingMore) {
                        onLoadMore()
                    }
                }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = sectionTitle,
                fontFamily = GoogleSansFontFamily,
                fontSize = fontSizes.sectionSp.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-0.5).sp,
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
                modifier = Modifier.weight(1f)
            )
            if (actionLabel != null && onActionClick != null) {
                Text(
                    text = actionLabel,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = accent,
                    modifier = Modifier.clickable(onClick = onActionClick)
                )
            }
        }
        LazyRow(
            state = rowState,
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            itemsIndexed(videos, key = { idx, v -> "${sectionTitle}_${v.id}_$idx" }) { idx, video ->
                val tileWidth = if (wideFirst && idx == 0) 284.dp else 186.dp
                val tileColor = MetroColors.TilePalette[(idx + seedOffset) % MetroColors.TilePalette.size]
                MetroVideoLiveTile(
                    video = video,
                    tileColor = tileColor,
                    seed = seedOffset + idx,
                    height = 152.dp,
                    onClick = { onVideoClick(video) },
                    modifier = Modifier.width(tileWidth)
                )
            }
            if (isLoadingMore || hasMore) {
                item(key = "${sectionTitle}_more_dots") {
                    Box(
                        modifier = Modifier
                            .width(84.dp)
                            .height(152.dp)
                            .background(Color(0xFF0E0E0E), RectangleShape)
                            .border(0.6.dp, Color.White.copy(alpha = 0.16f), RectangleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        MetroCirclingDots(
                            dotColor = Color.White,
                            ringSize = 30.dp,
                            dotRadius = 2.4.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetroPlaylistsPage(
    playlists: List<VideoPlaylist>,
    hasMiniPlayer: Boolean,
    onVideoClick: (VideoItem) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onRemoveVideo: (playlistId: String, videoId: String) -> Unit
) {
    val fontSizes = LocalMetroFontSizes.current
    val accent = MaterialTheme.colorScheme.primary
    var selectedPlaylistId by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val selectedPlaylist = playlists.firstOrNull { it.id == selectedPlaylistId }

    if (showCreateDialog) {
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            shape = RectangleShape,
            containerColor = Color(0xFF0A0A0A),
            title = { Text("new playlist", color = Color.White, fontWeight = FontWeight.Light) },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    placeholder = { Text("playlist title") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (title.isNotBlank()) {
                            onCreatePlaylist(title.trim())
                            showCreateDialog = false
                        }
                    }
                ) { Text("create", color = accent) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("cancel", color = Color.White) }
            }
        )
    }

    val plListState = rememberLazyListState()
    var visiblePlCount by remember { mutableIntStateOf(12) }
    var visiblePlVidCount by remember(selectedPlaylistId) { mutableIntStateOf(12) }

    LaunchedEffect(plListState, selectedPlaylistId, playlists.size, selectedPlaylist?.videos?.size, visiblePlCount, visiblePlVidCount) {
        snapshotFlow {
            val info = plListState.layoutInfo
            val total = info.totalItemsCount
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && last >= total - 3
        }
            .distinctUntilChanged()
            .collect { nearEnd ->
                if (nearEnd) {
                    if (selectedPlaylist != null && visiblePlVidCount < selectedPlaylist.videos.size) {
                        visiblePlVidCount = (visiblePlVidCount + 12).coerceAtMost(selectedPlaylist.videos.size)
                    } else if (selectedPlaylist == null && visiblePlCount < playlists.size) {
                        visiblePlCount = (visiblePlCount + 12).coerceAtMost(playlists.size)
                    }
                }
            }
    }

    val visiblePlaylists = remember(playlists, visiblePlCount) { playlists.take(visiblePlCount) }
    val visiblePlVideos = remember(selectedPlaylist?.videos, visiblePlVidCount) {
        selectedPlaylist?.videos?.take(visiblePlVidCount).orEmpty()
    }

    LazyColumn(
        state = plListState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = selectedPlaylist?.title?.lowercase() ?: "playlists",
                    fontSize = fontSizes.sectionSp.sp,
                    fontWeight = FontWeight.Light,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                if (selectedPlaylist != null) {
                    Text(
                        text = "all playlists",
                        fontSize = 13.sp,
                        color = accent,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable { selectedPlaylistId = null }
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .background(accent, RectangleShape)
                            .clickable { showCreateDialog = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("new playlist", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (selectedPlaylist != null) {
            if (selectedPlaylist.videos.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 64.dp), contentAlignment = Alignment.Center) {
                        Text("no videos in this playlist yet", color = MetroColors.SubtleText, fontSize = 15.sp)
                    }
                }
            } else {
                items(visiblePlVideos, key = { it.id }) { vid ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.weight(1f)) {
                            MetroVideoListRow(video = vid, onClick = { onVideoClick(vid) })
                        }
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Remove",
                            tint = Color.White.copy(alpha = 0.65f),
                            modifier = Modifier
                                .size(34.dp)
                                .clickable { onRemoveVideo(selectedPlaylist.id, vid.id) }
                                .padding(6.dp)
                        )
                    }
                }
                if (visiblePlVidCount < selectedPlaylist.videos.size) {
                    item(key = "home_pl_vids_more") {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                            MetroCirclingDots(dotColor = Color.White, ringSize = 24.dp, dotRadius = 2.dp)
                        }
                    }
                }
            }
        } else if (playlists.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 72.dp), contentAlignment = Alignment.Center) {
                    Text("create a playlist or sync your youtube account in settings", fontSize = 15.5.sp, fontWeight = FontWeight.Light, color = MetroColors.SubtleText)
                }
            }
        } else {
            items(visiblePlaylists, key = { it.id }) { pl ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF101010), RectangleShape)
                        .border(0.8.dp, Color.White.copy(alpha = 0.24f), RectangleShape)
                        .clickable { selectedPlaylistId = pl.id }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 88.dp, height = 56.dp)
                            .background(accent, RectangleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val thumb = pl.thumbnailUrl ?: pl.videos.firstOrNull()?.thumbnailUrl
                        if (!thumb.isNullOrBlank()) {
                            AsyncImage(
                                model = thumb,
                                contentDescription = pl.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pl.title.lowercase(),
                            fontSize = fontSizes.listTitleSp.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = if (pl.isSyncedFromYouTube) {
                            "${pl.videos.size} videos · synced with youtube"
                        } else {
                            "${pl.videos.size} videos · local"
                        }
                        Text(meta, fontSize = fontSizes.listSubtitleSp.sp, color = if (pl.isSyncedFromYouTube) accent else MetroColors.SubtleText)
                    }
                    if (!pl.isSyncedFromYouTube) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete playlist",
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier
                                .size(32.dp)
                                .clickable { onDeletePlaylist(pl.id) }
                                .padding(6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MetroVideoListPage(
    title: String,
    videos: List<VideoItem>,
    emptyText: String,
    hasMiniPlayer: Boolean,
    onVideoClick: (VideoItem) -> Unit,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val fontSizes = LocalMetroFontSizes.current
    val accent = MaterialTheme.colorScheme.primary

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(title, fontSize = fontSizes.sectionSp.sp, fontWeight = FontWeight.Light, color = Color.White)
                if (actionLabel != null && onAction != null) {
                    Text(
                        text = actionLabel,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = accent,
                        modifier = Modifier.clickable(onClick = onAction)
                    )
                }
            }
        }
        if (videos.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 80.dp), contentAlignment = Alignment.Center) {
                    Text(emptyText, fontSize = 17.sp, fontWeight = FontWeight.Light, color = MetroColors.SubtleText)
                }
            }
        } else {
            items(videos, key = { it.id }) { video ->
                MetroVideoListRow(video = video, onClick = { onVideoClick(video) })
            }
        }
    }
}

@Composable
fun MetroVideoListRow(
    video: VideoItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fontSizes = LocalMetroFontSizes.current
    val accent = MaterialTheme.colorScheme.primary
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                MetroHaptics.click(view, hapticsEnabled)
                onClick()
            }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(118.dp)
                .height(66.dp)
                .background(Color(0xFF141414), RectangleShape)
        ) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (video.is4kHint) {
                Text(
                    text = "4K",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .background(accent, RectangleShape)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
            if (video.durationText.isNotBlank()) {
                Text(
                    text = video.durationText,
                    fontSize = 9.5.sp,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .background(Color.Black.copy(alpha = 0.84f), RectangleShape)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.title.lowercase(),
                fontFamily = GoogleSansFontFamily,
                fontSize = fontSizes.listTitleSp.sp,
                lineHeight = (fontSizes.listTitleSp + 4).sp,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            val sub = listOf(video.channelName, video.viewCountText, video.publishedText)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
                .lowercase()
            Text(
                text = sub,
                fontSize = fontSizes.listSubtitleSp.sp,
                color = MetroColors.SubtleText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private sealed interface ChannelAppListRow {
    data class LetterHeader(val letter: Char) : ChannelAppListRow
    data class ChannelEntry(val channel: SubscribedChannel) : ChannelAppListRow
}

@Composable
private fun MetroChannelsPage(
    channels: List<SubscribedChannel>,
    onLoadChannelLogos: (List<String>) -> Unit,
    onClearSubscriptions: () -> Unit,
    onChannelClick: (SubscribedChannel) -> Unit
) {
    val fontSizes = LocalMetroFontSizes.current
    val accent = MaterialTheme.colorScheme.primary
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var filterQuery by remember { mutableStateOf("") }
    var showJumpGrid by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

    val sortedFiltered = remember(channels, filterQuery) {
        val q = filterQuery.trim()
        channels
            .filter { q.isBlank() || it.name.contains(q, ignoreCase = true) }
            .sortedBy { it.name.lowercase() }
    }

    val (flatRows, letterIndices) = remember(sortedFiltered) {
        val grouped = sortedFiltered.groupBy { ch ->
            val c = ch.name.trim().firstOrNull()?.lowercaseChar() ?: '#'
            if (c in 'a'..'z') c else '#'
        }.toSortedMap(compareBy { if (it == '#') ' ' else it })

        val rows = ArrayList<ChannelAppListRow>(sortedFiltered.size + grouped.size)
        val indices = HashMap<Char, Int>(grouped.size)
        grouped.forEach { (letter, chList) ->
            indices[letter] = rows.size
            rows.add(ChannelAppListRow.LetterHeader(letter))
            chList.forEach { ch -> rows.add(ChannelAppListRow.ChannelEntry(ch)) }
        }
        rows to indices
    }

    // Gradually load channel logos for rows currently visible (+ 4 row lookahead) as the user scrolls
    LaunchedEffect(listState, flatRows) {
        if (flatRows.isEmpty()) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo
            val first = visible.firstOrNull()?.index ?: 0
            val last = ((visible.lastOrNull()?.index ?: 10) + 4).coerceAtMost(flatRows.lastIndex)
            first..last
        }
            .distinctUntilChanged()
            .collect { range ->
                val names = range.mapNotNull { idx ->
                    (flatRows.getOrNull(idx) as? ChannelAppListRow.ChannelEntry)?.channel?.name
                }
                if (names.isNotEmpty()) {
                    onLoadChannelLogos(names)
                }
            }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Search bar aligned cleanly at 20.dp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .background(Color(0xFF0B0B0B), RectangleShape)
                    .border(1.4.dp, Color.White.copy(alpha = 0.58f), RectangleShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (filterQuery.isEmpty()) {
                        Text(
                            text = "search ${channels.size} channels...",
                            color = Color.White.copy(alpha = 0.45f),
                            fontSize = 14.5.sp
                        )
                    }
                    BasicTextField(
                        value = filterQuery,
                        onValueChange = { filterQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = GoogleSansFontFamily,
                            color = Color.White,
                            fontSize = 14.5.sp
                        ),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (filterQuery.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear",
                        tint = Color.White.copy(alpha = 0.75f),
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { filterQuery = "" }
                    )
                }
            }

            if (channels.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${channels.size} subscribed",
                        fontSize = 12.sp,
                        color = MetroColors.SubtleText
                    )
                    Text(
                        text = "clear all subscriptions",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFFF6B6B),
                        modifier = Modifier
                            .border(0.8.dp, Color(0xFFFF6B6B).copy(alpha = 0.55f), RectangleShape)
                            .clickable { showClearDialog = true }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (channels.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "subscribe while watching or sync youtube in settings",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Light,
                        color = MetroColors.SubtleText
                    )
                }
            } else if (sortedFiltered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "no channels match \"$filterQuery\"",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Light,
                        color = MetroColors.SubtleText
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = flatRows,
                        key = { row ->
                            when (row) {
                                is ChannelAppListRow.LetterHeader -> "hdr_${row.letter}"
                                is ChannelAppListRow.ChannelEntry -> "ch_${row.channel.channelId}_${row.channel.name}"
                            }
                        }
                    ) { row ->
                        when (row) {
                            is ChannelAppListRow.LetterHeader -> {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 6.dp, bottom = 2.dp)
                                        .size(40.dp)
                                        .border(1.6.dp, accent, RectangleShape)
                                        .clickable { showJumpGrid = true }
                                        .padding(start = 7.dp, bottom = 3.dp),
                                    contentAlignment = Alignment.BottomStart
                                ) {
                                    Text(
                                        text = row.letter.toString(),
                                        fontFamily = GoogleSansFontFamily,
                                        fontSize = 21.sp,
                                        fontWeight = FontWeight.Light,
                                        color = accent
                                    )
                                }
                            }
                            is ChannelAppListRow.ChannelEntry -> {
                                val ch = row.channel
                                val imgUrl = if (ch.sampleThumbnail.startsWith("//")) "https:${ch.sampleThumbnail}" else ch.sampleThumbnail
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onChannelClick(ch) }
                                        .padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .background(accent, RectangleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (imgUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = imgUrl,
                                                contentDescription = ch.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text(
                                                text = ch.name.take(1).lowercase(),
                                                fontFamily = GoogleSansFontFamily,
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Light,
                                                color = Color.White
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Text(
                                        text = ch.name.lowercase(),
                                        fontFamily = GoogleSansFontFamily,
                                        fontSize = (fontSizes.listTitleSp + 2).coerceIn(16, 28).sp,
                                        fontWeight = FontWeight.Light,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showClearDialog) {
            AlertDialog(
                onDismissRequest = { showClearDialog = false },
                containerColor = Color(0xFF101010),
                title = { Text("clear all subscriptions?", color = Color.White, fontWeight = FontWeight.Light) },
                text = { Text("Remove all ${channels.size} subscribed channels from tubesick?", color = MetroColors.SubtleText) },
                confirmButton = {
                    TextButton(onClick = {
                        showClearDialog = false
                        onClearSubscriptions()
                    }) { Text("clear all", color = Color(0xFFFF6B6B)) }
                },
                dismissButton = {
                    TextButton(onClick = { showClearDialog = false }) { Text("cancel", color = Color.White) }
                }
            )
        }

        if (showJumpGrid) {
            val allKeys = remember { listOf('#') + ('a'..'z').toList() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
                    .clickable { showJumpGrid = false }
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    allKeys.chunked(4).forEach { rowChars ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowChars.forEach { c ->
                                val targetIdx = letterIndices[c]
                                val enabled = targetIdx != null
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                        .background(if (enabled) accent else Color(0xFF1A1A1A), RectangleShape)
                                        .clickable(enabled = enabled) {
                                            showJumpGrid = false
                                            if (targetIdx != null) {
                                                scope.launch { listState.animateScrollToItem(targetIdx) }
                                            }
                                        }
                                        .padding(start = 10.dp, bottom = 6.dp),
                                    contentAlignment = Alignment.BottomStart
                                ) {
                                    Text(
                                        text = c.toString(),
                                        fontFamily = GoogleSansFontFamily,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Light,
                                        color = if (enabled) Color.White else Color.White.copy(alpha = 0.25f)
                                    )
                                }
                            }
                            if (rowChars.size < 4) {
                                repeat(4 - rowChars.size) { Spacer(modifier = Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}
