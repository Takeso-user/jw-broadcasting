package com.serhiimaltsev.jwvideo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.serhiimaltsev.jwvideo.data.DEFAULT_QUALITY_OPTIONS
import com.serhiimaltsev.jwvideo.data.ImageLoader
import com.serhiimaltsev.jwvideo.data.JwApiClient
import com.serhiimaltsev.jwvideo.data.NetworkMonitor
import com.serhiimaltsev.jwvideo.data.PreferencesStore
import com.serhiimaltsev.jwvideo.ui.ActiveModal
import com.serhiimaltsev.jwvideo.ui.ContainerCategoryContent
import com.serhiimaltsev.jwvideo.ui.HomeCatalogContent
import com.serhiimaltsev.jwvideo.ui.LeafCategoryContent
import com.serhiimaltsev.jwvideo.ui.MainViewModel
import com.serhiimaltsev.jwvideo.ui.NavEntry
import com.serhiimaltsev.jwvideo.ui.PlayerScreen
import com.serhiimaltsev.jwvideo.ui.ScreenContentState
import com.serhiimaltsev.jwvideo.ui.TvColors
import com.serhiimaltsev.jwvideo.ui.TvErrorScreen
import com.serhiimaltsev.jwvideo.ui.TvLoadingScreen
import com.serhiimaltsev.jwvideo.ui.TvModalHost
import com.serhiimaltsev.jwvideo.ui.TvOfflineBanner
import com.serhiimaltsev.jwvideo.ui.TvTopBar

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = PreferencesStore(applicationContext)
        val api = JwApiClient()
        val imageLoader = ImageLoader()
        val networkMonitor = NetworkMonitor(applicationContext)

        setContent {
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

            JWVideoTvApp(
                vm = vm,
                api = api,
                imageLoader = imageLoader,
                state = uiState,
                onExitApp = { finish() },
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun JWVideoTvApp(
    vm: MainViewModel,
    api: JwApiClient,
    imageLoader: ImageLoader,
    state: com.serhiimaltsev.jwvideo.ui.AppUiState,
    onExitApp: () -> Unit,
) {
    val activeTab = when (val entry = state.currentEntry) {
        is NavEntry.Home -> "home"
        is NavEntry.Category -> if (entry.key == "LatestVideos") "latest" else "categories"
    }
    val qualityLabel = DEFAULT_QUALITY_OPTIONS
        .firstOrNull { it.value == state.preferredQuality }
        ?.label ?: "Авто"
    val catalogInteractive = state.playerSession == null && state.activeModal == ActiveModal.NONE

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvColors.Bg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .focusProperties { canFocus = catalogInteractive },
        ) {
            TvTopBar(
                canGoBack = !state.isAtHome,
                activeTab = activeTab,
                qualityLabel = qualityLabel,
                languageLabel = state.currentLanguageLabel(),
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
                        onOpenPlayer = { list, idx, title -> vm.openPlayer(list, idx, title) },
                        onOpenCategory = { key, title -> vm.navigateToCategory(key, title) },
                    )
                    is ScreenContentState.ContainerCategoryLoaded -> ContainerCategoryContent(
                        state = content,
                        imageLoader = imageLoader,
                        onOpenPlayer = { list, idx, title -> vm.openPlayer(list, idx, title) },
                        onOpenCategory = { key, title -> vm.navigateToCategory(key, title) },
                    )
                    is ScreenContentState.LeafCategoryLoaded -> LeafCategoryContent(
                        state = content,
                        imageLoader = imageLoader,
                        onOpenPlayer = { list, idx, title -> vm.openPlayer(list, idx, title) },
                        onLoadMore = { vm.loadMoreInLeafCategory() },
                    )
                }
            }
        }

        if (!state.isOnline) {
            TvOfflineBanner(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 36.dp, bottom = 28.dp),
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
                onQualityChanged = { vm.updatePlayerQuality(it) },
                onSubtitlesChanged = { vm.updateSubtitlesEnabled(it) },
                onClose = { vm.closePlayer() },
            )
        }
    }
}
