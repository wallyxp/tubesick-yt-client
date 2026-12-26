package com.wally.musesicktube.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.webkit.CookieManager
import androidx.compose.ui.graphics.Color
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wally.musesicktube.model.ChannelPageData
import com.wally.musesicktube.model.ChannelSearchItem
import com.wally.musesicktube.model.CreatorPreset
import com.wally.musesicktube.model.MetroFontSizes
import com.wally.musesicktube.model.MetroThemeVariant
import com.wally.musesicktube.model.PanoramaHeaderMode
import com.wally.musesicktube.model.SearchCategory
import com.wally.musesicktube.model.SubscribedChannel
import com.wally.musesicktube.model.VideoComment
import com.wally.musesicktube.model.VideoItem
import com.wally.musesicktube.model.VideoPlaylist
import com.wally.musesicktube.model.VideoQualityOption
import com.wally.musesicktube.model.VideoStreamDetails
import com.wally.musesicktube.model.YtAccountInfo
import com.wally.musesicktube.player.TubePlayerManager
import com.wally.musesicktube.player.TubePlayerState
import com.wally.musesicktube.repository.AppReleaseInfo
import com.wally.musesicktube.repository.AppUpdateRepository
import com.wally.musesicktube.repository.AppUpdateState
import com.wally.musesicktube.repository.HomeFeeds
import com.wally.musesicktube.repository.SettingsRepository
import com.wally.musesicktube.repository.TubeNetworkClient
import com.wally.musesicktube.repository.YouTubeVideoRepository
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class TubeScreen {
    HOME,
    SEARCH,
    CHANNEL,
    WATCH,
    SETTINGS,
    SETTINGS_THEME,
    SETTINGS_FONTS
}

class TubeViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepo = SettingsRepository(application)
    private val ytRepo = YouTubeVideoRepository()
    private val updateRepo = AppUpdateRepository()
    val playerManager = TubePlayerManager(application, viewModelScope)

    val playerState: StateFlow<TubePlayerState> = playerManager.state

    private val _onboardingCompleted = MutableStateFlow(settingsRepo.isOnboardingCompleted())
    val onboardingCompleted: StateFlow<Boolean> = _onboardingCompleted.asStateFlow()

    private val _favoriteCreators = MutableStateFlow(settingsRepo.getFavoriteCreators())
    val favoriteCreators: StateFlow<List<String>> = _favoriteCreators.asStateFlow()

    private val _favoriteGenres = MutableStateFlow(settingsRepo.getFavoriteGenres())
    val favoriteGenres: StateFlow<List<String>> = _favoriteGenres.asStateFlow()

    private val _currentScreen = MutableStateFlow(TubeScreen.HOME)
    val currentScreen: StateFlow<TubeScreen> = _currentScreen.asStateFlow()

    private val _homePageIndex = MutableStateFlow(0)
    val homePageIndex: StateFlow<Int> = _homePageIndex.asStateFlow()

    private val _homeFeeds = MutableStateFlow(HomeFeeds())
    val homeFeeds: StateFlow<HomeFeeds> = _homeFeeds.asStateFlow()

    private val _isFeedLoading = MutableStateFlow(true)
    val isFeedLoading: StateFlow<Boolean> = _isFeedLoading.asStateFlow()

    // Search
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchCategory = MutableStateFlow(SearchCategory.ALL)
    val searchCategory: StateFlow<SearchCategory> = _searchCategory.asStateFlow()

    private val _searchResults = MutableStateFlow<List<VideoItem>>(emptyList())
    val searchResults: StateFlow<List<VideoItem>> = _searchResults.asStateFlow()

    private val _searchChannels = MutableStateFlow<List<ChannelSearchItem>>(emptyList())
    val searchChannels: StateFlow<List<ChannelSearchItem>> = _searchChannels.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _isSearchingMore = MutableStateFlow(false)
    val isSearchingMore: StateFlow<Boolean> = _isSearchingMore.asStateFlow()

    private val _hasMoreSearchResults = MutableStateFlow(false)
    val hasMoreSearchResults: StateFlow<Boolean> = _hasMoreSearchResults.asStateFlow()

    private var searchContinuationToken: String? = null
    private var searchJob: Job? = null
    private var suggestJob: Job? = null

    private val _searchSuggestions = MutableStateFlow<List<String>>(emptyList())
    val searchSuggestions: StateFlow<List<String>> = _searchSuggestions.asStateFlow()

    private val _recentSearches = MutableStateFlow(settingsRepo.getRecentSearches())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    // Active Video / Watch
    private val _activeVideo = MutableStateFlow<VideoItem?>(null)
    val activeVideo: StateFlow<VideoItem?> = _activeVideo.asStateFlow()

    private val _activeDetails = MutableStateFlow<VideoStreamDetails?>(null)
    val activeDetails: StateFlow<VideoStreamDetails?> = _activeDetails.asStateFlow()

    private val _isExtractingVideo = MutableStateFlow(false)
    val isExtractingVideo: StateFlow<Boolean> = _isExtractingVideo.asStateFlow()

    private val _extractError = MutableStateFlow<String?>(null)
    val extractError: StateFlow<String?> = _extractError.asStateFlow()

    // Library & Playlists
    private val _history = MutableStateFlow(settingsRepo.getHistory())
    val history: StateFlow<List<VideoItem>> = _history.asStateFlow()

    private val _playlists = MutableStateFlow(settingsRepo.getPlaylists())
    val playlists: StateFlow<List<VideoPlaylist>> = _playlists.asStateFlow()

    private val _liked = MutableStateFlow(settingsRepo.getLiked())
    val liked: StateFlow<List<VideoItem>> = _liked.asStateFlow()

    private val _subscriptions = MutableStateFlow(settingsRepo.getSubscriptions())
    val subscriptions: StateFlow<List<SubscribedChannel>> = _subscriptions.asStateFlow()

    // Channel Page
    private val _channelName = MutableStateFlow("")
    val channelName: StateFlow<String> = _channelName.asStateFlow()

    private val _channelPage = MutableStateFlow<ChannelPageData?>(null)
    val channelPage: StateFlow<ChannelPageData?> = _channelPage.asStateFlow()

    private val _isChannelLoading = MutableStateFlow(false)
    val isChannelLoading: StateFlow<Boolean> = _isChannelLoading.asStateFlow()

    private val _selectedChannelPlaylistTitle = MutableStateFlow<String?>(null)
    val selectedChannelPlaylistTitle: StateFlow<String?> = _selectedChannelPlaylistTitle.asStateFlow()

    private val _selectedChannelPlaylistVideos = MutableStateFlow<List<VideoItem>>(emptyList())
    val selectedChannelPlaylistVideos: StateFlow<List<VideoItem>> = _selectedChannelPlaylistVideos.asStateFlow()

    private val _isLoadingChannelPlaylist = MutableStateFlow(false)
    val isLoadingChannelPlaylist: StateFlow<Boolean> = _isLoadingChannelPlaylist.asStateFlow()

    private val _hasMoreChannelPlaylistVideos = MutableStateFlow(false)
    val hasMoreChannelPlaylistVideos: StateFlow<Boolean> = _hasMoreChannelPlaylistVideos.asStateFlow()

    // YouTube Account & Sync
    private val _ytAccountInfo = MutableStateFlow<YtAccountInfo?>(null)
    val ytAccountInfo: StateFlow<YtAccountInfo?> = _ytAccountInfo.asStateFlow()

    private val _isSyncingYt = MutableStateFlow(false)
    val isSyncingYt: StateFlow<Boolean> = _isSyncingYt.asStateFlow()

    private val _syncStatusMessage = MutableStateFlow<String?>(null)
    val syncStatusMessage: StateFlow<String?> = _syncStatusMessage.asStateFlow()

    // Appearance & Metro Settings
    private val _themeVariant = MutableStateFlow(settingsRepo.getThemeVariant())
    val themeVariant: StateFlow<MetroThemeVariant> = _themeVariant.asStateFlow()

    private val _customAccentColor = MutableStateFlow(Color(settingsRepo.getCustomAccentColor()))
    val customAccentColor: StateFlow<Color> = _customAccentColor.asStateFlow()

    private val _customWallpaperPath = MutableStateFlow(settingsRepo.getCustomWallpaperPath())
    val customWallpaperPath: StateFlow<String?> = _customWallpaperPath.asStateFlow()

    private val _wallpaperOpacity = MutableStateFlow(settingsRepo.getWallpaperOpacity())
    val wallpaperOpacity: StateFlow<Float> = _wallpaperOpacity.asStateFlow()

    private val _animationsEnabled = MutableStateFlow(settingsRepo.isAnimationsEnabled())
    val animationsEnabled: StateFlow<Boolean> = _animationsEnabled.asStateFlow()

    private val _liveTilesEnabled = MutableStateFlow(settingsRepo.isLiveTilesEnabled())
    val liveTilesEnabled: StateFlow<Boolean> = _liveTilesEnabled.asStateFlow()

    private val _liveTileIntervalSec = MutableStateFlow(settingsRepo.getLiveTileIntervalSec())
    val liveTileIntervalSec: StateFlow<Float> = _liveTileIntervalSec.asStateFlow()

    private val _panoramaHeaderMode = MutableStateFlow(settingsRepo.getPanoramaHeaderMode())
    val panoramaHeaderMode: StateFlow<PanoramaHeaderMode> = _panoramaHeaderMode.asStateFlow()

    private val _panoramaCustomText = MutableStateFlow(settingsRepo.getPanoramaCustomText())
    val panoramaCustomText: StateFlow<String> = _panoramaCustomText.asStateFlow()

    private val _fontSizes = MutableStateFlow(settingsRepo.getFontSizes())
    val fontSizes: StateFlow<MetroFontSizes> = _fontSizes.asStateFlow()

    private val _defaultMaxHeight = MutableStateFlow(settingsRepo.getDefaultMaxHeight())
    val defaultMaxHeight: StateFlow<Int> = _defaultMaxHeight.asStateFlow()

    private val _preferAv1 = MutableStateFlow(settingsRepo.isPreferAv1())
    val preferAv1: StateFlow<Boolean> = _preferAv1.asStateFlow()

    private val _backgroundAudioEnabled = MutableStateFlow(settingsRepo.isBackgroundAudioEnabled())
    val backgroundAudioEnabled: StateFlow<Boolean> = _backgroundAudioEnabled.asStateFlow()

    private val _autoplayNextEnabled = MutableStateFlow(settingsRepo.isAutoplayNextEnabled())
    val autoplayNextEnabled: StateFlow<Boolean> = _autoplayNextEnabled.asStateFlow()

    private val _hapticsEnabled = MutableStateFlow(settingsRepo.isHapticsEnabled())
    val hapticsEnabled: StateFlow<Boolean> = _hapticsEnabled.asStateFlow()

    private val _autoHideBottomBar = MutableStateFlow(settingsRepo.isAutoHideBottomBarEnabled())
    val autoHideBottomBar: StateFlow<Boolean> = _autoHideBottomBar.asStateFlow()

    private val _mixedFeedMode = MutableStateFlow(settingsRepo.isMixedFeedMode())
    val mixedFeedMode: StateFlow<Boolean> = _mixedFeedMode.asStateFlow()

    private val _secretThemesUnlocked = MutableStateFlow(settingsRepo.isSecretThemesUnlocked())
    val secretThemesUnlocked: StateFlow<Boolean> = _secretThemesUnlocked.asStateFlow()

    private val _loadingHomeSections = MutableStateFlow<Set<String>>(emptySet())
    val loadingHomeSections: StateFlow<Set<String>> = _loadingHomeSections.asStateFlow()

    private val _isLoadingMoreChannelVideos = MutableStateFlow(false)
    val isLoadingMoreChannelVideos: StateFlow<Boolean> = _isLoadingMoreChannelVideos.asStateFlow()

    private val _isLoadingMoreChannelPlaylists = MutableStateFlow(false)
    val isLoadingMoreChannelPlaylists: StateFlow<Boolean> = _isLoadingMoreChannelPlaylists.asStateFlow()

    private val _isLoadingMorePlaylistVideos = MutableStateFlow(false)
    val isLoadingMorePlaylistVideos: StateFlow<Boolean> = _isLoadingMorePlaylistVideos.asStateFlow()

    // Comments
    private val _comments = MutableStateFlow<List<VideoComment>>(emptyList())
    val comments: StateFlow<List<VideoComment>> = _comments.asStateFlow()

    private val _commentsCountText = MutableStateFlow("")
    val commentsCountText: StateFlow<String> = _commentsCountText.asStateFlow()

    private val _isLoadingComments = MutableStateFlow(false)
    val isLoadingComments: StateFlow<Boolean> = _isLoadingComments.asStateFlow()

    private val _isLoadingMoreComments = MutableStateFlow(false)
    val isLoadingMoreComments: StateFlow<Boolean> = _isLoadingMoreComments.asStateFlow()

    private val _hasMoreComments = MutableStateFlow(false)
    val hasMoreComments: StateFlow<Boolean> = _hasMoreComments.asStateFlow()

    private var commentsContinuationToken: String? = null
    private var commentsJob: Job? = null
    private var feedJob: Job? = null
    private var feedRequestSeq = 0
    private var feedRefreshCount = 0
    private val seenFeedVideoIds = LinkedHashSet<String>()
    private var lastValidatedNetworkHandle: Long? = null
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private var activeChannelPlaylistId: String? = null
    private var activeChannelPlaylistContinuation: String? = null

    private var returnFromWatch: TubeScreen = TubeScreen.HOME
    private var returnFromChannel: TubeScreen = TubeScreen.HOME
    private var extractJob: Job? = null
    private var relatedJob: Job? = null
    private var channelJob: Job? = null
    private val attemptedLogoNames = mutableSetOf<String>()

    init {
        playerManager.setOnPlaybackEndedListener {
            if (_autoplayNextEnabled.value) {
                val curId = _activeVideo.value?.id
                val nextVid = _activeDetails.value?.relatedVideos
                    ?.firstOrNull { it.id != curId }
                if (nextVid != null) {
                    playVideo(nextVid)
                }
            }
        }
        // Normalize any cached protocol-relative ("//yt3...") URLs stored before URL normalization was added
        val sanitized = _subscriptions.value.map { sub ->
            val fixed = ytRepo.normalizeAvatarUrl(sub.sampleThumbnail)
            if (fixed != sub.sampleThumbnail) sub.copy(sampleThumbnail = fixed) else sub
        }
        if (sanitized != _subscriptions.value) {
            _subscriptions.value = sanitized
            settingsRepo.saveSubscriptions(sanitized)
        }

        val savedCookie = settingsRepo.getYtCookie()
        ytRepo.cookie = savedCookie
        if (!savedCookie.isNullOrBlank()) {
            _ytAccountInfo.value = YtAccountInfo(
                name = settingsRepo.getYtUserName() ?: "YouTube Account",
                handle = settingsRepo.getYtUserHandle().orEmpty(),
                avatarUrl = settingsRepo.getYtUserAvatarUrl()
            )
        }
        if (_onboardingCompleted.value) {
            refreshHomeFeeds()
        }
        // Stagger silent account sync so initial For You feed load gets full bandwidth and isn't throttled or cancelled
        if (!savedCookie.isNullOrBlank()) {
            viewModelScope.launch {
                feedJob?.join()
                delay(1500L)
                syncWithYouTube(silent = true)
            }
        }
        registerNetworkRecoveryCallback(application)
    }

    private fun hasAnyHomeFeedVideos(feeds: HomeFeeds): Boolean {
        return feeds.fromChosenCreators.isNotEmpty() ||
            feeds.fromRelatedCreators.isNotEmpty() ||
            feeds.genreHighlights.isNotEmpty()
    }

    private fun registerNetworkRecoveryCallback(application: Application) {
        runCatching {
            val cm = application.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            connectivityManager = cm
            lastValidatedNetworkHandle = cm.activeNetwork?.networkHandle
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return
                    val handle = network.networkHandle
                    val prev = lastValidatedNetworkHandle
                    if (prev != handle) {
                        lastValidatedNetworkHandle = handle
                        TubeNetworkClient.resetNetworkHints()
                        ytRepo.resetRateLimitHints()
                        if (_onboardingCompleted.value && !_isFeedLoading.value && !hasAnyHomeFeedVideos(_homeFeeds.value)) {
                            viewModelScope.launch {
                                refreshHomeFeeds(allowAutoRetry = false)
                            }
                        }
                    }
                }

                override fun onLost(network: Network) {
                    if (lastValidatedNetworkHandle == network.networkHandle) {
                        lastValidatedNetworkHandle = null
                    }
                }
            }
            cm.registerDefaultNetworkCallback(cb)
            networkCallback = cb
        }
    }

    /**
     * Progressively resolves missing/low-quality channel avatars for channels currently visible
     * or entering the scroll viewport in the Windows Phone Channels list.
     */
    fun loadChannelLogosLazily(visibleChannelNames: List<String>) {
        val pending = visibleChannelNames
            .map { it.trim() }
            .filter { name ->
                val key = name.lowercase()
                if (name.isBlank() || key in attemptedLogoNames) return@filter false
                val sub = _subscriptions.value.firstOrNull { it.name.equals(name, ignoreCase = true) }
                sub != null && (sub.sampleThumbnail.isBlank() || !sub.sampleThumbnail.startsWith("http") || sub.sampleThumbnail.contains("i.ytimg.com"))
            }
            .distinctBy { it.lowercase() }
            .take(6)

        if (pending.isEmpty()) return
        pending.forEach { attemptedLogoNames.add(it.lowercase()) }

        viewModelScope.launch {
            val resolvedPairs = pending.chunked(3).flatMap { batch ->
                batch.map { name ->
                    async {
                        val hit = runCatching { ytRepo.searchContent(name, SearchCategory.CHANNELS).channels.firstOrNull() }.getOrNull()
                        name to hit
                    }
                }.awaitAll()
            }

            var updated = _subscriptions.value
            var changed = false
            resolvedPairs.forEach { (name, hit) ->
                if (hit != null && hit.thumbnailUrl.isNotBlank()) {
                    updated = updated.map { sub ->
                        if (sub.name.equals(name, ignoreCase = true)) {
                            sub.copy(
                                channelId = hit.channelId.ifBlank { sub.channelId },
                                sampleThumbnail = hit.thumbnailUrl
                            )
                        } else sub
                    }
                    changed = true
                }
            }
            if (changed) {
                _subscriptions.value = updated
                settingsRepo.saveSubscriptions(updated)
            }
        }
    }

    suspend fun searchCreators(query: String): List<CreatorPreset> = ytRepo.searchChannels(query)

    fun completeOnboarding(creators: List<String>, genres: List<String>) {
        val cleanCreators = creators.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val cleanGenres = genres.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        settingsRepo.saveFavoriteCreators(cleanCreators)
        settingsRepo.saveFavoriteGenres(cleanGenres)
        settingsRepo.setOnboardingCompleted(true)
        _favoriteCreators.value = cleanCreators
        _favoriteGenres.value = cleanGenres
        _onboardingCompleted.value = true
        refreshHomeFeeds()
    }

    fun updateFavoriteCreators(creators: List<String>) {
        val clean = creators.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        settingsRepo.saveFavoriteCreators(clean)
        _favoriteCreators.value = clean
        seenFeedVideoIds.clear()
        feedRefreshCount = 0
        refreshHomeFeeds()
    }

    fun updateFavoriteGenres(genres: List<String>) {
        val clean = genres.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        settingsRepo.saveFavoriteGenres(clean)
        _favoriteGenres.value = clean
        seenFeedVideoIds.clear()
        feedRefreshCount = 0
        refreshHomeFeeds()
    }

    private fun recordSeenFeedVideos(feeds: HomeFeeds) {
        val ids = buildList {
            feeds.fromChosenCreators.forEach { add(it.id) }
            feeds.fromRelatedCreators.forEach { add(it.id) }
            feeds.genreHighlights.forEach { (_, list) -> list.forEach { add(it.id) } }
        }
        ids.forEach { id ->
            seenFeedVideoIds.remove(id)
            seenFeedVideoIds.add(id)
        }
        while (seenFeedVideoIds.size > 240) {
            val first = seenFeedVideoIds.iterator().next()
            seenFeedVideoIds.remove(first)
        }
    }

    fun refreshHomeFeeds(allowAutoRetry: Boolean = true) {
        feedJob?.cancel()
        val requestSeq = ++feedRequestSeq
        val prevFeeds = _homeFeeds.value
        val existingHasVideos = prevFeeds.fromChosenCreators.isNotEmpty() ||
            prevFeeds.fromRelatedCreators.isNotEmpty() ||
            prevFeeds.genreHighlights.isNotEmpty()
        val currentSeed = if (existingHasVideos) ++feedRefreshCount else feedRefreshCount
        val prevGenreContinuations = if (existingHasVideos) prevFeeds.genreContinuations else emptyMap()
        val seenSnapshot = if (existingHasVideos) seenFeedVideoIds.toSet() else emptySet()

        feedJob = viewModelScope.launch {
            _isFeedLoading.value = true
            try {
                val fetched = ytRepo.loadPersonalizedForYouFeed(
                    favoriteCreators = _favoriteCreators.value,
                    favoriteGenres = _favoriteGenres.value,
                    subscribedChannels = _subscriptions.value,
                    seenVideoIds = seenSnapshot,
                    previousGenreContinuations = prevGenreContinuations,
                    refreshSeed = currentSeed
                )
                if (feedRequestSeq != requestSeq) return@launch

                val fetchedHasVideos = fetched.fromChosenCreators.isNotEmpty() ||
                    fetched.fromRelatedCreators.isNotEmpty() ||
                    fetched.genreHighlights.isNotEmpty()

                if (fetchedHasVideos || !existingHasVideos) {
                    if (fetchedHasVideos) recordSeenFeedVideos(fetched)
                    _homeFeeds.value = fetched
                }
                if (!fetchedHasVideos && !existingHasVideos && allowAutoRetry) {
                    delay(1500L)
                    if (feedRequestSeq != requestSeq) return@launch
                    ytRepo.resetRateLimitHints()
                    val retry = ytRepo.loadPersonalizedForYouFeed(
                        favoriteCreators = _favoriteCreators.value,
                        favoriteGenres = _favoriteGenres.value,
                        subscribedChannels = _subscriptions.value
                    )
                    if (feedRequestSeq != requestSeq) return@launch
                    val retryHasVideos = retry.fromChosenCreators.isNotEmpty() ||
                        retry.fromRelatedCreators.isNotEmpty() ||
                        retry.genreHighlights.isNotEmpty()
                    if (retryHasVideos) {
                        recordSeenFeedVideos(retry)
                        _homeFeeds.value = retry
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                // Keep existing feed on transient errors
            } finally {
                if (feedRequestSeq == requestSeq) {
                    _isFeedLoading.value = false
                }
            }
        }
    }

    fun loadMoreHomeSection(sectionKey: String) {
        if (sectionKey in _loadingHomeSections.value || _isFeedLoading.value) return
        val requestSeq = feedRequestSeq
        val feeds = _homeFeeds.value

        if (sectionKey == "related_creators") {
            val tokens = feeds.relatedContinuationTokens
            val token = tokens.firstOrNull() ?: return
            _loadingHomeSections.value = _loadingHomeSections.value + sectionKey
            viewModelScope.launch {
                try {
                    val page = ytRepo.searchContent("", SearchCategory.VIDEOS, token)
                    if (feedRequestSeq != requestSeq) return@launch
                    val nextTokens = (tokens.drop(1) + listOfNotNull(page.continuationToken)).distinct()
                    val chosenSet = _favoriteCreators.value.map { it.lowercase() }.toSet()
                    val extra = page.videos.filterNot { v ->
                        chosenSet.any { ch -> v.channelName.contains(ch, ignoreCase = true) }
                    }
                    _homeFeeds.value = _homeFeeds.value.copy(
                        fromRelatedCreators = (_homeFeeds.value.fromRelatedCreators + extra).distinctBy { it.id },
                        relatedContinuationTokens = nextTokens
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    // Ignore transient pagination errors
                } finally {
                    _loadingHomeSections.value = _loadingHomeSections.value - sectionKey
                }
            }
        } else if (sectionKey.startsWith("genre_")) {
            val genre = sectionKey.removePrefix("genre_")
            val token = feeds.genreContinuations[genre] ?: return
            _loadingHomeSections.value = _loadingHomeSections.value + sectionKey
            viewModelScope.launch {
                try {
                    val page = ytRepo.searchContent("", SearchCategory.VIDEOS, token)
                    if (feedRequestSeq != requestSeq) return@launch
                    val nextMap = _homeFeeds.value.genreContinuations.toMutableMap()
                    if (!page.continuationToken.isNullOrBlank()) {
                        nextMap[genre] = page.continuationToken
                    } else {
                        nextMap.remove(genre)
                    }
                    val updatedHighlights = _homeFeeds.value.genreHighlights.map { (g, list) ->
                        if (g == genre) g to (list + page.videos).distinctBy { it.id } else g to list
                    }
                    _homeFeeds.value = _homeFeeds.value.copy(
                        genreHighlights = updatedHighlights,
                        genreContinuations = nextMap
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    // Ignore transient pagination errors
                } finally {
                    _loadingHomeSections.value = _loadingHomeSections.value - sectionKey
                }
            }
        }
    }

    fun setHomePageIndex(idx: Int) {
        _homePageIndex.value = idx.coerceIn(0, 4)
    }

    fun navigateTo(screen: TubeScreen) {
        if (screen == TubeScreen.WATCH && _currentScreen.value != TubeScreen.WATCH) {
            returnFromWatch = _currentScreen.value
        }
        _currentScreen.value = screen
    }

    fun navigateBack(): Boolean {
        return when (_currentScreen.value) {
            TubeScreen.WATCH -> {
                _currentScreen.value = returnFromWatch
                true
            }
            TubeScreen.CHANNEL -> {
                _currentScreen.value = returnFromChannel
                true
            }
            TubeScreen.SETTINGS_THEME, TubeScreen.SETTINGS_FONTS -> {
                _currentScreen.value = TubeScreen.SETTINGS
                true
            }
            TubeScreen.SEARCH, TubeScreen.SETTINGS -> {
                _currentScreen.value = TubeScreen.HOME
                true
            }
            TubeScreen.HOME -> false
        }
    }

    fun openChannel(channelId: String, channelName: String, avatarUrl: String = "") {
        if (_currentScreen.value != TubeScreen.CHANNEL) {
            returnFromChannel = if (_currentScreen.value == TubeScreen.WATCH) returnFromWatch else _currentScreen.value
        }
        _channelName.value = channelName
        _channelPage.value = null
        _selectedChannelPlaylistTitle.value = null
        _selectedChannelPlaylistVideos.value = emptyList()
        _currentScreen.value = TubeScreen.CHANNEL

        channelJob?.cancel()
        channelJob = viewModelScope.launch {
            _isChannelLoading.value = true
            val page = runCatching { ytRepo.fetchChannelPage(channelId, channelName, avatarUrl) }.getOrNull()
            _channelPage.value = page
            _isChannelLoading.value = false

            if (page != null && page.avatarUrl.isNotBlank()) {
                val updated = _subscriptions.value.map { sub ->
                    if (sub.name.equals(page.name, ignoreCase = true) || sub.name.equals(channelName, ignoreCase = true)) {
                        sub.copy(
                            channelId = page.channelId.ifBlank { sub.channelId },
                            sampleThumbnail = page.avatarUrl
                        )
                    } else sub
                }
                if (updated != _subscriptions.value) {
                    _subscriptions.value = updated
                    settingsRepo.saveSubscriptions(updated)
                }
            }
        }
    }

    fun loadMoreChannelVideos() {
        val page = _channelPage.value ?: return
        val token = page.videosContinuation?.takeIf { it.isNotBlank() } ?: return
        if (_isLoadingMoreChannelVideos.value || _isChannelLoading.value) return
        viewModelScope.launch {
            _isLoadingMoreChannelVideos.value = true
            val next = runCatching {
                ytRepo.fetchChannelVideosPage(token, page.name, page.channelId)
            }.getOrNull()
            if (next != null) {
                val cur = _channelPage.value
                if (cur != null && cur.channelId == page.channelId) {
                    _channelPage.value = cur.copy(
                        videos = (cur.videos + next.videos).distinctBy { it.id },
                        videosContinuation = next.continuationToken
                    )
                }
            }
            _isLoadingMoreChannelVideos.value = false
        }
    }

    fun loadMoreChannelPlaylists() {
        val page = _channelPage.value ?: return
        val token = page.playlistsContinuation?.takeIf { it.isNotBlank() } ?: return
        if (_isLoadingMoreChannelPlaylists.value || _isChannelLoading.value) return
        viewModelScope.launch {
            _isLoadingMoreChannelPlaylists.value = true
            val next = runCatching { ytRepo.fetchChannelPlaylistsPage(token) }.getOrNull()
            if (next != null) {
                val cur = _channelPage.value
                if (cur != null && cur.channelId == page.channelId) {
                    _channelPage.value = cur.copy(
                        playlists = (cur.playlists + next.playlists).distinctBy { it.id },
                        playlistsContinuation = next.continuationToken
                    )
                }
            }
            _isLoadingMoreChannelPlaylists.value = false
        }
    }

    fun openChannelPlaylist(playlist: VideoPlaylist) {
        activeChannelPlaylistId = playlist.id
        activeChannelPlaylistContinuation = null
        _selectedChannelPlaylistTitle.value = playlist.title
        _selectedChannelPlaylistVideos.value = emptyList()
        _hasMoreChannelPlaylistVideos.value = false
        viewModelScope.launch {
            _isLoadingChannelPlaylist.value = true
            val res = runCatching { ytRepo.fetchPlaylistVideosPage(playlist.id, null) }.getOrNull()
            _selectedChannelPlaylistVideos.value = res?.videos.orEmpty()
            activeChannelPlaylistContinuation = res?.continuationToken
            _hasMoreChannelPlaylistVideos.value = !res?.continuationToken.isNullOrBlank()
            _isLoadingChannelPlaylist.value = false
        }
    }

    fun loadMoreChannelPlaylistVideos() {
        val plId = activeChannelPlaylistId ?: return
        val token = activeChannelPlaylistContinuation?.takeIf { it.isNotBlank() } ?: return
        if (_isLoadingMorePlaylistVideos.value || _isLoadingChannelPlaylist.value) return
        viewModelScope.launch {
            _isLoadingMorePlaylistVideos.value = true
            val res = runCatching { ytRepo.fetchPlaylistVideosPage(plId, token) }.getOrNull()
            if (res != null) {
                _selectedChannelPlaylistVideos.value =
                    (_selectedChannelPlaylistVideos.value + res.videos).distinctBy { it.id }
                activeChannelPlaylistContinuation = res.continuationToken
                _hasMoreChannelPlaylistVideos.value = !res.continuationToken.isNullOrBlank()
            }
            _isLoadingMorePlaylistVideos.value = false
        }
    }

    fun clearChannelPlaylistSelection() {
        activeChannelPlaylistId = null
        activeChannelPlaylistContinuation = null
        _hasMoreChannelPlaylistVideos.value = false
        _selectedChannelPlaylistTitle.value = null
        _selectedChannelPlaylistVideos.value = emptyList()
    }

    fun setSearchCategory(category: SearchCategory) {
        if (_searchCategory.value == category) return
        _searchCategory.value = category
        val q = _searchQuery.value.trim()
        if (q.isNotBlank()) {
            submitSearch(q, category)
        }
    }

    fun updateSearchDraft(text: String) {
        val clean = text.trim()
        suggestJob?.cancel()
        if (clean.isBlank()) {
            _searchSuggestions.value = emptyList()
            return
        }
        suggestJob = viewModelScope.launch {
            kotlinx.coroutines.delay(180L)
            val list = runCatching { ytRepo.fetchSearchSuggestions(clean) }.getOrDefault(emptyList())
            _searchSuggestions.value = list
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        suggestJob?.cancel()
        searchContinuationToken = null
        _searchQuery.value = ""
        _searchResults.value = emptyList()
        _searchChannels.value = emptyList()
        _searchSuggestions.value = emptyList()
        _hasMoreSearchResults.value = false
        _isSearching.value = false
        _isSearchingMore.value = false
    }

    fun submitSearch(query: String, category: SearchCategory = _searchCategory.value) {
        val clean = query.trim()
        _searchQuery.value = clean
        _searchCategory.value = category
        if (clean.isBlank()) return

        val directId = ytRepo.extractVideoIdFromInput(clean)
        if (directId != null) {
            playVideoById(directId)
            return
        }

        val updatedRecent = listOf(clean) + _recentSearches.value.filterNot { it.equals(clean, ignoreCase = true) }
        _recentSearches.value = updatedRecent.take(12)
        settingsRepo.saveRecentSearches(_recentSearches.value)

        searchJob?.cancel()
        searchContinuationToken = null
        _hasMoreSearchResults.value = false
        _searchResults.value = emptyList()
        _searchChannels.value = emptyList()

        searchJob = viewModelScope.launch {
            _isSearching.value = true
            _isSearchingMore.value = false
            val page = runCatching { ytRepo.searchContent(clean, category, null) }.getOrNull()
            if (page != null) {
                _searchResults.value = page.videos
                _searchChannels.value = page.channels
                searchContinuationToken = page.continuationToken
                _hasMoreSearchResults.value = !page.continuationToken.isNullOrBlank()
            }
            _isSearching.value = false
        }
    }

    fun loadMoreSearchResults() {
        val token = searchContinuationToken?.takeIf { it.isNotBlank() } ?: return
        if (_isSearching.value || _isSearchingMore.value) return
        val q = _searchQuery.value.trim()
        val cat = _searchCategory.value

        viewModelScope.launch {
            _isSearchingMore.value = true
            val next = runCatching { ytRepo.searchContent(q, cat, token) }.getOrNull()
            if (next != null) {
                _searchResults.value = (_searchResults.value + next.videos).distinctBy { it.id }
                _searchChannels.value = (_searchChannels.value + next.channels).distinctBy { it.name.lowercase() }
                searchContinuationToken = next.continuationToken
                _hasMoreSearchResults.value = !next.continuationToken.isNullOrBlank()
            } else {
                searchContinuationToken = null
                _hasMoreSearchResults.value = false
            }
            _isSearchingMore.value = false
        }
    }

    fun playVideo(item: VideoItem) {
        if (_currentScreen.value != TubeScreen.WATCH) {
            returnFromWatch = _currentScreen.value
        }
        _activeVideo.value = item
        _activeDetails.value = null
        _extractError.value = null
        _currentScreen.value = TubeScreen.WATCH
        extractAndStart(item.id, item)
    }

    fun playVideoById(videoId: String) {
        val placeholder = VideoItem(id = videoId, title = "loading stream...", channelName = "youtube")
        playVideo(placeholder)
    }

    private fun extractAndStart(videoId: String, fallbackItem: VideoItem) {
        extractJob?.cancel()
        relatedJob?.cancel()
        loadComments(videoId)
        extractJob = viewModelScope.launch {
            _isExtractingVideo.value = true
            _extractError.value = null
            val details = ytRepo.extractVideoDetails(videoId, preferAv1 = _preferAv1.value)
            _isExtractingVideo.value = false
            if (details == null) {
                val hint = ytRepo.lastExtractFailureHint.orEmpty()
                _extractError.value = when {
                    hint.contains("LOGIN_REQUIRED", ignoreCase = true) ||
                        hint.contains("bot", ignoreCase = true) ->
                        "YouTube blocked this stream (bot check). Sign in to YouTube under Account, then tap retry."
                    hint.isNotBlank() && !hint.equals("network", ignoreCase = true) ->
                        "Could not resolve stream for this video ($hint)"
                    else ->
                        "Could not resolve 4K/HD stream for this video. Check your connection and tap retry."
                }
                return@launch
            }
            val baseItem = if (details.video.title.isNotBlank()) details.video else fallbackItem
            val resolvedItem = if (baseItem.publishedText.isBlank() && fallbackItem.publishedText.isNotBlank()) {
                baseItem.copy(publishedText = fallbackItem.publishedText)
            } else baseItem
            _activeVideo.value = resolvedItem
            _activeDetails.value = details
            recordHistory(resolvedItem)
            playerManager.playVideoDetails(details, preferredMaxHeight = _defaultMaxHeight.value)

            relatedJob = viewModelScope.launch {
                if (details.uploadDate.isBlank()) {
                    val releaseDate = ytRepo.fetchWatchReleaseDate(resolvedItem.id)
                    if (!releaseDate.isNullOrBlank() && _activeDetails.value?.video?.id == resolvedItem.id) {
                        _activeDetails.value = _activeDetails.value?.copy(uploadDate = releaseDate)
                    }
                }
                if (details.relatedVideos.isEmpty()) {
                    val related = ytRepo.fetchRelatedVideos(resolvedItem)
                    if (_activeDetails.value?.video?.id == resolvedItem.id && related.isNotEmpty()) {
                        _activeDetails.value = _activeDetails.value?.copy(relatedVideos = related)
                    }
                }
            }
        }
    }

    fun retryActiveVideo() {
        val v = _activeVideo.value ?: return
        extractAndStart(v.id, v)
    }

    fun selectStreamQuality(quality: VideoQualityOption) {
        playerManager.playQuality(quality)
    }

    fun stopPlaybackAndDismissMini() {
        extractJob?.cancel()
        relatedJob?.cancel()
        playerManager.stop()
        _activeVideo.value = null
        _activeDetails.value = null
    }

    private fun recordHistory(item: VideoItem) {
        val next = listOf(item) + _history.value.filterNot { it.id == item.id }
        _history.value = next.take(60)
        settingsRepo.saveHistory(_history.value)
    }

    fun clearHistory() {
        _history.value = emptyList()
        settingsRepo.saveHistory(emptyList())
    }

    // Playlists (replaces Watch Later) + Two-way YouTube push when signed in
    fun createPlaylist(title: String, initialVideo: VideoItem? = null) {
        val updated = settingsRepo.createLocalPlaylist(title, initialVideo)
        _playlists.value = updated
        val createdLocal = updated.firstOrNull()
        if (!ytRepo.cookie.isNullOrBlank() && createdLocal != null) {
            viewModelScope.launch {
                val ytId = ytRepo.createYouTubePlaylist(
                    title = createdLocal.title,
                    videoIds = createdLocal.videos.map { it.id }
                )
                if (!ytId.isNullOrBlank()) {
                    _playlists.value = settingsRepo.replacePlaylistId(createdLocal.id, "yt_sync_$ytId")
                }
            }
        }
    }

    fun toggleVideoInPlaylist(playlistId: String, video: VideoItem) {
        val current = _playlists.value
        var added = false
        val updated = current.map { pl ->
            if (pl.id == playlistId) {
                val exists = pl.videos.any { it.id == video.id }
                val nextVideos = if (exists) {
                    pl.videos.filterNot { it.id == video.id }
                } else {
                    added = true
                    listOf(video) + pl.videos
                }
                pl.copy(
                    videos = nextVideos,
                    thumbnailUrl = pl.thumbnailUrl ?: nextVideos.firstOrNull()?.thumbnailUrl
                )
            } else pl
        }
        settingsRepo.savePlaylists(updated)
        _playlists.value = updated

        if (added && !ytRepo.cookie.isNullOrBlank() && playlistId.startsWith("yt_sync_")) {
            viewModelScope.launch {
                ytRepo.addVideosToYouTubePlaylist(playlistId, listOf(video.id))
            }
        }
    }

    fun removeVideoFromPlaylist(playlistId: String, videoId: String) {
        val updated = _playlists.value.map { pl ->
            if (pl.id == playlistId) {
                pl.copy(videos = pl.videos.filterNot { it.id == videoId })
            } else pl
        }
        settingsRepo.savePlaylists(updated)
        _playlists.value = updated
    }

    fun deletePlaylist(playlistId: String) {
        val updated = _playlists.value.filterNot { it.id == playlistId }
        settingsRepo.savePlaylists(updated)
        _playlists.value = updated
    }

    fun toggleAutoplayNext() {
        val next = !_autoplayNextEnabled.value
        _autoplayNextEnabled.value = next
        settingsRepo.setAutoplayNextEnabled(next)
    }

    fun toggleLike(item: VideoItem) {
        val exists = _liked.value.any { it.id == item.id }
        val next = if (exists) _liked.value.filterNot { it.id == item.id } else listOf(item) + _liked.value
        _liked.value = next
        settingsRepo.saveLiked(next)
    }

    fun clearAllSubscriptions() {
        _subscriptions.value = emptyList()
        settingsRepo.saveSubscriptions(emptyList())
    }

    fun toggleSubscribe(channelName: String, channelId: String, thumb: String) {
        val exists = _subscriptions.value.any { it.name.equals(channelName, ignoreCase = true) }
        val normalizedThumb = ytRepo.normalizeAvatarUrl(thumb)
        val next = if (exists) {
            _subscriptions.value.filterNot { it.name.equals(channelName, ignoreCase = true) }
        } else {
            listOf(SubscribedChannel(channelName, channelId, normalizedThumb)) + _subscriptions.value
        }
        _subscriptions.value = next
        settingsRepo.saveSubscriptions(next)

        // If added from a video (which has i.ytimg thumbnail instead of yt3 avatar), resolve real avatar fast
        if (!exists && (normalizedThumb.isBlank() || normalizedThumb.contains("i.ytimg.com"))) {
            viewModelScope.launch {
                val hit = runCatching { ytRepo.searchContent(channelName, SearchCategory.CHANNELS).channels.firstOrNull() }.getOrNull()
                if (hit != null && hit.thumbnailUrl.isNotBlank()) {
                    val patched = _subscriptions.value.map { sub ->
                        if (sub.name.equals(channelName, ignoreCase = true)) {
                            sub.copy(
                                channelId = hit.channelId.ifBlank { sub.channelId },
                                sampleThumbnail = hit.thumbnailUrl
                            )
                        } else sub
                    }
                    _subscriptions.value = patched
                    settingsRepo.saveSubscriptions(patched)
                }
            }
        }
    }

    // YouTube Account & Sync (like Musesick)
    fun onYtLoginSuccess(cookie: String) {
        settingsRepo.setYtCookie(cookie)
        ytRepo.cookie = cookie
        _syncStatusMessage.value = "connected · syncing playlists & channels..."
        syncWithYouTube(silent = false)
    }

    fun syncWithYouTube(silent: Boolean = false) {
        if (ytRepo.cookie.isNullOrBlank()) {
            if (!silent) _syncStatusMessage.value = "sign in with youtube first to sync"
            return
        }
        viewModelScope.launch {
            _isSyncingYt.value = true
            try {
                val account = ytRepo.fetchAccountInfo()
                if (account != null) {
                    settingsRepo.setYtUserName(account.name)
                    settingsRepo.setYtUserHandle(account.handle)
                    settingsRepo.setYtUserAvatarUrl(account.avatarUrl)
                    _ytAccountInfo.value = account
                } else if (_ytAccountInfo.value == null) {
                    _ytAccountInfo.value = YtAccountInfo("YouTube User")
                }

                // 1. Fetch remote playlists & push unsynced local playlists
                val initialRemote = ytRepo.fetchUserLibraryPlaylists()
                var pushed = 0
                for (localPl in settingsRepo.getPlaylists()) {
                    if (!localPl.id.startsWith("yt_sync_")) {
                        val match = initialRemote.firstOrNull { it.title.equals(localPl.title, ignoreCase = true) }
                        if (match != null) {
                            val remoteIds = match.videos.map { it.id }.toSet()
                            val missing = localPl.videos.map { it.id }.filter { it !in remoteIds }
                            if (missing.isNotEmpty()) ytRepo.addVideosToYouTubePlaylist(match.id, missing)
                            settingsRepo.replacePlaylistId(localPl.id, match.id)
                            pushed++
                        } else {
                            val createdId = ytRepo.createYouTubePlaylist(localPl.title, localPl.videos.map { it.id })
                            if (!createdId.isNullOrBlank()) {
                                settingsRepo.replacePlaylistId(localPl.id, "yt_sync_$createdId")
                                pushed++
                            }
                        }
                    } else {
                        val match = initialRemote.firstOrNull { it.id == localPl.id }
                        if (match != null) {
                            val remoteIds = match.videos.map { it.id }.toSet()
                            val missing = localPl.videos.map { it.id }.filter { it !in remoteIds }
                            if (missing.isNotEmpty()) ytRepo.addVideosToYouTubePlaylist(localPl.id, missing)
                        }
                    }
                }

                val finalRemote = if (pushed > 0) ytRepo.fetchUserLibraryPlaylists().ifEmpty { initialRemote } else initialRemote
                val mergedPlaylists = settingsRepo.syncYouTubePlaylists(finalRemote)
                _playlists.value = mergedPlaylists

                // 2. Sync YouTube Subscriptions into Channels (preserving best non-blank channelId & avatar URL)
                val remoteSubs = ytRepo.fetchUserSubscriptions()
                if (remoteSubs.isNotEmpty()) {
                    val mergedByKey = LinkedHashMap<String, SubscribedChannel>()
                    (_subscriptions.value + remoteSubs).forEach { candidate ->
                        val key = candidate.name.lowercase()
                        val existing = mergedByKey[key]
                        if (existing == null) {
                            mergedByKey[key] = candidate
                        } else {
                            val bestThumb = when {
                                candidate.sampleThumbnail.startsWith("http") && !candidate.sampleThumbnail.contains("i.ytimg.com") -> candidate.sampleThumbnail
                                existing.sampleThumbnail.startsWith("http") -> existing.sampleThumbnail
                                else -> candidate.sampleThumbnail.ifBlank { existing.sampleThumbnail }
                            }
                            mergedByKey[key] = existing.copy(
                                channelId = candidate.channelId.ifBlank { existing.channelId },
                                sampleThumbnail = bestThumb
                            )
                        }
                    }
                    val prevSubNames = _subscriptions.value.map { it.name.lowercase() }.toSet()
                    val combinedSubs = mergedByKey.values.toList()
                    val newSubNames = combinedSubs.map { it.name.lowercase() }.toSet()
                    _subscriptions.value = combinedSubs
                    settingsRepo.saveSubscriptions(combinedSubs)
                    if (newSubNames != prevSubNames || !hasAnyHomeFeedVideos(_homeFeeds.value)) {
                        refreshHomeFeeds()
                    }
                }

                settingsRepo.setLastSyncTimeMs(System.currentTimeMillis())
                val syncedCount = mergedPlaylists.count { it.isSyncedFromYouTube }
                if (!silent) {
                    _syncStatusMessage.value = "synced $syncedCount playlists & ${remoteSubs.size} channels"
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                if (!silent) _syncStatusMessage.value = "failed to sync some youtube items"
            } finally {
                _isSyncingYt.value = false
            }
        }
    }

    fun logoutYouTube() {
        viewModelScope.launch {
            runCatching {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
            }
            settingsRepo.clearYtAccount()
            ytRepo.cookie = null
            _ytAccountInfo.value = null
            _playlists.value = settingsRepo.removeSyncedYouTubePlaylists()
            _syncStatusMessage.value = "signed out of youtube"
        }
    }

    // Settings Setters
    fun setThemeVariant(variant: MetroThemeVariant) {
        settingsRepo.setThemeVariant(variant)
        _themeVariant.value = variant
    }

    fun setCustomAccentColor(color: Color) {
        val argb = ((color.alpha * 255).toInt() shl 24) or
            ((color.red * 255).toInt() shl 16) or
            ((color.green * 255).toInt() shl 8) or
            (color.blue * 255).toInt()
        settingsRepo.setCustomAccentColor(argb)
        _customAccentColor.value = color
    }

    fun setCustomWallpaperUri(uri: Uri) {
        viewModelScope.launch {
            val saved = settingsRepo.saveCustomWallpaper(uri)
            if (saved != null) {
                settingsRepo.setCustomWallpaperPath(saved)
                _customWallpaperPath.value = saved
                setThemeVariant(MetroThemeVariant.CUSTOM_IMAGE)
            }
        }
    }

    fun setWallpaperOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(0f, 1f)
        settingsRepo.setWallpaperOpacity(clamped)
        _wallpaperOpacity.value = clamped
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        settingsRepo.setAnimationsEnabled(enabled)
        _animationsEnabled.value = enabled
    }

    fun setLiveTilesEnabled(enabled: Boolean) {
        settingsRepo.setLiveTilesEnabled(enabled)
        _liveTilesEnabled.value = enabled
    }

    fun setLiveTileIntervalSec(seconds: Float) {
        val rounded = (kotlin.math.round(seconds * 10f) / 10f).coerceIn(1.0f, 15.0f)
        settingsRepo.setLiveTileIntervalSec(rounded)
        _liveTileIntervalSec.value = rounded
    }

    fun setPanoramaHeaderMode(mode: PanoramaHeaderMode) {
        settingsRepo.setPanoramaHeaderMode(mode)
        _panoramaHeaderMode.value = mode
    }

    fun setPanoramaCustomText(text: String) {
        settingsRepo.setPanoramaCustomText(text)
        _panoramaCustomText.value = text
    }

    fun updateFontSizes(sizes: MetroFontSizes) {
        val clamped = sizes.clamped()
        settingsRepo.setFontSizes(clamped)
        _fontSizes.value = clamped
    }

    fun resetFontSizes() {
        settingsRepo.setFontSizes(MetroFontSizes.Default)
        _fontSizes.value = MetroFontSizes.Default
    }

    fun setDefaultMaxHeight(height: Int) {
        settingsRepo.setDefaultMaxHeight(height)
        _defaultMaxHeight.value = height
    }

    fun setPreferAv1(prefer: Boolean) {
        settingsRepo.setPreferAv1(prefer)
        _preferAv1.value = prefer
    }

    fun setBackgroundAudioEnabled(enabled: Boolean) {
        settingsRepo.setBackgroundAudioEnabled(enabled)
        _backgroundAudioEnabled.value = enabled
    }

    private val _updateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val updateState: StateFlow<AppUpdateState> = _updateState.asStateFlow()

    private val _canInstallPackages = MutableStateFlow(checkCanRequestPackageInstalls())
    val canInstallPackages: StateFlow<Boolean> = _canInstallPackages.asStateFlow()

    private var updateJob: Job? = null

    fun setHapticsEnabled(enabled: Boolean) {
        settingsRepo.setHapticsEnabled(enabled)
        _hapticsEnabled.value = enabled
    }

    fun setAutoHideBottomBar(enabled: Boolean) {
        settingsRepo.setAutoHideBottomBarEnabled(enabled)
        _autoHideBottomBar.value = enabled
    }

    fun setMixedFeedMode(enabled: Boolean) {
        settingsRepo.setMixedFeedMode(enabled)
        _mixedFeedMode.value = enabled
    }

    private fun loadComments(videoId: String) {
        commentsJob?.cancel()
        _comments.value = emptyList()
        _commentsCountText.value = ""
        _hasMoreComments.value = false
        commentsContinuationToken = null
        _isLoadingMoreComments.value = false
        commentsJob = viewModelScope.launch {
            _isLoadingComments.value = true
            val page = runCatching { ytRepo.fetchVideoComments(videoId) }
                .getOrDefault(com.wally.musesicktube.model.VideoCommentsPage())
            _comments.value = page.comments
            _commentsCountText.value = page.totalCountText
            commentsContinuationToken = page.continuationToken
            _hasMoreComments.value = !page.continuationToken.isNullOrBlank()
            _isLoadingComments.value = false
        }
    }

    fun loadMoreComments() {
        val videoId = _activeVideo.value?.id ?: return
        val token = commentsContinuationToken ?: return
        if (_isLoadingMoreComments.value) return
        viewModelScope.launch {
            _isLoadingMoreComments.value = true
            val page = runCatching { ytRepo.fetchVideoComments(videoId, token) }
                .getOrDefault(com.wally.musesicktube.model.VideoCommentsPage())
            val merged = (_comments.value + page.comments).distinctBy { it.id }
            _comments.value = merged
            if (page.totalCountText.isNotBlank()) {
                _commentsCountText.value = page.totalCountText
            }
            commentsContinuationToken = page.continuationToken
            _hasMoreComments.value = !page.continuationToken.isNullOrBlank()
            _isLoadingMoreComments.value = false
        }
    }

    fun unlockSecretThemes() {
        if (!_secretThemesUnlocked.value) {
            settingsRepo.setSecretThemesUnlocked(true)
            _secretThemesUnlocked.value = true
        }
    }

    fun lockSecretThemes() {
        if (_secretThemesUnlocked.value) {
            settingsRepo.setSecretThemesUnlocked(false)
            _secretThemesUnlocked.value = false
        }
        val current = _themeVariant.value
        if (current == MetroThemeVariant.AQUA || current == MetroThemeVariant.KENJI) {
            setThemeVariant(MetroThemeVariant.WIN81_PURPLE)
        }
    }

    private fun checkCanRequestPackageInstalls(): Boolean {
        val app = getApplication<Application>()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            app.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun refreshInstallPermission() {
        _canInstallPackages.value = checkCanRequestPackageInstalls()
    }

    fun checkForUpdates() {
        if (_updateState.value is AppUpdateState.Checking || _updateState.value is AppUpdateState.Downloading) {
            return
        }
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            val app = getApplication<Application>()
            val currentVersion = runCatching {
                app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: "1.42003"
            }.getOrDefault("1.42003")

            _updateState.value = AppUpdateState.Checking
            val result = updateRepo.checkForUpdates(currentVersion)
            result.fold(
                onSuccess = { release ->
                    _updateState.value = if (release != null) {
                        AppUpdateState.UpdateAvailable(release)
                    } else {
                        AppUpdateState.UpToDate(currentVersion)
                    }
                },
                onFailure = { err ->
                    _updateState.value = AppUpdateState.Error(
                        err.message ?: "Failed to check for updates"
                    )
                }
            )
        }
    }

    fun downloadUpdate(release: AppReleaseInfo) {
        if (_updateState.value is AppUpdateState.Downloading) return
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            val app = getApplication<Application>()
            val updatesDir = File(app.cacheDir, "updates")
            _updateState.value = AppUpdateState.Downloading(release, 0L, release.apkSizeBytes)

            val result = updateRepo.downloadApk(release, updatesDir) { downloaded, total ->
                _updateState.value = AppUpdateState.Downloading(release, downloaded, total)
            }

            result.fold(
                onSuccess = { apkFile ->
                    refreshInstallPermission()
                    _updateState.value = AppUpdateState.ReadyToInstall(release, apkFile)
                    if (_canInstallPackages.value) {
                        installReadyUpdate(apkFile)
                    }
                },
                onFailure = { err ->
                    _updateState.value = AppUpdateState.Error(
                        err.message ?: "Failed to download update"
                    )
                }
            )
        }
    }

    fun installReadyUpdate(apkFile: File) {
        val app = getApplication<Application>()
        refreshInstallPermission()
        if (!_canInstallPackages.value) return
        runCatching {
            val uri = FileProvider.getUriForFile(
                app,
                "${app.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(intent)
        }.onFailure { err ->
            _updateState.value = AppUpdateState.Error(
                err.message ?: "Unable to launch package installer"
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        networkCallback?.let { cb ->
            runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
        playerManager.release()
    }
}
