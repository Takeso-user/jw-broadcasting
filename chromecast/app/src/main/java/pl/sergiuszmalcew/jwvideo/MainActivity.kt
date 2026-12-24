package pl.sergiuszmalcew.jwvideo

import android.graphics.Color
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import pl.sergiuszmalcew.jwvideo.cast.CastController
import pl.sergiuszmalcew.jwvideo.cast.CastLogic
import pl.sergiuszmalcew.jwvideo.data.DEFAULT_QUALITY_OPTIONS
import pl.sergiuszmalcew.jwvideo.data.ImageLoader
import pl.sergiuszmalcew.jwvideo.data.JwApiClient
import pl.sergiuszmalcew.jwvideo.data.NetworkMonitor
import pl.sergiuszmalcew.jwvideo.data.PreferencesStore
import pl.sergiuszmalcew.jwvideo.ui.ActiveModal
import pl.sergiuszmalcew.jwvideo.ui.AdaptiveLayoutLogic
import pl.sergiuszmalcew.jwvideo.ui.ContainerCategoryContent
import pl.sergiuszmalcew.jwvideo.ui.HomeCatalogContent
import pl.sergiuszmalcew.jwvideo.ui.LeafCategoryContent
import pl.sergiuszmalcew.jwvideo.ui.LocalAppLayout
import pl.sergiuszmalcew.jwvideo.ui.MainViewModel
import pl.sergiuszmalcew.jwvideo.ui.MobileBottomBar
import pl.sergiuszmalcew.jwvideo.ui.NavEntry
import pl.sergiuszmalcew.jwvideo.ui.PlayerScreen
import pl.sergiuszmalcew.jwvideo.ui.ScreenContentState
import pl.sergiuszmalcew.jwvideo.ui.TvColors
import pl.sergiuszmalcew.jwvideo.ui.TvErrorScreen
import pl.sergiuszmalcew.jwvideo.ui.TvLoadingScreen
import pl.sergiuszmalcew.jwvideo.ui.TvModalHost
import pl.sergiuszmalcew.jwvideo.ui.TvOfflineBanner
import pl.sergiuszmalcew.jwvideo.ui.TvTopBar
import pl.sergiuszmalcew.jwvideo.ui.blockFocusWhen
import pl.sergiuszmalcew.jwvideo.ui.isTelevisionDevice

class MainActivity : AppCompatActivity() {
    private var castController: CastController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        val prefs = PreferencesStore(applicationContext)
        val api = JwApiClient()
        val imageLoader = ImageLoader()
        val networkMonitor = NetworkMonitor(applicationContext)
        val isTv = isTelevisionDevice(applicationContext)
        val controller = CastController(applicationContext, isTv = isTv).also {
            castController = it
        }

        setContent {
            val widthDp = LocalConfiguration.current.screenWidthDp
            val layoutSpec = remember(isTv, widthDp) {
                AdaptiveLayoutLogic.specFor(isTelevision = isTv, widthDp = widthDp)
            }

            val vm: MainViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        return MainViewModel(api = api, prefs = prefs) as T
                    }
                },
            )

            val uiState by vm.uiState.collectAsState()
            val onlineFlow by networkMonitor.isOnline.collectAsState()

            DisposableEffect(networkMonitor) {
                networkMonitor.start()
                onDispose { networkMonitor.stop() }
            }

            LaunchedEffect(onlineFlow) {
                vm.setOnlineStatus(onlineFlow)
            }

            // Route hardware/remote Back button cleanly when player isn't consuming Compose key events
            val backCallback = remember(vm) {
                object : OnBackPressedCallback(true) {
                    override fun handleOnBackPressed() {
                        if (!vm.handleCatalogBack()) {
                            vm.closePlayer()
                        }
                    }
                }
            }
            DisposableEffect(this, backCallback) {
                onBackPressedDispatcher.addCallback(this@MainActivity, backCallback)
                onDispose { backCallback.remove() }
            }

            CompositionLocalProvider(LocalAppLayout provides layoutSpec) {
                JWVideoTvApp(
                    vm = vm,
                    api = api,
                    imageLoader = imageLoader,
                    castController = controller,
                    state = uiState,
                    onExitApp = { finish() },
                )
            }
        }
    }

    override fun onDestroy() {
        castController?.release()
        castController = null
        super.onDestroy()
    }
}

