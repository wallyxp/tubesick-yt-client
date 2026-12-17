package com.wally.musesicktube.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.wally.musesicktube.repository.TubeNetworkClient
import java.io.IOException

/**
 * Chunk sizing profile for HTTP Range chunked streaming against YouTube CDNs.
 * Keeping each HTTP GET bounded prevents googlevideo per-connection throttling
 * and lets container headers + initial frames arrive in the first small chunk.
 */
data class ChunkProfile(
    val initialBytes: Long,
    val rampBytes: Long,
    val steadyBytes: Long
) {
    fun sizeForChunk(chunkIndex: Int): Long = when (chunkIndex) {
        0 -> initialBytes
        1 -> rampBytes
        else -> steadyBytes
    }

    companion object {
        val VIDEO = ChunkProfile(
            initialBytes = 512L * 1024L,       // 512 KB fast startup & seek probe
            rampBytes = 1024L * 1024L,         // 1 MB second chunk
            steadyBytes = 2L * 1024L * 1024L   // 2 MB steady 4K chunks
        )
        val AUDIO = ChunkProfile(
            initialBytes = 256L * 1024L,       // 256 KB (~12-16s AAC/Opus)
            rampBytes = 512L * 1024L,
            steadyBytes = 512L * 1024L
        )
    }
}

/**
 * A Media3 [DataSource] that splits open-ended or large [DataSpec] reads into bounded
 * sequential HTTP `Range: bytes=start-end` chunks using an underlying [DefaultHttpDataSource].
 */
