package pl.sergiuszmalcew.jwvideo.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import pl.sergiuszmalcew.jwvideo.data.CategoryItem
import pl.sergiuszmalcew.jwvideo.data.FALLBACK_LANGUAGES
import pl.sergiuszmalcew.jwvideo.data.HomeData
import pl.sergiuszmalcew.jwvideo.data.JwApiClient
import pl.sergiuszmalcew.jwvideo.data.LanguageItem
import pl.sergiuszmalcew.jwvideo.data.MediaItem
import pl.sergiuszmalcew.jwvideo.data.PaginationInfo
import pl.sergiuszmalcew.jwvideo.data.PreferencesStore
import pl.sergiuszmalcew.jwvideo.data.dedupeMedia
import pl.sergiuszmalcew.jwvideo.data.filterPlayableVideos
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BreadcrumbItem(
    val key: String?,
    val title: String,
)

sealed interface NavEntry {
    val title: String

    data class Home(override val title: String = "Главная") : NavEntry

    data class Category(
        val key: String,
        override val title: String,
        val breadcrumb: List<BreadcrumbItem>,
    ) : NavEntry
}

data class CategoryRail(
    val id: String,
    val key: String,
    val title: String,
    val videos: List<MediaItem>,
)

sealed interface ScreenContentState {
    data class Loading(val message: String) : ScreenContentState

    data class Error(val message: String) : ScreenContentState

    data class HomeLoaded(
        val data: HomeData,
        val watchAllQueue: List<MediaItem>,
    ) : ScreenContentState

    data class ContainerCategoryLoaded(
        val category: CategoryItem,
        val breadcrumb: List<BreadcrumbItem>,
        val featuredSubCategory: CategoryItem?,
        val featuredVideos: List<MediaItem>,
        val nestedContainers: List<CategoryItem>,
        val rails: List<CategoryRail>,
        val combinedQueue: List<MediaItem>,
    ) : ScreenContentState

    data class LeafCategoryLoaded(
        val category: CategoryItem,
        val breadcrumb: List<BreadcrumbItem>,
        val videos: List<MediaItem>,
        val totalCount: Int,
        val isLoadingMore: Boolean = false,
    ) : ScreenContentState
}

enum class ActiveModal {
    NONE,
    LANGUAGE,
    QUALITY,
    EXIT,
}

data class PlayerSession(
    val playlist: List<MediaItem>,
    val startIndex: Int,
    val langCode: String,
    val contextTitle: String,
)

data class AppUiState(
    val langCode: String = "U",
    val languages: List<LanguageItem> = emptyList(),
    val preferredQuality: String = "auto",
    val subtitlesEnabled: Boolean = false,
    val isOnline: Boolean = true,
    val navStack: List<NavEntry> = listOf(NavEntry.Home()),
    val content: ScreenContentState = ScreenContentState.Loading("Подключение к JW Video…"),
    val activeModal: ActiveModal = ActiveModal.NONE,
    val playerSession: PlayerSession? = null,
    val scrollToCategoriesTick: Int = 0,
) {
    val currentEntry: NavEntry
        get() = navStack.lastOrNull() ?: NavEntry.Home()

    val isAtHome: Boolean
        get() = navStack.size <= 1 && currentEntry is NavEntry.Home

    fun currentLanguageLabel(): String {
        val found = languages.firstOrNull { it.code == langCode }
        if (found != null) return found.displayName()
        return when (langCode) {
            "U" -> "Русский"
            "E" -> "English"
            "K" -> "Українська"
            else -> langCode
        }
    }
}

