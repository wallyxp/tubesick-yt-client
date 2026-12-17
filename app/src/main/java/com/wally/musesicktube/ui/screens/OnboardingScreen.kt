package com.wally.musesicktube.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.wally.musesicktube.model.CreatorPreset
import com.wally.musesicktube.model.TubesickCatalog
import com.wally.musesicktube.ui.components.LocalAnimationsEnabled
import com.wally.musesicktube.ui.components.LocalHapticsEnabled
import com.wally.musesicktube.ui.components.LocalLiveTileIntervalSec
import com.wally.musesicktube.ui.components.LocalLiveTilesEnabled
import com.wally.musesicktube.ui.components.MetroCirclingDots
import com.wally.musesicktube.ui.components.MetroColors
import com.wally.musesicktube.ui.components.MetroExpoEase
import com.wally.musesicktube.ui.components.MetroHaptics
import com.wally.musesicktube.ui.theme.GoogleSansFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

@Composable
fun MetroOnboardingScreen(
    initialCreators: List<String>,
    initialGenres: List<String>,
    onSearchChannels: suspend (String) -> List<CreatorPreset>,
    onFinish: (creators: List<String>, genres: List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    var step by remember { mutableIntStateOf(0) } // 0 = YouTubers (>=3), 1 = Genres (>=5)
    var chosenCreators by remember { mutableStateOf(initialCreators) }
    var chosenGenres by remember { mutableStateOf(initialGenres) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        if (step == 0) {
            CreatorsPickerContent(
                title = "welcome to tubesick",
                subtitle = "pick at least 3 favourite youtubers (if any)",
                selectedCreators = chosenCreators,
                onUpdateCreators = { chosenCreators = it },
                onSearchChannels = onSearchChannels,
                showPresetsInitially = true,
                modifier = Modifier.weight(1f)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A0A0A))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.8.dp)
                        .background(Color.White.copy(alpha = 0.2f))
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "skip if none",
                        fontSize = 14.sp,
                        color = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier
                            .border(1.dp, Color.White.copy(alpha = 0.35f), RectangleShape)
                            .clickable { step = 1 }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                    val ready = chosenCreators.size >= 3
                    Text(
                        text = if (ready) "next (${chosenCreators.size} chosen)" else "pick ${3 - chosenCreators.size} more",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier
                            .background(if (ready) accent else Color(0xFF242424), RectangleShape)
                            .clickable(enabled = ready) { step = 1 }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
        } else {
            GenresPickerContent(
                title = "your video taste",
                subtitle = "choose at least 5 favourite video genres",
                selectedGenres = chosenGenres,
                onUpdateGenres = { chosenGenres = it },
                modifier = Modifier.weight(1f)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A0A0A))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.8.dp)
                        .background(Color.White.copy(alpha = 0.2f))
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "back",
                        fontSize = 14.sp,
                        color = Color.White,
                        modifier = Modifier
                            .border(1.dp, Color.White.copy(alpha = 0.4f), RectangleShape)
                            .clickable { step = 0 }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                    val ready = chosenGenres.size >= 5
                    Text(
                        text = if (ready) "start watching (${chosenGenres.size})" else "pick ${5 - chosenGenres.size} more (${chosenGenres.size}/5)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier
                            .background(if (ready) accent else Color(0xFF242424), RectangleShape)
                            .clickable(enabled = ready) { onFinish(chosenCreators, chosenGenres) }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun EditFavoriteCreatorsDialog(
    initialCreators: List<String>,
    onSearchChannels: suspend (String) -> List<CreatorPreset>,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    var chosen by remember { mutableStateOf(initialCreators) }
    BackHandler(onBack = onDismiss)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(enabled = false) {}
            .statusBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            CreatorsPickerContent(
                title = "favourite youtubers",
                subtitle = "pick at least 3 creators (used to personalize for you)",
                selectedCreators = chosen,
                onUpdateCreators = { chosen = it },
                onSearchChannels = onSearchChannels,
                showPresetsInitially = false,
                modifier = Modifier.weight(1f)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A0A0A))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.8.dp)
                        .background(Color.White.copy(alpha = 0.2f))
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "cancel",
                        fontSize = 14.sp,
                        color = Color.White,
                        modifier = Modifier
                            .border(1.dp, Color.White.copy(alpha = 0.4f), RectangleShape)
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                    val valid = chosen.isEmpty() || chosen.size >= 3
                    Text(
                        text = if (valid) "save (${chosen.size})" else "pick ${3 - chosen.size} more",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier
                            .background(if (valid) accent else Color(0xFF242424), RectangleShape)
                            .clickable(enabled = valid) { onSave(chosen) }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun EditFavoriteGenresDialog(
    initialGenres: List<String>,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    var chosen by remember { mutableStateOf(initialGenres) }
    BackHandler(onBack = onDismiss)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(enabled = false) {}
            .statusBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            GenresPickerContent(
                title = "favourite genres",
                subtitle = "choose at least 5 video genres for your for you feed",
                selectedGenres = chosen,
                onUpdateGenres = { chosen = it },
                modifier = Modifier.weight(1f)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A0A0A))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.8.dp)
                        .background(Color.White.copy(alpha = 0.2f))
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "cancel",
                        fontSize = 14.sp,
                        color = Color.White,
                        modifier = Modifier
                            .border(1.dp, Color.White.copy(alpha = 0.4f), RectangleShape)
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                    val valid = chosen.size >= 5
                    Text(
                        text = if (valid) "save (${chosen.size} genres)" else "pick ${5 - chosen.size} more (${chosen.size}/5)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier
                            .background(if (valid) accent else Color(0xFF242424), RectangleShape)
                            .clickable(enabled = valid) { onSave(chosen) }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CreatorsPickerContent(
    title: String,
    subtitle: String,
    selectedCreators: List<String>,
    onUpdateCreators: (List<String>) -> Unit,
    onSearchChannels: suspend (String) -> List<CreatorPreset>,
    showPresetsInitially: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<CreatorPreset>>(emptyList()) }
    val creatorMetaCache = remember {
        mutableStateMapOf<String, CreatorPreset>().apply {
            TubesickCatalog.CREATORS.forEach { put(it.name.lowercase(), it) }
        }
    }

    // Live debounced search as the user types
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.isBlank()) {
            searchResults = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        delay(300)
        isSearching = true
        val results = runCatching { onSearchChannels(q) }.getOrDefault(emptyList())
        results.forEach { creatorMetaCache[it.name.lowercase()] = it }
        searchResults = results
        isSearching = false
    }

    // Hydrate channel photos for any already-pinned creators missing a thumbnail
    LaunchedEffect(selectedCreators) {
        selectedCreators.forEach { name ->
            val key = name.lowercase()
            val cached = creatorMetaCache[key]
            if (cached == null || cached.thumbnailUrl.isBlank()) {
                val results = runCatching { onSearchChannels(name) }.getOrDefault(emptyList())
                val match = results.firstOrNull { it.name.equals(name, ignoreCase = true) }
                    ?: results.firstOrNull()
                if (match != null && match.thumbnailUrl.isNotBlank()) {
                    creatorMetaCache[key] = match.copy(name = name)
                }
            }
        }
    }

    val pinnedList = remember(selectedCreators, creatorMetaCache.size, creatorMetaCache.values.toList()) {
        selectedCreators.map { name ->
            creatorMetaCache[name.lowercase()] ?: CreatorPreset(name, "pinned youtubers")
        }
    }
    val pinnedRows = remember(pinnedList) { pinnedList.chunked(2) }

    val resultList = remember(searchResults, selectedCreators, query, showPresetsInitially) {
        val base = when {
            query.isNotBlank() -> searchResults
            showPresetsInitially -> TubesickCatalog.CREATORS
            else -> emptyList()
        }
        base.filter { preset ->
            selectedCreators.none { it.equals(preset.name, ignoreCase = true) }
        }.distinctBy { it.name.lowercase() }
    }
    val resultRows = remember(resultList) { resultList.chunked(2) }

    fun toggleCreator(preset: CreatorPreset) {
        creatorMetaCache[preset.name.lowercase()] = preset
        val exists = selectedCreators.any { it.equals(preset.name, ignoreCase = true) }
        onUpdateCreators(
            if (exists) selectedCreators.filterNot { it.equals(preset.name, ignoreCase = true) }
            else selectedCreators + preset.name
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 18.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = title,
                fontFamily = GoogleSansFontFamily,
                fontSize = 34.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-1.0).sp,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(subtitle, fontSize = 13.5.sp, color = MetroColors.SubtleText, modifier = Modifier.weight(1f).padding(end = 12.dp))
                Text(
                    text = "${selectedCreators.size} selected",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("search or add any youtuber...", fontSize = 13.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = accent
                    ),
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .height(54.dp)
                        .background(accent, RectangleShape)
                        .clickable {
                            val q = query.trim()
                            if (q.isNotBlank()) {
                                scope.launch {
                                    isSearching = true
                                    val results = runCatching { onSearchChannels(q) }.getOrDefault(emptyList())
                                    results.forEach { creatorMetaCache[it.name.lowercase()] = it }
                                    searchResults = results
                                    isSearching = false
                                }
                            }
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSearching) {
                        MetroCirclingDots(ringSize = 20.dp, dotRadius = 1.8.dp)
                    } else {
                        Icon(Icons.Default.Search, contentDescription = "Search", tint = Color.White)
                    }
                }
                if (query.trim().isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .height(54.dp)
                            .border(1.dp, accent, RectangleShape)
                            .clickable {
                                val q = query.trim()
                                if (q.isNotBlank()) {
                                    if (selectedCreators.none { it.equals(q, ignoreCase = true) }) {
                                        onUpdateCreators(selectedCreators + q)
                                    }
                                    query = ""
                                }
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add directly", tint = accent)
                    }
                }
            }
        }

        if (pinnedRows.isNotEmpty()) {
            item(key = "pinned_header") {
                Text(
                    text = "PINNED",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(
                items = pinnedRows,
                key = { pair -> "pinned_" + pair.joinToString("_") { it.name.lowercase() } }
            ) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth().animateItem(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEachIndexed { idx, preset ->
                        CreatorLiveTile(
                            preset = preset,
                            isSelected = true,
                            tileColor = accent,
                            seed = preset.name.hashCode() + idx,
                            onClick = { toggleCreator(preset) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        if (resultRows.isNotEmpty()) {
            item(key = "results_header") {
                Text(
                    text = if (query.isNotBlank()) "SEARCH RESULTS" else "SUGGESTED",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MetroColors.SubtleText,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(
                items = resultRows,
                key = { pair -> "result_" + pair.joinToString("_") { it.name.lowercase() } }
            ) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth().animateItem(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEachIndexed { idx, preset ->
                        val paletteColor = MetroColors.TilePalette[(preset.name.hashCode().let { if (it < 0) -it else it } + idx) % MetroColors.TilePalette.size]
                        CreatorLiveTile(
                            preset = preset,
                            isSelected = false,
                            tileColor = paletteColor,
                            seed = preset.name.hashCode() + idx,
                            onClick = { toggleCreator(preset) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        } else if (!isSearching && pinnedRows.isEmpty()) {
            item(key = "empty_hint") {
                Text(
                    text = if (query.isNotBlank()) "no channels found for \"${query.trim()}\"" else "type a channel name above to search youtubers",
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.56f),
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun CreatorLiveTile(
    preset: CreatorPreset,
    isSelected: Boolean,
    tileColor: Color,
    seed: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val animationsEnabled = LocalAnimationsEnabled.current
    val liveTilesEnabled = LocalLiveTilesEnabled.current
    val intervalSec = LocalLiveTileIntervalSec.current
    val density = LocalDensity.current.density
    val accent = MaterialTheme.colorScheme.primary

    val entrance = remember(preset.name) { Animatable(if (animationsEnabled) 0f else 1f) }
    LaunchedEffect(preset.name, animationsEnabled) {
        if (!animationsEnabled) {
            entrance.snapTo(1f)
        } else {
            entrance.animateTo(1f, tween(280, easing = MetroExpoEase))
        }
    }

    var liveTick by remember(preset.name, intervalSec) { mutableIntStateOf(0) }
    LaunchedEffect(animationsEnabled, liveTilesEnabled, preset.name, intervalSec) {
        if (!animationsEnabled || !liveTilesEnabled) {
            liveTick = 0
            return@LaunchedEffect
        }
        val absSeed = if (seed < 0) -seed else seed
        val baseMs = (intervalSec.coerceIn(1.0f, 15.0f) * 1000f).roundToLong()
        delay(800L + (absSeed % 5) * (baseMs / 4L).coerceAtLeast(250L))
        while (true) {
            liveTick++
            delay(baseMs + (absSeed % 4) * 350L)
        }
    }

    val isFlippedBack = animationsEnabled && liveTilesEnabled && (liveTick % 2 == 1)
    val flipDegrees by animateFloatAsState(
        targetValue = if (isFlippedBack) 180f else 0f,
        animationSpec = tween(if (animationsEnabled) 540 else 0, easing = MetroExpoEase),
        label = "creator_tile_flip"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && animationsEnabled) 0.96f else 1f,
        animationSpec = tween(if (animationsEnabled) 130 else 0, easing = MetroExpoEase),
        label = "creator_tile_press"
    )

    Box(
        modifier = modifier
            .height(104.dp)
            .graphicsLayer {
                val p = entrance.value
                if (p < 0.999f) {
                    alpha = p
                    translationY = (1f - p) * (18f * density)
                    scaleX = 0.94f + 0.06f * p
                    scaleY = 0.94f + 0.06f * p
                }
            }
            .graphicsLayer {
                cameraDistance = 12f * density
                scaleX = pressScale
                scaleY = pressScale
                rotationX = flipDegrees
            }
            .clip(RectangleShape)
            .background(if (isSelected) accent else Color(0xFF101010), RectangleShape)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.24f),
                shape = RectangleShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                MetroHaptics.click(view, hapticsEnabled)
                onClick()
            }
    ) {
        if (flipDegrees > 90f) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationX = 180f }
                    .background(if (isSelected) accent else tileColor)
                    .padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = preset.name.lowercase(),
                        fontFamily = GoogleSansFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isSelected) {
                        Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
                Text(
                    text = if (isSelected) "pinned · ${preset.genre.lowercase()}" else preset.genre.lowercase(),
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                if (preset.thumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = preset.thumbnailUrl,
                        contentDescription = preset.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.28f),
                                        Color.Black.copy(alpha = 0.82f)
                                    )
                                )
                            )
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (isSelected) accent.copy(alpha = 0.85f) else Color(0xFF161616)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset.name.take(1).uppercase(),
                            fontFamily = GoogleSansFontFamily,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Light,
                            color = Color.White.copy(alpha = 0.24f)
                        )
                    }
                }

                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .background(accent, RectangleShape)
                            .padding(3.dp)
                    ) {
                        Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = preset.name.lowercase(),
                        fontFamily = GoogleSansFontFamily,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun GenresPickerContent(
    title: String,
    subtitle: String,
    selectedGenres: List<String>,
    onUpdateGenres: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val rows = remember { TubesickCatalog.VIDEO_GENRES.chunked(2) }

    LazyColumn(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 18.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(
                text = title,
                fontFamily = GoogleSansFontFamily,
                fontSize = 34.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-1.0).sp,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = subtitle,
                    fontSize = 13.5.sp,
                    color = MetroColors.SubtleText,
                    modifier = Modifier.weight(1f).padding(end = 12.dp)
                )
                Text(
                    text = if (selectedGenres.size >= 5) "${selectedGenres.size} selected" else "${selectedGenres.size} / 5 min",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        items(rows) { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEachIndexed { colIdx, genre ->
                    val isSelected = genre in selectedGenres
                    val tileColor = MetroColors.TilePalette[(TubesickCatalog.VIDEO_GENRES.indexOf(genre) + colIdx) % MetroColors.TilePalette.size]
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(68.dp)
                            .background(if (isSelected) accent else Color(0xFF101010), RectangleShape)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) Color.White else tileColor.copy(alpha = 0.65f),
                                shape = RectangleShape
                            )
                            .clickable {
                                if (isSelected) {
                                    onUpdateGenres(selectedGenres - genre)
                                } else {
                                    onUpdateGenres(selectedGenres + genre)
                                }
                            }
                            .padding(12.dp)
                    ) {
                        Text(
                            text = genre,
                            fontFamily = GoogleSansFontFamily,
                            fontSize = 14.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Light,
                            color = Color.White,
                            modifier = Modifier.align(Alignment.BottomStart)
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp).align(Alignment.TopEnd)
                            )
                        }
                    }
                }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}