@UnstableApi
class ChunkedYouTubeDataSource(
    private val upstreamFactory: HttpDataSource.Factory,
    private val profile: ChunkProfile = ChunkProfile.VIDEO
) : BaseDataSource(/* isNetwork = */ true) {

    class Factory(
        userAgent: String,
        private val profile: ChunkProfile = ChunkProfile.VIDEO
    ) : DataSource.Factory {
        private val httpFactory: HttpDataSource.Factory = OkHttpDataSource.Factory(TubeNetworkClient.okHttpClient)
            .setUserAgent(userAgent)

        override fun createDataSource(): DataSource = ChunkedYouTubeDataSource(httpFactory, profile)
    }

    private var upstream: HttpDataSource? = null
    private var activeDataSpec: DataSpec? = null
    private var activeUri: Uri? = null

    private var chunkingActive: Boolean = false
    private var serverIgnoredRange: Boolean = false
    private var opened: Boolean = false

    private var currentPosition: Long = 0L
    private var remainingRequested: Long = C.LENGTH_UNSET.toLong()
    private var knownTotalSize: Long = C.LENGTH_UNSET.toLong()
    private var chunkBytesRemaining: Long = 0L
    private var bytesReadInChunk: Long = 0L
    private var chunkIndex: Int = 0

    override fun open(dataSpec: DataSpec): Long {
        activeDataSpec = dataSpec
        activeUri = dataSpec.uri
        currentPosition = dataSpec.position
        remainingRequested = dataSpec.length
        knownTotalSize = parseClenFromUri(dataSpec.uri)
        chunkIndex = 0
        chunkBytesRemaining = 0L
        bytesReadInChunk = 0L
        serverIgnoredRange = false

        transferInitializing(dataSpec)

        val path = dataSpec.uri.path.orEmpty()
        val isManifest = path.contains(".m3u8", ignoreCase = true) || path.contains(".mpd", ignoreCase = true)
        val smallBoundedRequest = dataSpec.length != C.LENGTH_UNSET.toLong() && dataSpec.length <= profile.initialBytes

        if (isManifest || smallBoundedRequest) {
            chunkingActive = false
            val u = upstreamFactory.createDataSource()
            upstream = u
            val len = u.open(dataSpec)
            opened = true
            transferStarted(dataSpec)
            return len
        }

        chunkingActive = true

        if (knownTotalSize != C.LENGTH_UNSET.toLong() && currentPosition >= knownTotalSize) {
            opened = true
            transferStarted(dataSpec)
            return 0L
        }

        val firstChunkLen = computeNextChunkLength()
        if (firstChunkLen <= 0L) {
            opened = true
            transferStarted(dataSpec)
            return 0L
        }

        openChunkAtCurrentPosition(firstChunkLen)
        opened = true
        transferStarted(dataSpec)

        return when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
            knownTotalSize != C.LENGTH_UNSET.toLong() -> (knownTotalSize - dataSpec.position).coerceAtLeast(0L)
            else -> C.LENGTH_UNSET.toLong()
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0

        if (!chunkingActive || serverIgnoredRange) {
            val u = upstream ?: return C.RESULT_END_OF_INPUT
            val read = u.read(buffer, offset, length)
            if (read > 0) {
                currentPosition += read
                bytesTransferred(read)
            }
            return read
        }

        while (true) {
            if (remainingRequested == 0L) return C.RESULT_END_OF_INPUT
            if (knownTotalSize != C.LENGTH_UNSET.toLong() && currentPosition >= knownTotalSize) {
                return C.RESULT_END_OF_INPUT
            }

            if (chunkBytesRemaining == 0L) {
                closeUpstreamQuietly()
                val nextLen = computeNextChunkLength()
                if (nextLen <= 0L) return C.RESULT_END_OF_INPUT
                try {
                    openChunkAtCurrentPosition(nextLen)
                } catch (e: HttpDataSource.InvalidResponseCodeException) {
                    if (e.responseCode == 416) {
                        closeUpstreamQuietly()
                        return C.RESULT_END_OF_INPUT
                    }
                    throw e
                }
            }

            val u = upstream ?: return C.RESULT_END_OF_INPUT
            val maxToRead = if (chunkBytesRemaining == C.LENGTH_UNSET.toLong()) {
                length
            } else {
                minOf(length.toLong(), chunkBytesRemaining).toInt()
            }.coerceAtLeast(1)

            val read = u.read(buffer, offset, maxToRead)
            if (read == C.RESULT_END_OF_INPUT) {
                closeUpstreamQuietly()
                if (bytesReadInChunk == 0L) {
                    return C.RESULT_END_OF_INPUT
                }
                chunkBytesRemaining = 0L
                continue
            }

            if (read > 0) {
                currentPosition += read
                bytesReadInChunk += read
                if (chunkBytesRemaining != C.LENGTH_UNSET.toLong()) {
                    chunkBytesRemaining = (chunkBytesRemaining - read).coerceAtLeast(0L)
                }
                if (remainingRequested != C.LENGTH_UNSET.toLong()) {
                    remainingRequested = (remainingRequested - read).coerceAtLeast(0L)
                }
                bytesTransferred(read)
            }
            return read
        }
    }

    private fun computeNextChunkLength(): Long {
        var cap = profile.sizeForChunk(chunkIndex)
        if (remainingRequested != C.LENGTH_UNSET.toLong()) {
            cap = minOf(cap, remainingRequested)
        }
        if (knownTotalSize != C.LENGTH_UNSET.toLong()) {
            val left = (knownTotalSize - currentPosition).coerceAtLeast(0L)
            if (left <= 0L) return 0L
            cap = minOf(cap, left)
        }
        return cap
    }

    @Throws(IOException::class)
    private fun openChunkAtCurrentPosition(chunkLen: Long) {
        val base = activeDataSpec ?: throw IOException("Missing DataSpec")
        val chunkSpec = base.buildUpon()
            .setPosition(currentPosition)
            .setLength(chunkLen)
            .build()

        val u = upstreamFactory.createDataSource()
        upstream = u
        bytesReadInChunk = 0L

        val openedLen = u.open(chunkSpec)
        val headers = u.responseHeaders
        val contentRangeHeader = headers.entries
            .firstOrNull { it.key.equals("Content-Range", ignoreCase = true) }
            ?.value
            ?.firstOrNull()
        val parsedTotal = parseContentRangeTotal(contentRangeHeader)
        if (parsedTotal > 0L) {
            knownTotalSize = parsedTotal
        }

        if (u.responseCode == 200) {
            serverIgnoredRange = true
            chunkBytesRemaining = openedLen
        } else {
            serverIgnoredRange = false
            chunkBytesRemaining = if (openedLen != C.LENGTH_UNSET.toLong()) openedLen else chunkLen
        }
        chunkIndex++
    }

    private fun closeUpstreamQuietly() {
        val u = upstream
        upstream = null
        if (u != null) {
            runCatching { u.close() }
        }
    }

    override fun getUri(): Uri? = upstream?.uri ?: activeUri

    override fun close() {
        closeUpstreamQuietly()
        activeDataSpec = null
        activeUri = null
        if (opened) {
            opened = false
            transferEnded()
        }
    }

    companion object {
        fun parseContentRangeTotal(header: String?): Long {
            if (header.isNullOrBlank()) return C.LENGTH_UNSET.toLong()
            val slashIdx = header.lastIndexOf('/')
            if (slashIdx < 0 || slashIdx + 1 >= header.length) return C.LENGTH_UNSET.toLong()
            val totalStr = header.substring(slashIdx + 1).trim()
            if (totalStr == "*") return C.LENGTH_UNSET.toLong()
            return totalStr.toLongOrNull()?.takeIf { it > 0L } ?: C.LENGTH_UNSET.toLong()
        }

        fun parseClenFromUri(uri: Uri): Long {
            val raw = runCatching { uri.getQueryParameter("clen") }.getOrNull() ?: return C.LENGTH_UNSET.toLong()
            return raw.toLongOrNull()?.takeIf { it > 0L } ?: C.LENGTH_UNSET.toLong()
        }
    }
}
