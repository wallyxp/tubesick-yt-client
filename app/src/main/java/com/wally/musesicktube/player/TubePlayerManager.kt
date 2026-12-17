package com.wally.musesicktube.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import com.wally.musesicktube.model.AudioTrackOption
import com.wally.musesicktube.model.CaptionTrackOption
import com.wally.musesicktube.model.VideoQualityOption
import com.wally.musesicktube.model.VideoStreamDetails
import com.wally.musesicktube.repository.TubeNetworkClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

data class TubePlayerState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val activeQuality: VideoQualityOption? = null,
    val activeAudioTrack: AudioTrackOption? = null,
    val activeCaptionTrack: CaptionTrackOption? = null,
    val subtitlesEnabled: Boolean = false,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val error: String? = null
)

@OptIn(UnstableApi::class)
class TubePlayerManager(
    context: Context,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext

    // Buffer 12-25s ahead in small HTTP chunks instead of pre-buffering 50s+; start playback around 600ms.
    private val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            12_000, // minBufferMs
            25_000, // maxBufferMs
            600,    // bufferForPlaybackMs (fast first frame)
            1_500   // bufferForPlaybackAfterRebufferMs
        )
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(appContext)
        .setLoadControl(loadControl)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private val _state = MutableStateFlow(TubePlayerState())
    val state: StateFlow<TubePlayerState> = _state.asStateFlow()

    private val _activeSubtitleText = MutableStateFlow<String?>(null)
    val activeSubtitleText: StateFlow<String?> = _activeSubtitleText.asStateFlow()

    private var positionJob: Job? = null
    private var subtitleJob: Job? = null
    private var subtitleTickerJob: Job? = null
    private var subtitleCues: List<SubtitleCue> = emptyList()
    private val subtitleCache = mutableMapOf<String, List<SubtitleCue>>()
    private var currentDetails: VideoStreamDetails? = null
    private var muxedFallbackAttempted: Boolean = false
    private var hlsFallbackAttempted: Boolean = false
    private var onPlaybackEndedListener: (() -> Unit)? = null

    fun setOnPlaybackEndedListener(listener: (() -> Unit)?) {
        onPlaybackEndedListener = listener
    }

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.value = _state.value.copy(isPlaying = isPlaying)
                if (isPlaying) startPositionTicker() else stopPositionTicker()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val buffering = playbackState == Player.STATE_BUFFERING
                _state.value = _state.value.copy(
                    isBuffering = buffering,
                    durationMs = exoPlayer.duration.coerceAtLeast(0L),
                    bufferedPositionMs = exoPlayer.bufferedPosition.coerceAtLeast(0L)
                )
                if (playbackState == Player.STATE_ENDED) {
                    onPlaybackEndedListener?.invoke()
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                _state.value = _state.value.copy(
                    videoWidth = videoSize.width,
                    videoHeight = videoSize.height
                )
            }

            override fun onPlayerError(error: PlaybackException) {
                // Fallback chain (each step tried at most once, so playback errors always
                // terminate in a visible error instead of retrying forever):
                // next lower adaptive quality -> muxed progressive stream -> HLS -> error.
                val details = currentDetails
                val currentQ = _state.value.activeQuality
                val resumeMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                val resumePlay = exoPlayer.playWhenReady
                if (details != null && currentQ != null) {
                    val isMuxedFallback = details.fallbackQualities.any { it.videoUrl == currentQ.videoUrl }
                    if (!isMuxedFallback) {
                        val idx = details.qualities.indexOfFirst { it.itag == currentQ.itag }
                        val nextLower = if (idx >= 0) details.qualities.getOrNull(idx + 1) else null
                        if (nextLower != null && nextLower.videoUrl != currentQ.videoUrl) {
                            playQuality(nextLower, resumeMs, resumePlay, fromFallback = true)
                            return
                        }
                    }
                    if (!muxedFallbackAttempted) {
                        val muxed = details.fallbackQualities.firstOrNull { it.videoUrl != currentQ.videoUrl }
                        if (muxed != null) {
                            muxedFallbackAttempted = true
                            playQuality(muxed, resumeMs, resumePlay, fromFallback = true)
                            return
                        }
                    }
                    if (!hlsFallbackAttempted && !details.hlsManifestUrl.isNullOrBlank()) {
                        hlsFallbackAttempted = true
                        playHlsFallback(details.hlsManifestUrl, currentQ.userAgent, resumeMs)
                        return
                    }
                }
                _state.value = _state.value.copy(
                    isBuffering = false,
                    error = error.localizedMessage ?: "Playback error"
                )
            }
        })
    }

    fun playVideoDetails(details: VideoStreamDetails, preferredMaxHeight: Int = 2160) {
        currentDetails = details
        muxedFallbackAttempted = false
        hlsFallbackAttempted = false
        resetSubtitleState()
        val defaultAudio = details.audioTracks.firstOrNull { it.isDefault } ?: details.audioTracks.firstOrNull()
        val preferredCaption = details.captionTracks.firstOrNull { it.languageCode.startsWith("en") && !it.isAutoGenerated }
            ?: details.captionTracks.firstOrNull { it.languageCode.startsWith("en") }
            ?: details.captionTracks.firstOrNull()
        _state.value = _state.value.copy(
            activeAudioTrack = defaultAudio,
            activeCaptionTrack = preferredCaption,
            subtitlesEnabled = false
        )
        // Subtitles are rendered by our own overlay (Media3 1.4.1 legacy text decoding is disabled).
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        val chosen = details.qualities.firstOrNull { it.height <= preferredMaxHeight }
            ?: details.qualities.lastOrNull()
        if (chosen != null) {
            playQuality(chosen, resumePositionMs = 0L, autoPlay = true)
            TubePlaybackService.startOrUpdate(
                context = appContext,
                player = exoPlayer,
                title = details.video.title,
                channel = details.video.channelName,
                thumbUrl = details.video.thumbnailUrl
            )
        } else if (!details.hlsManifestUrl.isNullOrBlank()) {
            hlsFallbackAttempted = true
            playHlsFallback(details.hlsManifestUrl, com.wally.musesicktube.repository.YouTubeVideoRepository.VISIONOS_UA, 0L)
            TubePlaybackService.startOrUpdate(
                context = appContext,
                player = exoPlayer,
                title = details.video.title,
                channel = details.video.channelName,
                thumbUrl = details.video.thumbnailUrl
            )
        } else {
            _state.value = _state.value.copy(error = "No playable 4K/HD stream found")
        }
    }

    fun playQuality(quality: VideoQualityOption, resumePositionMs: Long = exoPlayer.currentPosition.coerceAtLeast(0L), autoPlay: Boolean = true, fromFallback: Boolean = false) {
        if (!fromFallback) {
            muxedFallbackAttempted = false
            hlsFallbackAttempted = false
        }
        _state.value = _state.value.copy(
            activeQuality = quality,
            isBuffering = true,
            error = null
        )

        val videoDsFactory = ChunkedYouTubeDataSource.Factory(
            userAgent = quality.userAgent,
            profile = ChunkProfile.VIDEO
        )
        val audioDsFactory = ChunkedYouTubeDataSource.Factory(
            userAgent = quality.userAgent,
            profile = ChunkProfile.AUDIO
        )

        val videoSource = ProgressiveMediaSource.Factory(videoDsFactory)
            .createMediaSource(MediaItem.fromUri(Uri.parse(quality.videoUrl)))

        val effectiveAudioUrl = _state.value.activeAudioTrack?.url ?: quality.audioUrl
        val baseMediaSource: MediaSource = if (!quality.isMuxed && !effectiveAudioUrl.isNullOrBlank()) {
            val audioSource = ProgressiveMediaSource.Factory(audioDsFactory)
                .createMediaSource(MediaItem.fromUri(Uri.parse(effectiveAudioUrl)))
            MergingMediaSource(true, true, videoSource, audioSource)
        } else {
            videoSource
        }

        val activeCap = _state.value.activeCaptionTrack
        val mediaSource: MediaSource = if (_state.value.subtitlesEnabled && activeCap != null) {
            val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(activeCap.url))
                .setMimeType(MimeTypes.TEXT_VTT)
                .setLanguage(activeCap.languageCode)
                .setLabel(activeCap.label)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            val subDsFactory = OkHttpDataSource.Factory(TubeNetworkClient.okHttpClient).setUserAgent(quality.userAgent)
            val subSource = SingleSampleMediaSource.Factory(subDsFactory)
                .createMediaSource(subConfig, C.TIME_UNSET)
            MergingMediaSource(baseMediaSource, subSource)
        } else {
            baseMediaSource
        }

        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !_state.value.subtitlesEnabled)
            .build()

        exoPlayer.setMediaSource(mediaSource)
        exoPlayer.prepare()
        if (resumePositionMs > 500L) {
            exoPlayer.seekTo(resumePositionMs)
        }
        exoPlayer.playWhenReady = autoPlay
    }

    private fun playHlsFallback(hlsUrl: String, userAgent: String, resumeMs: Long) {
        val dsFactory = ChunkedYouTubeDataSource.Factory(
            userAgent = userAgent,
            profile = ChunkProfile.VIDEO
        )
        val source = HlsMediaSource.Factory(dsFactory).createMediaSource(MediaItem.fromUri(Uri.parse(hlsUrl)))
        exoPlayer.setMediaSource(source)
        exoPlayer.prepare()
        if (resumeMs > 500L) exoPlayer.seekTo(resumeMs)
        exoPlayer.playWhenReady = true
    }

    fun toggleSubtitles() {
        if (_state.value.subtitlesEnabled) {
            selectCaptionTrack(null)
            return
        }
        val details = currentDetails ?: return
        if (details.captionTracks.isEmpty()) return
        val track = _state.value.activeCaptionTrack
            ?: details.captionTracks.firstOrNull { it.languageCode.startsWith("en") && !it.isAutoGenerated }
            ?: details.captionTracks.firstOrNull { it.languageCode.startsWith("en") }
            ?: details.captionTracks.firstOrNull()
            ?: return
        selectCaptionTrack(track)
    }

    fun selectCaptionTrack(track: CaptionTrackOption?) {
        if (track == null) {
            subtitleJob?.cancel()
            subtitleJob = null
            stopSubtitleTicker()
            subtitleCues = emptyList()
            _activeSubtitleText.value = null
            _state.value = _state.value.copy(subtitlesEnabled = false)
            return
        }

        val selectedUrl = track.url
        _state.value = _state.value.copy(
            subtitlesEnabled = true,
            activeCaptionTrack = track
        )

        val cached = subtitleCache[selectedUrl]
        if (cached != null) {
            subtitleJob?.cancel()
            subtitleJob = null
            subtitleCues = cached
            updateActiveSubtitleCue(exoPlayer.currentPosition.coerceAtLeast(0L))
            if (cached.isNotEmpty()) startSubtitleTicker() else stopSubtitleTicker()
            return
        }

        subtitleJob?.cancel()
        stopSubtitleTicker()
        subtitleCues = emptyList()
        _activeSubtitleText.value = null
        subtitleJob = scope.launch {
            val raw = runCatching { fetchSubtitleFile(selectedUrl) }.getOrNull() ?: return@launch
            val cues = runCatching { SubtitleParser.parse(raw) }.getOrDefault(emptyList())
            if (cues.isNotEmpty()) subtitleCache[selectedUrl] = cues
            if (_state.value.subtitlesEnabled && _state.value.activeCaptionTrack?.url == selectedUrl) {
                subtitleCues = cues
                updateActiveSubtitleCue(exoPlayer.currentPosition.coerceAtLeast(0L))
                if (cues.isNotEmpty()) startSubtitleTicker() else stopSubtitleTicker()
            }
        }
    }

    private fun resetSubtitleState() {
        subtitleJob?.cancel()
        subtitleJob = null
        stopSubtitleTicker()
        subtitleCues = emptyList()
        _activeSubtitleText.value = null
    }

    private fun startSubtitleTicker() {
        subtitleTickerJob?.cancel()
        subtitleTickerJob = scope.launch(Dispatchers.Main) {
            while (true) {
                updateActiveSubtitleCue(exoPlayer.currentPosition.coerceAtLeast(0L))
                delay(80L)
            }
        }
    }

    private fun stopSubtitleTicker() {
        subtitleTickerJob?.cancel()
        subtitleTickerJob = null
    }

    private fun updateActiveSubtitleCue(positionMs: Long) {
        val text = SubtitleParser.activeTextAt(subtitleCues, positionMs)
        if (_activeSubtitleText.value != text) {
            _activeSubtitleText.value = text
        }
    }

    private suspend fun fetchSubtitleFile(url: String): String = withContext(Dispatchers.IO) {
        val userAgent = _state.value.activeQuality?.userAgent
            ?: com.wally.musesicktube.repository.YouTubeVideoRepository.VISIONOS_UA
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Referer", "https://www.youtube.com/")
            setRequestProperty("Accept", "text/vtt,*/*")
        }
        try {
            if (conn.responseCode !in 200..299) {
                throw IOException("Subtitle request failed with HTTP ${conn.responseCode}")
            }
            val stream = if (conn.contentEncoding?.contains("gzip", ignoreCase = true) == true) {
                GZIPInputStream(conn.inputStream)
            } else {
                conn.inputStream
            }
            stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    fun selectAudioTrack(track: AudioTrackOption) {
        if (_state.value.activeAudioTrack?.id == track.id) return
        _state.value = _state.value.copy(activeAudioTrack = track)
        val curQ = _state.value.activeQuality ?: return
        playQuality(curQ, exoPlayer.currentPosition.coerceAtLeast(0L), exoPlayer.playWhenReady)
    }

    fun pause() {
        exoPlayer.pause()
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, exoPlayer.duration.coerceAtLeast(0L))
        exoPlayer.seekTo(clamped)
        _state.value = _state.value.copy(currentPositionMs = clamped)
        updateActiveSubtitleCue(clamped)
    }

    fun seekBy(deltaMs: Long) {
        seekTo(exoPlayer.currentPosition + deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 2.0f)
        exoPlayer.setPlaybackSpeed(clamped)
        _state.value = _state.value.copy(playbackSpeed = clamped)
    }

    fun stop() {
        resetSubtitleState()
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        stopPositionTicker()
        TubePlaybackService.stop(appContext)
        _state.value = TubePlayerState()
    }

    private fun startPositionTicker() {
        positionJob?.cancel()
        positionJob = scope.launch(Dispatchers.Main) {
            while (true) {
                _state.value = _state.value.copy(
                    currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                    bufferedPositionMs = exoPlayer.bufferedPosition.coerceAtLeast(0L),
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                )
                delay(300L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionJob?.cancel()
        positionJob = null
    }

    fun release() {
        resetSubtitleState()
        stopPositionTicker()
        TubePlaybackService.stop(appContext)
        exoPlayer.release()
    }
}
