package com.wally.musesicktube.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.wally.musesicktube.model.CreatorPreset
import com.wally.musesicktube.model.GreetingHelper
import com.wally.musesicktube.model.MetroFontSizes
import com.wally.musesicktube.model.MetroThemeVariant
import com.wally.musesicktube.model.PanoramaHeaderMode
import com.wally.musesicktube.model.YtAccountInfo
import com.wally.musesicktube.repository.AppReleaseInfo
import com.wally.musesicktube.repository.AppUpdateState
import com.wally.musesicktube.ui.components.LocalHapticsEnabled
import com.wally.musesicktube.ui.components.MetroCirclingDots
import com.wally.musesicktube.ui.components.MetroColors
import com.wally.musesicktube.ui.components.MetroHaptics
import com.wally.musesicktube.ui.components.MetroPhoneSlider
import com.wally.musesicktube.ui.components.MetroScreenHeaderBar
import com.wally.musesicktube.ui.components.MetroToggleSwitch
import com.wally.musesicktube.ui.components.RgbColorPalettePicker
import com.wally.musesicktube.ui.theme.GoogleSansFontFamily
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun MetroBackButton(onClick: () -> Unit) {
    com.wally.musesicktube.ui.components.MetroBackCircleButton(onClick = onClick)
}

@Composable
fun TubeSettingsScreen(
    themeVariant: MetroThemeVariant,
    animationsEnabled: Boolean,
    liveTilesEnabled: Boolean,
    liveTileIntervalSec: Float,
    panoramaMode: PanoramaHeaderMode,
    panoramaCustomText: String,
    fontSizes: MetroFontSizes,
    defaultMaxHeight: Int,
    preferAv1: Boolean,
    backgroundAudioEnabled: Boolean,
    hapticsEnabled: Boolean = true,
    autoHideBottomBar: Boolean = false,
    mixedFeedMode: Boolean = false,
    favoriteCreators: List<String>,
    favoriteGenres: List<String>,
    ytAccountInfo: YtAccountInfo?,
    isSyncingYt: Boolean,
    syncStatusMessage: String?,
    onSearchChannels: suspend (String) -> List<CreatorPreset>,
    onUpdateFavoriteCreators: (List<String>) -> Unit,
    onUpdateFavoriteGenres: (List<String>) -> Unit,
    onLoginYouTube: () -> Unit,
    onSyncYouTube: () -> Unit,
    onLogoutYouTube: () -> Unit,
    onToggleAnimations: (Boolean) -> Unit,
    onToggleLiveTiles: (Boolean) -> Unit,
    onIntervalChange: (Float) -> Unit,
    onPanoramaModeChange: (PanoramaHeaderMode) -> Unit,
    onPanoramaCustomTextChange: (String) -> Unit,
    onMaxHeightChange: (Int) -> Unit,
    onPreferAv1Change: (Boolean) -> Unit,
    onToggleBackgroundAudio: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit = {},
    onToggleAutoHideBottomBar: (Boolean) -> Unit = {},
    onMixedFeedModeChange: (Boolean) -> Unit = {},
    onOpenEditCreators: () -> Unit = {},
    onOpenEditGenres: () -> Unit = {},
    onOpenThemeSettings: () -> Unit,
    onOpenFontSettings: () -> Unit,
    updateState: AppUpdateState = AppUpdateState.Idle,
    canInstallPackages: Boolean = true,
    onCheckForUpdates: () -> Unit = {},
    onDownloadUpdate: (AppReleaseInfo) -> Unit = {},
    onInstallUpdate: (File) -> Unit = {},
    onRefreshInstallPermission: () -> Unit = {},
    onBack: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val bg = if (MaterialTheme.colorScheme.background == Color.Transparent) Color.Transparent else Color.Black
    val context = LocalContext.current
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val installPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        onRefreshInstallPermission()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshInstallPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .statusBarsPadding()
    ) {
        MetroScreenHeaderBar(title = "settings", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // Sync with YouTube Card (like Musesick)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.84f), RectangleShape)
                        .border(0.8.dp, Color.White.copy(alpha = 0.24f), RectangleShape)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("SYNC WITH YOUTUBE", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = accent)
                    if (ytAccountInfo != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(accent.copy(alpha = 0.25f), CircleShape)
                                    .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!ytAccountInfo.avatarUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ytAccountInfo.avatarUrl,
                                        contentDescription = ytAccountInfo.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                                    )
                                } else {
                                    Icon(Icons.Default.Person, null, tint = Color.White)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ytAccountInfo.name, fontSize = 16.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (ytAccountInfo.handle.isNotBlank()) {
                                    Text(ytAccountInfo.handle, fontSize = 12.sp, color = Color.White.copy(alpha = 0.62f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (isSyncingYt) {
                                MetroCirclingDots(ringSize = 22.dp, dotRadius = 2.dp)
                            }
                        }
                        if (!syncStatusMessage.isNullOrBlank()) {
                            Text(syncStatusMessage, fontSize = 12.sp, color = accent)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(accent, RectangleShape)
                                    .clickable(enabled = !isSyncingYt, onClick = onSyncYouTube)
                                    .padding(vertical = 9.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Sync, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("sync now", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            }
                            Box(
                                modifier = Modifier
                                    .border(1.dp, Color.White.copy(alpha = 0.4f), RectangleShape)
                                    .clickable(onClick = onLogoutYouTube)
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("sign out", color = Color.White, fontSize = 13.5.sp)
                            }
                        }
                    } else {
                        Text(
                            text = "sign in to your youtube account to two-way sync playlists & import subscriptions",
                            fontSize = 12.5.sp,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(accent, RectangleShape)
                                .clickable(onClick = onLoginYouTube)
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("connect youtube account", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Favourite YouTubers & Genres Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.82f), RectangleShape)
                        .border(0.8.dp, Color.White.copy(alpha = 0.24f), RectangleShape)
                ) {
                    SettingsNavRow(
                        title = "favourite youtubers",
                        subtitle = if (favoriteCreators.isEmpty()) "none chosen · tap to pick ≥ 3" else favoriteCreators.joinToString(", ").lowercase(),
                        onClick = onOpenEditCreators
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        title = "favourite video genres",
                        subtitle = if (favoriteGenres.isEmpty()) "tap to choose ≥ 5 genres" else favoriteGenres.joinToString(", "),
                        onClick = onOpenEditGenres
                    )
                }
            }

            // For You Feed Layout Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.82f), RectangleShape)
                        .border(0.8.dp, Color.White.copy(alpha = 0.24f), RectangleShape)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("FOR YOU FEED", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = accent)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(false to "categorized", true to "mixed").forEach { (isMixed, lbl) ->
                            val selected = mixedFeedMode == isMixed
                            Text(
                                text = lbl,
                                fontSize = 13.sp,
                                color = Color.White,
                                modifier = Modifier
                                    .background(if (selected) accent else Color.Black, RectangleShape)
                                    .border(1.dp, if (selected) accent else Color.White.copy(alpha = 0.36f), RectangleShape)
                                    .clickable {
                                        MetroHaptics.click(view, hapticsEnabled)
                                        onMixedFeedModeChange(isMixed)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                    Text(
                        text = if (mixedFeedMode) {
                            "continue watching followed by mixed suggested videos one after another"
                        } else {
                            "grouped by related creators, chosen creators, and genres"
                        },
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.62f)
                    )
                }
            }

            // Appearance & Theme Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.82f), RectangleShape)
                        .border(0.8.dp, Color.White.copy(alpha = 0.24f), RectangleShape)
                ) {
                    SettingsNavRow(
                        title = "metro appearance",
                        subtitle = themeVariant.displayName.lowercase(),
                        onClick = onOpenThemeSettings
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "animations",
                        subtitle = "boot hinge, 3d turnstile & tile wave",
                        checked = animationsEnabled,
                        onCheckedChange = onToggleAnimations
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "live tiles",
                        subtitle = "periodic flipping start tiles",
                        checked = liveTilesEnabled,
                        onCheckedChange = onToggleLiveTiles
                    )
                    AnimatedVisibility(visible = liveTilesEnabled) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SettingsDivider()
                            val fmt = remember(liveTileIntervalSec) { String.format(Locale.US, "%.1f", liveTileIntervalSec) }
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("live tile interval", fontSize = 15.sp, color = Color.White)
                                    Text("${fmt}s", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = accent)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                MetroPhoneSlider(
                                    value = liveTileIntervalSec,
                                    onValueChange = { raw ->
                                        onIntervalChange(((raw * 10f).roundToInt() / 10f).coerceIn(1.0f, 15.0f))
                                    },
                                    valueRange = 1.0f..15.0f,
                                    accentColor = accent,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "auto-hide bottom bar",
                        subtitle = "slide bottom bar down when scrolling down, up when scrolling up",
                        checked = autoHideBottomBar,
                        onCheckedChange = onToggleAutoHideBottomBar
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        title = "metro font sizes",
                        subtitle = if (fontSizes == MetroFontSizes.Default) "default · live sample window" else "custom · live sample window",
                        onClick = onOpenFontSettings
                    )
                }
            }

            // Panorama Header Options
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.82f), RectangleShape)
                        .border(0.8.dp, Color.White.copy(alpha = 0.24f), RectangleShape)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("PANORAMA HEADER", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = accent)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PanoramaHeaderMode.entries, key = { it.name }) { mode ->
                            val selected = panoramaMode == mode
                            Text(
                                text = mode.label.lowercase(),
                                fontSize = 13.sp,
                                color = Color.White,
                                modifier = Modifier
                                    .background(if (selected) accent else Color.Black, RectangleShape)
                                    .border(1.dp, if (selected) accent else Color.White.copy(alpha = 0.36f), RectangleShape)
                                    .clickable { onPanoramaModeChange(mode) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                    if (panoramaMode == PanoramaHeaderMode.TIME_GREETING) {
                        Text(
                            text = "preview: \"${GreetingHelper.getClaudeGreeting(name = ytAccountInfo?.name)}\"",
                            fontSize = 12.5.sp,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    } else if (panoramaMode == PanoramaHeaderMode.CUSTOM) {
                        OutlinedTextField(
                            value = panoramaCustomText,
                            onValueChange = onPanoramaCustomTextChange,
                            singleLine = true,
                            label = { Text("custom panorama text") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accent,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 4K Streaming Quality Settings
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.82f), RectangleShape)
                        .border(0.8.dp, Color.White.copy(alpha = 0.24f), RectangleShape)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("4K STREAMING ENGINE", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = accent)
                    Text("default max streaming resolution", fontSize = 14.sp, color = Color.White)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(2160 to "2160p (4k)", 1440 to "1440p (2k)", 1080 to "1080p fhd", 720 to "720p hd")) { (h, lbl) ->
                            val selected = defaultMaxHeight == h
                            Text(
                                text = lbl,
                                fontSize = 13.sp,
                                color = Color.White,
                                modifier = Modifier
                                    .background(if (selected) accent else Color.Black, RectangleShape)
                                    .border(1.dp, if (selected) accent else Color.White.copy(alpha = 0.36f), RectangleShape)
                                    .clickable { onMaxHeightChange(h) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                    SettingsSwitchRow(
                        title = "prefer av1 4k codec",
                        subtitle = "higher efficiency when supported by device hardware",
                        checked = preferAv1,
                        onCheckedChange = onPreferAv1Change,
                        padHorizontal = 0.dp
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "background audio",
                        subtitle = "keep playing audio & media notification when app is minimized",
                        checked = backgroundAudioEnabled,
                        onCheckedChange = onToggleBackgroundAudio,
                        padHorizontal = 0.dp
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "haptic feedback",
                        subtitle = "tactile vibration on taps, toggles, tiles & controls",
                        checked = hapticsEnabled,
                        onCheckedChange = onToggleHaptics,
                        padHorizontal = 0.dp
                    )
                }
            }

            // App Updates Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.82f), RectangleShape)
                        .border(0.8.dp, Color.White.copy(alpha = 0.24f), RectangleShape)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("APP UPDATES", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = accent)
                    when (updateState) {
                        is AppUpdateState.Idle -> {
                            Text(
                                text = "check github releases for newer versions of tubesick",
                                fontSize = 12.5.sp,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(accent, RectangleShape)
                                    .clickable {
                                        MetroHaptics.click(view, hapticsEnabled)
                                        onCheckForUpdates()
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("check for updates", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        is AppUpdateState.Checking -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MetroCirclingDots(ringSize = 20.dp, dotRadius = 2.dp)
                                Text("checking for updates...", fontSize = 13.5.sp, color = Color.White)
                            }
                        }

                        is AppUpdateState.UpToDate -> {
                            Text(
                                text = "you're on the latest version (${updateState.currentVersion})",
                                fontSize = 13.sp,
                                color = accent
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color.White.copy(alpha = 0.4f), RectangleShape)
                                    .clickable {
                                        MetroHaptics.click(view, hapticsEnabled)
                                        onCheckForUpdates()
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("check for updates", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        is AppUpdateState.UpdateAvailable -> {
                            val release = updateState.release
                            val sizeLabel = remember(release.apkSizeBytes) {
                                if (release.apkSizeBytes > 0L) {
                                    String.format(Locale.US, " · %.1f mb", release.apkSizeBytes / (1024f * 1024f))
                                } else {
                                    ""
                                }
                            }
                            Text(
                                text = "${release.releaseTitle.lowercase()} (v${release.versionName}$sizeLabel)",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                            if (release.releaseNotes.isNotBlank()) {
                                Text(
                                    text = release.releaseNotes,
                                    fontSize = 12.5.sp,
                                    color = Color.White.copy(alpha = 0.72f),
                                    maxLines = 6,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(accent, RectangleShape)
                                    .clickable {
                                        MetroHaptics.click(view, hapticsEnabled)
                                        onDownloadUpdate(release)
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("download & update", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        is AppUpdateState.Downloading -> {
                            val total = updateState.totalBytes
                            val downloaded = updateState.bytesDownloaded
                            val fraction = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                            val pct = (fraction * 100).roundToInt()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "downloading v${updateState.release.versionName}...",
                                    fontSize = 13.5.sp,
                                    color = Color.White
                                )
                                if (total > 0L) {
                                    Text("$pct%", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accent)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .background(Color.White.copy(alpha = 0.16f), RectangleShape)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction)
                                        .fillMaxHeight()
                                        .background(accent, RectangleShape)
                                )
                            }
                        }

                        is AppUpdateState.ReadyToInstall -> {
                            if (!canInstallPackages) {
                                Text(
                                    text = "allow installing apps permission in settings to install v${updateState.release.versionName}",
                                    fontSize = 12.5.sp,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(accent, RectangleShape)
                                        .clickable {
                                            MetroHaptics.click(view, hapticsEnabled)
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                val intent = Intent(
                                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                                    Uri.parse("package:${context.packageName}")
                                                )
                                                installPermissionLauncher.launch(intent)
                                            } else {
                                                onRefreshInstallPermission()
                                            }
                                        }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("allow app installs", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Text(
                                    text = "update v${updateState.release.versionName} downloaded and ready to install",
                                    fontSize = 13.sp,
                                    color = accent
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(accent, RectangleShape)
                                        .clickable {
                                            MetroHaptics.click(view, hapticsEnabled)
                                            onInstallUpdate(updateState.apkFile)
                                        }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("install update", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        is AppUpdateState.Error -> {
                            Text(
                                text = updateState.message,
                                fontSize = 12.5.sp,
                                color = Color(0xFFFF7A7A)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color.White.copy(alpha = 0.4f), RectangleShape)
                                    .clickable {
                                        MetroHaptics.click(view, hapticsEnabled)
                                        onCheckForUpdates()
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("try again", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            item {
                val versionName = remember(context) {
                    runCatching {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName
                    }.getOrNull() ?: "1.42003"
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Tubesick",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MetroColors.SubtleText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Version $versionName",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.45f)
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsThemeScreen(
    selectedVariant: MetroThemeVariant,
    customAccentColor: Color,
    customWallpaperPath: String?,
    wallpaperOpacity: Float,
    secretThemesUnlocked: Boolean = false,
    onSelectVariant: (MetroThemeVariant) -> Unit,
    onAccentColorSelected: (Color) -> Unit,
    onWallpaperPicked: (Uri) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onBack: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val bg = if (MaterialTheme.colorScheme.background == Color.Transparent) Color.Transparent else Color.Black
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onWallpaperPicked(uri)
    }
    val availableVariants = remember(secretThemesUnlocked) {
        if (secretThemesUnlocked) MetroThemeVariant.entries
        else MetroThemeVariant.entries.filter {
            it != MetroThemeVariant.AQUA && it != MetroThemeVariant.KENJI
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .statusBarsPadding()
    ) {
        MetroScreenHeaderBar(title = "metro appearance", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                Text("STYLE & BACKGROUND", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = accent)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(availableVariants, key = { it.id }) { variant ->
                        val active = selectedVariant == variant
                        Text(
                            text = variant.displayName.lowercase(),
                            fontSize = 13.sp,
                            color = Color.White,
                            modifier = Modifier
                                .background(if (active) accent else Color.Black, RectangleShape)
                                .border(1.dp, if (active) accent else Color.White.copy(alpha = 0.36f), RectangleShape)
                                .clickable {
                                    onSelectVariant(variant)
                                    if (variant == MetroThemeVariant.CUSTOM_IMAGE && customWallpaperPath.isNullOrBlank()) {
                                        picker.launch("image/*")
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            if (selectedVariant == MetroThemeVariant.CUSTOM_IMAGE) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black, RectangleShape)
                            .border(0.8.dp, Color.White.copy(alpha = 0.25f), RectangleShape)
                            .clickable { picker.launch("image/*") }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!customWallpaperPath.isNullOrBlank()) {
                            AsyncImage(
                                model = File(customWallpaperPath),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(52.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("wallpaper active · tap to change", color = Color.White, fontSize = 14.sp)
                        } else {
                            Icon(Icons.Default.AddPhotoAlternate, null, tint = accent, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("select custom wallpaper", color = accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (selectedVariant.supportsOpacity) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.78f), RectangleShape)
                            .border(0.8.dp, Color.White.copy(alpha = 0.24f), RectangleShape)
                            .padding(12.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("background opacity", fontSize = 14.sp, color = Color.White)
                            Text("${(wallpaperOpacity * 100f).roundToInt()}%", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accent)
                        }
                        MetroPhoneSlider(
                            value = wallpaperOpacity,
                            onValueChange = onOpacityChange,
                            valueRange = 0f..1f,
                            accentColor = accent,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (selectedVariant.supportsCustomColor) {
                item {
                    RgbColorPalettePicker(
                        selectedColor = customAccentColor,
                        onColorSelected = onAccentColorSelected,
                        title = "custom accent color"
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsFontSizesScreen(
    fontSizes: MetroFontSizes,
    panoramaSampleTitle: String,
    onUpdateFontSizes: (MetroFontSizes) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val bg = if (MaterialTheme.colorScheme.background == Color.Transparent) Color.Transparent else Color.Black

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .statusBarsPadding()
    ) {
        MetroScreenHeaderBar(
            title = "metro font sizes",
            subtitle = "live sample preview",
            onBack = onBack,
            trailing = if (fontSizes != MetroFontSizes.Default) {
                {
                    Text(
                        text = "reset",
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .border(1.dp, accent, RectangleShape)
                            .clickable(onClick = onReset)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            } else null
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .background(Color(0xFF060606), RectangleShape)
                .border(1.dp, Color.White.copy(alpha = 0.30f), RectangleShape)
                .padding(14.dp)
                .clipToBounds()
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("SAMPLE WINDOW", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accent)
                Text("live preview", fontSize = 10.5.sp, color = Color.White.copy(alpha = 0.55f))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = panoramaSampleTitle.lowercase(),
                fontFamily = GoogleSansFontFamily,
                fontSize = fontSizes.panoramaSp.sp,
                fontWeight = FontWeight.Thin,
                letterSpacing = (-1.2).sp,
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("for you", fontSize = fontSizes.pivotSp.sp, fontWeight = FontWeight.Light, color = Color.White, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
                Text("playlists", fontSize = fontSizes.pivotSp.sp, fontWeight = FontWeight.Light, color = Color.White.copy(alpha = 0.36f), maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text("suggested creators", fontSize = fontSizes.sectionSp.sp, fontWeight = FontWeight.Light, color = Color.White, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(96.dp)
                        .height(70.dp)
                        .background(accent, RectangleShape)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "4k nature",
                        fontSize = fontSizes.tileSp.sp,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Visible,
                        modifier = Modifier.align(Alignment.BottomStart)
                    )
                }
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(38.dp).background(accent.copy(alpha = 0.25f), RectangleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.PlayArrow, null, tint = accent, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f).clipToBounds()) {
                        Text("4k hdr nature 60fps", fontSize = fontSizes.listTitleSp.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("demo • 2160p60", fontSize = fontSizes.listSubtitleSp.sp, color = Color.White.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.8f), RectangleShape)
                        .border(0.8.dp, Color.White.copy(alpha = 0.22f), RectangleShape)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    FontSizeRow("Panorama Header", fontSizes.panoramaSp, 28..96, accent) { onUpdateFontSizes(fontSizes.copy(panoramaSp = it)) }
                    FontSizeRow("Pivot Sub-Options", fontSizes.pivotSp, 18..72, accent) { onUpdateFontSizes(fontSizes.copy(pivotSp = it)) }
                    FontSizeRow("Section Headers", fontSizes.sectionSp, 16..56, accent) { onUpdateFontSizes(fontSizes.copy(sectionSp = it)) }
                    FontSizeRow("Tile Labels", fontSizes.tileSp, 11..36, accent) { onUpdateFontSizes(fontSizes.copy(tileSp = it)) }
                    FontSizeRow("Video Titles", fontSizes.listTitleSp, 12..38, accent) { onUpdateFontSizes(fontSizes.copy(listTitleSp = it)) }
                    FontSizeRow("Channel & Stats", fontSizes.listSubtitleSp, 10..30, accent) { onUpdateFontSizes(fontSizes.copy(listSubtitleSp = it)) }
                }
            }
        }
    }
}

@Composable
private fun FontSizeRow(
    label: String,
    value: Int,
    range: IntRange,
    accent: Color,
    onValueChange: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 14.sp, color = Color.White)
            Text("${value}sp", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accent)
        }
        MetroPhoneSlider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt().coerceIn(range)) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            accentColor = accent,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                MetroHaptics.click(view, hapticsEnabled)
                onClick()
            }
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 15.5.sp, color = Color.White)
            Text(subtitle, fontSize = 12.5.sp, color = Color.White.copy(alpha = 0.56f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White.copy(alpha = 0.55f))
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    padHorizontal: androidx.compose.ui.unit.Dp = 16.dp
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = padHorizontal, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontSize = 15.5.sp, color = Color.White)
            Text(subtitle, fontSize = 12.sp, color = Color.White.copy(alpha = 0.56f))
        }
        MetroToggleSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(0.6.dp)
            .background(Color.White.copy(alpha = 0.14f))
    )
}
