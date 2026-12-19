package pl.sergiuszmalcew.jwvideo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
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
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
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

@Composable
private fun ModalHeader(title: String, onClose: () -> Unit) {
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
        TvPillButton(text = "✕", onClick = onClose, compact = true)
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.QualityModalContent(
    currentQuality: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val layout = LocalAppLayout.current
    val selectedFocus = remember { FocusRequester() }
    val selectedIdx = DEFAULT_QUALITY_OPTIONS.indexOfFirst { it.value == currentQuality }.coerceAtLeast(0)
    LaunchedEffect(layout.isTv) {
        if (layout.isTv) {
            runCatching { selectedFocus.requestFocus() }
        }
    }

    ModalHeader(title = "Качество стриминга по умолчанию", onClose = onDismiss)

    LazyColumn(
        modifier = Modifier.weight(1f, fill = false),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(DEFAULT_QUALITY_OPTIONS, key = { _, opt -> opt.value }) { idx, opt ->
            val isSelected = opt.value == currentQuality
            ModalSelectableRow(
                title = opt.label,
                subtitle = opt.description,
                selected = isSelected,
                focusRequester = if (idx == selectedIdx) selectedFocus else null,
                onClick = { onSelect(opt.value) },
            )
        }
    }
}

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
    val selectedFocus = remember { FocusRequester() }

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

    LaunchedEffect(languages.isNotEmpty(), layout.isTv) {
        if (layout.isTv && languages.isNotEmpty()) {
            runCatching { selectedFocus.requestFocus() }
        }
    }

    ModalHeader(title = "Выбор языка", onClose = onDismiss)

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
            modifier = Modifier
                .weight(1f, fill = false)
                .heightIn(max = if (layout.isCompact) 420.dp else 360.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(filtered, key = { it.code }) { lang ->
                val isSelected = lang.code == currentLangCode
                val useFocus = isSelected || (filtered.firstOrNull()?.code == lang.code && filtered.none { it.code == currentLangCode })
                ModalSelectableRow(
                    title = lang.displayName(),
                    subtitle = lang.subtitleName(),
                    selected = isSelected,
                    focusRequester = if (useFocus) selectedFocus else null,
                    onClick = { onSelect(lang.code) },
                )
            }
        }
    }
}

@Composable
private fun ExitModalContent(
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val layout = LocalAppLayout.current
    val cancelFocus = remember { FocusRequester() }
    val exitFocus = remember { FocusRequester() }
    LaunchedEffect(layout.isTv) {
        if (layout.isTv) {
            runCatching { cancelFocus.requestFocus() }
        }
    }

    ModalHeader(title = "Выйти из JW Video?", onClose = onCancel)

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
            modifier = Modifier.linearFocusOrder(left = null, right = exitFocus),
        )
        TvPillButton(
            text = "Выйти",
            onClick = onConfirm,
            primary = true,
            focusRequester = exitFocus,
            modifier = Modifier.linearFocusOrder(left = cancelFocus, right = null),
        )
    }
}

@Composable
fun ModalSelectableRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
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
        modifier = Modifier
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
