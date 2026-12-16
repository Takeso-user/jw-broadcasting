package pl.sergiuszmalcew.jwvideo

import pl.sergiuszmalcew.jwvideo.data.HttpTextResponse
import pl.sergiuszmalcew.jwvideo.data.JwApiClient
import pl.sergiuszmalcew.jwvideo.data.LanguageItem
import pl.sergiuszmalcew.jwvideo.data.MediaFile
import pl.sergiuszmalcew.jwvideo.data.MediaImageSizes
import pl.sergiuszmalcew.jwvideo.data.MediaImages
import pl.sergiuszmalcew.jwvideo.data.MediaItem
import pl.sergiuszmalcew.jwvideo.data.SubtitleInfo
import pl.sergiuszmalcew.jwvideo.data.dedupeMedia
import pl.sergiuszmalcew.jwvideo.data.filterPlayableVideos
import pl.sergiuszmalcew.jwvideo.data.formatDuration
import pl.sergiuszmalcew.jwvideo.data.getBestImage
import pl.sergiuszmalcew.jwvideo.data.getSubtitleUrl
import pl.sergiuszmalcew.jwvideo.data.getVideoStreams
import pl.sergiuszmalcew.jwvideo.data.parseWebVtt
import pl.sergiuszmalcew.jwvideo.data.pickStreamByQuality
import pl.sergiuszmalcew.jwvideo.data.sortLanguagesWithPopular
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JwApiClientTest {

    @Test
    fun formatDuration_formatsSecondsMinutesAndHours() {
        assertEquals("0:00", formatDuration(-5.0))
        assertEquals("0:00", formatDuration(Double.NaN))
        assertEquals("0:45", formatDuration(45.0))
        assertEquals("2:05", formatDuration(125.0))
        assertEquals("1:01:01", formatDuration(3661.0))
    }

    @Test
    fun filterPlayableVideos_removesNonVideoItems() {
        val list = listOf(
            MediaItem(guid = "1", type = "video"),
            MediaItem(guid = "2", type = "audio"),
            MediaItem(guid = "3", type = null),
        )
        val filtered = filterPlayableVideos(list)
        assertEquals(listOf("1", "3"), filtered.map { it.guid })
    }

    @Test
    fun getBestImage_respectsHeroVsCardPreferences() {
        val images = MediaImages(
            pnr = MediaImageSizes(lg = "https://cdn/pnr-lg.jpg", sm = "https://cdn/pnr-sm.jpg"),
            wss = MediaImageSizes(sm = "https://cdn/wss-sm.jpg", lg = "https://cdn/wss-lg.jpg"),
        )
        assertEquals("https://cdn/pnr-lg.jpg", getBestImage(images, preferHero = true))
        assertEquals("https://cdn/wss-sm.jpg", getBestImage(images, preferHero = false))
        assertNull(getBestImage(null, false))
    }

    @Test
    fun getVideoStreams_deduplicatesPrefersNonBurnedSubtitlesAndSortsDesc() {
        val media = MediaItem(
            files = listOf(
                MediaFile(label = "480p", frameHeight = 480, progressiveDownloadURL = "https://cdn/480-sub.mp4", subtitled = true),
                MediaFile(label = "480p", frameHeight = 480, progressiveDownloadURL = "https://cdn/480.mp4", subtitled = false),
                MediaFile(label = "720p", frameHeight = 720, progressiveDownloadURL = "https://cdn/720.mp4", subtitled = false, subtitles = SubtitleInfo("https://cdn/720.vtt")),
                MediaFile(label = "mp3", mimetype = "audio/mp3", progressiveDownloadURL = "https://cdn/a.mp3"),
            ),
        )
        val streams = getVideoStreams(media)
        assertEquals(listOf("720p", "480p"), streams.map { it.label })
        assertEquals("https://cdn/480.mp4", streams[1].progressiveDownloadURL)
        assertEquals("https://cdn/720.vtt", getSubtitleUrl(media, streams[0]))
    }

    @Test
    fun pickStreamByQuality_picksAutoExactOrClosest() {
        val streams = listOf(
            MediaFile(label = "720p", frameHeight = 720, progressiveDownloadURL = "u720"),
            MediaFile(label = "480p", frameHeight = 480, progressiveDownloadURL = "u480"),
            MediaFile(label = "240p", frameHeight = 240, progressiveDownloadURL = "u240"),
        )
        assertEquals("720p", pickStreamByQuality(streams, "auto")?.label)
        assertEquals("480p", pickStreamByQuality(streams, "480p")?.label)
        assertEquals("480p", pickStreamByQuality(streams, "360p")?.label)
    }

    @Test
    fun sortLanguagesWithPopular_pinsPopularWithoutDuplicates() {
        val langs = listOf(
            LanguageItem(code = "Z", vernacular = "Zulu", name = "Zulu"),
            LanguageItem(code = "E", vernacular = "English", name = "English"),
            LanguageItem(code = "U", vernacular = "Русский", name = "Russian"),
            LanguageItem(code = "A", vernacular = "Afrikaans", name = "Afrikaans"),
        )
        val sorted = sortLanguagesWithPopular(langs)
        assertEquals(listOf("U", "E"), sorted.popular.map { it.code })
        assertEquals(listOf("A", "Z"), sorted.rest.map { it.code })
        assertEquals(4, sorted.all.size)
    }

    @Test
    fun parseWebVtt_parsesCuesAndStripsTags() {
        val raw = """
            WEBVTT

            1
            00:00:01.200 --> 00:00:04.500 align:middle
            <c.italic>Привет</c>, мир!

            00:05.000 --> 00:08.500
            Вторая строка &amp; проверка
        """.trimIndent()

        val cues = parseWebVtt(raw)
        assertEquals(2, cues.size)
        assertEquals(1200L, cues[0].startMs)
        assertEquals(4500L, cues[0].endMs)
        assertEquals("Привет, мир!", cues[0].text)
        assertEquals(5000L, cues[1].startMs)
        assertEquals("Вторая строка & проверка", cues[1].text)
    }

    @Test
    fun dedupeMedia_preservesOrderAndDropsDuplicates() {
        val items = listOf(
            MediaItem(languageAgnosticNaturalKey = "k1", title = "A"),
            MediaItem(languageAgnosticNaturalKey = "k2", title = "B"),
            MediaItem(languageAgnosticNaturalKey = "k1", title = "A-dup"),
        )
        assertEquals(listOf("k1", "k2"), dedupeMedia(items).map { it.languageAgnosticNaturalKey })
    }

    @Test
    fun apiClient_attachesJwtCachesResponsesAndToleratesPartialHomeFailure() = runTest {
        var tokenCalls = 0
        var apiCalls = 0
        val authHeaders = mutableListOf<String?>()

        val client = JwApiClient(
            apiBase = "https://mock.local/v1",
            tokenUrl = "https://mock.local/jwt",
            httpGet = { url, headers ->
                if (url == "https://mock.local/jwt") {
                    tokenCalls++
                    HttpTextResponse(200, "tok_$tokenCalls")
                } else {
                    apiCalls++
                    authHeaders.add(headers["Authorization"])
                    when {
                        url.contains("FeaturedLibraryVideos") -> HttpTextResponse(
                            200,
                            """{"category":{"key":"FeaturedLibraryVideos","name":"Featured","media":[{"guid":"f1","type":"video","title":"Hero"}]}}""",
                        )
                        url.contains("LatestVideos") -> HttpTextResponse(500, "err")
                        url.contains("VideoOnDemand") -> HttpTextResponse(
                            200,
                            """{"category":{"key":"VideoOnDemand","subcategories":[{"key":"Sub1","name":"Sub 1"},{"key":"Hidden","tags":["WebExclude"]}]}}""",
                        )
                        url.contains("/categories/U/Sub1") -> HttpTextResponse(
                            200,
                            """{"category":{"key":"Sub1","name":"Sub 1","media":[{"guid":"m1","type":"video","title":"Video 1"}]},"pagination":{"totalCount":1,"offset":0}}""",
                        )
                        else -> HttpTextResponse(404, "not found")
                    }
                }
            },
        )

        val home = client.fetchHomeData("U")
        assertEquals(1, home.featuredVideos.size)
        assertTrue(home.latestVideos.isEmpty())
        assertEquals(listOf("Sub1"), home.categories.map { it.key })
        assertTrue(authHeaders.all { it == "Bearer tok_1" })

        // Second call hits cache for the 2 succeeded endpoints, retrying only the failed 500 endpoint
        val callsBeforeCache = apiCalls
        client.fetchHomeData("U")
        assertEquals(callsBeforeCache + 1, apiCalls)

        // Category endpoint caches cleanly on 200
        val cat1 = client.fetchCategory("U", "Sub1")
        assertEquals(1, cat1.category?.media?.size)
        val callsAfterCat = apiCalls
        client.fetchCategory("U", "Sub1")
        assertEquals(callsAfterCat, apiCalls)
    }
}
