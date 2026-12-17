package com.wally.musesicktube.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val htmlUrl: String
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(val currentVersion: String) : AppUpdateState
    data class UpdateAvailable(val release: AppReleaseInfo) : AppUpdateState
    data class Downloading(
        val release: AppReleaseInfo,
        val bytesDownloaded: Long,
        val totalBytes: Long
    ) : AppUpdateState
    data class ReadyToInstall(val release: AppReleaseInfo, val apkFile: File) : AppUpdateState
    data class Error(val message: String) : AppUpdateState
}

class AppUpdateRepository {

    companion object {
        const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/wallyxp/tubesick-yt-client/releases/latest"
        const val RELEASES_LIST_URL =
            "https://api.github.com/repos/wallyxp/tubesick-yt-client/releases?per_page=5"

        fun normalizeVersion(raw: String): String {
            return raw.trim().removePrefix("v").removePrefix("V").trim()
        }

        /**
         * Returns > 0 if [remote] is newer than [current], 0 if equal, < 0 if older.
         * Handles zero-padded numeric segments like "1.002" vs "1.003" as well as semver.
         */
        fun compareVersions(remote: String, current: String): Int {
            val rNorm = normalizeVersion(remote)
            val cNorm = normalizeVersion(current)
            if (rNorm == cNorm) return 0

            val rParts = rNorm.split(".", "-", "_").mapNotNull { seg ->
                val digits = seg.takeWhile { it.isDigit() }
                digits.toIntOrNull()
            }
            val cParts = cNorm.split(".", "-", "_").mapNotNull { seg ->
                val digits = seg.takeWhile { it.isDigit() }
                digits.toIntOrNull()
            }

            if (rParts.isEmpty() || cParts.isEmpty()) {
                return rNorm.compareTo(cNorm)
            }

            val maxLen = maxOf(rParts.size, cParts.size)
            for (i in 0 until maxLen) {
                val rVal = rParts.getOrElse(i) { 0 }
                val cVal = cParts.getOrElse(i) { 0 }
                if (rVal != cVal) return rVal.compareTo(cVal)
            }
            return 0
        }

        fun parseReleaseJson(json: JSONObject): AppReleaseInfo? {
            if (json.optBoolean("draft", false)) return null
            val tagName = json.optString("tag_name", "").trim()
            if (tagName.isBlank()) return null

            val assets = json.optJSONArray("assets") ?: JSONArray()
            var apkUrl = ""
            var apkName = ""
            var apkSize = 0L

            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url", "")
                    apkName = name
                    apkSize = asset.optLong("size", 0L)
                    break
                }
            }

            if (apkUrl.isBlank()) return null

            val versionName = normalizeVersion(tagName)
            val title = json.optString("name", "").trim().ifBlank { "Tubesick $versionName" }
            val notes = json.optString("body", "").trim()
            val htmlUrl = json.optString("html_url", "")

            return AppReleaseInfo(
                tagName = tagName,
                versionName = versionName,
                releaseTitle = title,
                releaseNotes = notes,
                apkDownloadUrl = apkUrl,
                apkFileName = apkName,
                apkSizeBytes = apkSize,
                htmlUrl = htmlUrl
            )
        }
    }

    private val downloadClient by lazy {
        TubeNetworkClient.okHttpClient.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    suspend fun checkForUpdates(currentVersion: String): Result<AppReleaseInfo?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val latestRelease = fetchLatestRelease()
                    ?: throw IllegalStateException("No releases with an APK asset were found.")
                if (compareVersions(latestRelease.versionName, currentVersion) > 0) {
                    latestRelease
                } else {
                    null
                }
            }
        }

    private fun fetchLatestRelease(): AppReleaseInfo? {
        val request = Request.Builder()
            .url(LATEST_RELEASE_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Tubesick-Android")
            .build()

        TubeNetworkClient.okHttpClient.newCall(request).execute().use { response ->
            if (response.isSuccessful) {
                val body = response.body?.string() ?: return null
                return parseReleaseJson(JSONObject(body))
            }
            if (response.code != 404) {
                throw IllegalStateException("GitHub API returned HTTP ${response.code}")
            }
        }

        // Fallback to /releases list if /releases/latest returns 404 (e.g., prerelease-only)
        val listRequest = Request.Builder()
            .url(RELEASES_LIST_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Tubesick-Android")
            .build()

        TubeNetworkClient.okHttpClient.newCall(listRequest).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("GitHub API returned HTTP ${response.code}")
            }
            val body = response.body?.string() ?: return null
            val array = JSONArray(body)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val parsed = parseReleaseJson(obj)
                if (parsed != null) return parsed
            }
            return null
        }
    }

    suspend fun downloadApk(
        release: AppReleaseInfo,
        updatesDir: File,
        onProgress: (bytesDownloaded: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (!updatesDir.exists()) updatesDir.mkdirs()

            // Clean up any stale APKs or partial downloads
            updatesDir.listFiles()?.forEach { existing ->
                if (existing.isFile) existing.delete()
            }

            val sanitizedVersion = release.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val targetFile = File(updatesDir, "tubesick-$sanitizedVersion.apk")
            val tempFile = File(updatesDir, "tubesick-$sanitizedVersion.apk.part")

            val request = Request.Builder()
                .url(release.apkDownloadUrl)
                .header("User-Agent", "Tubesick-Android")
                .build()

            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Download failed with HTTP ${response.code}")
                }
                val body = response.body ?: throw IllegalStateException("Empty download body")
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastReported = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (downloaded - lastReported >= 64 * 1024) {
                                lastReported = downloaded
                                onProgress(downloaded, totalBytes)
                            }
                        }
                        output.flush()
                        onProgress(downloaded, totalBytes)
                    }
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            targetFile
        }
    }
}
