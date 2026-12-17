package com.nuvio.tv.ui.screens.detail

import com.nuvio.tv.ui.theme.NuvioTheme

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.ui.focus.focusProperties
import com.nuvio.tv.ui.iris.s
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.ui.components.GridContentCard
import com.nuvio.tv.ui.components.PanelEyebrow
import com.nuvio.tv.ui.components.PosterCardStyle
import com.nuvio.tv.ui.components.rememberScaledPosterCardStyle

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
fun CollectionSection(
    items: List<MetaPreview>,
    listState: LazyListState,
    title: String? = null,
    posterCardCornerRadius: Dp = NuvioTheme.spacing.md,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    sectionFocusRequester: FocusRequester? = null,
    restoreItemId: String? = null,
    restoreFocusToken: Int = 0,
    blockDefaultRestore: Boolean = false,
    lastFocusedItemId: String? = null,
    onLastFocusedItemIdChange: (String) -> Unit = {},
    onRestoreFocusHandled: () -> Unit = {},
    onItemFocused: (MetaPreview) -> Unit = {},
    onItemClick: (MetaPreview) -> Unit,
    onItemLongPress: (MetaPreview) -> Unit = {},
    isItemWatched: (MetaPreview) -> Boolean = { false },
    windowResetKey: String? = null,
    /** Iris : le nom de la saga (en-tete avec progression) et le film ouvert (« CE FILM »). */
    irisSagaName: String? = null,
    irisCurrentId: String? = null,
    irisCurrentName: String? = null,
    irisCurrentYear: String? = null
) {
    if (items.isEmpty()) return
    val iris = IRIS_DETAIL_ENABLED
    val irisSc = com.nuvio.tv.ui.iris.rememberIrisScale()
    val irisContext = androidx.compose.ui.platform.LocalContext.current

    val itemIds = remember(items) { items.map { it.id } }
    listState.keepDetailRowWindow(
        itemIds = itemIds,
        lazyKeyAt = { index ->
            items.getOrNull(index)?.let { previewRowLazyKey(index, it.id, it.name) }
        },
        resetKey = windowResetKey
    )

    val firstItemFocusRequester = remember { FocusRequester() }
    val restoreFocusRequester = remember { FocusRequester() }
    val itemFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val lastFocusedRequester = remember(lastFocusedItemId, items, restoreItemId) {
        when {
            lastFocusedItemId == null -> firstItemFocusRequester
            lastFocusedItemId == restoreItemId -> restoreFocusRequester
            lastFocusedItemId == items.firstOrNull()?.id -> firstItemFocusRequester
            else -> itemFocusRequesters.getOrPut(lastFocusedItemId) { FocusRequester() }
        }
    }

    val suppressRestoreScroll = !restoreItemId.isNullOrBlank()
    var restorePending by remember(restoreItemId) { mutableStateOf(suppressRestoreScroll) }
    var placedFocused by remember(restoreItemId) { mutableStateOf(false) }
    LaunchedEffect(restoreItemId) {
        if (restoreItemId.isNullOrBlank()) return@LaunchedEffect
        restoreFocusRequester.requestFocusAfterFrames(frames = 0)
    }
    val restoreNoScrollResponder = remember {
        object : BringIntoViewResponder {
            override fun calculateRectForParent(localRect: Rect): Rect = Rect.Zero
            override suspend fun bringChildIntoView(localRect: () -> Rect?) {}
        }
    }
    val restoreItemModifier = if (suppressRestoreScroll) {
        Modifier.bringIntoViewResponder(restoreNoScrollResponder)
    } else {
        Modifier
    }

    LaunchedEffect(items) {
        val validIds = items.mapTo(mutableSetOf()) { it.id }
        itemFocusRequesters.keys.retainAll(validIds)
    }

    val landscapeStyle = rememberScaledPosterCardStyle(remember(posterCardCornerRadius) {
        PosterCardStyle(
            width = 260.dp,
            height = 146.dp,
            cornerRadius = posterCardCornerRadius,
            focusedBorderWidth = NuvioTheme.spacing.xxs,
            focusedScale = 1.02f
        )
    })

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (title.isNullOrBlank()) NuvioTheme.spacing.sm else 20.dp, bottom = NuvioTheme.spacing.sm)
    ) {
        if (iris) {
            val sagaName = irisSagaTitle(irisSagaName ?: title)
            if (!sagaName.isNullOrBlank()) {
                com.nuvio.tv.ui.iris.detail.IrisSagaHeader(
                    sc = irisSc,
                    name = sagaName,
                    total = items.size,
                    seen = items.count(isItemWatched),
                    modifier = Modifier.padding(start = detailStartInset, top = irisSc.d(14))
                )
            }
        } else if (!title.isNullOrBlank()) {
            Box(modifier = Modifier.padding(start = detailStartInset, end = NuvioTheme.spacing.xxxl)) {
                PanelEyebrow(text = title)
            }
        }
        LazyRow(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (sectionFocusRequester != null) Modifier.focusRequester(sectionFocusRequester) else Modifier)
                .focusRestorer {
                    when {
                        restorePending -> restoreFocusRequester
                        blockDefaultRestore -> FocusRequester.Cancel
                        else -> lastFocusedRequester
                    }
                }
                .focusGroup(),
            contentPadding = if (iris) {
                PaddingValues(start = detailStartInset, end = detailStartInset, top = irisSc.d(26), bottom = irisSc.d(24))
            } else {
                PaddingValues(start = detailStartInset, end = NuvioTheme.spacing.xxxl, top = 6.dp, bottom = 6.dp)
            },
            horizontalArrangement = Arrangement.spacedBy(if (iris) irisSc.d(28) else NuvioTheme.spacing.md)
        ) {
            itemsIndexed(
                items = items,
                key = { index, item -> previewRowLazyKey(index, item.id, item.name) }
            ) { index, item ->
                val isRestoreTarget = item.id == restoreItemId
                val isFirstItem = index == 0
                val focusRequester = when {
                    isRestoreTarget -> restoreFocusRequester
                    isFirstItem -> firstItemFocusRequester
                    else -> remember(item.id) { itemFocusRequesters.getOrPut(item.id) { FocusRequester() } }
                }

                Column(
                    modifier = restoreItemModifier.then(
                        if (isRestoreTarget && suppressRestoreScroll) {
                            Modifier.onPlaced {
                                if (placedFocused) return@onPlaced
                                placedFocused = true
                                runCatching { focusRequester.requestFocus() }
                            }
                        } else {
                            Modifier
                        }
                    )
                ) {
                    val onCardFocused = {
                        onLastFocusedItemIdChange(item.id)
                        onItemFocused(item)
                        if (isRestoreTarget && !restoreItemId.isNullOrBlank()) {
                            restorePending = false
                            onRestoreFocusHandled()
                        }
                    }
                    if (iris) {
                        // Iris (maquette validee le 17/12) : l'ordre de la saga, le ✓ des films vus,
                        // « CE FILM » sur la fiche ouverte, le logo du film sur son image.
                        androidx.compose.runtime.LaunchedEffect(item.id) {
                            com.nuvio.tv.ui.iris.IrisLogoGuard.fetchLogo(irisContext, item.id)
                        }
                        val sagaLogo = com.nuvio.tv.ui.iris.IrisLogoGuard.logoFor(item.id)
                        val current = irisIsCurrent(item, irisCurrentId, irisCurrentName, irisCurrentYear)
                        val watched = isItemWatched(item)
                        com.nuvio.tv.ui.iris.IrisCard(
                            sc = irisSc,
                            width = 500,
                            height = 281,
                            image = item.background ?: item.poster,
                            title = item.name,
                            // Le logo dans l'image quand on l'a ; sinon rien dessus, le titre est dessous.
                            titleLogo = sagaLogo,
                            caption = sagaLogo != null,
                            indexLabel = (index + 1).toString(),
                            cornerLabel = when {
                                current -> androidx.compose.ui.res.stringResource(com.nuvio.tv.R.string.iris_saga_this_film)
                                watched -> "\u2713"
                                else -> null
                            },
                            cornerAccent = current,
                            modifier = Modifier
                                .focusRequester(focusRequester)
                                .focusProperties {
                                    if (upFocusRequester != null) up = upFocusRequester
                                    if (downFocusRequester != null) down = downFocusRequester
                                },
                            onFocused = onCardFocused,
                            onLongClick = { onItemLongPress(item) },
                            onClick = { onItemClick(item) }
                        )
                        val sub = listOfNotNull(
                            item.releaseInfo?.takeIf { it.isNotBlank() },
                            if (watched && !current) androidx.compose.ui.res.stringResource(com.nuvio.tv.R.string.iris_saga_seen) else null
                        ).joinToString(" · ")
                        androidx.compose.foundation.layout.Spacer(Modifier.height(irisSc.d(16)))
                        Text(
                            text = item.name,
                            color = com.nuvio.tv.ui.iris.IrisColors.t1,
                            fontFamily = com.nuvio.tv.ui.iris.IrisFont,
                            fontSize = irisSc.s(21),
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(irisSc.d(500))
                        )
                        if (sub.isNotBlank()) Text(
                            text = sub,
                            color = com.nuvio.tv.ui.iris.IrisColors.t2,
                            fontFamily = com.nuvio.tv.ui.iris.IrisFont,
                            fontSize = irisSc.s(18),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                    GridContentCard(
                        item = item,
                        onClick = { onItemClick(item) },
                        onLongPress = { onItemLongPress(item) },
                        posterCardStyle = landscapeStyle,
                        showLabel = true,
                        imageCrossfade = true,
                        isWatched = isItemWatched(item),
                        focusRequester = focusRequester,
                        upFocusRequester = upFocusRequester,
                        downFocusRequester = downFocusRequester,
                        onFocused = onCardFocused
                    )
                    }
                    val year = item.releaseInfo
                    if (!iris && !year.isNullOrBlank()) {
                        Text(
                            text = year,
                            style = MaterialTheme.typography.bodySmall,
                            color = NuvioTheme.colors.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .width(landscapeStyle.width)
                                .padding(start = NuvioTheme.spacing.xxs, end = NuvioTheme.spacing.xxs, top = NuvioTheme.spacing.xxs)
                        )
                    }
                }
            }
        }
    }
}

