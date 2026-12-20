package com.wally.musesicktube

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.wally.musesicktube.model.GreetingHelper
import com.wally.musesicktube.model.MetroThemeVariant
import com.wally.musesicktube.model.PanoramaHeaderMode
import com.wally.musesicktube.model.SearchCategory
import com.wally.musesicktube.player.TubePlaybackService
import com.wally.musesicktube.repository.YouTubeVideoRepository
import com.wally.musesicktube.ui.TubeScreen
import com.wally.musesicktube.ui.TubeViewModel
import com.wally.musesicktube.ui.components.AnimatedAquaBackground
import com.wally.musesicktube.ui.components.LocalAnimationsEnabled
import com.wally.musesicktube.ui.components.LocalHapticsEnabled
import com.wally.musesicktube.ui.components.LocalLiveTileIntervalSec
import com.wally.musesicktube.ui.components.LocalLiveTilesEnabled
import com.wally.musesicktube.ui.components.LocalMetroFontSizes
import com.wally.musesicktube.ui.components.LocalMetroTileEntrance
import com.wally.musesicktube.ui.components.MetroBootSplashOverlay
import com.wally.musesicktube.ui.components.MetroBottomAppBar
import com.wally.musesicktube.ui.components.MetroExpoEase
import com.wally.musesicktube.ui.components.MetroFloatingPipPlayer
import com.wally.musesicktube.ui.components.MetroTileEntranceState
import com.wally.musesicktube.ui.components.MetroWin81StartBackground
import com.wally.musesicktube.ui.components.YouTubeLoginDialog
import com.wally.musesicktube.ui.screens.MetroChannelScreen
import com.wally.musesicktube.ui.screens.MetroHomeScreen
import com.wally.musesicktube.ui.screens.MetroOnboardingScreen
import com.wally.musesicktube.ui.screens.MetroSearchScreen
import com.wally.musesicktube.ui.screens.MetroWatchScreen
import com.wally.musesicktube.ui.screens.SettingsFontSizesScreen
import com.wally.musesicktube.ui.screens.SettingsThemeScreen
import com.wally.musesicktube.ui.screens.TubeSettingsScreen
import com.wally.musesicktube.ui.theme.MusesickTubeTheme
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: TubeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)

        setContent {
            val variant by viewModel.themeVariant.collectAsState()
            val customAccent by viewModel.customAccentColor.collectAsState()
            val playerState by viewModel.playerState.collectAsState()

            DisposableEffect(playerState.isPlaying) {
                if (playerState.isPlaying) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            MusesickTubeTheme(
                variant = variant,
                customAccentColor = customAccent
            ) {
                TubeAppRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !viewModel.backgroundAudioEnabled.value) {
            viewModel.playerManager.pause()
            TubePlaybackService.stop(this)
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(TubePlaybackService.EXTRA_OPEN_WATCH, false) == true) {
            if (viewModel.activeVideo.value != null) {
                viewModel.navigateTo(TubeScreen.WATCH)
            }
        }
        val dataStr = intent?.dataString ?: return
        val vid = YouTubeVideoRepository().extractVideoIdFromInput(dataStr) ?: return
        viewModel.playVideoById(vid)
    }
}

