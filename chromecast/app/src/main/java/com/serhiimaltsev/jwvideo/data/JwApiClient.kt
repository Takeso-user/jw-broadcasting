package com.serhiimaltsev.jwvideo.data

import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.floor

data class HttpTextResponse(
    val statusCode: Int,
    val body: String,
)

class JwApiException(message: String, val statusCode: Int? = null) : IOException(message)

class JwApiClient(
    private val apiBase: String = DEFAULT_API_BASE,
    private val tokenUrl: String = DEFAULT_TOKEN_URL,
    private val httpGet: suspend (url: String, headers: Map<String, String>) -> HttpTextResponse = ::defaultHttpGet,
) {
    private val gson = Gson()
    private val responseCache = ConcurrentHashMap<String, String>()
    private val tokenMutex = Mutex()
    @Volatile
    private var cachedToken: String? = null

    fun clearCache() {
        responseCache.clear()
    }

    private suspend fun getAuthToken(forceRefresh: Boolean = false): String? {
        if (!forceRefresh) {
            cachedToken?.let { return it }
        }
        return tokenMutex.withLock {
            if (!forceRefresh) {
                cachedToken?.let { return@withLock it }
            }
            try {
                val res = httpGet(tokenUrl, emptyMap())
                if (res.statusCode in 200..299) {
                    val token = res.body.trim().takeIf { it.isNotEmpty() }
                    cachedToken = token
                    token
                } else {
                    null
                }
            } catch (_: Throwable) {
                null
            }
        }
    }

    private suspend fun apiGetRaw(endpoint: String, useCache: Boolean = true): String {
        val url = "$apiBase$endpoint"
        if (useCache) {
            responseCache[url]?.let { return it }
        }

        suspend fun execute(forceRefreshToken: Boolean): HttpTextResponse {
            val token = getAuthToken(forceRefreshToken)
            val headers = if (!token.isNullOrBlank()) {
                mapOf("Authorization" to "Bearer $token")
            } else {
                emptyMap()
            }
            return httpGet(url, headers)
        }

        var res = execute(forceRefreshToken = false)
        if ((res.statusCode == 401 || res.statusCode == 403) && cachedToken != null) {
            res = execute(forceRefreshToken = true)
        }
        if (res.statusCode !in 200..299) {
            throw JwApiException("JW API ${res.statusCode}: $endpoint", res.statusCode)
        }
        if (useCache) {
            responseCache[url] = res.body
        }
        return res.body
    }

    suspend fun fetchLanguages(langCode: String = "U"): List<LanguageItem> {
        val enc = encodePathSegment(langCode)
        val json = apiGetRaw("/languages/$enc/all?clientType=www")
        val parsed = gson.fromJson(json, LanguagesResponse::class.java)
        return parsed?.languages.orEmpty()
    }

    suspend fun fetchHomeData(langCode: String = "U"): HomeData = coroutineScope {
        val enc = encodePathSegment(langCode)
        val featuredDef = async {
            runCatching {
                gson.fromJson(
                    apiGetRaw("/categories/$enc/FeaturedLibraryVideos?detailed=1&clientType=www"),
                    CategoryResponse::class.java,
                )?.category
            }
        }
        val latestDef = async {
            runCatching {
                gson.fromJson(
                    apiGetRaw("/categories/$enc/LatestVideos?detailed=1&clientType=www"),
                    CategoryResponse::class.java,
                )?.category
            }
        }
        val vodDef = async {
            runCatching {
                gson.fromJson(
                    apiGetRaw("/categories/$enc/VideoOnDemand?detailed=1&mediaLimit=0&clientType=www"),
                    CategoryResponse::class.java,
                )?.category
            }
        }

        val featuredResult = featuredDef.await()
        val latestResult = latestDef.await()
        val vodResult = vodDef.await()

        val featuredCategory = featuredResult.getOrNull()
        val latestCategory = latestResult.getOrNull()
        val vodCategory = vodResult.getOrNull()

        if (featuredCategory == null && latestCategory == null && vodCategory == null) {
            val err = vodResult.exceptionOrNull()
                ?: latestResult.exceptionOrNull()
                ?: featuredResult.exceptionOrNull()
            throw (err ?: JwApiException("Не удалось загрузить каталог"))
        }

        val featuredVideos = filterPlayableVideos(featuredCategory?.media)
        val latestVideos = filterPlayableVideos(latestCategory?.media)
        val categories = vodCategory?.subcategories.orEmpty().filter { sub ->
            !sub.tags.orEmpty().contains("WebExclude")
        }

        HomeData(
            featuredCategory = featuredCategory,
            featuredVideos = featuredVideos,
            latestCategory = latestCategory,
            latestVideos = latestVideos,
            vodCategory = vodCategory,
            categories = categories,
        )
    }

    suspend fun fetchCategory(
        langCode: String,
        categoryKey: String,
        detailed: Int = 1,
        mediaLimit: Int? = null,
        offset: Int = 0,
    ): CategoryResult {
        val encLang = encodePathSegment(langCode)
        val encKey = encodePathSegment(categoryKey)
        val params = buildList {
            add("detailed=$detailed")
            add("clientType=www")
            if (mediaLimit != null) add("mediaLimit=$mediaLimit")
            if (offset > 0) add("offset=$offset")
        }.joinToString("&")

        val json = apiGetRaw("/categories/$encLang/$encKey?$params")
        val parsed = gson.fromJson(json, CategoryResponse::class.java)
        return CategoryResult(
            category = parsed?.category,
            pagination = parsed?.pagination,
        )
    }

    suspend fun fetchMediaItem(langCode: String, naturalKey: String): MediaItem? {
        val encLang = encodePathSegment(langCode)
        val encKey = encodePathSegment(naturalKey)
        val json = apiGetRaw("/media-items/$encLang/$encKey?clientType=www")
        val parsed = gson.fromJson(json, MediaItemResponse::class.java)
        return parsed?.media?.firstOrNull()
    }

    suspend fun fetchText(url: String): String {
        val res = httpGet(url, emptyMap())
        if (res.statusCode !in 200..299) {
            throw JwApiException("HTTP ${res.statusCode} fetching $url", res.statusCode)
        }
        return res.body
    }

    companion object {
        const val DEFAULT_API_BASE = "https://b.jw-cdn.org/apis/mediator/v1"
        const val DEFAULT_TOKEN_URL = "https://b.jw-cdn.org/tokens/jworg.jwt"

        val POPULAR_LANG_CODES = listOf(
            "U", "K", "E", "P", "X", "S", "F", "I", "T", "J", "KO", "CHS", "TR", "RSL",
        )

        private fun encodePathSegment(segment: String): String {
            return URLEncoder.encode(segment, Charsets.UTF_8.name()).replace("+", "%20")
        }

        suspend fun defaultHttpGet(url: String, headers: Map<String, String>): HttpTextResponse =
            withContext(Dispatchers.IO) {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    setRequestProperty("Accept", "application/json, text/vtt, text/plain, */*")
                    setRequestProperty("User-Agent", "JWVideo-AndroidTV/1.0")
                    headers.forEach { (k, v) -> setRequestProperty(k, v) }
                }
                try {
                    val code = conn.responseCode
                    val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
                    val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                    HttpTextResponse(code, body)
                } finally {
                    conn.disconnect()
                }
            }
    }
}

