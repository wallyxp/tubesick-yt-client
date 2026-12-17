package com.wally.musesicktube.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.wally.musesicktube.model.ChannelPageData
import com.wally.musesicktube.model.SubscribedChannel
import com.wally.musesicktube.model.VideoItem
import com.wally.musesicktube.model.VideoPlaylist
import androidx.compose.ui.platform.LocalView
import com.wally.musesicktube.ui.components.LocalHapticsEnabled
import com.wally.musesicktube.ui.components.LocalMetroFontSizes
import com.wally.musesicktube.ui.components.MetroCirclingDots
import com.wally.musesicktube.ui.components.MetroColors
import com.wally.musesicktube.ui.components.MetroExpoEase
import com.wally.musesicktube.ui.components.MetroHaptics
import com.wally.musesicktube.ui.components.MetroPivotTabs
import com.wally.musesicktube.ui.components.MetroScreenHeaderBar
import com.wally.musesicktube.ui.theme.GoogleSansFontFamily
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun MetroChannelScreen(
    channelName: String,
    channelPage: ChannelPageData?,
    isLoading: Boolean,
    isLoadingMoreVideos: Boolean,
    isLoadingMorePlaylists: Boolean,
    selectedPlaylistTitle: String?,
    selectedPlaylistVideos: List<VideoItem>,
    isLoadingPlaylist: Boolean,
    isLoadingMorePlaylistVideos: Boolean,
    hasMorePlaylistVideos: Boolean = false,
    subscriptions: List<SubscribedChannel>,
    hasMiniPlayer: Boolean,
    onToggleSubscribe: (name: String, id: String, avatarUrl: String) -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onLoadMoreVideos: () -> Unit,
    onLoadMorePlaylists: () -> Unit,
    onOpenPlaylist: (VideoPlaylist) -> Unit,
    onLoadMorePlaylistVideos: () -> Unit,
    onClearPlaylistSelection: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val fontSizes = LocalMetroFontSizes.current
    val scope = rememberCoroutineScope()
    val tabs = remember { listOf("videos", "playlists") }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
    val bottomPad = 24.dp

    val displayName = channelPage?.name?.takeIf { it.isNotBlank() } ?: channelName
    val displayAvatar = channelPage?.avatarUrl.orEmpty()
    val displayId = channelPage?.channelId.orEmpty()
    val isSubscribed = subscriptions.any { it.name.equals(displayName, ignoreCase = true) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        MetroScreenHeaderBar(
            title = displayName,
            subtitle = channelPage?.handle?.takeIf { it.isNotBlank() },
            onBack = onBack
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .background(Color(0xFF0E0E0E), RectangleShape)
                .border(0.8.dp, Color.White.copy(alpha = 0.22f), RectangleShape)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .background(accent, RectangleShape),
                contentAlignment = Alignment.Center
            ) {
                if (displayAvatar.isNotBlank()) {
                    AsyncImage(
                        model = displayAvatar,
                        contentDescription = displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(28.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName.lowercase(),
                    fontFamily = GoogleSansFontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subMeta = listOfNotNull(
                    channelPage?.subscriberText?.takeIf { it.isNotBlank() }?.lowercase(),
                    channelPage?.let { "${it.videos.size}${if (it.videosContinuation != null) "+" else ""} videos · ${it.playlists.size}${if (it.playlistsContinuation != null) "+" else ""} playlists" }
                ).joinToString(" • ")
                if (subMeta.isNotBlank()) {
                    Text(
                        text = subMeta,
                        fontSize = 11.5.sp,
                        color = MetroColors.SubtleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isSubscribed) "subscribed" else "subscribe",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier
                    .background(if (isSubscribed) accent else Color.Black, RectangleShape)
                    .border(1.dp, if (isSubscribed) accent else Color.White.copy(alpha = 0.45f), RectangleShape)
                    .clickable { onToggleSubscribe(displayName, displayId, displayAvatar) }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }

        val view = LocalView.current
        val hapticsEnabled = LocalHapticsEnabled.current
        var lastSettledChPage by remember { mutableIntStateOf(pagerState.settledPage) }
        LaunchedEffect(pagerState.settledPage) {
            if (pagerState.settledPage != lastSettledChPage) {
                lastSettledChPage = pagerState.settledPage
                MetroHaptics.tick(view, hapticsEnabled)
            }
        }

        MetroPivotTabs(
            tabs = tabs,
            selectedIndex = pagerState.targetPage,
            onSelectTab = { idx ->
                onClearPlaylistSelection()
                scope.launch {
                    pagerState.animateScrollToPage(
                        idx,
                        animationSpec = androidx.compose.animation.core.tween(240, easing = MetroExpoEase)
                    )
                }
            },
            pagerState = pagerState,
            modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)
        )

        if (isLoading && channelPage == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    MetroCirclingDots(dotColor = Color.White, ringSize = 42.dp, dotRadius = 3.dp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("loading channel videos & playlists...", color = MetroColors.SubtleText, fontWeight = FontWeight.Light)
                }
            }
        } else {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                if (page == 0) {
                    val videos = channelPage?.videos.orEmpty()
                    val hasMoreV = !channelPage?.videosContinuation.isNullOrBlank()
                    val videosListState = rememberLazyListState()
                    var visibleCount by remember(displayId) { mutableIntStateOf(8) }
                    var isRevealingVideos by remember(displayId) { mutableStateOf(false) }
                    val visibleVideos = remember(videos, visibleCount) { videos.take(visibleCount) }
                    val latestVideosSize by rememberUpdatedState(videos.size)
                    val latestHasMoreV by rememberUpdatedState(hasMoreV)
                    val latestLoadingMoreV by rememberUpdatedState(isLoadingMoreVideos)

                    LaunchedEffect(videosListState, displayId) {
                        snapshotFlow {
                            val info = videosListState.layoutInfo
                            val total = info.totalItemsCount
                            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                            Triple(total > 0 && last >= total - 2, latestVideosSize, latestHasMoreV)
                        }.collect { (nearEnd, totalLoaded, hasMoreRemote) ->
                            if (nearEnd && !isRevealingVideos && !latestLoadingMoreV) {
                                if (visibleCount < totalLoaded) {
                                    isRevealingVideos = true
                                    delay(260L)
                                    visibleCount = (visibleCount + 10).coerceAtMost(latestVideosSize)
                                    isRevealingVideos = false
                                } else if (hasMoreRemote) {
                                    onLoadMoreVideos()
                                }
                            }
                        }
                    }

                    if (videos.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("no videos found for this channel", color = MetroColors.SubtleText, fontSize = 15.sp)
                        }
                    } else {
                        LazyColumn(
                            state = videosListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottomPad),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(visibleVideos, key = { it.id }) { vid ->
                                MetroVideoListRow(video = vid, onClick = { onVideoClick(vid) })
                            }
                            if (isLoadingMoreVideos || isRevealingVideos || visibleCount < videos.size || hasMoreV) {
                                item(key = "ch_videos_loading") {
                                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                                        MetroCirclingDots(dotColor = Color.White, ringSize = 28.dp, dotRadius = 2.4.dp)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val playlists = channelPage?.playlists.orEmpty()
                    val hasMorePl = !channelPage?.playlistsContinuation.isNullOrBlank()
                    if (selectedPlaylistTitle != null) {
                        val plVidState = rememberLazyListState()
                        var visiblePlVidCount by remember(selectedPlaylistTitle) { mutableIntStateOf(8) }
                        var isRevealingPlVideos by remember(selectedPlaylistTitle) { mutableStateOf(false) }
                        val visiblePlVideos = remember(selectedPlaylistVideos, visiblePlVidCount) {
                            selectedPlaylistVideos.take(visiblePlVidCount)
                        }
                        val latestPlVidSize by rememberUpdatedState(selectedPlaylistVideos.size)
                        val latestHasMorePlVid by rememberUpdatedState(hasMorePlaylistVideos)
                        val latestLoadingMorePlVid by rememberUpdatedState(isLoadingMorePlaylistVideos)

                        LaunchedEffect(plVidState, selectedPlaylistTitle) {
                            snapshotFlow {
                                val info = plVidState.layoutInfo
                                val total = info.totalItemsCount
                                val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                                Triple(total > 0 && last >= total - 2, latestPlVidSize, latestHasMorePlVid)
                            }.collect { (nearEnd, totalLoaded, hasMoreRemote) ->
                                if (nearEnd && !isRevealingPlVideos && !latestLoadingMorePlVid) {
                                    if (visiblePlVidCount < totalLoaded) {
                                        isRevealingPlVideos = true
                                        delay(260L)
                                        visiblePlVidCount = (visiblePlVidCount + 10).coerceAtMost(latestPlVidSize)
                                        isRevealingPlVideos = false
                                    } else if (hasMoreRemote) {
                                        onLoadMorePlaylistVideos()
                                    }
                                }
                            }
                        }

                        LazyColumn(
                            state = plVidState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottomPad),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Text(
                                        text = selectedPlaylistTitle.lowercase(),
                                        fontSize = fontSizes.sectionSp.sp,
                                        fontWeight = FontWeight.Light,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "all playlists",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = accent,
                                        modifier = Modifier.clickable(onClick = onClearPlaylistSelection)
                                    )
                                }
                            }
                            if (isLoadingPlaylist) {
                                item {
                                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) {
                                        MetroCirclingDots(dotColor = Color.White, ringSize = 32.dp, dotRadius = 2.6.dp)
                                    }
                                }
                            } else if (selectedPlaylistVideos.isEmpty()) {
                                item {
                                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                                        Text("no videos in this playlist", color = MetroColors.SubtleText, fontSize = 15.sp)
                                    }
                                }
                            } else {
                                items(visiblePlVideos, key = { it.id }) { vid ->
                                    MetroVideoListRow(video = vid, onClick = { onVideoClick(vid) })
                                }
                                if (isLoadingMorePlaylistVideos || isRevealingPlVideos || visiblePlVidCount < selectedPlaylistVideos.size || hasMorePlaylistVideos) {
                                    item(key = "pl_videos_loading") {
                                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                                            MetroCirclingDots(dotColor = Color.White, ringSize = 28.dp, dotRadius = 2.4.dp)
                                        }
                                    }
                                }
                            }
                        }
                    } else if (playlists.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("no public playlists on this channel", color = MetroColors.SubtleText, fontSize = 15.sp)
                        }
                    } else {
                        val plListState = rememberLazyListState()
                        var visiblePlCount by remember(displayId) { mutableIntStateOf(8) }
                        var isRevealingPlaylists by remember(displayId) { mutableStateOf(false) }
                        val visiblePlaylists = remember(playlists, visiblePlCount) { playlists.take(visiblePlCount) }
                        val latestPlSize by rememberUpdatedState(playlists.size)
                        val latestHasMorePl by rememberUpdatedState(hasMorePl)
                        val latestLoadingMorePl by rememberUpdatedState(isLoadingMorePlaylists)

                        LaunchedEffect(plListState, displayId) {
                            snapshotFlow {
                                val info = plListState.layoutInfo
                                val total = info.totalItemsCount
                                val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                                Triple(total > 0 && last >= total - 2, latestPlSize, latestHasMorePl)
                            }.collect { (nearEnd, totalLoaded, hasMoreRemote) ->
                                if (nearEnd && !isRevealingPlaylists && !latestLoadingMorePl) {
                                    if (visiblePlCount < totalLoaded) {
                                        isRevealingPlaylists = true
                                        delay(260L)
                                        visiblePlCount = (visiblePlCount + 10).coerceAtMost(latestPlSize)
                                        isRevealingPlaylists = false
                                    } else if (hasMoreRemote) {
                                        onLoadMorePlaylists()
                                    }
                                }
                            }
                        }

                        LazyColumn(
                            state = plListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottomPad),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(visiblePlaylists, key = { it.id }) { pl ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFF101010), RectangleShape)
                                        .border(0.8.dp, Color.White.copy(alpha = 0.22f), RectangleShape)
                                        .clickable { onOpenPlaylist(pl) }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 92.dp, height = 54.dp)
                                            .background(accent, RectangleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!pl.thumbnailUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = pl.thumbnailUrl,
                                                contentDescription = pl.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Icon(Icons.Default.PlayArrow, null, tint = Color.White)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pl.title.lowercase(),
                                            fontFamily = GoogleSansFontFamily,
                                            fontSize = fontSizes.listTitleSp.sp,
                                            color = Color.White,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text("channel playlist · tap to open", fontSize = 11.5.sp, color = MetroColors.SubtleText)
                                    }
                                }
                            }
                            if (isLoadingMorePlaylists || isRevealingPlaylists || visiblePlCount < playlists.size || hasMorePl) {
                                item(key = "ch_playlists_loading") {
                                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                                        MetroCirclingDots(dotColor = Color.White, ringSize = 28.dp, dotRadius = 2.4.dp)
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
