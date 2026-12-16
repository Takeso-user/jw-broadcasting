package pl.sergiuszmalcew.jwvideo.data

data class LanguageItem(
    val code: String = "",
    val vernacular: String? = null,
    val name: String? = null,
    val locale: String? = null,
) {
    fun displayName(): String {
        val raw = vernacular?.takeIf { it.isNotBlank() }
            ?: name?.takeIf { it.isNotBlank() }
            ?: code
        return raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

    fun subtitleName(): String {
        val primary = vernacular ?: name ?: code
        return if (!name.isNullOrBlank() && name != primary) {
            name
        } else {
            locale?.takeIf { it.isNotBlank() } ?: code
        }
    }
}

data class MediaImageSizes(
    val xs: String? = null,
    val sm: String? = null,
    val md: String? = null,
    val lg: String? = null,
    val xl: String? = null,
)

data class MediaImages(
    val wss: MediaImageSizes? = null,
    val lsr: MediaImageSizes? = null,
    val lss: MediaImageSizes? = null,
    val pnr: MediaImageSizes? = null,
    val sqr: MediaImageSizes? = null,
    val cvr: MediaImageSizes? = null,
    val pss: MediaImageSizes? = null,
)

data class SubtitleInfo(
    val url: String? = null,
)

data class MediaFile(
    val label: String? = null,
    val progressiveDownloadURL: String? = null,
    val mimetype: String? = null,
    val frameWidth: Int? = null,
    val frameHeight: Int? = null,
    val bitRate: Double? = null,
    val subtitled: Boolean = false,
    val subtitles: SubtitleInfo? = null,
)

data class MediaItem(
    val guid: String? = null,
    val naturalKey: String? = null,
    val languageAgnosticNaturalKey: String? = null,
    val type: String? = null,
    val title: String? = null,
    val duration: Double = 0.0,
    val durationFormattedHHMM: String? = null,
    val images: MediaImages? = null,
    val files: List<MediaFile>? = null,
    val availableLanguages: List<String>? = null,
    val loadedLangCode: String? = null,
)

data class CategoryItem(
    val key: String = "",
    val name: String? = null,
    val description: String? = null,
    val type: String? = null,
    val tags: List<String>? = null,
    val images: MediaImages? = null,
    val subcategories: List<CategoryItem>? = null,
    val media: List<MediaItem>? = null,
)

data class PaginationInfo(
    val totalCount: Int = 0,
    val offset: Int = 0,
)

data class HomeData(
    val featuredCategory: CategoryItem?,
    val featuredVideos: List<MediaItem>,
    val latestCategory: CategoryItem?,
    val latestVideos: List<MediaItem>,
    val vodCategory: CategoryItem?,
    val categories: List<CategoryItem>,
)

data class CategoryResult(
    val category: CategoryItem?,
    val pagination: PaginationInfo?,
)

data class SortedLanguages(
    val popular: List<LanguageItem>,
    val rest: List<LanguageItem>,
    val all: List<LanguageItem>,
)

data class QualityOption(
    val value: String,
    val label: String,
    val description: String,
)

data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

data class LanguagesResponse(
    val languages: List<LanguageItem>? = null,
)

data class CategoryResponse(
    val category: CategoryItem? = null,
    val pagination: PaginationInfo? = null,
)

data class MediaItemResponse(
    val media: List<MediaItem>? = null,
)

val DEFAULT_QUALITY_OPTIONS = listOf(
    QualityOption("auto", "Авто", "Максимальное доступное (обычно 720p)"),
    QualityOption("720p", "720p HD", "Высокое качество · 1280×720"),
    QualityOption("480p", "480p", "Среднее качество · 854×480"),
    QualityOption("360p", "360p", "Экономия трафика · 640×360"),
    QualityOption("240p", "240p", "Минимальный трафик · 426×240"),
)

val FALLBACK_LANGUAGES = listOf(
    LanguageItem(code = "U", vernacular = "Русский", name = "Russian", locale = "ru"),
    LanguageItem(code = "K", vernacular = "Українська", name = "Ukrainian", locale = "uk"),
    LanguageItem(code = "E", vernacular = "English", name = "English", locale = "en"),
)
