package com.wally.musesicktube.repository

import android.util.Log
import com.wally.musesicktube.model.AudioTrackOption
import com.wally.musesicktube.model.CaptionTrackOption
import com.wally.musesicktube.model.ChannelPageData
import com.wally.musesicktube.model.ChannelPlaylistsPage
import com.wally.musesicktube.model.ChannelSearchItem
import com.wally.musesicktube.model.ChannelVideosPage
import com.wally.musesicktube.model.CreatorPreset
import com.wally.musesicktube.model.RelatedCreatorSuggestion
import com.wally.musesicktube.model.SearchCategory
import com.wally.musesicktube.model.SearchPageResult
import com.wally.musesicktube.model.SubscribedChannel
import com.wally.musesicktube.model.TubesickCatalog
import com.wally.musesicktube.model.VideoComment
import com.wally.musesicktube.model.VideoCommentsPage
import com.wally.musesicktube.model.VideoItem
import com.wally.musesicktube.model.VideoPlaylist
import com.wally.musesicktube.model.VideoQualityOption
import com.wally.musesicktube.model.VideoStreamDetails
import com.wally.musesicktube.model.YtAccountInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

data class HomeFeeds(
    val fromChosenCreators: List<VideoItem> = emptyList(),
    val relatedCreators: List<RelatedCreatorSuggestion> = emptyList(),
    val fromRelatedCreators: List<VideoItem> = emptyList(),
    val relatedContinuationTokens: List<String> = emptyList(),
    val genreHighlights: List<Pair<String, List<VideoItem>>> = emptyList(),
    val genreContinuations: Map<String, String> = emptyMap()
)

class YouTubeVideoRepository {

    companion object {
        const val VISIONOS_UA =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Safari/605.1.15"
        const val IOS_UA =
            "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X; en_US)"
        const val ANDROID_UA =
            "com.google.android.youtube/20.10.38 (Linux; U; Android 11) gzip"
        const val WEB_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        const val ANDROID_VR_UA =
            "com.google.android.youtube/1.65.10 (Linux; U; Android 12L; en_US; Quest 3) gzip"
        const val TV_UA =
            "Mozilla/5.0 (SMART-TV; Linux; Tizen 6.5) AppleWebkit/605.1.15 (KHTML, like Gecko) Version/6.5 TV Safari/605.1.15"
    }

    @Volatile
    var cookie: String? = null

    @Volatile
    private var searchPostBlockedUntilMs: Long = 0L

    fun resetRateLimitHints() {
        searchPostBlockedUntilMs = 0L
    }

    private val streamCache = mutableMapOf<String, VideoStreamDetails>()

    fun extractVideoIdFromInput(input: String): String? {
        val s = input.trim()
        if (Regex("^[a-zA-Z0-9_-]{11}$").matches(s)) return s
        val patterns = listOf(
            Regex("""(?:youtu\.be/|youtube\.com/(?:watch\?(?:.*&)?v=|shorts/|embed/|live/))([a-zA-Z0-9_-]{11})""")
        )
        for (p in patterns) {
            val m = p.find(s)
            if (m != null) return m.groupValues[1]
        }
        return null
    }

    suspend fun loadPersonalizedForYouFeed(
        favoriteCreators: List<String>,
        favoriteGenres: List<String>,
        subscribedChannels: List<SubscribedChannel> = emptyList(),
        seenVideoIds: Set<String> = emptySet(),
        previousGenreContinuations: Map<String, String> = emptyMap(),
        refreshSeed: Int = 0
    ): HomeFeeds = coroutineScope {
        val allCreatorSeeds = (favoriteCreators + subscribedChannels.map { it.name })
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }

        val creatorSeeds = if (allCreatorSeeds.size > 5 && refreshSeed > 0) {
            val offset = (refreshSeed * 3) % allCreatorSeeds.size
            (allCreatorSeeds.drop(offset) + allCreatorSeeds.take(offset)).take(5)
        } else {
            allCreatorSeeds.take(5)
        }

        val genreSeeds = favoriteGenres
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .ifEmpty { listOf("4k hdr nature", "tech & reviews", "science & physics", "music & live", "space & cosmos") }
            .take(5)

        val creatorModifiers = listOf("", "latest", "new videos", "best videos")
        val creatorMod = creatorModifiers[refreshSeed.coerceAtLeast(0) % creatorModifiers.size]

        val subChannelIdByName = subscribedChannels
            .filter { it.channelId.startsWith("UC") }
            .associate { it.name.trim().lowercase() to it.channelId.trim() }

        // Limit burst concurrency so YouTube doesn't throttle cold starts
        val requestGate = Semaphore(3)

        // Fetch chosen creators with bounded concurrency (rotating modifier on refresh for fresh videos)
        val creatorJobs = creatorSeeds.map { creator ->
            async {
                requestGate.withPermit {
                    val query = if (creatorMod.isBlank()) creator else "$creator $creatorMod"
                    val page = try {
                        val primary = searchContent(query, SearchCategory.VIDEOS)
                        if (primary.videos.isEmpty() && creatorMod.isNotBlank()) {
                            searchContent(creator, SearchCategory.VIDEOS)
                        } else {
                            primary
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        Log.w("TubeRepo", "creator search failed for '$creator': ${e.message}")
                        SearchPageResult()
                    }
                    val finalPage = if (page.videos.isEmpty()) {
                        val cid = subChannelIdByName[creator.lowercase()]
                        val rssVideos = if (!cid.isNullOrBlank()) fetchChannelRssVideos(cid, creator) else emptyList()
                        if (rssVideos.isNotEmpty()) SearchPageResult(videos = rssVideos) else page
                    } else {
                        page
                    }
                    creator to finalPage
                }
            }
        }

        // Fetch genre queries with bounded concurrency (using continuation token or rotated query on refresh)
        val genreJobs = genreSeeds.map { genre ->
            async {
                requestGate.withPermit {
                    val prevToken = if (refreshSeed > 0) previousGenreContinuations[genre] else null
                    val genreQueries = listOf(
                        "$genre recent videos 4k",
                        "$genre latest videos",
                        "$genre best videos",
                        "$genre new uploads"
                    )
                    val fallbackQuery = genreQueries[refreshSeed.coerceAtLeast(0) % genreQueries.size]
                    val page = try {
                        val fromContinuation = if (!prevToken.isNullOrBlank()) {
                            searchContent("", SearchCategory.VIDEOS, continuationToken = prevToken)
                        } else {
                            null
                        }
                        if (fromContinuation != null && fromContinuation.videos.isNotEmpty()) {
                            fromContinuation
                        } else {
                            searchContent(fallbackQuery, SearchCategory.VIDEOS)
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        Log.w("TubeRepo", "genre search failed for '$genre': ${e.message}")
                        SearchPageResult()
                    }
                    genre to page
                }
            }
        }

        val creatorResults = creatorJobs.awaitAll()
        val genreResults = genreJobs.awaitAll()

        val chosenSet = creatorSeeds.map { it.lowercase() }.toSet()

        val fromChosen = mutableListOf<VideoItem>()
        val discoveredCreators = LinkedHashMap<String, RelatedCreatorSuggestion>()
        val fromRelated = mutableListOf<VideoItem>()
        val relatedTokens = mutableListOf<String>()
        val genreContinuations = mutableMapOf<String, String>()

        creatorResults.forEach { (seedCreator, page) ->
            val videos = page.videos
            page.continuationToken?.let { relatedTokens.add(it) }
            val matching = videos.filter {
                it.channelName.contains(seedCreator, ignoreCase = true) ||
                    seedCreator.contains(it.channelName, ignoreCase = true)
            }
            val nonMatching = videos.filterNot { v ->
                chosenSet.any { ch -> v.channelName.contains(ch, ignoreCase = true) }
            }
            fromChosen.addAll((if (matching.isNotEmpty()) matching else videos).take(4))
            nonMatching.forEach { relVid ->
                val cname = relVid.channelName.trim()
                if (cname.isNotBlank() && !cname.equals("YouTube", ignoreCase = true)) {
                    val key = cname.lowercase()
                    if (key !in chosenSet && !discoveredCreators.containsKey(key)) {
                        discoveredCreators[key] = RelatedCreatorSuggestion(
                            name = cname,
                            reason = "similar to ${seedCreator.lowercase()}",
                            thumbnailUrl = relVid.thumbnailUrl
                        )
                    }
                    fromRelated.add(relVid)
                }
            }
        }

        // Also harvest related creators & suggested videos from the user's 5 chosen genres
        genreResults.forEach { (genre, page) ->
            val videos = page.videos
            page.continuationToken?.let {
                genreContinuations[genre] = it
                relatedTokens.add(it)
            }
            videos.forEach { vid ->
                val cname = vid.channelName.trim()
                if (cname.isNotBlank() && !cname.equals("YouTube", ignoreCase = true)) {
                    val key = cname.lowercase()
                    if (key !in chosenSet && !discoveredCreators.containsKey(key)) {
                        discoveredCreators[key] = RelatedCreatorSuggestion(
                            name = cname,
                            reason = genre.lowercase(),
                            thumbnailUrl = vid.thumbnailUrl
                        )
                    }
                    if (key !in chosenSet) {
                        fromRelated.add(vid)
                    }
                }
            }
        }

        val hasAnyVideos = fromChosen.isNotEmpty() ||
            fromRelated.isNotEmpty() ||
            genreResults.any { it.second.videos.isNotEmpty() }

        if (!hasAnyVideos) {
            return@coroutineScope HomeFeeds()
        }

        // Supplement related creators from TubesickCatalog matching chosen genres if thin
        if (discoveredCreators.size < 6) {
            TubesickCatalog.CREATORS
                .filter { preset ->
                    preset.name.lowercase() !in chosenSet &&
                        genreSeeds.any { g -> preset.genre.contains(g.take(4), ignoreCase = true) }
                }
                .take(8)
                .forEach { preset ->
                    val key = preset.name.lowercase()
                    if (!discoveredCreators.containsKey(key)) {
                        discoveredCreators[key] = RelatedCreatorSuggestion(
                            name = preset.name,
                            reason = preset.genre,
                            thumbnailUrl = ""
                        )
                    }
                }
        }

        fun pickFresh(list: List<VideoItem>, limit: Int): List<VideoItem> {
            val deduped = list.distinctBy { it.id }
            if (seenVideoIds.isEmpty() && refreshSeed == 0) return deduped.take(limit)
            val unseen = deduped.filter { it.id !in seenVideoIds }
            val seen = deduped.filter { it.id in seenVideoIds }
            val ordered = if (refreshSeed > 0) unseen.shuffled() + seen.shuffled() else unseen + seen
            return ordered.take(limit)
        }

        val result = HomeFeeds(
            fromChosenCreators = pickFresh(fromChosen, 18),
            relatedCreators = discoveredCreators.values.toList().let { if (refreshSeed > 0) it.shuffled() else it }.take(14),
            fromRelatedCreators = pickFresh(fromRelated, 20),
            relatedContinuationTokens = relatedTokens.distinct(),
            genreHighlights = genreResults
                .filter { it.second.videos.isNotEmpty() }
                .map { (genre, page) -> genre to pickFresh(page.videos, 14) },
            genreContinuations = genreContinuations
        )
        Log.i(
            "TubeRepo",
            "feed built: chosen=${result.fromChosenCreators.size}, related=${result.fromRelatedCreators.size}, genres=${result.genreHighlights.size}, seed=$refreshSeed"
        )
        result
    }

    suspend fun searchChannels(query: String): List<CreatorPreset> {
        return searchContent(query, SearchCategory.CHANNELS)
            .channels
            .map {
                CreatorPreset(
                    name = it.name,
                    genre = it.subscriberText.ifBlank { "youtube creator" },
                    thumbnailUrl = it.thumbnailUrl
                )
            }
            .take(12)
    }

    suspend fun searchVideos(query: String): List<VideoItem> {
        return searchContent(query, SearchCategory.VIDEOS).videos
    }

    suspend fun searchContent(
        query: String,
        category: SearchCategory,
        continuationToken: String? = null
    ): SearchPageResult = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty() && continuationToken.isNullOrBlank()) return@withContext SearchPageResult()