class MainViewModel(
    private val api: JwApiClient,
    private val prefs: PreferencesStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AppUiState(
            langCode = prefs.langCode,
            preferredQuality = prefs.preferredQuality,
            subtitlesEnabled = prefs.subtitlesEnabled,
        ),
    )
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var loadToken = 0

    init {
        viewModelScope.launch {
            loadLanguagesAsync(prefs.langCode)
        }
        navigateToHome(replace = true)
    }

    fun setOnlineStatus(online: Boolean) {
        val wasOffline = !_uiState.value.isOnline
        _uiState.update { it.copy(isOnline = online) }
        if (wasOffline && online && _uiState.value.content is ScreenContentState.Error) {
            retryCurrentView()
        }
    }

    private suspend fun loadLanguagesAsync(langCode: String) {
        runCatching { api.fetchLanguages(langCode) }
            .onSuccess { list ->
                if (list.isNotEmpty()) {
                    _uiState.update { it.copy(languages = list) }
                }
            }
    }

    fun navigateToHome(replace: Boolean = false) {
        val entry = NavEntry.Home()
        _uiState.update { state ->
            val nextStack = if (replace) listOf(entry) else state.navStack + entry
            state.copy(navStack = nextStack, activeModal = ActiveModal.NONE)
        }
        loadHome()
    }

    fun navigateToCategoriesSection() {
        if (_uiState.value.isAtHome && _uiState.value.content is ScreenContentState.HomeLoaded) {
            _uiState.update { it.copy(scrollToCategoriesTick = it.scrollToCategoriesTick + 1) }
        } else {
            val entry = NavEntry.Home()
            _uiState.update {
                it.copy(
                    navStack = listOf(entry),
                    activeModal = ActiveModal.NONE,
                )
            }
            loadHome(scrollToCategories = true)
        }
    }

    fun navigateToCategory(key: String, title: String = "") {
        val current = _uiState.value.currentEntry
        val breadcrumb = when (current) {
            is NavEntry.Home -> listOf(BreadcrumbItem(null, "Главная"))
            is NavEntry.Category -> current.breadcrumb + BreadcrumbItem(current.key, current.title)
        }
        val entry = NavEntry.Category(
            key = key,
            title = title.ifBlank { key },
            breadcrumb = breadcrumb,
        )
        _uiState.update { it.copy(navStack = it.navStack + entry, activeModal = ActiveModal.NONE) }
        loadCategory(entry)
    }

    fun retryCurrentView() {
        when (val current = _uiState.value.currentEntry) {
            is NavEntry.Home -> {
                api.clearCache()
                loadHome()
            }
            is NavEntry.Category -> loadCategory(current)
        }
    }

    fun handleCatalogBack(): Boolean {
        val state = _uiState.value
        if (state.playerSession != null) return false
        if (state.activeModal != ActiveModal.NONE) {
            closeModal()
            return true
        }
        if (state.navStack.size > 1) {
            val popped = state.navStack.dropLast(1)
            val target = popped.last()
            _uiState.update { it.copy(navStack = popped) }
            when (target) {
                is NavEntry.Home -> loadHome()
                is NavEntry.Category -> loadCategory(target)
            }
            return true
        }
        openExitModal()
        return true
    }

    fun openQualityModal() {
        _uiState.update { it.copy(activeModal = ActiveModal.QUALITY) }
    }

    fun openLanguageModal() {
        _uiState.update { it.copy(activeModal = ActiveModal.LANGUAGE) }
        if (_uiState.value.languages.isEmpty()) {
            viewModelScope.launch {
                runCatching { api.fetchLanguages(_uiState.value.langCode) }
                    .onSuccess { list ->
                        _uiState.update {
                            it.copy(languages = list.ifEmpty { FALLBACK_LANGUAGES })
                        }
                    }
                    .onFailure {
                        _uiState.update { it.copy(languages = FALLBACK_LANGUAGES) }
                    }
            }
        }
    }

    fun openExitModal() {
        _uiState.update { it.copy(activeModal = ActiveModal.EXIT) }
    }

    fun closeModal() {
        _uiState.update { it.copy(activeModal = ActiveModal.NONE) }
    }

    fun selectGlobalQuality(quality: String) {
        prefs.preferredQuality = quality
        _uiState.update { it.copy(preferredQuality = quality, activeModal = ActiveModal.NONE) }
    }

    fun updatePlayerQuality(quality: String) {
        prefs.preferredQuality = quality
        _uiState.update { it.copy(preferredQuality = quality) }
    }

    fun updateSubtitlesEnabled(enabled: Boolean) {
        prefs.subtitlesEnabled = enabled
        _uiState.update { it.copy(subtitlesEnabled = enabled) }
    }

    fun selectGlobalLanguage(code: String) {
        val changed = code != _uiState.value.langCode
        prefs.langCode = code
        _uiState.update { it.copy(langCode = code, activeModal = ActiveModal.NONE) }
        if (changed) {
            api.clearCache()
            viewModelScope.launch { loadLanguagesAsync(code) }
            navigateToHome(replace = true)
        }
    }

    fun openPlayer(playlist: List<MediaItem>, startIndex: Int = 0, contextTitle: String = "") {
        if (playlist.isEmpty()) return
        val clamped = startIndex.coerceIn(0, playlist.lastIndex)
        _uiState.update {
            it.copy(
                playerSession = PlayerSession(
                    playlist = playlist,
                    startIndex = clamped,
                    langCode = it.langCode,
                    contextTitle = contextTitle,
                ),
            )
        }
    }

    fun closePlayer() {
        _uiState.update { it.copy(playerSession = null) }
    }

    fun loadMoreInLeafCategory() {
        val currentState = _uiState.value.content as? ScreenContentState.LeafCategoryLoaded ?: return
        if (currentState.isLoadingMore || currentState.videos.size >= currentState.totalCount) return
        val entry = _uiState.value.currentEntry as? NavEntry.Category ?: return
        val token = loadToken

        _uiState.update {
            it.copy(content = currentState.copy(isLoadingMore = true))
        }

        viewModelScope.launch {
            runCatching {
                api.fetchCategory(
                    langCode = _uiState.value.langCode,
                    categoryKey = entry.key,
                    detailed = 1,
                    offset = currentState.videos.size,
                )
            }.onSuccess { nextRes ->
                if (token != loadToken) return@onSuccess
                val nextBatch = filterPlayableVideos(nextRes.category?.media)
                val combined = currentState.videos + nextBatch
                val nextTotal = nextRes.pagination?.totalCount ?: combined.size
                _uiState.update {
                    it.copy(
                        content = currentState.copy(
                            videos = combined,
                            totalCount = nextTotal,
                            isLoadingMore = false,
                        ),
                    )
                }
            }.onFailure {
                if (token != loadToken) return@onFailure
                _uiState.update {
                    it.copy(content = currentState.copy(isLoadingMore = false))
                }
            }
        }
    }

    private fun loadHome(scrollToCategories: Boolean = false) {
        val token = ++loadToken
        loadJob?.cancel()
        _uiState.update { it.copy(content = ScreenContentState.Loading("Загрузка каталога видео…")) }

        loadJob = viewModelScope.launch {
            val lang = _uiState.value.langCode
            runCatching { api.fetchHomeData(lang) }
                .onSuccess { data ->
                    if (token != loadToken) return@onSuccess
                    val watchAll = dedupeMedia(data.featuredVideos + data.latestVideos)
                    _uiState.update { state ->
                        state.copy(
                            content = ScreenContentState.HomeLoaded(
                                data = data,
                                watchAllQueue = watchAll,
                            ),
                            scrollToCategoriesTick = if (scrollToCategories) {
                                state.scrollToCategoriesTick + 1
                            } else {
                                state.scrollToCategoriesTick
                            },
                        )
                    }
                }
                .onFailure { err ->
                    if (token != loadToken) return@onFailure
                    runCatching { android.util.Log.e("JWVideo", "loadHome failed", err) }
                    val msg = formatNetworkError(err, "Не удалось подключиться к серверу JW Video")
                    _uiState.update {
                        it.copy(content = ScreenContentState.Error(msg))
                    }
                }
        }
    }

    private fun loadCategory(entry: NavEntry.Category) {
        val token = ++loadToken
        loadJob?.cancel()
        _uiState.update { it.copy(content = ScreenContentState.Loading("Загрузка: ${entry.title}…")) }

        loadJob = viewModelScope.launch {
            val lang = _uiState.value.langCode
            runCatching { api.fetchCategory(lang, entry.key, detailed = 1) }
                .onSuccess { res ->
                    if (token != loadToken) return@onSuccess
                    val cat = res.category ?: throw IllegalStateException("Категория не найдена")
                    val isContainer = cat.type == "container" && !cat.subcategories.isNullOrEmpty()

                    if (isContainer) {
                        loadContainerCategory(lang, cat, entry.breadcrumb, token)
                    } else {
                        val videos = filterPlayableVideos(cat.media)
                        val total = res.pagination?.totalCount ?: videos.size
                        _uiState.update { state ->
                            state.copy(
                                navStack = updateEntryTitle(state.navStack, cat.name),
                                content = ScreenContentState.LeafCategoryLoaded(
                                    category = cat,
                                    breadcrumb = entry.breadcrumb,
                                    videos = videos,
                                    totalCount = total,
                                ),
                            )
                        }
                    }
                }
                .onFailure { err ->
                    if (token != loadToken) return@onFailure
                    runCatching { android.util.Log.e("JWVideo", "loadCategory(${entry.key}) failed", err) }
                    val msg = formatNetworkError(err, "Не удалось загрузить категорию")
                    _uiState.update {
                        it.copy(content = ScreenContentState.Error(msg))
                    }
                }
        }
    }

    private fun formatNetworkError(err: Throwable, fallback: String): String {
        return if (err is javax.net.ssl.SSLHandshakeException) {
            "Ошибка SSL-сертификата. Проверьте дату и время на устройстве (${err.message ?: "SSLHandshakeException"})"
        } else {
            err.message ?: fallback
        }
    }

    private suspend fun loadContainerCategory(
        lang: String,
        cat: CategoryItem,
        breadcrumb: List<BreadcrumbItem>,
        token: Int,
    ) {
        val visibleSubs = cat.subcategories.orEmpty().filter {
            !it.tags.orEmpty().contains("WebExclude")
        }
        val nestedContainers = visibleSubs.filter { it.type == "container" }
        val onDemandSubs = visibleSubs.filter { it.type != "container" }

        val loadedSubs = mutableListOf<Pair<CategoryItem, List<MediaItem>>>()
        val batchSize = 4
        for (i in onDemandSubs.indices step batchSize) {
            val batch = onDemandSubs.subList(i, minOf(i + batchSize, onDemandSubs.size))
            val results = coroutineScope {
                batch.map { sub ->
                    async {
                        runCatching { api.fetchCategory(lang, sub.key, detailed = 1) }.getOrNull()
                    }
                }.awaitAll()
            }
            if (token != loadToken) return
            results.forEach { res ->
                val subCat = res?.category ?: return@forEach
                val videos = filterPlayableVideos(subCat.media)
                if (videos.isNotEmpty()) {
                    loadedSubs.add(subCat to videos)
                }
            }
        }

        if (token != loadToken) return

        var featuredSub: CategoryItem? = null
        var featuredVideos: List<MediaItem> = emptyList()
        val rails = mutableListOf<CategoryRail>()
        val allCategoryVideos = mutableListOf<MediaItem>()

        for ((subCat, videos) in loadedSubs) {
            val tags = subCat.tags.orEmpty()
            val isFeatured = subCat.key.endsWith("Featured") ||
                tags.contains("Featured") ||
                tags.contains("WebFeatured")

            if (isFeatured && featuredSub == null) {
                featuredSub = subCat
                featuredVideos = videos
            } else {
                allCategoryVideos.addAll(videos)
                rails.add(
                    CategoryRail(
                        id = "rail-${subCat.key}",
                        key = subCat.key,
                        title = subCat.name ?: subCat.key,
                        videos = videos,
                    ),
                )
            }
        }

        val combined = dedupeMedia(allCategoryVideos)
        _uiState.update { state ->
            state.copy(
                navStack = updateEntryTitle(state.navStack, cat.name),
                content = ScreenContentState.ContainerCategoryLoaded(
                    category = cat,
                    breadcrumb = breadcrumb,
                    featuredSubCategory = featuredSub,
                    featuredVideos = featuredVideos,
                    nestedContainers = nestedContainers,
                    rails = rails,
                    combinedQueue = combined,
                ),
            )
        }
    }

    private fun updateEntryTitle(stack: List<NavEntry>, newTitle: String?): List<NavEntry> {
        if (newTitle.isNullOrBlank() || stack.isEmpty()) return stack
        val last = stack.last()
        return if (last is NavEntry.Category) {
            stack.dropLast(1) + last.copy(title = newTitle)
        } else {
            stack
        }
    }
}
