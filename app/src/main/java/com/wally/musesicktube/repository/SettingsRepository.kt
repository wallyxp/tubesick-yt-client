package com.wally.musesicktube.repository

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.wally.musesicktube.model.MetroFontSizes
import com.wally.musesicktube.model.MetroThemeVariant
import com.wally.musesicktube.model.PanoramaHeaderMode
import com.wally.musesicktube.model.SubscribedChannel
import com.wally.musesicktube.model.VideoItem
import com.wally.musesicktube.model.VideoPlaylist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.round

class SettingsRepository(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("musesick_tube_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_VARIANT = "theme_variant"
        private const val KEY_ACCENT_COLOR = "custom_accent_color"
        private const val KEY_CUSTOM_WALLPAPER = "custom_wallpaper_path"
        private const val KEY_WALLPAPER_OPACITY = "wallpaper_opacity"
        private const val KEY_ANIMATIONS = "animations_enabled"
        private const val KEY_LIVE_TILES = "live_tiles_enabled"
        private const val KEY_LIVE_TILE_INTERVAL = "live_tile_interval_sec"
        private const val KEY_PANORAMA_MODE = "panorama_mode"
        private const val KEY_PANORAMA_CUSTOM = "panorama_custom_text"
        private const val KEY_MAX_HEIGHT = "default_max_height"
        private const val KEY_PREFER_AV1 = "prefer_av1"
        private const val KEY_BG_AUDIO = "background_audio_enabled"
        private const val KEY_AUTOPLAY_NEXT = "autoplay_next_enabled"
        private const val KEY_HAPTICS_ENABLED = "haptics_enabled"
        private const val KEY_AUTO_HIDE_BOTTOM_BAR = "auto_hide_bottom_bar"
        private const val KEY_MIXED_FEED_MODE = "mixed_feed_mode"
        private const val KEY_FONT_PANORAMA = "font_panorama"
        private const val KEY_FONT_PIVOT = "font_pivot"
        private const val KEY_FONT_SECTION = "font_section"
        private const val KEY_FONT_TILE = "font_tile"
        private const val KEY_FONT_LIST_TITLE = "font_list_title"
        private const val KEY_FONT_LIST_SUBTITLE = "font_list_subtitle"
        private const val KEY_HISTORY = "watch_history"
        private const val KEY_PLAYLISTS = "video_playlists"
        private const val KEY_LIKED = "liked_videos"
        private const val KEY_SUBS = "subscriptions"
        private const val KEY_RECENT_SEARCHES = "recent_searches"

        private const val KEY_ONBOARDING_DONE = "onboarding_completed"
        private const val KEY_FAV_CREATORS = "favorite_creators"
        private const val KEY_FAV_GENRES = "favorite_genres"

        private const val KEY_YT_COOKIE = "yt_cookie"
        private const val KEY_YT_USER_NAME = "yt_user_name"
        private const val KEY_YT_USER_HANDLE = "yt_user_handle"
        private const val KEY_YT_USER_AVATAR = "yt_user_avatar"
        private const val KEY_YT_LAST_SYNC = "yt_last_sync_ms"
        private const val KEY_SECRET_THEMES_UNLOCKED = "secret_themes_unlocked"

        const val DEFAULT_COBALT_COLOR = 0xFF1BA1E2.toInt()
    }

    fun isOnboardingCompleted(): Boolean = prefs.getBoolean(KEY_ONBOARDING_DONE, false)

    fun setOnboardingCompleted(done: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, done).apply()
    }

    fun getFavoriteCreators(): List<String> = decodeStringList(prefs.getString(KEY_FAV_CREATORS, null))

    fun saveFavoriteCreators(creators: List<String>) =
        encodeStringList(KEY_FAV_CREATORS, creators.map { it.trim() }.filter { it.isNotBlank() }.distinct())

    fun getFavoriteGenres(): List<String> = decodeStringList(prefs.getString(KEY_FAV_GENRES, null))

    fun saveFavoriteGenres(genres: List<String>) =
        encodeStringList(KEY_FAV_GENRES, genres.map { it.trim() }.filter { it.isNotBlank() }.distinct())

    fun getYtCookie(): String? = prefs.getString(KEY_YT_COOKIE, null)
    fun setYtCookie(cookie: String?) {
        prefs.edit().putString(KEY_YT_COOKIE, cookie).apply()
    }

    fun getYtUserName(): String? = prefs.getString(KEY_YT_USER_NAME, null)
    fun setYtUserName(name: String?) {
        prefs.edit().putString(KEY_YT_USER_NAME, name).apply()
    }

    fun getYtUserHandle(): String? = prefs.getString(KEY_YT_USER_HANDLE, null)
    fun setYtUserHandle(handle: String?) {
        prefs.edit().putString(KEY_YT_USER_HANDLE, handle).apply()
    }

    fun getYtUserAvatarUrl(): String? = prefs.getString(KEY_YT_USER_AVATAR, null)
    fun setYtUserAvatarUrl(url: String?) {
        prefs.edit().putString(KEY_YT_USER_AVATAR, url).apply()
    }

    fun getLastSyncTimeMs(): Long = prefs.getLong(KEY_YT_LAST_SYNC, 0L)
    fun setLastSyncTimeMs(ms: Long) {
        prefs.edit().putLong(KEY_YT_LAST_SYNC, ms).apply()
    }

    fun clearYtAccount() {
        prefs.edit()
            .remove(KEY_YT_COOKIE)
            .remove(KEY_YT_USER_NAME)
            .remove(KEY_YT_USER_HANDLE)
            .remove(KEY_YT_USER_AVATAR)
            .remove(KEY_YT_LAST_SYNC)
            .apply()
    }

    fun isSecretThemesUnlocked(): Boolean = prefs.getBoolean(KEY_SECRET_THEMES_UNLOCKED, false)

    fun setSecretThemesUnlocked(unlocked: Boolean) {
        prefs.edit().putBoolean(KEY_SECRET_THEMES_UNLOCKED, unlocked).apply()
    }

    fun getThemeVariant(): MetroThemeVariant {
        val variant = MetroThemeVariant.fromId(prefs.getString(KEY_VARIANT, MetroThemeVariant.CUSTOM_COLOR.id))
        if (!isSecretThemesUnlocked() && (variant == MetroThemeVariant.AQUA || variant == MetroThemeVariant.KENJI)) {
            return MetroThemeVariant.WIN81_PURPLE
        }
        return variant
    }

    fun setThemeVariant(variant: MetroThemeVariant) {
        prefs.edit().putString(KEY_VARIANT, variant.id).apply()
    }

    fun getCustomAccentColor(): Int = prefs.getInt(KEY_ACCENT_COLOR, DEFAULT_COBALT_COLOR)

    fun setCustomAccentColor(argb: Int) {
        prefs.edit().putInt(KEY_ACCENT_COLOR, argb).apply()
    }

    fun getCustomWallpaperPath(): String? = prefs.getString(KEY_CUSTOM_WALLPAPER, null)

    fun setCustomWallpaperPath(path: String?) {
        prefs.edit().putString(KEY_CUSTOM_WALLPAPER, path).apply()
    }

    suspend fun saveCustomWallpaper(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val dest = File(context.filesDir, "metro_custom_wallpaper.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            }
            dest.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun getWallpaperOpacity(): Float = prefs.getFloat(KEY_WALLPAPER_OPACITY, 0.42f).coerceIn(0f, 1f)

    fun setWallpaperOpacity(opacity: Float) {
        prefs.edit().putFloat(KEY_WALLPAPER_OPACITY, opacity.coerceIn(0f, 1f)).apply()
    }

    fun isAnimationsEnabled(): Boolean = prefs.getBoolean(KEY_ANIMATIONS, true)

    fun setAnimationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ANIMATIONS, enabled).apply()
    }

    fun isLiveTilesEnabled(): Boolean = prefs.getBoolean(KEY_LIVE_TILES, true)

    fun setLiveTilesEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LIVE_TILES, enabled).apply()
    }

    fun getLiveTileIntervalSec(): Float =
        prefs.getFloat(KEY_LIVE_TILE_INTERVAL, 5.0f).coerceIn(1.0f, 15.0f)

    fun setLiveTileIntervalSec(seconds: Float) {
        val rounded = (round(seconds * 10f) / 10f).coerceIn(1.0f, 15.0f)
        prefs.edit().putFloat(KEY_LIVE_TILE_INTERVAL, rounded).apply()
    }

    fun getPanoramaHeaderMode(): PanoramaHeaderMode =
        PanoramaHeaderMode.fromString(prefs.getString(KEY_PANORAMA_MODE, PanoramaHeaderMode.BRAND.name))

    fun setPanoramaHeaderMode(mode: PanoramaHeaderMode) {
        prefs.edit().putString(KEY_PANORAMA_MODE, mode.name).apply()
    }

    fun getPanoramaCustomText(): String = prefs.getString(KEY_PANORAMA_CUSTOM, "") ?: ""

    fun setPanoramaCustomText(text: String) {
        prefs.edit().putString(KEY_PANORAMA_CUSTOM, text).apply()
    }

    fun getDefaultMaxHeight(): Int = prefs.getInt(KEY_MAX_HEIGHT, 2160)

    fun setDefaultMaxHeight(height: Int) {
        prefs.edit().putInt(KEY_MAX_HEIGHT, height.coerceIn(360, 2160)).apply()
    }

    fun isPreferAv1(): Boolean = prefs.getBoolean(KEY_PREFER_AV1, false)

    fun setPreferAv1(prefer: Boolean) {
        prefs.edit().putBoolean(KEY_PREFER_AV1, prefer).apply()
    }

    fun isBackgroundAudioEnabled(): Boolean = prefs.getBoolean(KEY_BG_AUDIO, true)

    fun setBackgroundAudioEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BG_AUDIO, enabled).apply()
    }

    fun isAutoplayNextEnabled(): Boolean = prefs.getBoolean(KEY_AUTOPLAY_NEXT, false)

    fun setAutoplayNextEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTOPLAY_NEXT, enabled).apply()
    }

    fun isHapticsEnabled(): Boolean = prefs.getBoolean(KEY_HAPTICS_ENABLED, true)

    fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, enabled).apply()
    }

    fun isAutoHideBottomBarEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_HIDE_BOTTOM_BAR, false)

    fun setAutoHideBottomBarEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_HIDE_BOTTOM_BAR, enabled).apply()
    }

    fun isMixedFeedMode(): Boolean = prefs.getBoolean(KEY_MIXED_FEED_MODE, false)

    fun setMixedFeedMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MIXED_FEED_MODE, enabled).apply()
    }

    fun getFontSizes(): MetroFontSizes {
        val def = MetroFontSizes.Default
        return MetroFontSizes(
            panoramaSp = prefs.getInt(KEY_FONT_PANORAMA, def.panoramaSp),
            pivotSp = prefs.getInt(KEY_FONT_PIVOT, def.pivotSp),
            sectionSp = prefs.getInt(KEY_FONT_SECTION, def.sectionSp),
            tileSp = prefs.getInt(KEY_FONT_TILE, def.tileSp),
            listTitleSp = prefs.getInt(KEY_FONT_LIST_TITLE, def.listTitleSp),
            listSubtitleSp = prefs.getInt(KEY_FONT_LIST_SUBTITLE, def.listSubtitleSp)
        ).clamped()
    }

    fun setFontSizes(sizes: MetroFontSizes) {
        val clamped = sizes.clamped()
        prefs.edit()
            .putInt(KEY_FONT_PANORAMA, clamped.panoramaSp)
            .putInt(KEY_FONT_PIVOT, clamped.pivotSp)
            .putInt(KEY_FONT_SECTION, clamped.sectionSp)
            .putInt(KEY_FONT_TILE, clamped.tileSp)
            .putInt(KEY_FONT_LIST_TITLE, clamped.listTitleSp)
            .putInt(KEY_FONT_LIST_SUBTITLE, clamped.listSubtitleSp)
            .apply()
    }

    fun getHistory(): List<VideoItem> = decodeVideosFromString(prefs.getString(KEY_HISTORY, null))
    fun saveHistory(list: List<VideoItem>) = encodeVideosToKey(KEY_HISTORY, list.take(60))

    fun getPlaylists(): List<VideoPlaylist> {
        val raw = prefs.getString(KEY_PLAYLISTS, null)
        if (raw.isNullOrBlank()) {
            // Migrate any previously saved items cleanly into a default "favorites queue" playlist
            val legacy = decodeVideosFromString(prefs.getString("watch_later", null))
            val initial = if (legacy.isNotEmpty()) {
                listOf(
                    VideoPlaylist(
                        id = "pl_default",
                        title = "favorites mix",
                        videos = legacy,
                        thumbnailUrl = legacy.firstOrNull()?.thumbnailUrl
                    )
                )
            } else emptyList()
            if (initial.isNotEmpty()) savePlaylists(initial)
            return initial
        }
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val title = obj.optString("title").ifBlank { "untitled playlist" }
                val videos = decodeVideosArray(obj.optJSONArray("videos"))
                VideoPlaylist(
                    id = id,
                    title = title,
                    videos = videos,
                    isSyncedFromYouTube = obj.optBoolean("isSyncedFromYouTube", false),
                    thumbnailUrl = obj.optString("thumbnailUrl").takeIf { it.isNotBlank() }
                        ?: videos.firstOrNull()?.thumbnailUrl
                )
            }
        }.getOrDefault(emptyList())
    }

    fun savePlaylists(playlists: List<VideoPlaylist>) {
        val arr = JSONArray()
        playlists.forEach { pl ->
            arr.put(JSONObject().apply {
                put("id", pl.id)
                put("title", pl.title)
                put("isSyncedFromYouTube", pl.isSyncedFromYouTube)
                if (!pl.thumbnailUrl.isNullOrBlank()) put("thumbnailUrl", pl.thumbnailUrl)
                put("videos", encodeVideosArray(pl.videos))
            })
        }
        prefs.edit().putString(KEY_PLAYLISTS, arr.toString()).apply()
    }

    fun createLocalPlaylist(title: String, initialVideo: VideoItem? = null): List<VideoPlaylist> {
        val clean = title.trim().ifBlank { "new playlist" }
        val current = getPlaylists().toMutableList()
        val pl = VideoPlaylist(
            id = "pl_${UUID.randomUUID().toString().take(8)}",
            title = clean,
            videos = listOfNotNull(initialVideo),
            isSyncedFromYouTube = false,
            thumbnailUrl = initialVideo?.thumbnailUrl
        )
        current.add(0, pl)
        savePlaylists(current)
        return current
    }

    fun replacePlaylistId(oldId: String, newId: String): List<VideoPlaylist> {
        val updated = getPlaylists().map { pl ->
            if (pl.id == oldId) {
                pl.copy(id = newId, isSyncedFromYouTube = newId.startsWith("yt_sync_"))
            } else pl
        }
        savePlaylists(updated)
        return updated
    }

    fun syncYouTubePlaylists(remotePlaylists: List<VideoPlaylist>): List<VideoPlaylist> {
        val local = getPlaylists().filterNot { it.isSyncedFromYouTube || it.id.startsWith("yt_sync_") }
        val synced = remotePlaylists.map { remote ->
            val syncId = if (remote.id.startsWith("yt_sync_")) remote.id else "yt_sync_${remote.id}"
            remote.copy(id = syncId, isSyncedFromYouTube = true)
        }
        val merged = (local + synced).distinctBy { it.id }
        savePlaylists(merged)
        return merged
    }

    fun removeSyncedYouTubePlaylists(): List<VideoPlaylist> {
        val remaining = getPlaylists().filterNot { it.isSyncedFromYouTube || it.id.startsWith("yt_sync_") }
        savePlaylists(remaining)
        return remaining
    }

    fun getLiked(): List<VideoItem> = decodeVideosFromString(prefs.getString(KEY_LIKED, null))
    fun saveLiked(list: List<VideoItem>) = encodeVideosToKey(KEY_LIKED, list)

    fun getSubscriptions(): List<SubscribedChannel> {
        val raw = prefs.getString(KEY_SUBS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                SubscribedChannel(
                    name = obj.optString("name"),
                    channelId = obj.optString("channelId"),
                    sampleThumbnail = obj.optString("sampleThumbnail")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveSubscriptions(list: List<SubscribedChannel>) {
        val arr = JSONArray()
        list.forEach { ch ->
            arr.put(JSONObject().apply {
                put("name", ch.name)
                put("channelId", ch.channelId)
                put("sampleThumbnail", ch.sampleThumbnail)
            })
        }
        prefs.edit().putString(KEY_SUBS, arr.toString()).apply()
    }

    fun getRecentSearches(): List<String> {
        val raw = prefs.getString(KEY_RECENT_SEARCHES, null) ?: return listOf(
            "4k hdr 60fps nature",
            "cyberpunk ambient 4k",
            "official music video 4k",
            "oled 4k black demo"
        )
        return decodeStringList(raw)
    }

    fun saveRecentSearches(queries: List<String>) = encodeStringList(KEY_RECENT_SEARCHES, queries.take(12))

    private fun decodeStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun encodeStringList(key: String, list: List<String>) {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    private fun decodeVideosFromString(raw: String?): List<VideoItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { decodeVideosArray(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    private fun decodeVideosArray(arr: JSONArray?): List<VideoItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id")
            if (id.isBlank()) return@mapNotNull null
            VideoItem(
                id = id,
                title = o.optString("title"),
                channelName = o.optString("channelName"),
                channelId = o.optString("channelId"),
                durationText = o.optString("durationText"),
                durationSec = o.optLong("durationSec"),
                viewCountText = o.optString("viewCountText"),
                publishedText = o.optString("publishedText"),
                thumbnailUrl = o.optString("thumbnailUrl", "https://i.ytimg.com/vi/$id/hqdefault.jpg"),
                is4kHint = o.optBoolean("is4kHint", false)
            )
        }
    }

    private fun encodeVideosToKey(key: String, list: List<VideoItem>) {
        prefs.edit().putString(key, encodeVideosArray(list).toString()).apply()
    }

    private fun encodeVideosArray(list: List<VideoItem>): JSONArray {
        val arr = JSONArray()
        list.forEach { v ->
            arr.put(JSONObject().apply {
                put("id", v.id)
                put("title", v.title)
                put("channelName", v.channelName)
                put("channelId", v.channelId)
                put("durationText", v.durationText)
                put("durationSec", v.durationSec)
                put("viewCountText", v.viewCountText)
                put("publishedText", v.publishedText)
                put("thumbnailUrl", v.thumbnailUrl)
                put("is4kHint", v.is4kHint)
            })
        }
        return arr
    }
}