/** « Dune - Saga » -> « Dune », « Harry Potter Collection » -> « Harry Potter ». */
private fun irisSagaTitle(raw: String?): String? = raw
    ?.replace(Regex("""\s*[-–:]?\s*(saga|collection)\s*$""", RegexOption.IGNORE_CASE), "")
    ?.replace(Regex("""^(saga|collection)\s+""", RegexOption.IGNORE_CASE), "")
    ?.trim()
    ?.ifBlank { raw }

/** Le film de la fiche ouverte : meme identifiant, ou meme titre (les ids d'une saga sont tmdb:, la fiche souvent tt). */
private fun irisIsCurrent(item: MetaPreview, id: String?, name: String?, year: String?): Boolean {
    if (!id.isNullOrBlank() && item.id == id) return true
    if (name.isNullOrBlank()) return false
    fun norm(v: String) = java.text.Normalizer.normalize(v, java.text.Normalizer.Form.NFD).lowercase().filter { it.isLetterOrDigit() }
    val a = norm(item.name)
    val b = norm(name)
    if (a.isEmpty() || b.isEmpty()) return false
    if (a == b) return true
    val sameYear = !year.isNullOrBlank() && item.releaseInfo?.take(4) == year.take(4)
    return sameYear && (a.contains(b) || b.contains(a))
}