        val now = System.currentTimeMillis()
        val canUsePost = now >= searchPostBlockedUntilMs

        var root: JSONObject? = null
        if (canUsePost) {
            val payload = JSONObject().apply {
                put("context", createWebContext())
                if (!continuationToken.isNullOrBlank()) {
                    put("continuation", continuationToken)
                } else {
                    put("query", clean)
                    when (category) {
                        SearchCategory.ALL -> Unit
                        SearchCategory.VIDEOS -> put("params", "EgIQAQ%3D%3D")
                        SearchCategory.CHANNELS -> put("params", "EgIQAg%3D%3D")
                    }
                }
            }

            val raw = postJson(
                urlStr = "https://www.youtube.com/youtubei/v1/search?prettyPrint=false",
                payload = payload,
                userAgent = WEB_UA,
                extraHeaders = mapOf("Origin" to "https://www.youtube.com"),
                onForbidden = {
                    // Only pause POST briefly after ALL fallback transports returned 403
                    searchPostBlockedUntilMs = System.currentTimeMillis() + 60_000L
                }
            )
            if (raw != null) {
                root = runCatching { JSONObject(raw) }.getOrNull()
            }
        }

        // Reliable fallback: YouTube HTML search (GET /results?search_query=...) embeds the
        // exact same ytInitialData JSON and works even when POST /youtubei/v1/search returns 403.
        if (root == null && clean.isNotBlank()) {
            root = fetchHtmlSearchJson(clean, category)
        }

        val resolvedRoot = root ?: return@withContext SearchPageResult()
        val videos = mutableListOf<VideoItem>()
        val channels = mutableListOf<ChannelSearchItem>()
        var nextToken: String? = null

        fun normalizeUrl(rawUrl: String?): String {
            if (rawUrl.isNullOrBlank()) return ""
            return if (rawUrl.startsWith("//")) "https:$rawUrl" else rawUrl
        }

        fun walk(node: Any?) {
            when (node) {
                is JSONObject -> {
                    when {
                        node.has("videoRenderer") -> {
                            parseVideoRenderer(node.getJSONObject("videoRenderer"))?.let(videos::add)
                        }
                        node.has("videoWithContextRenderer") -> {
                            parseVideoRenderer(node.getJSONObject("videoWithContextRenderer"))?.let(videos::add)
                        }
                        node.has("channelRenderer") -> {
                            val cr = node.getJSONObject("channelRenderer")
                            val name = readTextRuns(cr.optJSONObject("title")).trim()
                            val cid = cr.optString("channelId")
                            val subs = readTextRuns(cr.optJSONObject("subscriberCountText")).trim()
                            val vidCount = readTextRuns(cr.optJSONObject("videoCountText")).trim()
                            val thumbs = cr.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                            val thumb = if (thumbs != null && thumbs.length() > 0) {
                                normalizeAvatarUrl(thumbs.getJSONObject(thumbs.length() - 1).optString("url"))
                            } else ""
                            if (name.isNotBlank()) {
                                channels.add(
                                    ChannelSearchItem(
                                        channelId = cid.ifBlank { name },
                                        name = name,
                                        subscriberText = subs,
                                        videoCountText = vidCount,
                                        thumbnailUrl = thumb
                                    )
                                )
                            }
                        }
                        node.has("continuationItemRenderer") && nextToken == null -> {
                            val tok = node.getJSONObject("continuationItemRenderer")
                                .optJSONObject("continuationEndpoint")
                                ?.optJSONObject("continuationCommand")
                                ?.optString("token")
                                ?.takeIf { it.isNotBlank() }
                            if (tok != null) nextToken = tok
                        }
                        else -> {
                            val keys = node.keys()
                            while (keys.hasNext()) walk(node.get(keys.next()))
                        }
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) walk(node.get(i))
                }
            }
        }