@Composable
private fun TubeAppRoot(viewModel: TubeViewModel) {
    val onboardingCompleted by viewModel.onboardingCompleted.collectAsState()
    val favoriteCreators by viewModel.favoriteCreators.collectAsState()
    val favoriteGenres by viewModel.favoriteGenres.collectAsState()
    val screen by viewModel.currentScreen.collectAsState()
    val homePageIndex by viewModel.homePageIndex.collectAsState()
    val homeFeeds by viewModel.homeFeeds.collectAsState()
    val isFeedLoading by viewModel.isFeedLoading.collectAsState()
    val loadingHomeSections by viewModel.loadingHomeSections.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchCategory by viewModel.searchCategory.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val searchChannels by viewModel.searchChannels.collectAsState()
    val searchSuggestions by viewModel.searchSuggestions.collectAsState()
    val recentSearches by viewModel.recentSearches.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val isSearchingMore by viewModel.isSearchingMore.collectAsState()
    val hasMoreSearchResults by viewModel.hasMoreSearchResults.collectAsState()
    val activeVideo by viewModel.activeVideo.collectAsState()
    val activeDetails by viewModel.activeDetails.collectAsState()
    val isExtracting by viewModel.isExtractingVideo.collectAsState()
    val extractError by viewModel.extractError.collectAsState()
    val playerState by viewModel.playerState.collectAsState()
    val history by viewModel.history.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val liked by viewModel.liked.collectAsState()
    val subscriptions by viewModel.subscriptions.collectAsState()
    val channelName by viewModel.channelName.collectAsState()
    val channelPage by viewModel.channelPage.collectAsState()
    val isChannelLoading by viewModel.isChannelLoading.collectAsState()
    val isLoadingMoreChannelVideos by viewModel.isLoadingMoreChannelVideos.collectAsState()
    val isLoadingMoreChannelPlaylists by viewModel.isLoadingMoreChannelPlaylists.collectAsState()
    val selectedChannelPlaylistTitle by viewModel.selectedChannelPlaylistTitle.collectAsState()
    val selectedChannelPlaylistVideos by viewModel.selectedChannelPlaylistVideos.collectAsState()
    val isLoadingChannelPlaylist by viewModel.isLoadingChannelPlaylist.collectAsState()
    val isLoadingMorePlaylistVideos by viewModel.isLoadingMorePlaylistVideos.collectAsState()
    val hasMoreChannelPlaylistVideos by viewModel.hasMoreChannelPlaylistVideos.collectAsState()
    val ytAccountInfo by viewModel.ytAccountInfo.collectAsState()
    val isSyncingYt by viewModel.isSyncingYt.collectAsState()
    val syncStatusMessage by viewModel.syncStatusMessage.collectAsState()
    val comments by viewModel.comments.collectAsState()
    val commentsCountText by viewModel.commentsCountText.collectAsState()
    val isLoadingComments by viewModel.isLoadingComments.collectAsState()
    val isLoadingMoreComments by viewModel.isLoadingMoreComments.collectAsState()
    val hasMoreComments by viewModel.hasMoreComments.collectAsState()

    var showYtLoginDialog by remember { mutableStateOf(false) }
    var showEditCreators by remember { mutableStateOf(false) }
    var showEditGenres by remember { mutableStateOf(false) }

    val variant by viewModel.themeVariant.collectAsState()
    val customAccent by viewModel.customAccentColor.collectAsState()
    val customWallpaper by viewModel.customWallpaperPath.collectAsState()
    val wallpaperOpacity by viewModel.wallpaperOpacity.collectAsState()
    val animationsEnabled by viewModel.animationsEnabled.collectAsState()
    val liveTilesEnabled by viewModel.liveTilesEnabled.collectAsState()
    val liveTileIntervalSec by viewModel.liveTileIntervalSec.collectAsState()
    val panoramaMode by viewModel.panoramaHeaderMode.collectAsState()
    val panoramaCustomText by viewModel.panoramaCustomText.collectAsState()
    val fontSizes by viewModel.fontSizes.collectAsState()
    val defaultMaxHeight by viewModel.defaultMaxHeight.collectAsState()
    val preferAv1 by viewModel.preferAv1.collectAsState()
    val backgroundAudioEnabled by viewModel.backgroundAudioEnabled.collectAsState()
    val autoplayNextEnabled by viewModel.autoplayNextEnabled.collectAsState()
    val hapticsEnabled by viewModel.hapticsEnabled.collectAsState()
    val autoHideBottomBar by viewModel.autoHideBottomBar.collectAsState()
    val mixedFeedMode by viewModel.mixedFeedMode.collectAsState()
    val secretThemesUnlocked by viewModel.secretThemesUnlocked.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val canInstallPackages by viewModel.canInstallPackages.collectAsState()

    var settingsTapCount by remember { mutableIntStateOf(0) }
    var lastSettingsTapMs by remember { mutableStateOf(0L) }
    var showHeheBar by remember { mutableStateOf(false) }

    LaunchedEffect(showHeheBar) {
        if (showHeheBar) {
            delay(3000L)
            showHeheBar = false
        }
    }

    var bottomBarHeightPx by remember { mutableStateOf(0f) }
    var isBottomBarHidden by remember { mutableStateOf(false) }
    val scrollTriggerPx = with(LocalDensity.current) { 10.dp.toPx() }
    var scrollDirectionAccum by remember { mutableStateOf(0f) }

    LaunchedEffect(autoHideBottomBar, screen, showHeheBar) {
        if (!autoHideBottomBar || showHeheBar) {
            isBottomBarHidden = false
            scrollDirectionAccum = 0f
        }
    }
    LaunchedEffect(screen) {
        isBottomBarHidden = false
        scrollDirectionAccum = 0f
    }

    val bottomBarHideFraction by animateFloatAsState(
        targetValue = if (autoHideBottomBar && !showHeheBar && isBottomBarHidden) 1f else 0f,
        animationSpec = tween(durationMillis = if (animationsEnabled) 260 else 0, easing = MetroExpoEase),
        label = "bottom_bar_hide_fraction"
    )

    val bottomBarNestedScroll = remember(autoHideBottomBar, showHeheBar, scrollTriggerPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!autoHideBottomBar || showHeheBar || available.y == 0f) {
                    return Offset.Zero
                }
                val dy = available.y
                if ((dy < 0f && scrollDirectionAccum > 0f) || (dy > 0f && scrollDirectionAccum < 0f)) {
                    scrollDirectionAccum = 0f
                }
                scrollDirectionAccum += dy
                if (scrollDirectionAccum <= -scrollTriggerPx) {
                    isBottomBarHidden = true
                    scrollDirectionAccum = 0f
                } else if (scrollDirectionAccum >= scrollTriggerPx) {
                    isBottomBarHidden = false
                    scrollDirectionAccum = 0f
                }
                return Offset.Zero
            }
        }
    }

    val appCtx = LocalContext.current
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}
    LaunchedEffect(activeVideo?.id) {
        if (activeVideo != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(appCtx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    var showBootSplash by rememberSaveable { mutableStateOf(animationsEnabled) }
    var bootRevealEpoch by rememberSaveable { mutableIntStateOf(if (animationsEnabled) 1 else 0) }
    var isHingeOpen by remember { mutableStateOf(!(showBootSplash && animationsEnabled)) }

    LaunchedEffect(animationsEnabled) {
        if (!animationsEnabled) {
            showBootSplash = false
            isHingeOpen = true
        }
    }

    BackHandler(enabled = screen != TubeScreen.HOME || homePageIndex != 0) {
        if (!viewModel.navigateBack() && homePageIndex != 0) {
            viewModel.setHomePageIndex(0)
        }
    }

    val panoramaTitle = remember(panoramaMode, panoramaCustomText, ytAccountInfo?.name) {
        when (panoramaMode) {
            PanoramaHeaderMode.BRAND -> "tubesick"
            PanoramaHeaderMode.TIME_GREETING -> GreetingHelper.getClaudeGreeting(name = ytAccountInfo?.name)
            PanoramaHeaderMode.CUSTOM -> panoramaCustomText.trim().ifBlank { "tubesick" }
        }
    }

    CompositionLocalProvider(
        LocalAnimationsEnabled provides animationsEnabled,
        LocalLiveTilesEnabled provides liveTilesEnabled,
        LocalLiveTileIntervalSec provides liveTileIntervalSec,
        LocalHapticsEnabled provides hapticsEnabled,
        LocalMetroFontSizes provides fontSizes,
        LocalMetroTileEntrance provides MetroTileEntranceState(
            revealEpoch = if (animationsEnabled) bootRevealEpoch else 0,
            isReady = isHingeOpen
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            // Live Metro Backdrop Layer
            Crossfade(
                targetState = Triple(variant, customWallpaper, animationsEnabled),
                animationSpec = tween(if (animationsEnabled) 380 else 0),
                label = "tube_backdrop"
            ) { (activeVar, wpPath, anims) ->
                when {
                    activeVar == MetroThemeVariant.AQUA -> AnimatedAquaBackground(
                        animationsEnabled = anims,
                        wallpaperOpacity = wallpaperOpacity,
                        modifier = Modifier.fillMaxSize()
                    )
                    activeVar == MetroThemeVariant.KENJI -> Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                        Image(
                            painter = painterResource(R.drawable.kenji_bg),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .scale(1.05f)
                                .clipToBounds()
                                .graphicsLayer { alpha = wallpaperOpacity }
                        )
                    }
                    activeVar == MetroThemeVariant.CUSTOM_IMAGE -> Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                        if (!wpPath.isNullOrBlank()) {
                            val ctx = LocalContext.current
                            val req = remember(wpPath) {
                                ImageRequest.Builder(ctx).data(File(wpPath)).size(720, 1280).build()
                            }
                            AsyncImage(
                                model = req,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .scale(1.05f)
                                    .clipToBounds()
                                    .graphicsLayer { alpha = wallpaperOpacity }
                            )
                        }
                    }
                    activeVar.isWin81Pattern -> MetroWin81StartBackground(
                        variant = activeVar,
                        animationsEnabled = anims,
                        modifier = Modifier.fillMaxSize()
                    )
                    else -> Box(modifier = Modifier.fillMaxSize().background(Color.Black))
                }
            }

            // Main Hinge-Animated Foreground Shell
            val density = LocalDensity.current.density
            val bootHomeRot by animateFloatAsState(
                targetValue = if (isHingeOpen || !animationsEnabled) 0f else 48f,
                animationSpec = tween(if (animationsEnabled) 440 else 0, easing = MetroExpoEase),
                label = "boot_home_rot"
            )
            val bootHomeAlpha by animateFloatAsState(
                targetValue = if (isHingeOpen || !animationsEnabled) 1f else 0f,
                animationSpec = tween(if (animationsEnabled) 320 else 0, easing = MetroExpoEase),
                label = "boot_home_alpha"
            )
            val bootHomeScale by animateFloatAsState(
                targetValue = if (isHingeOpen || !animationsEnabled) 1f else 0.94f,
                animationSpec = tween(if (animationsEnabled) 440 else 0, easing = MetroExpoEase),
                label = "boot_home_scale"
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(bottomBarNestedScroll)
                    .graphicsLayer {
                        if (animationsEnabled && (bootHomeAlpha < 0.999f || bootHomeRot > 0.01f)) {
                            cameraDistance = 16f * density
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            rotationY = bootHomeRot
                            alpha = bootHomeAlpha
                            scaleX = bootHomeScale
                            scaleY = bootHomeScale
                        }
                    }
            ) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    var baseScreen by remember { mutableStateOf(if (screen == TubeScreen.WATCH) TubeScreen.HOME else screen) }
                    LaunchedEffect(screen) {
                        if (screen != TubeScreen.WATCH) {
                            baseScreen = screen
                        }
                    }
                    AnimatedContent(
                        targetState = baseScreen,
                        transitionSpec = {
                            if (!animationsEnabled) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                // Windows Phone Turnstile / Hinge transition duration window
                                fadeIn(tween(240, delayMillis = 50, easing = MetroExpoEase)) togetherWith
                                    fadeOut(tween(180, easing = MetroExpoEase))
                            }
                        },
                        label = "screen_transition"
                    ) { target ->
                        val hingeRot by transition.animateFloat(
                            transitionSpec = { tween(if (animationsEnabled) 260 else 0, easing = MetroExpoEase) },
                            label = "wp_hinge_rot"
                        ) { st ->
                            if (!animationsEnabled) 0f
                            else when (st) {
                                EnterExitState.PreEnter -> 52f
                                EnterExitState.Visible -> 0f
                                EnterExitState.PostExit -> -52f
                            }
                        }
                        val hingeScale by transition.animateFloat(
                            transitionSpec = { tween(if (animationsEnabled) 260 else 0, easing = MetroExpoEase) },
                            label = "wp_hinge_scale"
                        ) { st ->
                            if (!animationsEnabled) 1f
                            else if (st == EnterExitState.Visible) 1f else 0.96f
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    if (animationsEnabled && (hingeRot != 0f || hingeScale != 1f)) {
                                        cameraDistance = 16f * density
                                        transformOrigin = TransformOrigin(0f, 0.5f)
                                        rotationY = hingeRot
                                        scaleX = hingeScale
                                        scaleY = hingeScale
                                    }
                                }
                        ) {
                        if (!onboardingCompleted) {
                            MetroOnboardingScreen(
                                initialCreators = favoriteCreators,
                                initialGenres = favoriteGenres,
                                onSearchChannels = { viewModel.searchCreators(it) },
                                onFinish = { creators, genres -> viewModel.completeOnboarding(creators, genres) }
                            )
                        } else when (target) {
                            TubeScreen.HOME -> MetroHomeScreen(
                                panoramaTitle = panoramaTitle,
                                selectedPageIndex = homePageIndex,
                                onPageSelected = { viewModel.setHomePageIndex(it) },
                                homeFeeds = homeFeeds,
                                isFeedLoading = isFeedLoading,
                                loadingHomeSections = loadingHomeSections,
                                history = history,
                                playlists = playlists,
                                likedVideos = liked,
                                subscriptions = subscriptions,
                                hasMiniPlayer = activeVideo != null,
                                mixedFeedMode = mixedFeedMode,
                                onRefreshFeeds = { viewModel.refreshHomeFeeds() },
                                onLoadMoreSection = { viewModel.loadMoreHomeSection(it) },
                                onVideoClick = { viewModel.playVideo(it) },
                                onClearHistory = { viewModel.clearHistory() },
                                onClearSubscriptions = { viewModel.clearAllSubscriptions() },
                                onCreatePlaylist = { viewModel.createPlaylist(it) },
                                onDeletePlaylist = { viewModel.deletePlaylist(it) },
                                onRemoveFromPlaylist = { plId, vidId -> viewModel.removeVideoFromPlaylist(plId, vidId) },
                                onOpenChannel = { chId, chName, chAvatar ->
                                    viewModel.openChannel(chId, chName, chAvatar)
                                },
                                onLoadChannelLogos = { names -> viewModel.loadChannelLogosLazily(names) }
                            )
                            TubeScreen.SEARCH -> MetroSearchScreen(
                                query = searchQuery,
                                selectedCategory = searchCategory,
                                videos = searchResults,
                                channels = searchChannels,
                                suggestions = searchSuggestions,
                                recentSearches = recentSearches,
                                subscriptions = subscriptions,
                                isLoading = isSearching,
                                isLoadingMore = isSearchingMore,
                                hasMoreResults = hasMoreSearchResults,
                                hasMiniPlayer = activeVideo != null,
                                onSelectCategory = { viewModel.setSearchCategory(it) },
                                onQueryDraftChange = { viewModel.updateSearchDraft(it) },
                                onClearSearch = { viewModel.clearSearch() },
                                onQuerySubmit = { viewModel.submitSearch(it) },
                                onLoadMore = { viewModel.loadMoreSearchResults() },
                                onVideoClick = { viewModel.playVideo(it) },
                                onOpenChannel = { ch ->
                                    viewModel.openChannel(ch.channelId, ch.name, ch.thumbnailUrl)
                                },
                                onToggleSubscribe = { n, id, th -> viewModel.toggleSubscribe(n, id, th) },
                                onBack = { viewModel.navigateBack() }
                            )
                            TubeScreen.CHANNEL -> MetroChannelScreen(
                                channelName = channelName,
                                channelPage = channelPage,
                                isLoading = isChannelLoading,
                                isLoadingMoreVideos = isLoadingMoreChannelVideos,
                                isLoadingMorePlaylists = isLoadingMoreChannelPlaylists,
                                selectedPlaylistTitle = selectedChannelPlaylistTitle,
                                selectedPlaylistVideos = selectedChannelPlaylistVideos,
                                isLoadingPlaylist = isLoadingChannelPlaylist,
                                isLoadingMorePlaylistVideos = isLoadingMorePlaylistVideos,
                                hasMorePlaylistVideos = hasMoreChannelPlaylistVideos,
                                subscriptions = subscriptions,
                                hasMiniPlayer = activeVideo != null,
                                onToggleSubscribe = { n, id, th -> viewModel.toggleSubscribe(n, id, th) },
                                onVideoClick = { viewModel.playVideo(it) },
                                onLoadMoreVideos = { viewModel.loadMoreChannelVideos() },
                                onLoadMorePlaylists = { viewModel.loadMoreChannelPlaylists() },
                                onOpenPlaylist = { viewModel.openChannelPlaylist(it) },
                                onLoadMorePlaylistVideos = { viewModel.loadMoreChannelPlaylistVideos() },
                                onClearPlaylistSelection = { viewModel.clearChannelPlaylistSelection() },
                                onBack = { viewModel.navigateBack() }
                            )
                            TubeScreen.WATCH -> Unit
                            TubeScreen.SETTINGS -> TubeSettingsScreen(
                                themeVariant = variant,
                                animationsEnabled = animationsEnabled,
                                liveTilesEnabled = liveTilesEnabled,
                                liveTileIntervalSec = liveTileIntervalSec,
                                panoramaMode = panoramaMode,
                                panoramaCustomText = panoramaCustomText,
                                fontSizes = fontSizes,
                                defaultMaxHeight = defaultMaxHeight,
                                preferAv1 = preferAv1,
                                favoriteCreators = favoriteCreators,
                                favoriteGenres = favoriteGenres,
                                ytAccountInfo = ytAccountInfo,
                                isSyncingYt = isSyncingYt,
                                syncStatusMessage = syncStatusMessage,
                                onSearchChannels = { viewModel.searchCreators(it) },
                                onUpdateFavoriteCreators = { viewModel.updateFavoriteCreators(it) },
                                onUpdateFavoriteGenres = { viewModel.updateFavoriteGenres(it) },
                                onLoginYouTube = { showYtLoginDialog = true },
                                onSyncYouTube = { viewModel.syncWithYouTube(silent = false) },
                                onLogoutYouTube = { viewModel.logoutYouTube() },
                                onToggleAnimations = { viewModel.setAnimationsEnabled(it) },
                                onToggleLiveTiles = { viewModel.setLiveTilesEnabled(it) },
                                onIntervalChange = { viewModel.setLiveTileIntervalSec(it) },
                                onPanoramaModeChange = { viewModel.setPanoramaHeaderMode(it) },
                                onPanoramaCustomTextChange = { viewModel.setPanoramaCustomText(it) },
                                onMaxHeightChange = { viewModel.setDefaultMaxHeight(it) },
                                onPreferAv1Change = { viewModel.setPreferAv1(it) },
                                backgroundAudioEnabled = backgroundAudioEnabled,
                                hapticsEnabled = hapticsEnabled,
                                autoHideBottomBar = autoHideBottomBar,
                                mixedFeedMode = mixedFeedMode,
                                onToggleBackgroundAudio = { viewModel.setBackgroundAudioEnabled(it) },
                                onToggleHaptics = { viewModel.setHapticsEnabled(it) },
                                onToggleAutoHideBottomBar = { viewModel.setAutoHideBottomBar(it) },
                                onMixedFeedModeChange = { viewModel.setMixedFeedMode(it) },
                                onOpenEditCreators = { showEditCreators = true },
                                onOpenEditGenres = { showEditGenres = true },
                                onOpenThemeSettings = { viewModel.navigateTo(TubeScreen.SETTINGS_THEME) },
                                onOpenFontSettings = { viewModel.navigateTo(TubeScreen.SETTINGS_FONTS) },
                                updateState = updateState,
                                canInstallPackages = canInstallPackages,
                                onCheckForUpdates = { viewModel.checkForUpdates() },
                                onDownloadUpdate = { viewModel.downloadUpdate(it) },
                                onInstallUpdate = { viewModel.installReadyUpdate(it) },
                                onRefreshInstallPermission = { viewModel.refreshInstallPermission() },
                                onBack = { viewModel.navigateBack() }
                            )
                            TubeScreen.SETTINGS_THEME -> SettingsThemeScreen(
                                selectedVariant = variant,
                                customAccentColor = customAccent,
                                customWallpaperPath = customWallpaper,
                                wallpaperOpacity = wallpaperOpacity,
                                secretThemesUnlocked = secretThemesUnlocked,
                                onSelectVariant = { viewModel.setThemeVariant(it) },
                                onAccentColorSelected = { viewModel.setCustomAccentColor(it) },
                                onWallpaperPicked = { viewModel.setCustomWallpaperUri(it) },
                                onOpacityChange = { viewModel.setWallpaperOpacity(it) },
                                onBack = { viewModel.navigateBack() }
                            )
                            TubeScreen.SETTINGS_FONTS -> SettingsFontSizesScreen(
                                fontSizes = fontSizes,
                                panoramaSampleTitle = panoramaTitle,
                                onUpdateFontSizes = { viewModel.updateFontSizes(it) },
                                onReset = { viewModel.resetFontSizes() },
                                onBack = { viewModel.navigateBack() }
                            )
                        }
                        }
                    }

                    // Keep WatchScreen as a GPU-animated overlay so Home/Search/Channel stay composed underneath (zero re-compose lag)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = onboardingCompleted && screen == TubeScreen.WATCH && activeVideo != null,
                        enter = if (animationsEnabled) {
                            slideInVertically(tween(240, easing = MetroExpoEase)) { h -> (h * 0.28f).toInt() } +
                                scaleIn(initialScale = 0.92f, animationSpec = tween(240, easing = MetroExpoEase)) +
                                fadeIn(tween(180, easing = MetroExpoEase))
                        } else EnterTransition.None,
                        exit = if (animationsEnabled) {
                            slideOutVertically(tween(220, easing = MetroExpoEase)) { h -> (h * 0.28f).toInt() } +
                                scaleOut(targetScale = 0.92f, animationSpec = tween(220, easing = MetroExpoEase)) +
                                fadeOut(tween(160, easing = MetroExpoEase))
                        } else ExitTransition.None
                    ) {
                        val v = activeVideo
                        if (v != null) {
                            MetroWatchScreen(
                                video = v,
                                details = activeDetails,
                                isExtracting = isExtracting,
                                extractError = extractError,
                                playerManager = viewModel.playerManager,
                                playerState = playerState,
                                likedVideos = liked,
                                playlists = playlists,
                                subscriptions = subscriptions,
                                comments = comments,
                                commentsCountText = commentsCountText,
                                isLoadingComments = isLoadingComments,
                                isLoadingMoreComments = isLoadingMoreComments,
                                hasMoreComments = hasMoreComments,
                                onLoadMoreComments = { viewModel.loadMoreComments() },
                                autoplayNextEnabled = autoplayNextEnabled,
                                onToggleAutoplayNext = { viewModel.toggleAutoplayNext() },
                                onRetry = { viewModel.retryActiveVideo() },
                                onSelectQuality = { viewModel.selectStreamQuality(it) },
                                onSelectSpeed = { viewModel.playerManager.setPlaybackSpeed(it) },
                                onToggleLike = { viewModel.toggleLike(it) },
                                onToggleVideoInPlaylist = { plId, vid -> viewModel.toggleVideoInPlaylist(plId, vid) },
                                onCreatePlaylistAndAdd = { title, vid -> viewModel.createPlaylist(title, vid) },
                                onToggleSubscribe = { n, id, th -> viewModel.toggleSubscribe(n, id, th) },
                                onOpenChannel = { cId, cName -> viewModel.openChannel(cId, cName) },
                                onSelectRelated = { viewModel.playVideo(it) },
                                onBack = { viewModel.navigateBack() }
                            )
                        }
                    }
                    val pipVideo = activeVideo
                    val isSettingsScreen = screen == TubeScreen.SETTINGS ||
                        screen == TubeScreen.SETTINGS_THEME ||
                        screen == TubeScreen.SETTINGS_FONTS
                    if (onboardingCompleted && screen != TubeScreen.WATCH && !isSettingsScreen && pipVideo != null) {
                        MetroFloatingPipPlayer(
                            video = pipVideo,
                            playerManager = viewModel.playerManager,
                            playerState = playerState,
                            onOpenPlayer = { viewModel.navigateTo(TubeScreen.WATCH) },
                            onTogglePlayPause = { viewModel.playerManager.togglePlayPause() },
                            onClose = { viewModel.stopPlaybackAndDismissMini() }
                        )
                    }
                }

                // Fixed Bottom Metro App Bar placed directly below content weight(1f)
                val showChrome = onboardingCompleted && screen != TubeScreen.WATCH
                if (showChrome) {
                    AnimatedVisibility(
                        visible = showHeheBar,
                        enter = slideInVertically(tween(260, easing = MetroExpoEase)) { it } +
                            expandVertically(tween(260, easing = MetroExpoEase), expandFrom = Alignment.Top),
                        exit = slideOutVertically(tween(260, easing = MetroExpoEase)) { it } +
                            shrinkVertically(tween(260, easing = MetroExpoEase), shrinkTowards = Alignment.Top)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF141414))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.5.dp)
                                    .background(Color.White.copy(alpha = 0.16f))
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "hehe",
                                    fontSize = 14.sp,
                                    color = Color.White
                                )
                            }
                        }
                    }
                    MetroBottomAppBar(
                        modifier = Modifier
                            .clipToBounds()
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                val fullH = placeable.height.toFloat()
                                if (bottomBarHeightPx != fullH) {
                                    bottomBarHeightPx = fullH
                                }
                                val offsetPx = (fullH * bottomBarHideFraction).roundToInt().coerceIn(0, placeable.height)
                                val visibleH = (placeable.height - offsetPx).coerceIn(0, placeable.height)
                                layout(placeable.width, visibleH) {
                                    placeable.placeRelative(0, offsetPx)
                                }
                            },
                        onSearchClick = { viewModel.navigateTo(TubeScreen.SEARCH) },
                        onSettingsClick = {
                            viewModel.navigateTo(TubeScreen.SETTINGS)
                            if (!secretThemesUnlocked) {
                                val now = System.currentTimeMillis()
                                settingsTapCount = if (lastSettingsTapMs > 0L && (now - lastSettingsTapMs) <= 1000L) {
                                    settingsTapCount + 1
                                } else {
                                    1
                                }
                                lastSettingsTapMs = now
                                if (settingsTapCount >= 9) {
                                    settingsTapCount = 0
                                    lastSettingsTapMs = 0L
                                    viewModel.unlockSecretThemes()
                                    showHeheBar = true
                                }
                            } else {
                                settingsTapCount = 0
                                lastSettingsTapMs = 0L
                            }
                        },
                        onSettingsHold9Seconds = {
                            settingsTapCount = 0
                            lastSettingsTapMs = 0L
                            viewModel.lockSecretThemes()
                        }
                    )
                }
            }

            if (showYtLoginDialog) {
                YouTubeLoginDialog(
                    onLoginSuccess = { cookie ->
                        showYtLoginDialog = false
                        viewModel.onYtLoginSuccess(cookie)
                    },
                    onDismiss = { showYtLoginDialog = false }
                )
            }

            AnimatedVisibility(
                visible = showEditCreators,
                enter = if (animationsEnabled) {
                    slideInVertically(tween(260, easing = MetroExpoEase)) { h -> (h * 0.22f).toInt() } +
                        scaleIn(initialScale = 0.94f, animationSpec = tween(260, easing = MetroExpoEase)) +
                        fadeIn(tween(200, easing = MetroExpoEase))
                } else EnterTransition.None,
                exit = if (animationsEnabled) {
                    slideOutVertically(tween(220, easing = MetroExpoEase)) { h -> (h * 0.22f).toInt() } +
                        scaleOut(targetScale = 0.94f, animationSpec = tween(220, easing = MetroExpoEase)) +
                        fadeOut(tween(160, easing = MetroExpoEase))
                } else ExitTransition.None
            ) {
                com.wally.musesicktube.ui.screens.EditFavoriteCreatorsDialog(
                    initialCreators = favoriteCreators,
                    onSearchChannels = { viewModel.searchCreators(it) },
                    onSave = {
                        viewModel.updateFavoriteCreators(it)
                        showEditCreators = false
                    },
                    onDismiss = { showEditCreators = false }
                )
            }

            AnimatedVisibility(
                visible = showEditGenres,
                enter = if (animationsEnabled) {
                    slideInVertically(tween(260, easing = MetroExpoEase)) { h -> (h * 0.22f).toInt() } +
                        scaleIn(initialScale = 0.94f, animationSpec = tween(260, easing = MetroExpoEase)) +
                        fadeIn(tween(200, easing = MetroExpoEase))
                } else EnterTransition.None,
                exit = if (animationsEnabled) {
                    slideOutVertically(tween(220, easing = MetroExpoEase)) { h -> (h * 0.22f).toInt() } +
                        scaleOut(targetScale = 0.94f, animationSpec = tween(220, easing = MetroExpoEase)) +
                        fadeOut(tween(160, easing = MetroExpoEase))
                } else ExitTransition.None
            ) {
                com.wally.musesicktube.ui.screens.EditFavoriteGenresDialog(
                    initialGenres = favoriteGenres,
                    onSave = {
                        viewModel.updateFavoriteGenres(it)
                        showEditGenres = false
                    },
                    onDismiss = { showEditGenres = false }
                )
            }

            if (showBootSplash) {
                MetroBootSplashOverlay(
                    onHingeStart = { isHingeOpen = true },
                    onFinished = { showBootSplash = false }
                )
            }
        }
    }
}
