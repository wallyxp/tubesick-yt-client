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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.wally.musesicktube.model.ChannelSearchItem
import com.wally.musesicktube.model.SearchCategory
import com.wally.musesicktube.model.SubscribedChannel
import com.wally.musesicktube.model.VideoItem
import com.wally.musesicktube.ui.components.LocalHapticsEnabled
import com.wally.musesicktube.ui.components.LocalMetroFontSizes
import com.wally.musesicktube.ui.components.MetroCirclingDots
import com.wally.musesicktube.ui.components.MetroColors
import com.wally.musesicktube.ui.components.MetroHaptics
import com.wally.musesicktube.ui.components.MetroHorizontalDots
import com.wally.musesicktube.ui.components.MetroScreenHeaderBar
import com.wally.musesicktube.ui.theme.GoogleSansFontFamily
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun MetroSearchScreen(
    query: String,
    selectedCategory: SearchCategory,
    videos: List<VideoItem>,
    channels: List<ChannelSearchItem>,
    suggestions: List<String> = emptyList(),
    recentSearches: List<String>,
    subscriptions: List<SubscribedChannel>,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    hasMoreResults: Boolean,
    hasMiniPlayer: Boolean,
    onSelectCategory: (SearchCategory) -> Unit,
    onQueryDraftChange: (String) -> Unit = {},
    onClearSearch: () -> Unit = {},
    onQuerySubmit: (String) -> Unit,
    onLoadMore: () -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onOpenChannel: (ChannelSearchItem) -> Unit,
    onToggleSubscribe: (String, String, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by remember(query) { mutableStateOf(query) }
    val focusManager = LocalFocusManager.current
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val accent = MaterialTheme.colorScheme.primary
    val bottomPadding = 24.dp

    val displayedChannels = remember(channels, selectedCategory) {
        when (selectedCategory) {
            SearchCategory.ALL -> channels
            SearchCategory.CHANNELS -> channels
            SearchCategory.VIDEOS -> emptyList()
        }
    }
    val displayedVideos = remember(videos, selectedCategory) {
        when (selectedCategory) {
            SearchCategory.ALL, SearchCategory.VIDEOS -> videos
            SearchCategory.CHANNELS -> emptyList()
        }
    }
    val hasAnyResults = displayedChannels.isNotEmpty() || displayedVideos.isNotEmpty()

    val listState = rememberLazyListState()
    LaunchedEffect(listState, hasMoreResults, isLoadingMore, isLoading, selectedCategory, query) {
        snapshotFlow {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && lastVisible >= total - 3
        }
            .distinctUntilChanged()
            .collect { nearEnd ->
                if (nearEnd && hasMoreResults && !isLoadingMore && !isLoading) {
                    onLoadMore()
                }
            }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        MetroScreenHeaderBar(title = "search", onBack = onBack)

        // Sharp Metro Search Box (also accepts direct YouTube URL / video ID)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .background(Color(0xFF0B0B0B), RectangleShape)
                .border(1.5.dp, Color.White.copy(alpha = 0.65f), RectangleShape)
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (draft.isEmpty()) {
                    Text(
                        text = "search youtube or paste 4k url...",
                        color = Color.White.copy(alpha = 0.45f),
                        fontSize = 15.sp
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = {
                        draft = it
                        onQueryDraftChange(it)
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = GoogleSansFontFamily,
                        color = Color.White,
                        fontSize = 15.sp
                    ),
                    cursorBrush = SolidColor(accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            focusManager.clearFocus()
                            onQuerySubmit(draft)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (draft.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Clear",
                    tint = Color.White.copy(alpha = 0.75f),
                    modifier = Modifier
                        .size(20.dp)
                        .clickable {
                            MetroHaptics.click(view, hapticsEnabled)
                            draft = ""
                            onClearSearch()
                        }
                )
            }
        }

        // Category Strip: all, videos, channels
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SearchCategory.entries, key = { it.name }) { cat ->
                val active = selectedCategory == cat
                Text(
                    text = cat.label,
                    fontSize = 13.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = Color.White,
                    modifier = Modifier
                        .background(if (active) accent else Color.Black, RectangleShape)
                        .border(1.dp, if (active) accent else Color.White.copy(alpha = 0.35f), RectangleShape)
                        .clickable {
                            MetroHaptics.click(view, hapticsEnabled)
                            onSelectCategory(cat)
                        }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Horizontally scrollable recent searches below all / videos / channels
        if (recentSearches.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(recentSearches, key = { it }) { rec ->
                    Text(
                        text = rec.lowercase(),
                        fontSize = 12.5.sp,
                        color = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier
                            .background(Color(0xFF141414), RectangleShape)
                            .border(0.8.dp, Color.White.copy(alpha = 0.28f), RectangleShape)
                            .clickable {
                                MetroHaptics.click(view, hapticsEnabled)
                                draft = rec
                                focusManager.clearFocus()
                                onQuerySubmit(rec)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (isLoading && hasAnyResults) {
            MetroHorizontalDots(
                dotColor = accent,
                dotRadius = 2.4.dp,
                barHeight = 10.dp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
            )
        }

        when {
            isLoading && !hasAnyResults -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        MetroCirclingDots(dotColor = Color.White, ringSize = 44.dp, dotRadius = 3.2.dp)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text("searching...", color = Color.White.copy(alpha = 0.72f), fontWeight = FontWeight.Light)
                    }
                }
            }
            !hasAnyResults && query.isBlank() -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottomPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (suggestions.isNotEmpty() && draft.isNotBlank()) {
                        item {
                            Text("search suggestions", fontSize = 18.sp, fontWeight = FontWeight.Light, color = Color.White)
                        }
                        items(suggestions, key = { it }) { sug ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF0E0E0E), RectangleShape)
                                    .border(0.8.dp, Color.White.copy(alpha = 0.16f), RectangleShape)
                                    .clickable {
                                        MetroHaptics.click(view, hapticsEnabled)
                                        draft = sug
                                        focusManager.clearFocus()
                                        onQuerySubmit(sug)
                                    }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(sug.lowercase(), color = Color.White, fontSize = 15.sp)
                            }
                        }
                    } else if (draft.isBlank()) {
                        item {
                            Text(
                                text = "type to see search suggestions",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Light,
                                color = Color.White.copy(alpha = 0.56f),
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
            }
            !hasAnyResults -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("no matching ${selectedCategory.label} found", color = MetroColors.SubtleText, fontSize = 16.sp, fontWeight = FontWeight.Light)
                }
            }
            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 4.dp,
                        bottom = bottomPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (displayedChannels.isNotEmpty()) {
                        if (selectedCategory == SearchCategory.ALL) {
                            item(key = "header_channels") {
                                Text("channels", fontSize = 16.sp, fontWeight = FontWeight.Light, color = accent)
                            }
                        }
                        items(displayedChannels, key = { "ch_${it.channelId}_${it.name}" }) { ch ->
                            val isSub = subscriptions.any { it.name.equals(ch.name, ignoreCase = true) }
                            ChannelSearchRow(
                                channel = ch,
                                isSubscribed = isSub,
                                accent = accent,
                                onOpenChannel = { onOpenChannel(ch) },
                                onToggleSubscribe = { onToggleSubscribe(ch.name, ch.channelId, ch.thumbnailUrl) }
                            )
                        }
                    }

                    if (displayedVideos.isNotEmpty()) {
                        if (selectedCategory == SearchCategory.ALL && displayedChannels.isNotEmpty()) {
                            item(key = "header_videos") {
                                Text("videos", fontSize = 16.sp, fontWeight = FontWeight.Light, color = accent, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                        items(displayedVideos, key = { "vid_${it.id}" }) { item ->
                            MetroVideoListRow(video = item, onClick = { onVideoClick(item) })
                        }
                    }

                    if (isLoadingMore) {
                        item(key = "loading_more_dots") {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                MetroHorizontalDots(dotColor = accent, dotRadius = 2.4.dp, barHeight = 10.dp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("loading more results...", fontSize = 11.5.sp, color = MetroColors.SubtleText)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelSearchRow(
    channel: ChannelSearchItem,
    isSubscribed: Boolean,
    accent: Color,
    onOpenChannel: () -> Unit,
    onToggleSubscribe: () -> Unit
) {
    val fontSizes = LocalMetroFontSizes.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF101010), RectangleShape)
            .border(0.8.dp, Color.White.copy(alpha = 0.22f), RectangleShape)
            .clickable(onClick = onOpenChannel)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            if (channel.thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = channel.thumbnailUrl,
                    contentDescription = channel.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                )
            } else {
                Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel.name.lowercase(),
                fontFamily = GoogleSansFontFamily,
                fontSize = fontSizes.listTitleSp.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val sub = listOf(channel.subscriberText, channel.videoCountText)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
                .lowercase()
                .ifBlank { "youtube channel" }
            Text(
                text = sub,
                fontSize = fontSizes.listSubtitleSp.sp,
                color = MetroColors.SubtleText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (isSubscribed) "subscribed" else "subscribe",
            fontSize = 11.5.sp,
            fontWeight = if (isSubscribed) FontWeight.Bold else FontWeight.Medium,
            color = Color.White,
            modifier = Modifier
                .background(if (isSubscribed) accent else Color.Black, RectangleShape)
                .border(1.dp, if (isSubscribed) accent else Color.White.copy(alpha = 0.45f), RectangleShape)
                .clickable(onClick = onToggleSubscribe)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