        walk(resolvedRoot)
        SearchPageResult(
            videos = videos.distinctBy { it.id },
            channels = channels.distinctBy { it.name.lowercase() },
            continuationToken = nextToken
        )
    }

    private fun fetchHtmlSearchJson(query: String, category: SearchCategory): JSONObject? {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val sp = when (category) {
            SearchCategory.ALL -> ""
            SearchCategory.VIDEOS -> "&sp=EgIQAQ%3D%3D"
            SearchCategory.CHANNELS -> "&sp=EgIQAg%3D%3D"
        }
        val desktopUrl = "https://www.youtube.com/results?search_query=$encoded$sp"
        val mobileUrl = "https://m.youtube.com/results?search_query=$encoded$sp"
        val mobileUa = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        fun fetchOnce(urlStr: String, userAgent: String, referer: String, includeCookie: Boolean, label: String): JSONObject? {
            return try {
                val reqBuilder = Request.Builder()
                    .url(urlStr)
                    .header("User-Agent", userAgent)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .header("Referer", referer)
                    .get()
                if (includeCookie) {
                    cookie?.takeIf { it.isNotBlank() }?.let { reqBuilder.header("Cookie", it) }
                }
                val body = TubeNetworkClient.executeWithFallback(reqBuilder.build()).use { resp ->
                    if (resp.isSuccessful) {
                        resp.body?.string()
                    } else {
                        Log.w("TubeRepo", "htmlSearch($label) HTTP ${resp.code} (${resp.protocol}) for '$query'")
                        null
                    }
                } ?: return null

                val parsed = extractYtInitialDataJson(body)
                if (parsed == null) {
                    Log.w("TubeRepo", "htmlSearch($label) missing ytInitialData for '$query' (len=${body.length})")
                } else {
                    Log.i("TubeRepo", "htmlSearch($label) ok for '$query' (len=${body.length})")
                }
                parsed
            } catch (e: Exception) {
                Log.w("TubeRepo", "htmlSearch($label) error for '$query': ${e.message}")
                null
            }
        }

        // 1. Desktop HTML search without cookies first (avoids expired/flagged cookies triggering 403/bot checks)
        fetchOnce(desktopUrl, WEB_UA, "https://www.youtube.com/", includeCookie = false, label = "www-anon")
            ?.let { return it }

        // 2. Desktop HTML search with cookie (if signed in)
        if (!cookie.isNullOrBlank()) {
            fetchOnce(desktopUrl, WEB_UA, "https://www.youtube.com/", includeCookie = true, label = "www-auth")
                ?.let { return it }
        }

        // 3. Mobile HTML search fallback (separate host/endpoint)
        return fetchOnce(mobileUrl, mobileUa, "https://m.youtube.com/", includeCookie = false, label = "m-anon")
    }

    private fun extractYtInitialDataJson(html: String): JSONObject? {
        val markers = listOf("var ytInitialData = ", "window[\"ytInitialData\"] = ", "ytInitialData = ")
        for (marker in markers) {
            var searchFrom = 0
            while (true) {
                val idx = html.indexOf(marker, searchFrom)
                if (idx == -1) break
                val start = idx + marker.length
                searchFrom = start
                if (start >= html.length) break

                // Case A: Single-quoted hex-escaped JS string (used by m.youtube.com)
                if (html[start] == '\'') {
                    val endQuote = html.indexOf("';", start + 1)
                    if (endQuote > start + 1) {
                        val rawEscaped = html.substring(start + 1, endQuote)
                        val unescaped = unescapeJsHexString(rawEscaped)
                        val parsed = runCatching { JSONObject(unescaped) }.getOrNull()
                        if (parsed != null) return parsed
                    }
                    continue
                }

                // Case B: Raw JSON object literal (used by www.youtube.com)
                val objStart = html.indexOf('{', start)
                if (objStart == -1 || objStart - start > 8) continue
                val jsonSlice = extractBalancedJsonObject(html, objStart) ?: continue
                val parsed = runCatching { JSONObject(jsonSlice) }.getOrNull()
                if (parsed != null) return parsed
            }
        }
        return null
    }

    private fun extractBalancedJsonObject(src: String, startIdx: Int): String? {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in startIdx until src.length) {
            val c = src[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    inString = false
                }
            } else {
                when (c) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) return src.substring(startIdx, i + 1)
                    }
                }
            }
        }
        return null
    }

    private fun unescapeJsHexString(input: String): String {
        val sb = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val c = input[i]
            if (c == '\\' && i + 1 < input.length) {
                val next = input[i + 1]
                when {
                    next == 'x' && i + 3 < input.length -> {
                        val code = input.substring(i + 2, i + 4).toIntOrNull(16)
                        if (code != null) {
                            sb.append(code.toChar())
                            i += 4
                            continue
                        }
                    }
                    next == 'u' && i + 5 < input.length -> {
                        val code = input.substring(i + 2, i + 6).toIntOrNull(16)
                        if (code != null) {
                            sb.append(code.toChar())
                            i += 6
                            continue
                        }
                    }
                    next == '\\' || next == '\'' || next == '"' -> {
                        sb.append(next)
                        i += 2
                        continue
                    }
                }
            }
            sb.append(c)
            i++
        }
        return sb.toString()
    }

    private suspend fun fetchChannelRssVideos(channelId: String, fallbackChannelName: String): List<VideoItem> = withContext(Dispatchers.IO) {
        if (!channelId.startsWith("UC")) return@withContext emptyList()
        try {
            val req = Request.Builder()
                .url("https://www.youtube.com/feeds/videos.xml?channel_id=$channelId")
                .header("User-Agent", WEB_UA)
                .get()
                .build()
            val xml = TubeNetworkClient.executeWithFallback(req).use { resp ->
                if (resp.isSuccessful) resp.body?.string() else {
                    Log.w("TubeRepo", "rss HTTP ${resp.code} for $channelId")
                    null
                }
            } ?: return@withContext emptyList()

            val entries = Regex("<entry>(.*?)</entry>", RegexOption.DOT_MATCHES_ALL).findAll(xml)
            val vidRegex = Regex("<yt:videoId>([^<]+)</yt:videoId>")
            val titleRegex = Regex("<title>([^<]+)</title>")
            val authorRegex = Regex("<name>([^<]+)</name>")
            val viewsRegex = Regex("views=\"(\\d+)\"")
            val out = mutableListOf<VideoItem>()
            for (m in entries) {
                val block = m.groupValues[1]
                val vid = vidRegex.find(block)?.groupValues?.getOrNull(1)?.trim() ?: continue
                if (vid.length != 11) continue
                val title = decodeXmlEntities(titleRegex.find(block)?.groupValues?.getOrNull(1)?.trim().orEmpty())
                if (title.isBlank()) continue
                val author = decodeXmlEntities(authorRegex.find(block)?.groupValues?.getOrNull(1)?.trim().orEmpty())
                    .ifBlank { fallbackChannelName }
                val viewsNum = viewsRegex.find(block)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
                out.add(
                    VideoItem(
                        id = vid,
                        title = title,
                        channelName = author,
                        channelId = channelId,
                        viewCountText = if (viewsNum > 0) "${formatCount(viewsNum)} views" else "",
                        thumbnailUrl = "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
                        is4kHint = Regex("\\b4K\\b|2160", RegexOption.IGNORE_CASE).containsMatchIn(title)
                    )
                )
            }
            if (out.isNotEmpty()) {
                Log.i("TubeRepo", "rss fallback ok for '$fallbackChannelName': ${out.size} videos")
            }
            out
        } catch (e: Exception) {
            Log.w("TubeRepo", "rss error for '$fallbackChannelName': ${e.message}")
            emptyList()
        }
    }

    private fun decodeXmlEntities(s: String): String = s
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")

    @Volatile
    var lastExtractFailureHint: String? = null

    suspend fun extractVideoDetails(
        videoId: String,
        preferAv1: Boolean = false
    ): VideoStreamDetails? = withContext(Dispatchers.IO) {
        val cacheKey = "$videoId::$preferAv1"
        streamCache[cacheKey]?.let { return@withContext it }
        lastExtractFailureHint = null

        var parsedDetails: VideoStreamDetails? = null
        var lastStatusDetail: String? = null

        // Two rounds: when every client is bot-gated (LOGIN_REQUIRED) with the first
        // visitorData, retry once with a freshly fetched player session.
        for (round in 0..1) {
            if (parsedDetails != null) break
            val session = fetchPlayerSession(videoId)
            val visitorData = session?.first ?: ""
            val sts = session?.second ?: 20000

            fun clientCtx(name: String, version: String, extra: JSONObject.() -> Unit = {}): JSONObject {
                return JSONObject().apply {
                    put("clientName", name)
                    put("clientVersion", version)
                    put("hl", "en")
                    put("gl", "US")
                    if (visitorData.isNotBlank()) put("visitorData", visitorData)
                    extra()
                }
            }

            data class ClientAttempt(
                val url: String,
                val userAgent: String,
                val client: JSONObject,
                val headers: Map<String, String>,
                val authenticated: Boolean
            )

            val playerUrl = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
            val attempts = mutableListOf<ClientAttempt>()

            // Signed-in requests pass YouTube's bot check far more often than anonymous ones.
            if (!cookie.isNullOrBlank()) {
                attempts += ClientAttempt(
                    url = playerUrl,
                    userAgent = WEB_UA,
                    client = clientCtx("WEB", "2.20241210.01.00"),
                    headers = emptyMap(),
                    authenticated = true
                )
            }
            attempts += ClientAttempt(
                url = playerUrl,
                userAgent = VISIONOS_UA,
                client = clientCtx("VISIONOS", "1.02") {
                    put("osName", "visionOS")
                    put("osVersion", "2.0")
                },
                headers = mapOf(
                    "Origin" to "https://www.youtube.com",
                    "X-YouTube-Client-Name" to "101",
                    "X-YouTube-Client-Version" to "1.02",
                    "X-Goog-Visitor-Id" to visitorData
                ),
                authenticated = false
            )
            attempts += ClientAttempt(
                url = playerUrl,
                userAgent = IOS_UA,
                client = clientCtx("IOS", "20.10.4") {
                    put("deviceMake", "Apple")
                    put("deviceModel", "iPhone16,2")
                    put("osName", "iPhone")
                    put("osVersion", "18.3.2.22D82")
                },
                headers = mapOf(
                    "X-Goog-Api-Format-Version" to "2",
                    "X-Goog-Visitor-Id" to visitorData
                ),
                authenticated = false
            )
            attempts += ClientAttempt(
                url = playerUrl,
                userAgent = ANDROID_UA,
                client = clientCtx("ANDROID", "20.10.38") {
                    put("androidSdkVersion", 30)
                },
                headers = mapOf(
                    "X-Goog-Api-Format-Version" to "2",
                    "X-Goog-Visitor-Id" to visitorData
                ),
                authenticated = false
            )
            attempts += ClientAttempt(
                url = playerUrl,
                userAgent = ANDROID_VR_UA,
                client = clientCtx("ANDROID_VR", "1.65.10") {
                    put("deviceMake", "Oculus")
                    put("deviceModel", "Quest 3")
                    put("osName", "Android")
                    put("osVersion", "12L")
                },
                headers = mapOf(
                    "X-Goog-Api-Format-Version" to "2",
                    "X-Goog-Visitor-Id" to visitorData
                ),
                authenticated = false
            )
            attempts += ClientAttempt(
                url = "https://music.youtube.com/youtubei/v1/player?prettyPrint=false",
                userAgent = WEB_UA,
                client = clientCtx("WEB_REMIX", "1.20241210.01.00"),
                headers = mapOf("Origin" to "https://music.youtube.com"),
                authenticated = false
            )
            attempts += ClientAttempt(
                url = playerUrl,
                userAgent = TV_UA,
                client = clientCtx("TVHTML5", "7.20250205.16.00"),
                headers = mapOf("Origin" to "https://www.youtube.com"),
                authenticated = false
            )

            var acceptedCount = 0
            for (attempt in attempts) {
                val payload = JSONObject().apply {
                    put("context", JSONObject().put("client", attempt.client))
                    put("videoId", videoId)
                    put(
                        "playbackContext",
                        JSONObject().put(
                            "contentPlaybackContext",
                            JSONObject()
                                .put("html5Preference", "HTML5_PREF_WANTS")
                                .put("signatureTimestamp", sts)
                        )
                    )
                    put("contentCheckOk", true)
                    put("racyCheckOk", true)
                }
                val raw = if (attempt.authenticated) {
                    val activeCookie = cookie?.takeIf { it.isNotBlank() }
                    if (activeCookie == null) null
                    else executeAuthenticatedInnerTube(attempt.url, payload, activeCookie)
                } else {
                    postJson(
                        urlStr = attempt.url,
                        payload = payload,
                        userAgent = attempt.userAgent,
                        extraHeaders = attempt.headers.filterValues { it.isNotBlank() }
                    )
                }
                if (raw == null) {
                    if (lastStatusDetail == null) lastStatusDetail = "network"
                    continue
                }

                val json = runCatching { JSONObject(raw) }.getOrNull() ?: continue
                val playability = json.optJSONObject("playabilityStatus")
                val status = playability?.optString("status").orEmpty()
                val reason = playability?.optString("reason").orEmpty()
                if (status.isNotBlank() && status != "OK") {
                    lastStatusDetail = if (reason.isNotBlank()) "$status: $reason" else status
                }

                val candidate = parsePlayerJson(json, videoId, attempt.userAgent, preferAv1)
                if (candidate == null || candidate.qualities.isEmpty()) continue
                acceptedCount++

                val current = parsedDetails
                val merged = when {
                    current == null -> candidate
                    candidate.maxHeight > current.maxHeight -> candidate.copy(
                        captionTracks = candidate.captionTracks.ifEmpty { current.captionTracks },
                        audioTracks = candidate.audioTracks.ifEmpty { current.audioTracks },
                        fallbackQualities = candidate.fallbackQualities.ifEmpty { current.fallbackQualities },
                        hlsManifestUrl = candidate.hlsManifestUrl ?: current.hlsManifestUrl
                    )
                    else -> current.copy(
                        captionTracks = current.captionTracks.ifEmpty { candidate.captionTracks },
                        audioTracks = current.audioTracks.ifEmpty { candidate.audioTracks },
                        fallbackQualities = current.fallbackQualities.ifEmpty { candidate.fallbackQualities },
                        hlsManifestUrl = current.hlsManifestUrl ?: candidate.hlsManifestUrl
                    )
                }
                parsedDetails = merged
                // Some clients omit caption tracks; keep trying other clients until we have both
                // a high-resolution stream and captions (bounded so low-res videos stay fast).
                if (merged.maxHeight >= 1440 && merged.captionTracks.isNotEmpty()) break
                if (acceptedCount >= 3 && merged.maxHeight >= 720) break
                if (acceptedCount >= 4) break
            }
        }

        if (parsedDetails == null) lastExtractFailureHint = lastStatusDetail
        val finalDetails = parsedDetails ?: return@withContext null
        streamCache[cacheKey] = finalDetails
        finalDetails
    }

    suspend fun fetchRelatedVideos(video: VideoItem): List<VideoItem> = withContext(Dispatchers.IO) {
        runCatching {
            val q = "${video.channelName} ${video.title.take(36)}".trim()
            searchVideos(q).filter { it.id != video.id }.take(12)
        }.getOrDefault(emptyList())
    }

    suspend fun fetchWatchReleaseDate(videoId: String): String? = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("context", createWebContext())
            put("videoId", videoId)
        }
        val raw = postJson(
            urlStr = "https://www.youtube.com/youtubei/v1/next?prettyPrint=false",
            payload = payload,
            userAgent = WEB_UA,
            extraHeaders = mapOf("Origin" to "https://www.youtube.com")
        ) ?: return@withContext null
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return@withContext null
        var found: String? = null
        fun walk(node: Any?) {
            if (found != null) return
            when (node) {
                is JSONObject -> {
                    if (node.has("videoPrimaryInfoRenderer")) {
                        val dateObj = node.getJSONObject("videoPrimaryInfoRenderer").optJSONObject("dateText")
                        val txt = dateObj?.optString("simpleText")?.takeIf { it.isNotBlank() }
                            ?: readTextRuns(dateObj).takeIf { it.isNotBlank() }
                        if (txt != null) {
                            found = txt
                            return
                        }
                    }
                    val keys = node.keys()
                    while (keys.hasNext()) walk(node.get(keys.next()))
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) walk(node.get(i))
                }
            }
        }
        walk(root)
        found
    }

    suspend fun fetchVideoComments(
        videoId: String,
        continuationToken: String? = null
    ): VideoCommentsPage = withContext(Dispatchers.IO) {
        val tokenToFetch = if (!continuationToken.isNullOrBlank()) {
            continuationToken
        } else {
            val initPayload = JSONObject().apply {
                put("context", createWebContext())
                put("videoId", videoId)
            }
            val initRaw = postJson(
                urlStr = "https://www.youtube.com/youtubei/v1/next?prettyPrint=false",
                payload = initPayload,
                userAgent = WEB_UA,
                extraHeaders = mapOf("Origin" to "https://www.youtube.com")
            ) ?: return@withContext VideoCommentsPage()
            val initRoot = runCatching { JSONObject(initRaw) }.getOrNull()
                ?: return@withContext VideoCommentsPage()
            findCommentsContinuationToken(initRoot)
                ?: return@withContext VideoCommentsPage()
        }

        val commentsPayload = JSONObject().apply {
            put("context", createWebContext())
            put("continuation", tokenToFetch)
        }
        val raw = postJson(
            urlStr = "https://www.youtube.com/youtubei/v1/next?prettyPrint=false",
            payload = commentsPayload,
            userAgent = WEB_UA,
            extraHeaders = mapOf("Origin" to "https://www.youtube.com")
        ) ?: return@withContext VideoCommentsPage()

        val root = runCatching { JSONObject(raw) }.getOrNull()
            ?: return@withContext VideoCommentsPage()
        parseCommentsResponse(root)
    }

    private fun findCommentsContinuationToken(root: JSONObject): String? {
        var token: String? = null
        fun walk(node: Any?) {
            if (token != null) return
            when (node) {
                is JSONObject -> {
                    if (node.optString("sectionIdentifier") == "comment-item-section") {
                        val contents = node.optJSONArray("contents")
                        if (contents != null) {
                            for (i in 0 until contents.length()) {
                                val t = contents.optJSONObject(i)
                                    ?.optJSONObject("continuationItemRenderer")
                                    ?.optJSONObject("continuationEndpoint")
                                    ?.optJSONObject("continuationCommand")
                                    ?.optString("token")
                                if (!t.isNullOrBlank()) {
                                    token = t
                                    return
                                }
                            }
                        }
                    }
                    val keys = node.keys()
                    while (keys.hasNext()) walk(node.opt(keys.next()))
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) walk(node.opt(i))
                }
            }
        }
        walk(root)
        return token
    }

    private fun parseCommentsResponse(root: JSONObject): VideoCommentsPage {
        val commentPayloads = HashMap<String, JSONObject>()
        val mutations = root.optJSONObject("frameworkUpdates")
            ?.optJSONObject("entityBatchUpdate")
            ?.optJSONArray("mutations")
        if (mutations != null) {
            for (i in 0 until mutations.length()) {
                val m = mutations.optJSONObject(i) ?: continue
                val key = m.optString("entityKey")
                val payload = m.optJSONObject("payload")?.optJSONObject("commentEntityPayload")
                if (key.isNotBlank() && payload != null) {
                    commentPayloads[key] = payload
                }
            }
        }

        var countText = ""
        var nextToken: String? = null
        val comments = mutableListOf<VideoComment>()

        val endpoints = root.optJSONArray("onResponseReceivedEndpoints") ?: JSONArray()
        for (i in 0 until endpoints.length()) {
            val ep = endpoints.optJSONObject(i) ?: continue
            val items = ep.optJSONObject("reloadContinuationItemsCommand")?.optJSONArray("continuationItems")
                ?: ep.optJSONObject("appendContinuationItemsAction")?.optJSONArray("continuationItems")
                ?: continue

            for (j in 0 until items.length()) {
                val item = items.optJSONObject(j) ?: continue

                if (countText.isBlank()) {
                    val header = item.optJSONObject("commentsHeaderRenderer")
                    if (header != null) {
                        countText = readTextRuns(header.optJSONObject("countText")).trim()
                    }
                }

                val contToken = item.optJSONObject("continuationItemRenderer")
                    ?.optJSONObject("continuationEndpoint")
                    ?.optJSONObject("continuationCommand")
                    ?.optString("token")
                if (!contToken.isNullOrBlank()) {
                    nextToken = contToken
                    continue
                }

                val thread = item.optJSONObject("commentThreadRenderer") ?: continue
                val isPinned = thread.has("pinnedText") ||
                    thread.optJSONObject("commentViewModel")
                        ?.optJSONObject("commentViewModel")
                        ?.has("pinnedText") == true

                val vmKey = thread.optJSONObject("commentViewModel")
                    ?.optJSONObject("commentViewModel")
                    ?.optString("commentKey")
                    .orEmpty()

                val entity = commentPayloads[vmKey]
                if (entity != null) {
                    val props = entity.optJSONObject("properties")
                    val author = entity.optJSONObject("author")
                    val toolbar = entity.optJSONObject("toolbar")
                    val text = props?.optJSONObject("content")?.optString("content").orEmpty().trim()
                    if (text.isNotBlank()) {
                        val id = props?.optString("commentId")?.takeIf { it.isNotBlank() } ?: vmKey
                        val authorName = author?.optString("displayName").orEmpty().ifBlank { "youtube user" }
                        val avatar = normalizeAvatarUrl(author?.optString("avatarThumbnailUrl").orEmpty())
                        val published = props?.optString("publishedTime").orEmpty().trim()
                        val likes = toolbar?.optString("likeCountNotliked").orEmpty()
                            .ifBlank { toolbar?.optString("likeCountLiked").orEmpty() }
                            .trim()
                        val isCreator = author?.optBoolean("isCreator", false) == true
                        comments.add(
                            VideoComment(
                                id = id,
                                authorName = authorName,
                                authorAvatarUrl = avatar,
                                text = text,
                                publishedTimeText = published,
                                likeCountText = likes,
                                isCreator = isCreator,
                                isPinned = isPinned
                            )
                        )
                    }
                } else {
                    val cr = thread.optJSONObject("comment")?.optJSONObject("commentRenderer")
                    if (cr != null) {
                        val text = readTextRuns(cr.optJSONObject("contentText")).trim()
                        if (text.isNotBlank()) {
                            val id = cr.optString("commentId").ifBlank { "${comments.size}_${text.hashCode()}" }
                            val authorName = readTextRuns(cr.optJSONObject("authorText")).ifBlank { "youtube user" }
                            val thumbs = cr.optJSONObject("authorThumbnail")?.optJSONArray("thumbnails")
                            val avatar = if (thumbs != null && thumbs.length() > 0) {
                                normalizeAvatarUrl(thumbs.getJSONObject(thumbs.length() - 1).optString("url"))
                            } else ""
                            val published = readTextRuns(cr.optJSONObject("publishedTimeText")).trim()
                            val likes = readTextRuns(cr.optJSONObject("voteCount")).trim()
                            val isCreator = cr.optBoolean("authorIsChannelOwner", false)
                            comments.add(
                                VideoComment(
                                    id = id,
                                    authorName = authorName,
                                    authorAvatarUrl = avatar,
                                    text = text,
                                    publishedTimeText = published,
                                    likeCountText = likes,
                                    isCreator = isCreator,
                                    isPinned = isPinned || cr.has("pinnedCommentBadge")
                                )
                            )
                        }
                    }
                }
            }
        }

        return VideoCommentsPage(
            comments = comments.distinctBy { it.id },
            totalCountText = countText,
            continuationToken = nextToken
        )
    }

    // --- YouTube Account, Playlists & Subscriptions Sync (Cookie + SAPISIDHASH) ---

    suspend fun fetchAccountInfo(): YtAccountInfo? = withContext(Dispatchers.IO) {
        val activeCookie = cookie?.takeIf { it.isNotBlank() } ?: return@withContext null
        var bestName: String? = null
        var bestHandle: String? = null
        var bestAvatar: String? = null

        fun parseMenu(raw: String) {
            val root = runCatching { JSONObject(raw) }.getOrNull() ?: return
            fun walk(node: Any?) {
                when (node) {
                    is JSONObject -> {
                        if (node.has("activeAccountHeaderRenderer")) {
                            val h = node.getJSONObject("activeAccountHeaderRenderer")
                            bestName = bestName ?: readTextRuns(h.optJSONObject("accountName")).takeIf { it.isNotBlank() }
                            bestHandle = bestHandle ?: readTextRuns(h.optJSONObject("channelHandle"))
                                .ifBlank { readTextRuns(h.optJSONObject("email")) }
                                .takeIf { it.isNotBlank() }
                            val thumbs = h.optJSONObject("accountPhoto")?.optJSONArray("thumbnails")
                            val url = if (thumbs != null && thumbs.length() > 0) thumbs.getJSONObject(thumbs.length() - 1).optString("url") else null
                            bestAvatar = bestAvatar ?: url?.takeIf { it.isNotBlank() }
                        } else if (node.has("accountItemRenderer")) {
                            val item = node.getJSONObject("accountItemRenderer")
                            if (item.optBoolean("isSelected", true)) {
                                bestName = bestName ?: readTextRuns(item.optJSONObject("accountName")).takeIf { it.isNotBlank() }
                                bestHandle = bestHandle ?: readTextRuns(item.optJSONObject("channelHandle")).takeIf { it.isNotBlank() }
                            }
                        }
                        val keys = node.keys()
                        while (keys.hasNext()) walk(node.get(keys.next()))
                    }
                    is JSONArray -> {
                        for (i in 0 until node.length()) walk(node.get(i))
                    }
                }
            }
            walk(root)
        }

        executeAuthenticatedInnerTube(
            "https://www.youtube.com/youtubei/v1/account/account_menu",
            JSONObject().put("context", createWebContext()),
            activeCookie
        )?.let(::parseMenu)

        if (bestName == null) {
            executeAuthenticatedInnerTube(
                "https://music.youtube.com/youtubei/v1/account/account_menu",
                JSONObject().put("context", createWebRemixContext()),
                activeCookie
            )?.let(::parseMenu)
        }

        bestName?.let {
            YtAccountInfo(name = it, handle = bestHandle.orEmpty(), avatarUrl = bestAvatar)
        }
    }

    suspend fun fetchUserLibraryPlaylists(): List<VideoPlaylist> = withContext(Dispatchers.IO) {
        val activeCookie = cookie?.takeIf { it.isNotBlank() } ?: return@withContext emptyList()
        val discovered = LinkedHashMap<String, Pair<String, String?>>()

        fun addPl(rawId: String, rawTitle: String, thumb: String?) {
            val title = rawTitle.trim()
            if (title.isEmpty() || title.equals("New playlist", true) || title.equals("Create playlist", true)) return
            val browseId = when {
                rawId.startsWith("VL") -> rawId
                rawId.startsWith("PL") || rawId.startsWith("WL") || rawId.startsWith("LL") -> "VL$rawId"
                else -> return
            }
            if (!discovered.containsKey(browseId)) {
                discovered[browseId] = title to thumb
            }
        }

        fun scanJson(raw: String) {
            val root = runCatching { JSONObject(raw) }.getOrNull() ?: return
            fun walk(node: Any?) {
                when (node) {
                    is JSONObject -> {
                        if (node.has("playlistRenderer") || node.has("compactPlaylistRenderer") || node.has("gridPlaylistRenderer")) {
                            val item = node.optJSONObject("playlistRenderer")
                                ?: node.optJSONObject("compactPlaylistRenderer")
                                ?: node.optJSONObject("gridPlaylistRenderer")
                            if (item != null) {
                                val id = item.optString("playlistId").ifBlank {
                                    item.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
                                }
                                val title = readTextRuns(item.optJSONObject("title"))
                                val thumbs = item.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                                val thumb = if (thumbs != null && thumbs.length() > 0) thumbs.getJSONObject(thumbs.length() - 1).optString("url") else null
                                addPl(id, title, thumb)
                            }
                        } else if (node.has("lockupViewModel")) {
                            val lockup = node.getJSONObject("lockupViewModel")
                            val contentId = lockup.optString("contentId")
                            val title = lockup.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")
                                ?.optJSONObject("title")?.optString("content").orEmpty()
                            addPl(contentId, title, null)
                        } else if (node.has("musicTwoRowItemRenderer")) {
                            val item = node.getJSONObject("musicTwoRowItemRenderer")
                            val browseId = item.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
                            val title = readTextRuns(item.optJSONObject("title"))
                            addPl(browseId, title, null)
                        }
                        val keys = node.keys()
                        while (keys.hasNext()) walk(node.get(keys.next()))
                    }
                    is JSONArray -> for (i in 0 until node.length()) walk(node.get(i))
                }
            }
            walk(root)
        }

        executeAuthenticatedInnerTube(
            "https://www.youtube.com/youtubei/v1/browse",
            JSONObject().apply {
                put("context", createWebContext())
                put("browseId", "FEplaylist_aggregation")
            },
            activeCookie
        )?.let(::scanJson)

        executeAuthenticatedInnerTube(
            "https://www.youtube.com/youtubei/v1/browse",
            JSONObject().apply {
                put("context", createWebContext())
                put("browseId", "FElibrary")
            },
            activeCookie
        )?.let(::scanJson)

        val playlists = mutableListOf<VideoPlaylist>()
        for ((browseId, meta) in discovered.entries.take(15)) {
            val raw = executeAuthenticatedInnerTube(
                "https://www.youtube.com/youtubei/v1/browse",
                JSONObject().apply {
                    put("context", createWebContext())
                    put("browseId", browseId)
                },
                activeCookie
            )
            val videos = mutableListOf<VideoItem>()
            if (raw != null) {
                val rJson = runCatching { JSONObject(raw) }.getOrNull()
                if (rJson != null) collectPlaylistVideoRenderers(rJson, videos)
            }
            val cleanId = browseId.removePrefix("VL")
            playlists.add(
                VideoPlaylist(
                    id = "yt_sync_$cleanId",
                    title = meta.first,
                    videos = videos.distinctBy { it.id },
                    isSyncedFromYouTube = true,
                    thumbnailUrl = meta.second ?: videos.firstOrNull()?.thumbnailUrl
                )
            )
        }
        playlists
    }

    suspend fun fetchUserSubscriptions(): List<SubscribedChannel> = withContext(Dispatchers.IO) {
        val activeCookie = cookie?.takeIf { it.isNotBlank() } ?: return@withContext emptyList()
        val subs = mutableListOf<SubscribedChannel>()
        var continuation: String? = null
        var pages = 0

        do {
            pages++
            val payload = JSONObject().apply {
                put("context", createWebContext())
                if (continuation.isNullOrBlank()) {
                    put("browseId", "FEchannels")
                } else {
                    put("continuation", continuation)
                }
            }
            val raw = executeAuthenticatedInnerTube(
                "https://www.youtube.com/youtubei/v1/browse?prettyPrint=false",
                payload,
                activeCookie
            ) ?: break

            val root = runCatching { JSONObject(raw) }.getOrNull() ?: break
            var nextToken: String? = null

            fun extractAnyAvatar(obj: JSONObject): String {
                val t1 = obj.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                if (t1 != null && t1.length() > 0) {
                    return normalizeAvatarUrl(t1.getJSONObject(t1.length() - 1).optString("url"))
                }
                val t2 = obj.optJSONObject("channelAvatar")?.optJSONArray("thumbnails")
                if (t2 != null && t2.length() > 0) {
                    return normalizeAvatarUrl(t2.getJSONObject(t2.length() - 1).optString("url"))
                }
                return ""
            }

            fun walk(node: Any?) {
                when (node) {
                    is JSONObject -> {
                        when {
                            node.has("channelRenderer") || node.has("gridChannelRenderer") || node.has("channelListItemRenderer") -> {
                                val cr = node.optJSONObject("channelRenderer")
                                    ?: node.optJSONObject("gridChannelRenderer")
                                    ?: node.optJSONObject("channelListItemRenderer")
                                if (cr != null) {
                                    val name = readTextRuns(cr.optJSONObject("title")).trim()
                                    val cid = cr.optString("channelId").ifBlank {
                                        cr.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
                                    }
                                    val thumb = extractAnyAvatar(cr)
                                    if (name.isNotBlank()) subs.add(SubscribedChannel(name, cid, thumb))
                                }
                            }
                            node.has("continuationItemRenderer") && nextToken == null -> {
                                nextToken = node.getJSONObject("continuationItemRenderer")
                                    .optJSONObject("continuationEndpoint")
                                    ?.optJSONObject("continuationCommand")
                                    ?.optString("token")
                                    ?.takeIf { it.isNotBlank() }
                            }
                            else -> {
                                val keys = node.keys()
                                while (keys.hasNext()) walk(node.get(keys.next()))
                            }
                        }
                    }
                    is JSONArray -> for (i in 0 until node.length()) walk(node.get(i))
                }
            }
            walk(root)
            continuation = nextToken
        } while (!continuation.isNullOrBlank() && pages < 5)

        subs.distinctBy { it.name.lowercase() }
    }

    suspend fun fetchChannelPage(
        channelId: String,
        channelName: String,
        fallbackAvatar: String = ""
    ): ChannelPageData = withContext(Dispatchers.IO) {
        var resolvedId = channelId.trim()
        var resolvedName = channelName.trim()
        var resolvedAvatar = normalizeAvatarUrl(fallbackAvatar)
        var resolvedSubs = ""
        var resolvedHandle = ""
        var resolvedBanner = ""
        var resolvedDesc = ""

        if (!resolvedId.startsWith("UC") && resolvedName.isNotBlank()) {
            val found = searchContent(resolvedName, SearchCategory.CHANNELS).channels
                .firstOrNull { it.name.equals(resolvedName, ignoreCase = true) }
                ?: searchContent(resolvedName, SearchCategory.CHANNELS).channels.firstOrNull()
            if (found != null) {
                if (found.channelId.startsWith("UC")) resolvedId = found.channelId
                if (found.name.isNotBlank()) resolvedName = found.name
                if (found.thumbnailUrl.isNotBlank()) resolvedAvatar = normalizeAvatarUrl(found.thumbnailUrl)
                if (found.subscriberText.isNotBlank()) resolvedSubs = found.subscriberText
            }
        }

        val videos = mutableListOf<VideoItem>()
        val playlists = mutableListOf<VideoPlaylist>()
        var videosContinuation: String? = null
        var playlistsContinuation: String? = null

        if (resolvedId.startsWith("UC")) {
            coroutineScope {
                val videosDeferred = async {
                    postWebBrowse(browseId = resolvedId, params = "EgZ2aWRlb3PyBgQKAjoA")
                }
                val playlistsDeferred = async {
                    postWebBrowse(browseId = resolvedId, params = "EglwbGF5bGlzdHPyBgQKAkIA")
                }

                val videosRaw = videosDeferred.await()
                val playlistsRaw = playlistsDeferred.await()

                if (videosRaw != null) {
                    val vRoot = runCatching { JSONObject(videosRaw) }.getOrNull()
                    if (vRoot != null) {
                        extractChannelHeader(vRoot) { hName, hHandle, hSubs, hAvatar, hBanner, hDesc ->
                            if (hName.isNotBlank()) resolvedName = hName
                            if (hHandle.isNotBlank()) resolvedHandle = hHandle
                            if (hSubs.isNotBlank()) resolvedSubs = hSubs
                            if (hAvatar.isNotBlank()) resolvedAvatar = hAvatar
                            if (hBanner.isNotBlank()) resolvedBanner = hBanner
                            if (hDesc.isNotBlank()) resolvedDesc = hDesc
                        }
                        collectChannelVideos(vRoot, resolvedName, resolvedId, videos)
                        videosContinuation = extractFirstContinuationToken(vRoot.optJSONObject("contents") ?: vRoot)
                    }
                }

                if (playlistsRaw != null) {
                    val pRoot = runCatching { JSONObject(playlistsRaw) }.getOrNull()
                    if (pRoot != null) {
                        extractChannelHeader(pRoot) { hName, hHandle, hSubs, hAvatar, _, _ ->
                            if (resolvedName.isBlank() && hName.isNotBlank()) resolvedName = hName
                            if (resolvedHandle.isBlank() && hHandle.isNotBlank()) resolvedHandle = hHandle
                            if (resolvedSubs.isBlank() && hSubs.isNotBlank()) resolvedSubs = hSubs
                            if (resolvedAvatar.isBlank() && hAvatar.isNotBlank()) resolvedAvatar = hAvatar
                        }
                        collectChannelPlaylists(pRoot, playlists)
                        playlistsContinuation = extractFirstContinuationToken(pRoot.optJSONObject("contents") ?: pRoot)
                    }
                }
            }
        }

        if (videos.isEmpty() && resolvedName.isNotBlank()) {
            val searched = searchContent(resolvedName, SearchCategory.VIDEOS)
            val matching = searched.videos.filter { it.channelName.equals(resolvedName, ignoreCase = true) }
            videos.addAll(matching.ifEmpty { searched.videos }.take(24))
            videosContinuation = searched.continuationToken
        }

        ChannelPageData(
            channelId = resolvedId.ifBlank { resolvedName },
            name = resolvedName.ifBlank { "channel" },
            handle = resolvedHandle,
            subscriberText = resolvedSubs,
            avatarUrl = resolvedAvatar,
            bannerUrl = resolvedBanner,
            description = resolvedDesc,
            videos = videos.distinctBy { it.id },
            videosContinuation = videosContinuation,
            playlists = playlists.distinctBy { it.id },
            playlistsContinuation = playlistsContinuation
        )
    }

    suspend fun fetchChannelVideosPage(
        continuationToken: String,
        channelName: String,
        channelId: String
    ): ChannelVideosPage = withContext(Dispatchers.IO) {
        val raw = postWebBrowse(continuationToken = continuationToken) ?: return@withContext ChannelVideosPage()
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return@withContext ChannelVideosPage()
        val out = mutableListOf<VideoItem>()
        collectChannelVideos(root, channelName, channelId, out)
        ChannelVideosPage(
            videos = out.distinctBy { it.id },
            continuationToken = extractFirstContinuationToken(root)
        )
    }

    suspend fun fetchChannelPlaylistsPage(continuationToken: String): ChannelPlaylistsPage = withContext(Dispatchers.IO) {
        val raw = postWebBrowse(continuationToken = continuationToken) ?: return@withContext ChannelPlaylistsPage()
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return@withContext ChannelPlaylistsPage()
        val out = mutableListOf<VideoPlaylist>()
        collectChannelPlaylists(root, out)
        ChannelPlaylistsPage(
            playlists = out.distinctBy { it.id },
            continuationToken = extractFirstContinuationToken(root)
        )
    }

    suspend fun fetchPlaylistVideosPage(
        playlistId: String,
        continuationToken: String? = null
    ): ChannelVideosPage = withContext(Dispatchers.IO) {
        val cleanId = playlistId.removePrefix("yt_sync_").removePrefix("VL").trim()
        if (cleanId.isBlank() && continuationToken.isNullOrBlank()) return@withContext ChannelVideosPage()
        val raw = if (!continuationToken.isNullOrBlank()) {
            postWebBrowse(continuationToken = continuationToken)
        } else {
            postWebBrowse(browseId = "VL$cleanId")
        } ?: return@withContext ChannelVideosPage()
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return@withContext ChannelVideosPage()
        val out = mutableListOf<VideoItem>()
        collectPlaylistVideoRenderers(root, out)
        ChannelVideosPage(
            videos = out.distinctBy { it.id },
            continuationToken = extractFirstContinuationToken(root)
        )
    }

    private fun extractFirstContinuationToken(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                if (node.has("continuationItemRenderer")) {
                    val tok = node.getJSONObject("continuationItemRenderer")
                        .optJSONObject("continuationEndpoint")
                        ?.optJSONObject("continuationCommand")
                        ?.optString("token")
                        ?.takeIf { it.isNotBlank() }
                    if (tok != null) return tok
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val found = extractFirstContinuationToken(node.get(keys.next()))
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = extractFirstContinuationToken(node.get(i))
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun postWebBrowse(
        browseId: String? = null,
        params: String? = null,
        continuationToken: String? = null
    ): String? {
        val payload = JSONObject().apply {
            put("context", createWebContext())
            if (!continuationToken.isNullOrBlank()) {
                put("continuation", continuationToken)
            } else {
                if (!browseId.isNullOrBlank()) put("browseId", browseId)
                if (!params.isNullOrBlank()) put("params", params)
            }
        }
        val activeCookie = cookie?.takeIf { it.isNotBlank() }
        return if (activeCookie != null) {
            executeAuthenticatedInnerTube("https://www.youtube.com/youtubei/v1/browse?prettyPrint=false", payload, activeCookie)
        } else {
            postJson(
                urlStr = "https://www.youtube.com/youtubei/v1/browse?prettyPrint=false",
                payload = payload,
                userAgent = WEB_UA,
                extraHeaders = mapOf("Origin" to "https://www.youtube.com")
            )
        }
    }

    private inline fun extractChannelHeader(
        root: JSONObject,
        onHeader: (name: String, handle: String, subs: String, avatar: String, banner: String, desc: String) -> Unit
    ) {
        val meta = root.optJSONObject("metadata")?.optJSONObject("channelMetadataRenderer")
        var name = meta?.optString("title", "")?.trim().orEmpty()
        var desc = meta?.optString("description", "")?.trim().orEmpty()
        val metaThumbs = meta?.optJSONObject("avatar")?.optJSONArray("thumbnails")
        var avatar = if (metaThumbs != null && metaThumbs.length() > 0) {
            normalizeAvatarUrl(metaThumbs.getJSONObject(metaThumbs.length() - 1).optString("url"))
        } else ""
        var handle = meta?.optString("vanityChannelUrl", "")?.substringAfterLast("/")?.takeIf { it.startsWith("@") }.orEmpty()
        var subs = ""
        var banner = ""

        val c4 = root.optJSONObject("header")?.optJSONObject("c4TabbedHeaderRenderer")
        if (c4 != null) {
            if (name.isBlank()) name = c4.optString("title", "").trim()
            subs = readTextRuns(c4.optJSONObject("subscriberCountText")).trim()
            if (handle.isBlank()) handle = readTextRuns(c4.optJSONObject("channelHandleText")).trim()
            val c4Av = c4.optJSONObject("avatar")?.optJSONArray("thumbnails")
            if (avatar.isBlank() && c4Av != null && c4Av.length() > 0) {
                avatar = normalizeAvatarUrl(c4Av.getJSONObject(c4Av.length() - 1).optString("url"))
            }
            val ban = c4.optJSONObject("banner")?.optJSONArray("thumbnails")
            if (ban != null && ban.length() > 0) {
                banner = normalizeHttpsUrl(ban.getJSONObject(ban.length() - 1).optString("url"))
            }
        }

        // Also check modern pageHeaderViewModel if present
        val phvm = root.optJSONObject("header")?.optJSONObject("pageHeaderRenderer")
            ?.optJSONObject("content")?.optJSONObject("pageHeaderViewModel")
        if (phvm != null) {
            if (name.isBlank()) {
                name = phvm.optJSONObject("title")?.optJSONObject("dynamicTextViewModel")
                    ?.optJSONObject("text")?.optString("content").orEmpty().trim()
            }
            val phAv = phvm.optJSONObject("image")?.optJSONObject("decoratedAvatarViewModel")
                ?.optJSONObject("avatar")?.optJSONObject("avatarViewModel")
                ?.optJSONObject("image")?.optJSONArray("sources")
            if (avatar.isBlank() && phAv != null && phAv.length() > 0) {
                avatar = normalizeAvatarUrl(phAv.getJSONObject(phAv.length() - 1).optString("url"))
            }
            val metaRows = phvm.optJSONObject("metadata")?.optJSONObject("contentMetadataViewModel")
                ?.optJSONArray("metadataRows")
            if (metaRows != null) {
                for (i in 0 until metaRows.length()) {
                    val parts = metaRows.optJSONObject(i)?.optJSONArray("metadataParts") ?: continue
                    for (j in 0 until parts.length()) {
                        val txt = parts.optJSONObject(j)?.optJSONObject("text")?.optString("content")?.trim().orEmpty()
                        if (txt.startsWith("@") && handle.isBlank()) handle = txt
                        if (txt.contains("subscriber", ignoreCase = true) && subs.isBlank()) subs = txt
                    }
                }
            }
        }

        onHeader(name, handle, subs, avatar, banner, desc)
    }

    private fun collectChannelVideos(node: Any, chName: String, chId: String, out: MutableList<VideoItem>) {
        when (node) {
            is JSONObject -> {
                when {
                    node.has("videoRenderer") -> {
                        parseVideoRenderer(node.getJSONObject("videoRenderer"))?.let {
                            out.add(if (it.channelName == "YouTube" && chName.isNotBlank()) it.copy(channelName = chName, channelId = chId) else it)
                        }
                    }
                    node.has("gridVideoRenderer") -> {
                        val g = node.getJSONObject("gridVideoRenderer")
                        val id = g.optString("videoId").takeIf { it.length == 11 }
                        val title = readTextRuns(g.optJSONObject("title"))
                        if (id != null && title.isNotBlank()) {
                            var dur = readTextRuns(g.optJSONObject("lengthText"))
                            if (dur.isBlank()) {
                                val ov = g.optJSONArray("thumbnailOverlays")
                                if (ov != null) {
                                    for (i in 0 until ov.length()) {
                                        val t = ov.optJSONObject(i)?.optJSONObject("thumbnailOverlayTimeStatusRenderer")?.optJSONObject("text")
                                        val s = readTextRuns(t)
                                        if (s.isNotBlank()) { dur = s; break }
                                    }
                                }
                            }
                            val views = readTextRuns(g.optJSONObject("shortViewCountText"))
                                .ifBlank { readTextRuns(g.optJSONObject("viewCountText")) }
                            val thumbs = g.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                            val thumb = if (thumbs != null && thumbs.length() > 0) {
                                normalizeHttpsUrl(thumbs.getJSONObject(thumbs.length() - 1).optString("url"))
                            } else "https://i.ytimg.com/vi/$id/hqdefault.jpg"
                            out.add(
                                VideoItem(
                                    id = id,
                                    title = title,
                                    channelName = chName.ifBlank { "YouTube" },
                                    channelId = chId,
                                    durationText = dur,
                                    durationSec = parseDurationText(dur),
                                    viewCountText = views,
                                    publishedText = readTextRuns(g.optJSONObject("publishedTimeText")),
                                    thumbnailUrl = thumb,
                                    is4kHint = Regex("\\b4K\\b|2160", RegexOption.IGNORE_CASE).containsMatchIn(title)
                                )
                            )
                        }
                    }
                    node.has("lockupViewModel") -> {
                        parseLockupVideo(
                            lockup = node.getJSONObject("lockupViewModel"),
                            fallbackChannelName = chName.ifBlank { "YouTube" },
                            fallbackChannelId = chId
                        )?.let(out::add)
                    }
                    else -> {
                        val keys = node.keys()
                        while (keys.hasNext()) collectChannelVideos(node.get(keys.next()), chName, chId, out)
                    }
                }
            }
            is JSONArray -> for (i in 0 until node.length()) collectChannelVideos(node.get(i), chName, chId, out)
        }
    }

    private fun collectChannelPlaylists(node: Any, out: MutableList<VideoPlaylist>) {
        when (node) {
            is JSONObject -> {
                when {
                    node.has("gridPlaylistRenderer") || node.has("playlistRenderer") || node.has("compactPlaylistRenderer") -> {
                        val pl = node.optJSONObject("gridPlaylistRenderer")
                            ?: node.optJSONObject("playlistRenderer")
                            ?: node.optJSONObject("compactPlaylistRenderer")
                        if (pl != null) {
                            val pid = pl.optString("playlistId").ifBlank {
                                pl.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
                            }.removePrefix("VL").trim()
                            val title = readTextRuns(pl.optJSONObject("title")).trim()
                            val thumbs = pl.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                                ?: pl.optJSONArray("thumbnails")?.optJSONObject(0)?.optJSONArray("thumbnails")
                            val thumb = if (thumbs != null && thumbs.length() > 0) {
                                normalizeHttpsUrl(thumbs.getJSONObject(thumbs.length() - 1).optString("url"))
                            } else null
                            if (pid.isNotBlank() && title.isNotBlank()) {
                                out.add(VideoPlaylist(id = pid, title = title, thumbnailUrl = thumb))
                            }
                        }
                    }
                    node.has("lockupViewModel") -> {
                        val lockup = node.getJSONObject("lockupViewModel")
                        val pid = lockup.optString("contentId").removePrefix("VL").trim()
                        val title = lockup.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")
                            ?.optJSONObject("title")?.optString("content").orEmpty().trim()
                        val sources = lockup.optJSONObject("contentImage")
                            ?.optJSONObject("collectionThumbnailViewModel")
                            ?.optJSONObject("primaryThumbnail")
                            ?.optJSONObject("thumbnailViewModel")
                            ?.optJSONObject("image")?.optJSONArray("sources")
                        val thumb = if (sources != null && sources.length() > 0) {
                            normalizeHttpsUrl(sources.getJSONObject(sources.length() - 1).optString("url"))
                        } else null
                        if (pid.isNotBlank() && title.isNotBlank()) {
                            out.add(VideoPlaylist(id = pid, title = title, thumbnailUrl = thumb))
                        }
                    }
                    else -> {
                        val keys = node.keys()
                        while (keys.hasNext()) collectChannelPlaylists(node.get(keys.next()), out)
                    }
                }
            }
            is JSONArray -> for (i in 0 until node.length()) collectChannelPlaylists(node.get(i), out)
        }
    }

    private fun normalizeHttpsUrl(rawUrl: String?): String {
        if (rawUrl.isNullOrBlank()) return ""
        val trimmed = rawUrl.trim()
        return if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
    }

    fun normalizeAvatarUrl(rawUrl: String?): String {
        val url = normalizeHttpsUrl(rawUrl)
        if (url.isBlank()) return ""
        return if (url.contains("yt3.googleusercontent.com") || url.contains("yt3.ggpht.com")) {
            // Normalize size suffix to fast crisp 176px avatar so channel photos load rapidly
            url.replace(Regex("=s\\d+(-[a-zA-Z0-9-]+)?"), "=s176-c-k-c0x00ffffff-no-rj")
        } else {
            url
        }
    }

    suspend fun createYouTubePlaylist(
        title: String,
        videoIds: List<String> = emptyList(),
        privacyStatus: String = "PRIVATE"
    ): String? = withContext(Dispatchers.IO) {
        val activeCookie = cookie?.takeIf { it.isNotBlank() } ?: return@withContext null
        val payload = JSONObject().apply {
            put("context", createWebContext())
            put("title", title.trim().ifBlank { "tubesick playlist" })
            put("description", "Synced with tubesick")
            put("privacyStatus", privacyStatus)
            val cleanIds = videoIds.distinct().filter { it.isNotBlank() }
            if (cleanIds.isNotEmpty()) {
                put("videoIds", JSONArray(cleanIds))
            }
        }
        val res = executeAuthenticatedInnerTube(
            "https://www.youtube.com/youtubei/v1/playlist/create",
            payload,
            activeCookie
        ) ?: return@withContext null
        runCatching { JSONObject(res).optString("playlistId").removePrefix("VL").trim() }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
    }

    suspend fun addVideosToYouTubePlaylist(playlistId: String, videoIds: List<String>): Boolean = withContext(Dispatchers.IO) {
        val activeCookie = cookie?.takeIf { it.isNotBlank() } ?: return@withContext false
        val cleanId = playlistId.removePrefix("yt_sync_").removePrefix("VL").trim()
        val validIds = videoIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanId.isEmpty() || validIds.isEmpty()) return@withContext false
        val actions = JSONArray()
        validIds.forEach { vid ->
            actions.put(JSONObject().apply {
                put("action", "ACTION_ADD_VIDEO")
                put("addedVideoId", vid)
                put("dedupeOption", "DEDUPE_OPTION_SKIP")
            })
        }
        val payload = JSONObject().apply {
            put("context", createWebContext())
            put("playlistId", cleanId)
            put("actions", actions)
        }
        executeAuthenticatedInnerTube(
            "https://www.youtube.com/youtubei/v1/browse/edit_playlist",
            payload,
            activeCookie
        ) != null
    }

    suspend fun renameYouTubePlaylist(playlistId: String, newTitle: String): Boolean = withContext(Dispatchers.IO) {
        val activeCookie = cookie?.takeIf { it.isNotBlank() } ?: return@withContext false
        val cleanId = playlistId.removePrefix("yt_sync_").removePrefix("VL").trim()
        if (cleanId.isEmpty() || newTitle.isBlank()) return@withContext false
        val actions = JSONArray().put(JSONObject().apply {
            put("action", "ACTION_SET_PLAYLIST_NAME")
            put("playlistName", newTitle.trim())
        })
        val payload = JSONObject().apply {
            put("context", createWebContext())
            put("playlistId", cleanId)
            put("actions", actions)
        }
        executeAuthenticatedInnerTube(
            "https://www.youtube.com/youtubei/v1/browse/edit_playlist",
            payload,
            activeCookie
        ) != null
    }

    private fun collectPlaylistVideoRenderers(node: Any, out: MutableList<VideoItem>) {
        when (node) {
            is JSONObject -> {
                if (node.has("playlistVideoRenderer")) {
                    val r = node.getJSONObject("playlistVideoRenderer")
                    val id = r.optString("videoId").takeIf { it.length == 11 }
                    val title = readTextRuns(r.optJSONObject("title"))
                    if (id != null && title.isNotBlank()) {
                        val channel = readTextRuns(r.optJSONObject("shortBylineText")).ifBlank { "YouTube" }
                        val dur = readTextRuns(r.optJSONObject("lengthText"))
                        val thumbs = r.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                        val thumb = if (thumbs != null && thumbs.length() > 0) {
                            thumbs.getJSONObject(thumbs.length() - 1).optString("url")
                        } else null
                        out.add(
                            VideoItem(
                                id = id,
                                title = title,
                                channelName = channel,
                                durationText = dur,
                                durationSec = parseDurationText(dur),
                                thumbnailUrl = thumb ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
                            )
                        )
                    }
                } else if (node.has("videoRenderer")) {
                    parseVideoRenderer(node.getJSONObject("videoRenderer"))?.let(out::add)
                } else if (node.has("lockupViewModel")) {
                    parseLockupVideo(node.getJSONObject("lockupViewModel"))?.let(out::add)
                } else {
                    val keys = node.keys()
                    while (keys.hasNext()) collectPlaylistVideoRenderers(node.get(keys.next()), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) collectPlaylistVideoRenderers(node.get(i), out)
            }
        }
    }

    private fun parseLockupVideo(
        lockup: JSONObject,
        fallbackChannelName: String = "YouTube",
        fallbackChannelId: String = ""
    ): VideoItem? {
        val id = lockup.optString("contentId").trim().takeIf { it.length == 11 } ?: return null
        val contentType = lockup.optString("contentType", "")
        if (contentType.isNotBlank() && contentType != "LOCKUP_CONTENT_TYPE_VIDEO") return null

        val metaVm = lockup.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel") ?: return null
        val title = metaVm.optJSONObject("title")?.optString("content")?.trim().orEmpty()
        if (title.isBlank()) return null

        var duration = ""
        val thumbVm = lockup.optJSONObject("contentImage")?.optJSONObject("thumbnailViewModel")
        val overlays = thumbVm?.optJSONArray("overlays")
        if (overlays != null) {
            for (i in 0 until overlays.length()) {
                val badge = overlays.optJSONObject(i)
                    ?.optJSONObject("thumbnailBottomOverlayViewModel")
                    ?.optJSONArray("badges")
                    ?.optJSONObject(0)
                    ?.optJSONObject("thumbnailBadgeViewModel")
                val txt = badge?.optString("text")?.trim().orEmpty()
                if (txt.isNotBlank()) {
                    duration = txt
                    break
                }
            }
        }

        val sources = thumbVm?.optJSONObject("image")?.optJSONArray("sources")
        val thumb = if (sources != null && sources.length() > 0) {
            normalizeHttpsUrl(sources.getJSONObject(sources.length() - 1).optString("url"))
        } else "https://i.ytimg.com/vi/$id/hqdefault.jpg"

        var views = ""
        var published = ""
        var channelName = fallbackChannelName
        val rows = metaVm.optJSONObject("metadata")
            ?.optJSONObject("contentMetadataViewModel")
            ?.optJSONArray("metadataRows")
        if (rows != null) {
            for (i in 0 until rows.length()) {
                val parts = rows.optJSONObject(i)?.optJSONArray("metadataParts") ?: continue
                for (j in 0 until parts.length()) {
                    val txt = parts.optJSONObject(j)?.optJSONObject("text")?.optString("content")?.trim().orEmpty()
                    if (txt.isBlank()) continue
                    when {
                        txt.contains("view", ignoreCase = true) -> views = txt
                        txt.contains("ago", ignoreCase = true) || txt.contains("streamed", ignoreCase = true) -> published = txt
                        i == 0 && j == 0 && channelName == "YouTube" -> channelName = txt
                    }
                }
            }
        }

        return VideoItem(
            id = id,
            title = title,
            channelName = channelName,
            channelId = fallbackChannelId,
            durationText = duration,
            durationSec = parseDurationText(duration),
            viewCountText = views,
            publishedText = published,
            thumbnailUrl = thumb,
            is4kHint = Regex("\\b4K\\b|2160", RegexOption.IGNORE_CASE).containsMatchIn(title)
        )
    }

    private fun createWebContext(): JSONObject = JSONObject().apply {
        put("client", JSONObject().apply {
            put("clientName", "WEB")
            put("clientVersion", "2.20241210.01.00")
            put("hl", "en")
            put("gl", "US")
        })
    }

    private fun createWebRemixContext(): JSONObject = JSONObject().apply {
        put("client", JSONObject().apply {
            put("clientName", "WEB_REMIX")
            put("clientVersion", "1.20241210.01.00")
            put("hl", "en")
            put("gl", "US")
        })
    }

    private fun extractCookieValue(rawCookies: String, key: String): String? {
        val pattern = Regex("""(?:^|;\s*)${Regex.escape(key)}=([^;]*)""")
        return pattern.find(rawCookies)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun buildAuthorizationHeader(cookieStr: String, origin: String): String? {
        val timestamp = System.currentTimeMillis() / 1000
        val schemes = mutableListOf<String>()
        fun computeHash(v: String): String {
            val digest = MessageDigest.getInstance("SHA-1").digest("$timestamp $v $origin".toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
        extractCookieValue(cookieStr, "SAPISID")?.let { schemes.add("SAPISIDHASH ${timestamp}_${computeHash(it)}") }
        extractCookieValue(cookieStr, "__Secure-1PAPISID")?.let { schemes.add("SAPISID1PHASH ${timestamp}_${computeHash(it)}") }
        extractCookieValue(cookieStr, "__Secure-3PAPISID")?.let { schemes.add("SAPISID3PHASH ${timestamp}_${computeHash(it)}") }
        return schemes.takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    private fun executeAuthenticatedInnerTube(urlStr: String, payload: JSONObject, cookieStr: String): String? {
        return try {
            val origin = if (urlStr.contains("music.youtube.com")) "https://music.youtube.com" else "https://www.youtube.com"
            val reqBuilder = Request.Builder()
                .url(urlStr)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", WEB_UA)
                .header("Origin", origin)
                .header("Referer", "$origin/")
                .header("X-Origin", origin)
                .header("X-Goog-Api-Format-Version", "2")
                .header("X-Goog-AuthUser", "0")
                .header("Cookie", cookieStr)
            buildAuthorizationHeader(cookieStr, origin)?.let { reqBuilder.header("Authorization", it) }
            TubeNetworkClient.executeWithFallback(reqBuilder.build()).use { resp ->
                if (resp.isSuccessful) resp.body?.string()
                else {
                    Log.w("TubeRepo", "auth InnerTube HTTP ${resp.code} for $urlStr")
                    null
                }
            }
        } catch (e: Exception) {
            Log.w("TubeRepo", "auth InnerTube error for $urlStr: ${e.message}")
            null
        }
    }

    // --- Player Adaptive Stream Parsing ---

    private fun parsePlayerJson(
        root: JSONObject,
        videoId: String,
        userAgent: String,
        preferAv1: Boolean
    ): VideoStreamDetails? {
        val status = root.optJSONObject("playabilityStatus")?.optString("status")
        if (status != "OK") return null
        val streamingData = root.optJSONObject("streamingData") ?: return null
        val hlsManifestUrl = streamingData.optString("hlsManifestUrl").takeIf { it.isNotBlank() }
        val adaptive = streamingData.optJSONArray("adaptiveFormats") ?: JSONArray()
        val progressive = streamingData.optJSONArray("formats") ?: JSONArray()

        var bestAudioUrl: String? = null
        var bestAudioScore = -1L
        val audioTracksById = mutableMapOf<String, Pair<Long, AudioTrackOption>>()
        for (i in 0 until adaptive.length()) {
            val f = adaptive.optJSONObject(i) ?: continue
            val mime = f.optString("mimeType")
            val url = f.optString("url")
            if (!mime.startsWith("audio/") || url.isBlank()) continue
            val bitrate = f.optLong("bitrate", 0L)
            val isM4a = mime.contains("mp4a")
            val score = bitrate + (if (isM4a) 25_000L else 15_000L)

            val trackObj = f.optJSONObject("audioTrack")
            val trackId = trackObj?.optString("id")?.takeIf { it.isNotBlank() } ?: "default"
            val displayName = trackObj?.optString("displayName")?.takeIf { it.isNotBlank() } ?: "Original"
            val isDefault = trackObj?.optBoolean("audioIsDefault", false) ?: (trackId == "default")
            val langCode = trackId.substringBefore(".").ifBlank { "orig" }

            val prevTrack = audioTracksById[trackId]
            if (prevTrack == null || score > prevTrack.first) {
                audioTracksById[trackId] = score to AudioTrackOption(
                    id = trackId,
                    languageCode = langCode,
                    displayName = displayName,
                    url = url,
                    bitrateBps = bitrate,
                    isDefault = isDefault
                )
            }

            if (isDefault && score > bestAudioScore) {
                bestAudioScore = score
                bestAudioUrl = url
            }
        }
        val audioTracks = audioTracksById.values
            .map { it.second }
            .sortedWith(compareByDescending<AudioTrackOption> { it.isDefault }.thenBy { it.displayName })
        if (bestAudioUrl == null) {
            bestAudioUrl = audioTracks.firstOrNull()?.url
        }

        val captionTracks = mutableListOf<CaptionTrackOption>()
        val rawCaptions = root.optJSONObject("captions")
            ?.optJSONObject("playerCaptionsTracklistRenderer")
            ?.optJSONArray("captionTracks")
        if (rawCaptions != null) {
            for (i in 0 until rawCaptions.length()) {
                val c = rawCaptions.optJSONObject(i) ?: continue
                val baseUrl = c.optString("baseUrl").trim()
                if (baseUrl.isBlank()) continue
                val vttUrl = if (baseUrl.contains("fmt=")) {
                    baseUrl.replace(Regex("""([?&])fmt=[^&]*""")) { "${it.groupValues[1]}fmt=vtt" }
                } else {
                    "$baseUrl&fmt=vtt"
                }
                val langCode = c.optString("languageCode", "").ifBlank { "und" }
                val nameObj = c.optJSONObject("name")
                val label = nameObj?.optString("simpleText")?.takeIf { it.isNotBlank() }
                    ?: readTextRuns(nameObj).ifBlank { langCode }
                val isAuto = c.optString("kind") == "asr"
                captionTracks.add(
                    CaptionTrackOption(
                        languageCode = langCode,
                        label = label,
                        url = vttUrl,
                        isAutoGenerated = isAuto
                    )
                )
            }
        }

        val byTier = mutableMapOf<String, VideoQualityOption>()
        for (i in 0 until adaptive.length()) {
            val f = adaptive.optJSONObject(i) ?: continue
            val mime = f.optString("mimeType")
            val url = f.optString("url")
            val h = f.optInt("height", 0)
            if (!mime.startsWith("video/") || url.isBlank() || h < 240) continue

            val w = f.optInt("width", (h * 16) / 9)
            val fps = f.optInt("fps", 30)
            val itag = f.optInt("itag", 0)
            val bitrate = f.optLong("bitrate", 0L)
            val isHdr = mime.contains("vp09.02") || mime.contains("vp9.2") || mime.contains("av01.0.09M.10") || mime.contains("av01.0.13M.10")
            val codec = when {
                mime.contains("av01") -> "AV1"
                mime.contains("vp9") || mime.contains("vp09") -> if (isHdr) "VP9 HDR" else "VP9"
                else -> "H.264"
            }
            val fpsBucket = if (fps >= 50) 60 else 30
            val tierKey = "${h}::$fpsBucket"
            val codecScore = scoreCodec(mime, preferAv1, isHdr) + (bitrate / 100_000L).toInt()
            val candidate = VideoQualityOption(
                itag = itag,
                height = h,
                width = w,
                fps = fps,
                codec = codec,
                tag = resolutionTag(h),
                label = "${h}p${if (fps >= 50) fps else ""}",
                bitrateBps = bitrate,
                videoUrl = url,
                audioUrl = bestAudioUrl,
                userAgent = userAgent,
                isMuxed = false
            )
            val prev = byTier[tierKey]
            val prevScore = if (prev != null) {
                scoreCodecName(prev.codec, preferAv1) + (prev.bitrateBps / 100_000L).toInt()
            } else Int.MIN_VALUE

            if (prev == null || codecScore > prevScore) {
                byTier[tierKey] = candidate
            }
        }

        val progressiveOptions = mutableListOf<VideoQualityOption>()
        for (i in 0 until progressive.length()) {
            val f = progressive.optJSONObject(i) ?: continue
            val url = f.optString("url")
            val h = f.optInt("height", 360)
            if (url.isBlank() || h < 144) continue
            progressiveOptions.add(
                VideoQualityOption(
                    itag = f.optInt("itag"),
                    height = h,
                    width = f.optInt("width", (h * 16) / 9),
                    fps = f.optInt("fps", 30),
                    codec = "MP4",
                    tag = resolutionTag(h),
                    label = "${h}p",
                    bitrateBps = f.optLong("bitrate", 0L),
                    videoUrl = url,
                    audioUrl = null,
                    userAgent = userAgent,
                    isMuxed = true
                )
            )
        }
        val sortedProgressive = progressiveOptions
            .distinctBy { "${it.height}::${it.fps}::${it.videoUrl}" }
            .sortedByDescending { it.height }

        val options = byTier.values.toMutableList()
        if (options.isEmpty() || bestAudioUrl == null) {
            options.addAll(sortedProgressive)
        }

        val sortedQualities = options
            .distinctBy { "${it.height}::${it.fps}::${it.isMuxed}" }
            .sortedWith(compareByDescending<VideoQualityOption> { it.height }.thenByDescending { it.fps }.thenByDescending { it.bitrateBps })

        val vd = root.optJSONObject("videoDetails") ?: JSONObject()
        val lengthSec = vd.optString("lengthSeconds", "0").toLongOrNull() ?: 0L
        val title = vd.optString("title", "Untitled")
        val author = vd.optString("author", "YouTube")
        val chId = vd.optString("channelId", "")
        val viewCountRaw = vd.optString("viewCount", "0").toLongOrNull() ?: 0L
        val thumbArr = vd.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        val bestThumb = if (thumbArr != null && thumbArr.length() > 0) {
            thumbArr.optJSONObject(thumbArr.length() - 1)?.optString("url")
        } else null

        val micro = root.optJSONObject("microformat")?.optJSONObject("playerMicroformatRenderer")
        val publishDate = micro?.optString("publishDate")?.takeIf { it.isNotBlank() }
            ?: micro?.optString("uploadDate")?.takeIf { it.isNotBlank() }
            ?: ""

        val item = VideoItem(
            id = videoId,
            title = title,
            channelName = author,
            channelId = chId,
            durationText = formatDuration(lengthSec),
            durationSec = lengthSec,
            viewCountText = if (viewCountRaw > 0) "${formatCount(viewCountRaw)} views" else "",
            publishedText = publishDate,
            thumbnailUrl = bestThumb ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            is4kHint = (sortedQualities.firstOrNull()?.height ?: 0) >= 2160
        )

        return VideoStreamDetails(
            video = item,
            description = vd.optString("shortDescription", ""),
            uploadDate = publishDate,
            maxHeight = sortedQualities.firstOrNull()?.height ?: 0,
            qualities = sortedQualities,
            fallbackQualities = sortedProgressive,
            audioTracks = audioTracks,
            captionTracks = captionTracks.distinctBy { "${it.languageCode}::${it.isAutoGenerated}" },
            hlsManifestUrl = hlsManifestUrl
        )
    }

    private fun scoreCodec(mime: String, preferAv1: Boolean, isHdr: Boolean): Int {
        val m = mime.lowercase()
        val base = when {
            preferAv1 && m.contains("av01") -> 130
            m.contains("vp9") || m.contains("vp09") -> 115
            m.contains("av01") -> 95
            m.contains("avc1") -> 85
            else -> 50
        }
        return base - (if (isHdr) 12 else 0)
    }

    private fun scoreCodecName(codec: String, preferAv1: Boolean): Int {
        return when {
            preferAv1 && codec == "AV1" -> 130
            codec == "VP9" -> 115
            codec == "AV1" -> 95
            codec == "H.264" -> 85
            codec == "VP9 HDR" -> 103
            else -> 50
        }
    }

    private fun resolutionTag(h: Int): String = when {
        h >= 2160 -> "4K"
        h >= 1440 -> "2K"
        h >= 1080 -> "FHD"
        h >= 720 -> "HD"
        else -> "SD"
    }

    private fun collectVideoRenderers(node: Any, out: MutableList<VideoItem>) {
        when (node) {
            is JSONObject -> {
                if (node.has("videoRenderer")) {
                    parseVideoRenderer(node.getJSONObject("videoRenderer"))?.let { out.add(it) }
                } else {
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        collectVideoRenderers(node.get(keys.next()), out)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectVideoRenderers(node.get(i), out)
                }
            }
        }
    }

    private fun parseVideoRenderer(r: JSONObject): VideoItem? {
        val id = r.optString("videoId").takeIf { it.length == 11 } ?: return null
        val title = readTextRuns(r.optJSONObject("title"))
            .ifBlank { readTextRuns(r.optJSONObject("headline")) }
            .ifBlank { return null }
        val channel = readTextRuns(r.optJSONObject("ownerText"))
            .ifBlank { readTextRuns(r.optJSONObject("longBylineText")) }
            .ifBlank { readTextRuns(r.optJSONObject("shortBylineText")) }
            .ifBlank { "YouTube" }
        val duration = readTextRuns(r.optJSONObject("lengthText"))
        val views = readTextRuns(r.optJSONObject("shortViewCountText"))
            .ifBlank { readTextRuns(r.optJSONObject("viewCountText")) }
        val published = readTextRuns(r.optJSONObject("publishedTimeText"))
        val thumbArr = r.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        val rawThumb = if (thumbArr != null && thumbArr.length() > 0) {
            thumbArr.optJSONObject(thumbArr.length() - 1)?.optString("url")
        } else null
        val thumb = rawThumb?.takeIf { it.isNotBlank() }?.let { normalizeHttpsUrl(it) }
        val badgesArr = r.optJSONArray("badges")
        var has4k = Regex("\\b4K\\b|2160", RegexOption.IGNORE_CASE).containsMatchIn(title)
        if (badgesArr != null) {
            for (i in 0 until badgesArr.length()) {
                val lbl = badgesArr.optJSONObject(i)?.optJSONObject("metadataBadgeRenderer")?.optString("label", "") ?: ""
                if (lbl.contains("4K", ignoreCase = true)) has4k = true
            }
        }
        val chId = r.optJSONObject("ownerText")
            ?.optJSONArray("runs")?.optJSONObject(0)
            ?.optJSONObject("navigationEndpoint")
            ?.optJSONObject("browseEndpoint")?.optString("browseId", "") ?: ""

        return VideoItem(
            id = id,
            title = title,
            channelName = channel,
            channelId = chId,
            durationText = duration,
            durationSec = parseDurationText(duration),
            viewCountText = views,
            publishedText = published,
            thumbnailUrl = thumb ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg",
            is4kHint = has4k
        )
    }

    private fun readTextRuns(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText")
        if (simple.isNotBlank()) return simple
        val runs = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text", "") ?: "")
        }
        return sb.toString().trim()
    }

    private fun fetchPlayerSession(videoId: String): Pair<String, Int>? {
        return try {
            val req = Request.Builder()
                .url("https://www.youtube.com/embed/$videoId")
                .header("User-Agent", WEB_UA)
                .get()
                .build()
            val html = TubeNetworkClient.executeWithFallback(req).use { resp ->
                if (resp.isSuccessful) resp.body?.string() else {
                    Log.w("TubeRepo", "fetchPlayerSession HTTP ${resp.code} for $videoId")
                    null
                }
            } ?: return null
            val vis = Regex("\"visitorData\":\"([^\"]+)\"").find(html)?.groupValues?.getOrNull(1) ?: ""
            val sts = Regex("\"STS\":(\\d+)").find(html)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 20000
            if (vis.isNotBlank()) vis to sts else null
        } catch (e: Exception) {
            Log.w("TubeRepo", "fetchPlayerSession error for $videoId: ${e.message}")
            null
        }
    }

    private fun postJson(
        urlStr: String,
        payload: JSONObject,
        userAgent: String,
        extraHeaders: Map<String, String> = emptyMap(),
        onForbidden: (() -> Unit)? = null
    ): String? {
        val bodyBytes = payload.toString()
        val reqBuilder = Request.Builder()
            .url(urlStr)
            .post(bodyBytes.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", userAgent)
        extraHeaders.forEach { (k, v) -> reqBuilder.header(k, v) }
        return try {
            TubeNetworkClient.executeWithFallback(reqBuilder.build()).use { resp ->
                if (resp.isSuccessful) {
                    resp.body?.string()
                } else {
                    if (resp.code == 403) onForbidden?.invoke()
                    Log.w("TubeRepo", "postJson HTTP ${resp.code} for $urlStr")
                    null
                }
            }
        } catch (e: Exception) {
            Log.w("TubeRepo", "postJson error for $urlStr: ${e.message}")
            null
        }
    }

    private fun formatDuration(sec: Long): String {
        if (sec <= 0L) return ""
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val s = sec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    private fun parseDurationText(txt: String): Long {
        val parts = txt.split(":").mapNotNull { it.trim().toLongOrNull() }
        return when (parts.size) {
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            2 -> parts[0] * 60 + parts[1]
            1 -> parts[0]
            else -> 0L
        }
    }

    suspend fun fetchSearchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext emptyList()
        val encoded = java.net.URLEncoder.encode(clean, "UTF-8")
        val raw = runCatching {
            val conn = (java.net.URL("https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&q=$encoded")
                .openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", WEB_UA)
            }
            try {
                if (conn.responseCode in 200..299) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else null
            } finally {
                conn.disconnect()
            }
        }.getOrNull() ?: return@withContext emptyList()

        val root = runCatching { JSONArray(raw) }.getOrNull() ?: return@withContext emptyList()
        val arr = root.optJSONArray(1) ?: return@withContext emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i).trim()
            if (s.isNotBlank()) out.add(s)
        }
        out.distinct().take(12)
    }

    private fun formatCount(n: Long): String = when {
        n >= 1_000_000_000L -> "${(n / 1_000_000_000.0).toString().take(3).removeSuffix(".0")}B"
        n >= 1_000_000L -> "%.1fM".format(n / 1_000_000.0).replace(".0M", "M")
        n >= 1_000L -> "%.1fK".format(n / 1_000.0).replace(".0K", "K")
        else -> n.toString()
    }
}