fun sortLanguagesWithPopular(languages: List<LanguageItem>): SortedLanguages {
    val byCode = languages.associateBy { it.code }
    val popular = mutableListOf<LanguageItem>()
    val seen = HashSet<String>()

    for (code in JwApiClient.POPULAR_LANG_CODES) {
        val found = byCode[code]
        if (found != null) {
            popular.add(found)
            seen.add(code)
        }
    }

    val rest = languages
        .filter { !seen.contains(it.code) }
        .sortedBy { (it.vernacular ?: it.name ?: "").lowercase() }

    return SortedLanguages(
        popular = popular,
        rest = rest,
        all = popular + rest,
    )
}

fun filterPlayableVideos(mediaList: List<MediaItem>?): List<MediaItem> {
    if (mediaList.isNullOrEmpty()) return emptyList()
    return mediaList.filter { item ->
        item.type == null || item.type == "video"
    }
}

fun getBestImage(images: MediaImages?, preferHero: Boolean = false): String? {
    if (images == null) return null
    val order = if (preferHero) {
        listOf(images.pnr, images.lsr, images.wss, images.lss, images.sqr, images.cvr, images.pss)
    } else {
        listOf(images.wss, images.lsr, images.lss, images.pnr, images.sqr, images.cvr, images.pss)
    }
    for (group in order) {
        if (group == null) continue
        val candidates = if (preferHero) {
            listOf(group.lg, group.xl, group.md, group.sm, group.xs)
        } else {
            listOf(group.sm, group.md, group.lg, group.xs, group.xl)
        }
        val match = candidates.firstOrNull { !it.isNullOrBlank() }
        if (match != null) return match
    }
    return null
}

