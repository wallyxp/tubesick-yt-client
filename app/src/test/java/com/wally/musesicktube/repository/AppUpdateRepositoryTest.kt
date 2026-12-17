package com.wally.musesicktube.repository

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateRepositoryTest {

    @Test
    fun compareVersions_handlesPaddedAndSemverVersions() {
        assertTrue(AppUpdateRepository.compareVersions("1.003", "1.002") > 0)
        assertTrue(AppUpdateRepository.compareVersions("v1.003", "1.002") > 0)
        assertTrue(AppUpdateRepository.compareVersions("1.010", "1.002") > 0)
        assertTrue(AppUpdateRepository.compareVersions("2.000", "1.999") > 0)
        assertEquals(0, AppUpdateRepository.compareVersions("v1.002", "1.002"))
        assertTrue(AppUpdateRepository.compareVersions("1.001", "1.002") < 0)
    }

    @Test
    fun parseReleaseJson_extractsApkAssetAndMetadata() {
        val json = JSONObject().apply {
            put("tag_name", "1.003")
            put("name", "Tubesick 1.003")
            put("body", "Added in-app updater")
            put("html_url", "https://github.com/wallyxp/tubesick-yt-client/releases/tag/1.003")
            put("draft", false)
            put("assets", JSONArray().apply {
                put(JSONObject().apply {
                    put("name", "app-release.apk")
                    put("browser_download_url", "https://github.com/wallyxp/tubesick-yt-client/releases/download/1.003/app-release.apk")
                    put("size", 12345678L)
                })
            })
        }

        val release = AppUpdateRepository.parseReleaseJson(json)
        assertNotNull(release)
        assertEquals("1.003", release!!.versionName)
        assertEquals("Tubesick 1.003", release.releaseTitle)
        assertEquals("Added in-app updater", release.releaseNotes)
        assertEquals("app-release.apk", release.apkFileName)
        assertEquals(12345678L, release.apkSizeBytes)
    }

    @Test
    fun parseReleaseJson_skipsDraftOrMissingApk() {
        val draftJson = JSONObject().apply {
            put("tag_name", "1.003")
            put("draft", true)
            put("assets", JSONArray().apply {
                put(JSONObject().apply {
                    put("name", "app-release.apk")
                    put("browser_download_url", "https://example.com/app-release.apk")
                })
            })
        }
        assertNull(AppUpdateRepository.parseReleaseJson(draftJson))

        val noApkJson = JSONObject().apply {
            put("tag_name", "1.003")
            put("draft", false)
            put("assets", JSONArray().apply {
                put(JSONObject().apply {
                    put("name", "source.zip")
                    put("browser_download_url", "https://example.com/source.zip")
                })
            })
        }
        assertNull(AppUpdateRepository.parseReleaseJson(noApkJson))
    }
}
