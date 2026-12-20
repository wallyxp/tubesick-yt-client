package com.wally.musesicktube

import androidx.media3.common.C
import com.wally.musesicktube.model.GreetingHelper
import com.wally.musesicktube.model.MetroFontSizes
import com.wally.musesicktube.model.MetroThemeVariant
import com.wally.musesicktube.model.PanoramaHeaderMode
import com.wally.musesicktube.model.SearchCategory
import com.wally.musesicktube.model.TubesickCatalog
import com.wally.musesicktube.player.ChunkProfile
import com.wally.musesicktube.player.ChunkedYouTubeDataSource
import com.wally.musesicktube.player.SubtitleParser
import com.wally.musesicktube.repository.YouTubeVideoRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TubeModelsAndParserTest {

    @Test
    fun extractVideoIdFromInput_parsesValidIdsAndUrls() {
        val repo = YouTubeVideoRepository()
        assertEquals("NNS5Piu-EII", repo.extractVideoIdFromInput("NNS5Piu-EII"))
        assertEquals("NNS5Piu-EII", repo.extractVideoIdFromInput("  NNS5Piu-EII  "))
        assertEquals("NNS5Piu-EII", repo.extractVideoIdFromInput("https://www.youtube.com/watch?v=NNS5Piu-EII"))
        assertEquals("NNS5Piu-EII", repo.extractVideoIdFromInput("https://youtu.be/NNS5Piu-EII?t=42"))
        assertEquals("NNS5Piu-EII", repo.extractVideoIdFromInput("https://www.youtube.com/shorts/NNS5Piu-EII"))
        assertEquals("NNS5Piu-EII", repo.extractVideoIdFromInput("https://www.youtube.com/embed/NNS5Piu-EII"))
        assertEquals("NNS5Piu-EII", repo.extractVideoIdFromInput("https://www.youtube.com/live/NNS5Piu-EII?feature=share"))
        assertNull(repo.extractVideoIdFromInput("4k hdr nature demo"))
        assertNull(repo.extractVideoIdFromInput("tooShort"))
    }

    @Test
    fun metroFontSizes_clampedRespectsBounds() {
        val tiny = MetroFontSizes(
            panoramaSp = 5,
            pivotSp = 2,
            sectionSp = 1,
            tileSp = 3,
            listTitleSp = 4,
            listSubtitleSp = 1
        ).clamped()
        assertEquals(28, tiny.panoramaSp)
        assertEquals(18, tiny.pivotSp)
        assertEquals(16, tiny.sectionSp)
        assertEquals(11, tiny.tileSp)
        assertEquals(12, tiny.listTitleSp)
        assertEquals(10, tiny.listSubtitleSp)

        val huge = MetroFontSizes(
            panoramaSp = 200,
            pivotSp = 150,
            sectionSp = 100,
            tileSp = 90,
            listTitleSp = 90,
            listSubtitleSp = 80
        ).clamped()
        assertEquals(96, huge.panoramaSp)
        assertEquals(72, huge.pivotSp)
        assertEquals(56, huge.sectionSp)
        assertEquals(36, huge.tileSp)
        assertEquals(38, huge.listTitleSp)
        assertEquals(30, huge.listSubtitleSp)
    }

    @Test
    fun metroThemeVariant_fromIdResolvesKnownAndFallback() {
        assertEquals(MetroThemeVariant.KENJI, MetroThemeVariant.fromId("kenji"))
        assertEquals(MetroThemeVariant.AQUA, MetroThemeVariant.fromId("AQUA"))
        assertEquals(MetroThemeVariant.CUSTOM_COLOR, MetroThemeVariant.fromId("unknown_id"))
        assertEquals(MetroThemeVariant.CUSTOM_COLOR, MetroThemeVariant.fromId(null))
    }

    @Test
    fun greetingHelper_mapsAllHoursCleanly() {
        assertEquals("good morning", GreetingHelper.getClaudeGreeting(8, seed = 0))
        assertEquals("good afternoon", GreetingHelper.getClaudeGreeting(14, seed = 0))
        assertEquals("good evening", GreetingHelper.getClaudeGreeting(19, seed = 0))
        assertEquals("hello night owl", GreetingHelper.getClaudeGreeting(2, seed = 0))
        assertEquals("hello night owl, wally", GreetingHelper.getClaudeGreeting(2, name = "Wally", seed = 0))
    }

    @Test
    fun chunkProfile_rampsFromSmallStartupToSteadyChunks() {
        assertEquals(512L * 1024L, ChunkProfile.VIDEO.sizeForChunk(0))
        assertEquals(1024L * 1024L, ChunkProfile.VIDEO.sizeForChunk(1))
        assertEquals(2L * 1024L * 1024L, ChunkProfile.VIDEO.sizeForChunk(2))
        assertEquals(2L * 1024L * 1024L, ChunkProfile.VIDEO.sizeForChunk(10))

        assertEquals(256L * 1024L, ChunkProfile.AUDIO.sizeForChunk(0))
        assertEquals(512L * 1024L, ChunkProfile.AUDIO.sizeForChunk(1))
    }

    @Test
    fun chunkedDataSource_parsesContentRangeTotals() {
        assertEquals(184930221L, ChunkedYouTubeDataSource.parseContentRangeTotal("bytes 0-524287/184930221"))
        assertEquals(C.LENGTH_UNSET.toLong(), ChunkedYouTubeDataSource.parseContentRangeTotal("bytes 0-524287/*"))
        assertEquals(C.LENGTH_UNSET.toLong(), ChunkedYouTubeDataSource.parseContentRangeTotal(null))
        assertEquals(C.LENGTH_UNSET.toLong(), ChunkedYouTubeDataSource.parseContentRangeTotal("invalid"))
    }

    @Test
    fun tubesickCatalog_hasCreatorsAndGenres() {
        assertEquals("tubesick", PanoramaHeaderMode.BRAND.label)
        assertEquals(listOf("all", "videos", "channels"), SearchCategory.entries.map { it.label })
        org.junit.Assert.assertTrue(TubesickCatalog.CREATORS.size >= 15)
        org.junit.Assert.assertTrue(TubesickCatalog.VIDEO_GENRES.size >= 10)
    }

    @Test
    fun subtitleParser_parsesVttWithTagsEntitiesAndTiming() {
        val vtt = """
            WEBVTT
            Kind: captions
            Language: en

            00:00:01.360 --> 00:00:03.040 align:start position:0%
            [♪ ♪ ♪]

            00:00:03.040 --> 00:00:05.500
            We're <c>no</c> strangers
            &amp; to love
        """.trimIndent()
        val cues = SubtitleParser.parse(vtt)
        assertEquals(2, cues.size)
        assertEquals(1360L, cues[0].startMs)
        assertEquals(3040L, cues[0].endMs)
        assertEquals("[♪ ♪ ♪]", cues[0].text)
        assertEquals("We're no strangers\n& to love", cues[1].text)
        assertEquals("[♪ ♪ ♪]", SubtitleParser.activeTextAt(cues, 2000L))
        assertNull(SubtitleParser.activeTextAt(cues, 500L))
        assertEquals("We're no strangers\n& to love", SubtitleParser.activeTextAt(cues, 4000L))
    }

    @Test
    fun subtitleParser_parsesLegacyAndFormat3XmlTimedText() {
        val legacy = """<?xml version="1.0" encoding="utf-8" ?><transcript>
            <text start="1.36" dur="1.68">hello &amp;#39;world&amp;#39;</text>
            <text start="4.5" dur="2.0">second line</text>
        </transcript>"""
        val legacyCues = SubtitleParser.parse(legacy)
        assertEquals(2, legacyCues.size)
        assertEquals(1360L, legacyCues[0].startMs)
        assertEquals(3040L, legacyCues[0].endMs)
        assertEquals("hello 'world'", legacyCues[0].text)
        assertEquals("second line", legacyCues[1].text)

        val format3 = """<?xml version="1.0" encoding="utf-8" ?><timedtext format="3">
            <body><p t="1360" d="1680">hello <s>there</s></p></body>
        </timedtext>"""
        val format3Cues = SubtitleParser.parse(format3)
        assertEquals(1, format3Cues.size)
        assertEquals(1360L, format3Cues[0].startMs)
        assertEquals(3040L, format3Cues[0].endMs)
        assertEquals("hello there", format3Cues[0].text)
    }

    @Test
    fun youtubeRepository_normalizesChannelAvatars() {
        val repo = YouTubeVideoRepository()
        assertEquals(
            "https://yt3.googleusercontent.com/abc=s176-c-k-c0x00ffffff-no-rj",
            repo.normalizeAvatarUrl("//yt3.googleusercontent.com/abc=s48-c-k-c0x00ffffff-no-rj")
        )
        assertEquals("", repo.normalizeAvatarUrl(null))
    }
}