fun getVideoStreams(media: MediaItem?): List<MediaFile> {
    val raw = media?.files.orEmpty()
    val videos = raw.filter { file ->
        !file.progressiveDownloadURL.isNullOrBlank() &&
            (file.mimetype.isNullOrBlank() || file.mimetype.startsWith("video/"))
    }

    val byLabel = LinkedHashMap<String, MediaFile>()
    for (file in videos) {
        val label = file.label?.takeIf { it.isNotBlank() }
            ?: file.frameHeight?.let { "${it}p" }
            ?: "SD"
        val existing = byLabel[label]
        if (existing == null || (existing.subtitled && !file.subtitled)) {
            byLabel[label] = file
        }
    }

    return byLabel.values.sortedWith { a, b ->
        val hDiff = (b.frameHeight ?: 0) - (a.frameHeight ?: 0)
        if (hDiff != 0) hDiff else ((b.bitRate ?: 0.0) - (a.bitRate ?: 0.0)).toInt()
    }
}

fun getSubtitleUrl(media: MediaItem?, selectedStream: MediaFile? = null): String? {
    val direct = selectedStream?.subtitles?.url?.takeIf { it.isNotBlank() }
    if (direct != null) return direct
    return media?.files.orEmpty()
        .firstOrNull { !it.subtitles?.url.isNullOrBlank() }
        ?.subtitles
        ?.url
}

fun pickStreamByQuality(streams: List<MediaFile>, preferredLabel: String = "auto"): MediaFile? {
    if (streams.isEmpty()) return null
    if (preferredLabel.isNotBlank() && preferredLabel != "auto") {
        val exact = streams.firstOrNull { it.label == preferredLabel }
        if (exact != null) return exact
        val targetHeight = Regex("\\d+").find(preferredLabel)?.value?.toIntOrNull()
        if (targetHeight != null) {
            val closest = streams.minByOrNull { abs((it.frameHeight ?: 0) - targetHeight) }
            if (closest != null) return closest
        }
    }
    return streams.first()
}

fun formatDuration(seconds: Double): String {
    if (!seconds.isFinite() || seconds < 0.0) return "0:00"
    val total = floor(seconds).toLong()
    val h = total / 3600L
    val m = (total % 3600L) / 60L
    val s = total % 60L
    val ss = s.toString().padStart(2, '0')
    return if (h > 0L) {
        "$h:${m.toString().padStart(2, '0')}:$ss"
    } else {
        "$m:$ss"
    }
}

fun dedupeMedia(list: List<MediaItem>): List<MediaItem> {
    val seen = HashSet<String>()
    val out = ArrayList<MediaItem>(list.size)
    for (item in list) {
        val key = item.languageAgnosticNaturalKey?.takeIf { it.isNotBlank() }
            ?: item.guid?.takeIf { it.isNotBlank() }
            ?: item.title?.takeIf { it.isNotBlank() }
            ?: continue
        if (seen.add(key)) {
            out.add(item)
        }
    }
    return out
}

fun parseWebVtt(rawVtt: String): List<SubtitleCue> {
    if (rawVtt.isBlank()) return emptyList()
    val normalized = rawVtt.replace("\r\n", "\n").replace('\r', '\n')
    val blocks = normalized.split(Regex("\n{2,}"))
    val cues = mutableListOf<SubtitleCue>()

    for (block in blocks) {
        val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) continue
        val arrowIdx = lines.indexOfFirst { it.contains("-->") }
        if (arrowIdx == -1) continue

        val timingLine = lines[arrowIdx]
        val parts = timingLine.split("-->")
        if (parts.size < 2) continue

        val startMs = parseVttTimestamp(parts[0].trim()) ?: continue
        val endToken = parts[1].trim().split(Regex("\\s+")).firstOrNull() ?: continue
        val endMs = parseVttTimestamp(endToken) ?: continue

        val rawText = lines.drop(arrowIdx + 1).joinToString("\n")
        val cleanText = rawText
            .replace(Regex("<[^>]+>"), "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .trim()

        if (cleanText.isNotEmpty() && endMs > startMs) {
            cues.add(SubtitleCue(startMs = startMs, endMs = endMs, text = cleanText))
        }
    }
    return cues.sortedBy { it.startMs }
}

private fun parseVttTimestamp(token: String): Long? {
    val clean = token.trim().replace(',', '.')
    val parts = clean.split(':')
    return try {
        when (parts.size) {
            2 -> {
                val mins = parts[0].toLong()
                val secParts = parts[1].split('.')
                val secs = secParts[0].toLong()
                val ms = if (secParts.size > 1) secParts[1].padEnd(3, '0').take(3).toLong() else 0L
                (mins * 60L + secs) * 1000L + ms
            }
            3 -> {
                val hours = parts[0].toLong()
                val mins = parts[1].toLong()
                val secParts = parts[2].split('.')
                val secs = secParts[0].toLong()
                val ms = if (secParts.size > 1) secParts[1].padEnd(3, '0').take(3).toLong() else 0L
                ((hours * 3600L) + (mins * 60L) + secs) * 1000L + ms
            }
            else -> null
        }
    } catch (_: NumberFormatException) {
        null
    }
}