@Composable
private fun JWVideoTvApp(
    vm: MainViewModel,
    api: JwApiClient,
    imageLoader: ImageLoader,
    castController: CastController,
    state: pl.sergiuszmalcew.jwvideo.ui.AppUiState,
    onExitApp: () -> Unit,
) {
    val layout = LocalAppLayout.current
    val castState by castController.state.collectAsState()
    val activeTab = when (val entry = state.currentEntry) {
        is NavEntry.Home -> "home"
        is NavEntry.Category -> if (entry.key == "LatestVideos") "latest" else "categories"
    }
    val qualityLabel = DEFAULT_QUALITY_OPTIONS
        .firstOrNull { it.value == state.preferredQuality }
        ?.label ?: "Авто"
    val catalogInteractive = state.playerSession == null && state.activeModal == ActiveModal.NONE
    val firstContentFocus = remember { FocusRequester() }

    // Restore focus to catalog content when closing player or modal overlay on TV
    val overlayWasOpen = remember { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(catalogInteractive, layout.isTv) {
        if (!catalogInteractive) {
            overlayWasOpen.value = true
        } else if (overlayWasOpen.value) {
            overlayWasOpen.value = false
            if (layout.isTv) {
                runCatching { firstContentFocus.requestFocus() }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvColors.Bg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .blockFocusWhen(!catalogInteractive),
        ) {
            TvTopBar(
                canGoBack = !state.isAtHome,
                activeTab = activeTab,
                qualityLabel = qualityLabel,
                languageLabel = state.currentLanguageLabel(),
                showCastButton = CastLogic.shouldShowCastUi(layout.isTv, castState.isAvailable),
                onBack = { vm.handleCatalogBack() },
                onHome = { vm.navigateToHome(replace = true) },
                onLatest = { vm.navigateToCategory("LatestVideos", "Новые видео") },
                onCategories = { vm.navigateToCategoriesSection() },
                onQualityClick = { vm.openQualityModal() },
                onLanguageClick = { vm.openLanguageModal() },
            )

            Box(modifier = Modifier.weight(1f)) {
                when (val content = state.content) {
                    is ScreenContentState.Loading -> TvLoadingScreen(content.message)
                    is ScreenContentState.Error -> TvErrorScreen(
                        message = content.message,
                        onRetry = { vm.retryCurrentView() },
                    )
                    is ScreenContentState.HomeLoaded -> HomeCatalogContent(
                        state = content,
                        imageLoader = imageLoader,
                        scrollToCategoriesTick = state.scrollToCategoriesTick,
                        firstContentFocus = firstContentFocus,
                        onOpenPlayer = { list, idx, title -> vm.openPlayer(list, idx, title) },
                        onOpenCategory = { key, title -> vm.navigateToCategory(key, title) },
                    )
                    is ScreenContentState.ContainerCategoryLoaded -> ContainerCategoryContent(
                        state = content,
                        imageLoader = imageLoader,
                        firstContentFocus = firstContentFocus,
                        onOpenPlayer = { list, idx, title -> vm.openPlayer(list, idx, title) },
                        onOpenCategory = { key, title -> vm.navigateToCategory(key, title) },
                    )
                    is ScreenContentState.LeafCategoryLoaded -> LeafCategoryContent(
                        state = content,
                        imageLoader = imageLoader,
                        firstContentFocus = firstContentFocus,
                        onOpenPlayer = { list, idx, title -> vm.openPlayer(list, idx, title) },
                        onLoadMore = { vm.loadMoreInLeafCategory() },
                    )
                }
            }

            if (layout.useBottomNavBar) {
                MobileBottomBar(
                    activeTab = activeTab,
                    onHome = { vm.navigateToHome(replace = true) },
                    onLatest = { vm.navigateToCategory("LatestVideos", "Новые видео") },
                    onCategories = { vm.navigateToCategoriesSection() },
                )
            }
        }

        if (!state.isOnline) {
            TvOfflineBanner(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = if (layout.isCompact) 16.dp else 36.dp,
                        bottom = if (layout.useBottomNavBar) 84.dp else 28.dp,
                    ),
            )
        }

        TvModalHost(
            activeModal = state.activeModal,
            currentQuality = state.preferredQuality,
            currentLangCode = state.langCode,
            languages = state.languages,
            onSelectQuality = { vm.selectGlobalQuality(it) },
            onSelectLanguage = { vm.selectGlobalLanguage(it) },
            onExitApp = onExitApp,
            onDismiss = { vm.closeModal() },
        )

        val playerSession = state.playerSession
        if (playerSession != null) {
            PlayerScreen(
                session = playerSession,
                api = api,
                imageLoader = imageLoader,
                languages = state.languages,
                preferredQuality = state.preferredQuality,
                subtitlesEnabled = state.subtitlesEnabled,
                castController = castController,
                castState = castState,
                onQualityChanged = { vm.updatePlayerQuality(it) },
                onSubtitlesChanged = { vm.updateSubtitlesEnabled(it) },
                onClose = { vm.closePlayer() },
            )
        }
    }
}
