package pl.sergiuszmalcew.jwvideo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.sergiuszmalcew.jwvideo.data.DEFAULT_QUALITY_OPTIONS
import pl.sergiuszmalcew.jwvideo.data.LanguageItem
import pl.sergiuszmalcew.jwvideo.data.sortLanguagesWithPopular

@Composable
fun TvModalHost(
    activeModal: ActiveModal,
    currentQuality: String,
    currentLangCode: String,
    languages: List<LanguageItem>,
    onSelectQuality: (String) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onExitApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (activeModal == ActiveModal.NONE) return
    val layout = LocalAppLayout.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC8050609))
            .pointerInput(onDismiss) {
                detectTapGestures { onDismiss() }
            }
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = if (layout.isCompact) 14.dp else 24.dp, vertical = 20.dp)
            .onPreviewKeyEvent { evt ->
                if (evt.type == KeyEventType.KeyDown &&
                    (evt.key == Key.Back || evt.key == Key.Escape)
                ) {
                    onDismiss()
                    true
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val boxShape = RoundedCornerShape(20.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .heightIn(max = if (layout.isCompact) 640.dp else 560.dp)
                .clip(boxShape)
                .background(TvColors.BgElevated)
                .border(1.dp, TvColors.BorderStrong, boxShape)
                .pointerInput(Unit) {
                    detectTapGestures { }
                }
                .padding(if (layout.isCompact) 18.dp else 24.dp)
                .focusGroup(),
            verticalArrangement = Arrangement.spacedBy(if (layout.isCompact) 12.dp else 16.dp),
        ) {
            when (activeModal) {
                ActiveModal.QUALITY -> QualityModalContent(
                    currentQuality = currentQuality,
                    onSelect = onSelectQuality,
                    onDismiss = onDismiss,
                )
                ActiveModal.LANGUAGE -> LanguageModalContent(
                    currentLangCode = currentLangCode,
                    languages = languages,
                    onSelect = onSelectLanguage,
                    onDismiss = onDismiss,
                )
                ActiveModal.EXIT -> ExitModalContent(
                    onCancel = onDismiss,
                    onConfirm = onExitApp,
                )
                ActiveModal.NONE -> Unit
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ModalHeader(
    title: String,
    onClose: () -> Unit,
    closeFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = TvColors.TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
        )
        TvPillButton(
            text = "✕",
            onClick = onClose,
            compact = true,
            focusRequester = closeFocusRequester,
            modifier = Modifier
                .testTag("modal_close")
                .linearFocusOrder(
                    left = null,
                    right = null,
                    up = FocusRequester.Cancel,
                    down = downFocusRequester,
                ),
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.QualityModalContent(
    currentQuality: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val layout = LocalAppLayout.current
    val selectedIdx = DEFAULT_QUALITY_OPTIONS.indexOfFirst { it.value == currentQuality }.coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIdx)
    val closeFocus = remember { FocusRequester() }
    val listEntryFocus = remember { FocusRequester() }
    var lastFocusedIndex by remember { mutableIntStateOf(selectedIdx) }
    val entryIndex by remember {
        derivedStateOf {
            TvFocusLogic.resolveVerticalListEntryIndex(
                visibleIndices = listState.layoutInfo.visibleItemsInfo.map { it.index },
                totalItems = DEFAULT_QUALITY_OPTIONS.size,
                lastFocusedIndex = lastFocusedIndex,
            )
        }
    }

    LaunchedEffect(layout.isTv) {
        if (layout.isTv) {
            listState.scrollToItem(selectedIdx)
            withFrameNanos { }
            withFrameNanos { }
            runCatching { listEntryFocus.requestFocus() }
        }
    }

    ModalHeader(
        title = "Качество стриминга по умолчанию",
        onClose = onDismiss,
        closeFocusRequester = closeFocus,
        downFocusRequester = listEntryFocus,
    )

    LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f, fill = false),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(DEFAULT_QUALITY_OPTIONS, key = { _, opt -> opt.value }) { idx, opt ->
            val isSelected = opt.value == currentQuality
            ModalSelectableRow(
                title = opt.label,
                subtitle = opt.description,
                selected = isSelected,
                focusRequester = if (idx == entryIndex) listEntryFocus else null,
                modifier = Modifier
                    .testTag("modal_quality_$idx")
                    .onFocusChanged { if (it.isFocused) lastFocusedIndex = idx }
                    .focusProperties {
                        left = FocusRequester.Cancel
                        right = FocusRequester.Cancel
                        if (idx == 0) up = closeFocus
                        if (idx == DEFAULT_QUALITY_OPTIONS.lastIndex) down = FocusRequester.Cancel
                    },
                onClick = { onSelect(opt.value) },
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.LanguageModalContent(
    currentLangCode: String,
    languages: List<LanguageItem>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val layout = LocalAppLayout.current
    var query by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }

    val sorted = remember(languages) { sortLanguagesWithPopular(languages).all }
    val filtered = remember(sorted, query) {
        val q = query.trim().lowercase()
        val list = if (q.isEmpty()) {
            sorted
        } else {
            sorted.filter { lang ->
                (lang.vernacular ?: "").lowercase().contains(q) ||
                    (lang.name ?: "").lowercase().contains(q) ||
                    (lang.locale ?: "").lowercase().contains(q)
            }
        }
        list.take(120)
    }

    val selectedIdx = remember(filtered, currentLangCode) {
        filtered.indexOfFirst { it.code == currentLangCode }.coerceAtLeast(0)
    }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = if (filtered.isNotEmpty()) selectedIdx else 0,
    )
    val closeFocus = remember { FocusRequester() }
    val searchFocus = remember { FocusRequester() }
    val listEntryFocus = remember { FocusRequester() }
    var lastFocusedIndex by remember(filtered.size, selectedIdx) { mutableIntStateOf(selectedIdx) }
    val entryIndex by remember(filtered.size) {
        derivedStateOf {
            TvFocusLogic.resolveVerticalListEntryIndex(
                visibleIndices = listState.layoutInfo.visibleItemsInfo.map { it.index },
                totalItems = filtered.size,
                lastFocusedIndex = lastFocusedIndex,
            )
        }
    }

    LaunchedEffect(languages.isNotEmpty(), layout.isTv) {
        if (layout.isTv && filtered.isNotEmpty()) {
            lastFocusedIndex = selectedIdx
            listState.scrollToItem(selectedIdx)
            withFrameNanos { }
            withFrameNanos { }
            runCatching { listEntryFocus.requestFocus() }
        }
    }

    ModalHeader(
        title = "Выбор языка",
        onClose = onDismiss,
        closeFocusRequester = closeFocus,
        downFocusRequester = searchFocus,
    )

    val searchShape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(searchShape)
            .background(TvColors.BgCard)
            .border(
                width = if (searchFocused) 2.5.dp else 1.dp,
                color = if (searchFocused) TvColors.FocusRing else TvColors.BorderStrong,
                shape = searchShape,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        if (query.isEmpty()) {
            Text(
                text = "Поиск языка (например: Русский, English, Українська)…",
                color = TvColors.TextMuted,
                fontSize = 14.sp,
            )
        }
        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = TextStyle(color = TvColors.TextPrimary, fontSize = 14.sp),
            cursorBrush = SolidColor(TvColors.Accent),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("modal_lang_search")
                .focusRequester(searchFocus)
                .focusProperties {
                    up = closeFocus
                    down = if (filtered.isNotEmpty()) listEntryFocus else FocusRequester.Cancel
                    left = FocusRequester.Cancel
                    right = FocusRequester.Cancel
                }
                .onPreviewKeyEvent { evt ->
                    if (evt.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (evt.key) {
                        Key.DirectionUp -> {
                            runCatching { closeFocus.requestFocus() }
                            true
                        }
                        Key.DirectionDown -> {
                            if (filtered.isNotEmpty()) {
                                runCatching { listEntryFocus.requestFocus() }
                            }
                            true
                        }
                        else -> false
                    }
                }
                .onFocusChanged { searchFocused = it.isFocused },
        )
    }

    if (languages.isEmpty()) {
        Text(
            text = "Загрузка языков…",
            color = TvColors.TextSecondary,
            fontSize = 15.sp,
            modifier = Modifier.padding(vertical = 18.dp),
        )
    } else if (filtered.isEmpty()) {
        Text(
            text = "Языки не найдены",
            color = TvColors.TextSecondary,
            fontSize = 15.sp,
            modifier = Modifier.padding(vertical = 18.dp),
        )
    } else {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f, fill = false)
                .heightIn(max = if (layout.isCompact) 420.dp else 360.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(filtered, key = { _, lang -> lang.code }) { idx, lang ->
                val isSelected = lang.code == currentLangCode
                ModalSelectableRow(
                    title = lang.displayName(),
                    subtitle = lang.subtitleName(),
                    selected = isSelected,
                    focusRequester = if (idx == entryIndex) listEntryFocus else null,
                    modifier = Modifier
                        .testTag("modal_lang_$idx")
                        .onFocusChanged { if (it.isFocused) lastFocusedIndex = idx }
                        .focusProperties {
                            left = FocusRequester.Cancel
                            right = FocusRequester.Cancel
                            if (idx == 0) up = searchFocus
                            if (idx == filtered.lastIndex) down = FocusRequester.Cancel
                        },
                    onClick = { onSelect(lang.code) },
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ExitModalContent(
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val layout = LocalAppLayout.current
    val closeFocus = remember { FocusRequester() }
    val cancelFocus = remember { FocusRequester() }
    val exitFocus = remember { FocusRequester() }
    LaunchedEffect(layout.isTv) {
        if (layout.isTv) {
            withFrameNanos { }
            runCatching { cancelFocus.requestFocus() }
        }
    }

    ModalHeader(
        title = "Выйти из JW Video?",
        onClose = onCancel,
        closeFocusRequester = closeFocus,
        downFocusRequester = cancelFocus,
    )

    Text(
        text = "Вы действительно хотите закрыть приложение?",
        color = TvColors.TextSecondary,
        fontSize = 15.sp,
    )

    Spacer(modifier = Modifier.height(6.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TvPillButton(
            text = "Остаться",
            onClick = onCancel,
            primary = false,
            focusRequester = cancelFocus,
            modifier = Modifier
                .testTag("modal_exit_cancel")
                .linearFocusOrder(
                    left = null,
                    right = exitFocus,
                    up = closeFocus,
                    down = FocusRequester.Cancel,
                ),
        )
        TvPillButton(
            text = "Выйти",
            onClick = onConfirm,
            primary = true,
            focusRequester = exitFocus,
            modifier = Modifier
                .testTag("modal_exit_confirm")
                .linearFocusOrder(
                    left = cancelFocus,
                    right = null,
                    up = closeFocus,
                    down = FocusRequester.Cancel,
                ),
        )
    }
}

@Composable
fun ModalSelectableRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val bg = when {
        isFocused -> TvColors.BgSurface
        selected -> Color(0x1CFFFFFF)
        else -> TvColors.BgCard
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { isFocused = it.isFocused }
            .clip(shape)
            .background(bg)
            .border(
                width = if (isFocused) 2.5.dp else 1.dp,
                color = if (isFocused) TvColors.FocusRing else TvColors.Border,
                shape = shape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                color = TvColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = if (selected || isFocused) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = TvColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) {
            Text(
                text = "✓",
                color = TvColors.Accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
