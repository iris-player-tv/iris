package com.nuvio.tv.ui.iris.detail

import android.os.SystemClock
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.core.tracking.TrackingMediaReference
import com.nuvio.tv.domain.model.EpisodeOptionsOverlayStyle
import com.nuvio.tv.domain.model.Video
import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.domain.model.isFlaggedUnavailable
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.irisFocusProgress
import com.nuvio.tv.ui.iris.irisFocusable
import com.nuvio.tv.ui.iris.irisHalo
import com.nuvio.tv.ui.iris.s
import com.nuvio.tv.ui.screens.detail.EpisodeOptionsOverlay
import com.nuvio.tv.ui.screens.detail.adjacentEpisode
import com.nuvio.tv.ui.screens.detail.keepDetailRowWindow
import com.nuvio.tv.ui.screens.detail.requestFocusAfterFrames
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/*
 * Le bloc « saisons + episodes » des maquettes 07 (serie) et 08 (anime) : une colonne de
 * saisons a gauche, puis le titre de la saison, sa progression, et la rangee d'episodes.
 *
 * C'est NOTRE dessin, dans un fichier a nous. Tout le reste vient d'Arc, a l'identique : les
 * donnees (episodes, progression, vus), la memoire du focus (restauration, ancre, fenetre de la
 * rangee), le passage d'une saison a l'autre au bout de la rangee, et le menu d'options d'un
 * episode (appui long), qui est celui d'Arc. La page d'Arc n'a qu'un aiguillage.
 */

private const val SEASON_SELECT_DELAY_MS = 150L
/** Touche maintenue dans la colonne des saisons : une saison au plus tous les 90 ms. */
private const val SEASON_RAIL_REPEAT_MS = 90L
private const val SCROLL_REPEAT_THROTTLE_MS = 80L
private const val RESTORE_FALLBACK_MS = 250L
private const val RESTORE_FOCUS_ATTEMPTS = 24

/** Largeurs de la maquette 07, en pixels du prototype (1920). */
internal const val IRIS_SEASON_RAIL_WIDTH = 326
internal const val IRIS_SEASON_RAIL_GAP = 40
private const val EPISODE_CARD_WIDTH = 300
private const val EPISODE_STILL_HEIGHT = 169
private const val EPISODE_TEXT_HEIGHT = 86

@Composable
private fun seasonLabel(season: Int): String =
    if (season == 0) stringResource(R.string.episodes_specials) else stringResource(R.string.episodes_season, season)

/**
 * La colonne des saisons. Comme les onglets d'Arc, le focus pose sur une saison la choisit
 * apres 150 ms ; OK la choisit tout de suite et passe aux episodes.
 */
@Composable
fun IrisSeasonRail(
    sc: IrisScale,
    seasons: List<Int>,
    selectedSeason: Int,
    episodeCount: (Int) -> Int,
    isFullyWatched: (Int) -> Boolean,
    onSeasonSelected: (Int) -> Unit,
    onSeasonLongPress: (Int) -> Unit,
    selectedFocusRequester: FocusRequester,
    rightFocusRequester: FocusRequester?,
    upFocusRequester: FocusRequester?,
    onUpFromTop: () -> Boolean,
    isFocusEnabled: Boolean,
    height: Int,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val currentRight by rememberUpdatedState(rightFocusRequester)
    val currentSelect by rememberUpdatedState(onSeasonSelected)
    var pending by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(pending) {
        val target = pending ?: return@LaunchedEffect
        delay(SEASON_SELECT_DELAY_MS)
        if (target != selectedSeason) currentSelect(target)
        pending = null
    }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = seasons.indexOf(selectedSeason).coerceAtLeast(0)
    )
    // Haut / bas : c'est la colonne qui deplace le focus, pas la recherche de Compose. Touche
    // maintenue, la saison suivante n'etait pas encore dessinee : le focus sortait de la colonne
    // vers le bas de la fiche, et la page sautait. Au bord, une pression simple sort encore ;
    // une touche maintenue s'arrete sur la premiere ou la derniere saison.
    val requesters = remember(seasons) { seasons.associateWith { FocusRequester() } }
    val currentSelected by rememberUpdatedState(selectedSeason)
    val currentSelectedRequester by rememberUpdatedState(selectedFocusRequester)
    fun requesterOf(season: Int): FocusRequester =
        if (season == currentSelected) currentSelectedRequester else requesters.getValue(season)
    var focusedIndex by remember { mutableIntStateOf(-1) }
    var lastMoveAt by remember { mutableLongStateOf(0L) }
    LazyColumn(
        modifier = modifier.width(sc.d(IRIS_SEASON_RAIL_WIDTH)).height(sc.d(height))
            .onPreviewKeyEvent { e ->
                val n = e.nativeKeyEvent
                val step = when (n.keyCode) {
                    AndroidKeyEvent.KEYCODE_DPAD_DOWN -> 1
                    AndroidKeyEvent.KEYCODE_DPAD_UP -> -1
                    else -> return@onPreviewKeyEvent false
                }
                if (n.action != AndroidKeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                val from = focusedIndex.takeIf { it in seasons.indices } ?: return@onPreviewKeyEvent false
                val to = from + step
                if (to !in seasons.indices) return@onPreviewKeyEvent n.repeatCount > 0
                val now = SystemClock.uptimeMillis()
                if (n.repeatCount > 0 && now - lastMoveAt < SEASON_RAIL_REPEAT_MS) return@onPreviewKeyEvent true
                lastMoveAt = now
                val shown = listState.layoutInfo.visibleItemsInfo.any { it.index == to }
                if (shown && runCatching { requesterOf(seasons[to]).requestFocus() }.isSuccess) {
                    return@onPreviewKeyEvent true
                }
                scope.launch {
                    // La saison quittee reste a l'ecran pendant le defilement : le focus ne se perd pas.
                    val keep = (listState.layoutInfo.visibleItemsInfo.size - 1).coerceAtLeast(1)
                    listState.scrollToItem(if (step > 0) (to - keep + 1).coerceAtLeast(0) else to)
                    withFrameNanos { }
                    runCatching { requesterOf(seasons[to]).requestFocus() }
                }
                true
            },
        state = listState,
        contentPadding = PaddingValues(vertical = sc.d(10)),
        verticalArrangement = Arrangement.spacedBy(sc.d(14))
    ) {
        items(seasons, key = { it }) { season ->
            val isTop = season == seasons.firstOrNull()
            val selected = season == selectedSeason
            val ownRequester = requesters.getValue(season)
            IrisSeasonCard(
                sc = sc,
                label = seasonLabel(season),
                detail = episodeCount(season).let { n ->
                    if (n > 0) pluralStringResource(R.plurals.iris_detail_episode_count, n, n) else ""
                },
                selected = selected,
                watched = isFullyWatched(season),
                focusRequester = if (selected) selectedFocusRequester else ownRequester,
                rightFocusRequester = rightFocusRequester,
                upFocusRequester = if (isTop) upFocusRequester else null,
                isFocusEnabled = isFocusEnabled,
                onUpFromTop = if (isTop) onUpFromTop else null,
                onFocused = {
                    focusedIndex = seasons.indexOf(season)
                    if (season != selectedSeason) pending = season
                },
                onClick = {
                    pending = null
                    if (season != selectedSeason) currentSelect(season)
                    scope.launch {
                        // La rangee de la nouvelle saison se compose d'abord ; son requester suit.
                        withFrameNanos { }
                        currentRight?.requestFocusAfterFrames(frames = 2)
                    }
                },
                onLongClick = { onSeasonLongPress(season) }
            )
        }
    }
}

@Composable
private fun IrisSeasonCard(
    sc: IrisScale,
    label: String,
    detail: String,
    selected: Boolean,
    watched: Boolean,
    focusRequester: FocusRequester,
    rightFocusRequester: FocusRequester?,
    upFocusRequester: FocusRequester?,
    isFocusEnabled: Boolean,
    onUpFromTop: (() -> Boolean)?,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(14))
    Row(
        Modifier
            .focusRequester(focusRequester)
            .focusProperties {
                canFocus = isFocusEnabled
                if (rightFocusRequester != null) right = rightFocusRequester
                if (upFocusRequester != null) up = upFocusRequester
            }
            .onPreviewKeyEvent { e ->
                val n = e.nativeKeyEvent
                if (onUpFromTop != null && n.keyCode == AndroidKeyEvent.KEYCODE_DPAD_UP &&
                    n.action == AndroidKeyEvent.ACTION_DOWN && n.repeatCount == 0
                ) onUpFromTop() else false
            }
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .irisFocusable(onClick, onLongClick)
            .graphicsLayer { val s = 1f + 0.02f * p; scaleX = s; scaleY = s }
            .fillMaxWidth().height(sc.d(85))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(14), sc.d(20))
            .clip(shape)
            .background(Color.White.copy(alpha = if (focused) .10f else if (selected) .07f else .04f))
            .border(
                when {
                    focused -> sc.d(3) * theme.border
                    selected -> sc.d(2)
                    else -> sc.d(1)
                },
                when {
                    focused -> theme.focusBorder
                    selected -> theme.accent.copy(alpha = .7f)
                    else -> Color.White.copy(alpha = .10f)
                },
                shape
            )
            .padding(start = sc.d(28), end = sc.d(22)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(24),
                lineHeight = sc.s(30), fontWeight = FontWeight.Medium, letterSpacing = sc.s(0),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail.isNotBlank()) Text(detail, color = IrisColors.t2, fontFamily = IrisFont,
                fontSize = sc.s(20), lineHeight = sc.s(26), letterSpacing = sc.s(0), maxLines = 1)
        }
        // Lecture pour la saison en cours, coche pour une saison terminee.
        val icon = when {
            watched -> IrisIcons.Check
            selected -> IrisIcons.Play
            else -> null
        }
        if (icon != null) {
            val ink = if (selected || focused) theme.accent else IrisColors.t2
            Box(
                Modifier.size(sc.d(34)).border(sc.d(2), ink, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, Modifier.size(sc.d(if (icon == IrisIcons.Play) 14 else 18)), tint = ink)
            }
        }
    }
}

/** « Saison 2 » a gauche ; « 4 / 10 épisodes », la barre et le pourcentage a droite. */
/** « 59 min », « 1 h », « 1 h 05 » : le format de la maquette, avec ses espaces. */
private fun irisRuntime(minutes: Int): String {
    if (minutes < 60) return "$minutes min"
    val h = minutes / 60
    val m = minutes % 60
    return if (m == 0) "$h h" else "$h h %02d".format(m)
}

@Composable
fun IrisSeasonHeader(sc: IrisScale, season: Int, watched: Int, total: Int, modifier: Modifier = Modifier) {
    val theme = LocalIrisTheme.current
    // Marge droite : la meme que la marge gauche de la fiche, pour que « 0 % » ne colle pas au bord.
    Row(modifier.fillMaxWidth().padding(end = sc.d(84), bottom = sc.d(16)), verticalAlignment = Alignment.CenterVertically) {
        Text(seasonLabel(season), color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(34),
            fontWeight = FontWeight.SemiBold, letterSpacing = sc.s(0), maxLines = 1,
            modifier = Modifier.weight(1f))
        if (total > 0) {
            val fraction = (watched.toFloat() / total).coerceIn(0f, 1f)
            Text(stringResource(R.string.iris_detail_episodes_progress, watched, total), color = IrisColors.t2,
                fontFamily = IrisFont, fontSize = sc.s(20), letterSpacing = sc.s(0), maxLines = 1)
            Box(
                Modifier.padding(horizontal = sc.d(22)).width(sc.d(250)).height(sc.d(8))
                    .clip(RoundedCornerShape(sc.d(4))).background(Color.White.copy(alpha = .16f))
            ) {
                Box(Modifier.fillMaxWidth(fraction).fillMaxHeight()
                    .background(Brush.horizontalGradient(listOf(theme.accentDark, theme.accentLight))))
            }
            Text("${(fraction * 100).toInt()} %", color = IrisColors.t1, fontFamily = IrisFont,
                fontSize = sc.s(20), letterSpacing = sc.s(0), maxLines = 1)
        }
    }
}

/**
 * La rangee d'episodes. Le contrat est celui d'EpisodesRow d'Arc, parametre pour parametre, et
 * son mecanisme est repris tel quel : restauration du focus au retour du lecteur, defilement vers
 * le prochain episode, ancre, fenetre de la rangee, passage de saison en bout de rangee, et le
 * menu d'options d'Arc sur appui long (ou touche Menu).
 */
@Composable
fun IrisEpisodesRow(
    sc: IrisScale,
    episodes: List<Video>,
    episodeProgressMap: Map<Pair<Int, Int>, WatchProgress>,
    episodeRatings: Map<Pair<Int, Int>, Double>,
    watchedEpisodes: Set<Pair<Int, Int>>,
    rewatchedEpisodes: Set<Pair<Int, Int>>,
    episodeWatchedPendingKeys: Set<String>,
    blurUnwatchedEpisodes: Boolean,
    episodeOptionsOverlayStyle: EpisodeOptionsOverlayStyle,
    onEpisodeClick: (Video) -> Unit,
    canPlayEpisode: (Video) -> Boolean,
    onEpisodeManualPlayClick: (Video) -> Unit,
    onEpisodeStartFromBeginningClick: (Video) -> Unit,
    onToggleEpisodeWatched: (Video) -> Unit,
    onMarkEpisodeRewatched: (Video) -> Unit,
    onUnmarkEpisodeRewatched: (Video) -> Unit,
    showManualPlayOption: Boolean,
    onMarkSeasonWatched: (Int) -> Unit,
    onMarkSeasonUnwatched: (Int) -> Unit,
    isSeasonFullyWatched: Boolean,
    selectedSeason: Int,
    onOpenEpisodeComments: (Video) -> Unit,
    showOpenEpisodeComments: Boolean,
    onMarkPreviousEpisodesWatched: (Video) -> Unit,
    upFocusRequester: FocusRequester?,
    downFocusRequester: FocusRequester?,
    leftFocusRequester: FocusRequester?,
    episodeFocusRequesters: MutableMap<String, FocusRequester>,
    restoreEpisodeId: String?,
    restoreFocusToken: Int,
    onRestoreFocusHandled: () -> Unit,
    onEpisodeFocused: (Video) -> Unit,
    scrollToEpisodeId: String?,
    onScrollToEpisodeHandled: () -> Unit,
    anchorEpisodeId: String?,
    windowResetKey: String?,
    ratingMedia: (Video) -> TrackingMediaReference?,
    onSeasonEdgeReached: (direction: Int) -> Boolean
) {
    val deduped = remember(episodes) { episodes.distinctBy { it.id } }
    var optionsEpisode by remember { mutableStateOf<Video?>(null) }
    val focusedId = remember { mutableStateOf<String?>(null) }
    val density = LocalDensity.current
    val initialIndex = remember(deduped, restoreEpisodeId, scrollToEpisodeId, anchorEpisodeId) {
        val id = restoreEpisodeId ?: scrollToEpisodeId ?: anchorEpisodeId
        val i = deduped.indexOfFirst { it.id == id }
        if (restoreEpisodeId != null) (i - 1).coerceAtLeast(0) else i.coerceAtLeast(0)
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val windowIds = remember(deduped) { deduped.map { it.id } }
    listState.keepDetailRowWindow(
        itemIds = windowIds,
        lazyKeyAt = { index -> deduped.getOrNull(index)?.id },
        resetKey = windowResetKey
    )
    var lastRepeat by remember { mutableStateOf(0L) }
    val ids = remember(deduped) { deduped.mapTo(mutableSetOf()) { it.id } }
    LaunchedEffect(ids, episodeFocusRequesters) { episodeFocusRequesters.keys.retainAll(ids) }
    // Une carte et demie a gauche de l'episode vise : il ne colle pas au bord.
    val leadPx = with(density) { (sc.d(EPISODE_CARD_WIDTH) * 2f / 3f - sc.d(24)).roundToPx() }

    LaunchedEffect(restoreFocusToken, restoreEpisodeId, deduped) {
        if (restoreFocusToken <= 0 || restoreEpisodeId.isNullOrBlank()) return@LaunchedEffect
        if (deduped.none { it.id == restoreEpisodeId }) {
            if (deduped.isEmpty()) return@LaunchedEffect
            delay(RESTORE_FALLBACK_MS)
            if (deduped.none { it.id == restoreEpisodeId }) onRestoreFocusHandled()
            return@LaunchedEffect
        }
        val index = deduped.indexOfFirst { it.id == restoreEpisodeId }
        if (index >= 0) listState.scrollToItem(index, scrollOffset = -leadPx)
        repeat(RESTORE_FOCUS_ATTEMPTS) {
            val requester = episodeFocusRequesters[restoreEpisodeId]
            if (requester != null && requester.requestFocusAfterFrames(frames = 1)) {
                delay(RESTORE_FALLBACK_MS)
                onRestoreFocusHandled()
                return@LaunchedEffect
            }
            withFrameNanos { }
        }
    }
    LaunchedEffect(scrollToEpisodeId, deduped) {
        if (scrollToEpisodeId.isNullOrBlank()) return@LaunchedEffect
        val index = deduped.indexOfFirst { it.id == scrollToEpisodeId }
        if (index < 0) return@LaunchedEffect
        listState.scrollToItem(index, scrollOffset = -leadPx)
        onScrollToEpisodeHandled()
    }
    var anchorPlaced by remember { mutableStateOf(false) }
    LaunchedEffect(deduped) {
        if (anchorPlaced) return@LaunchedEffect
        if (!restoreEpisodeId.isNullOrBlank() || !scrollToEpisodeId.isNullOrBlank()) {
            anchorPlaced = true
            return@LaunchedEffect
        }
        val anchor = anchorEpisodeId ?: run { anchorPlaced = true; return@LaunchedEffect }
        val index = deduped.indexOfFirst { it.id == anchor }
        if (index < 0) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.map { it.index } }.first { it.isNotEmpty() }
        if (index !in listState.layoutInfo.visibleItemsInfo.map { it.index }) listState.scrollToItem(index)
        anchorPlaced = true
    }

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .onPreviewKeyEvent { event ->
                val n = event.nativeKeyEvent
                val horizontal = n.keyCode == AndroidKeyEvent.KEYCODE_DPAD_LEFT ||
                    n.keyCode == AndroidKeyEvent.KEYCODE_DPAD_RIGHT
                if (horizontal && n.action == AndroidKeyEvent.ACTION_DOWN && n.repeatCount == 0) {
                    val towardEnd = n.keyCode == AndroidKeyEvent.KEYCODE_DPAD_RIGHT
                    val edgeId = if (towardEnd) deduped.lastOrNull()?.id else deduped.firstOrNull()?.id
                    if (edgeId != null && focusedId.value == edgeId &&
                        onSeasonEdgeReached(if (towardEnd) 1 else -1)
                    ) return@onPreviewKeyEvent true
                }
                if (horizontal && n.action == AndroidKeyEvent.ACTION_DOWN && n.repeatCount > 0) {
                    val now = System.currentTimeMillis()
                    if (now - lastRepeat < SCROLL_REPEAT_THROTTLE_MS) return@onPreviewKeyEvent true
                    lastRepeat = now
                }
                false
            },
        state = listState,
        // Le halo et l'agrandissement du focus debordent de la carte : on leur laisse la place.
        contentPadding = PaddingValues(start = sc.d(6), end = sc.d(84), top = sc.d(14), bottom = sc.d(26)),
        horizontalArrangement = Arrangement.spacedBy(sc.d(24))
    ) {
        items(deduped, key = { it.id }, contentType = { "iris_episode" }) { episode ->
            val key = remember(episode.season, episode.episode) {
                episode.season?.let { s -> episode.episode?.let { e -> s to e } }
            }
            val progress = key?.let { episodeProgressMap[it] }
            val watched = progress?.isCompleted() == true || (key != null && watchedEpisodes.contains(key))
            val requester = remember(episode.id) { episodeFocusRequesters.getOrPut(episode.id) { FocusRequester() } }
            val isRestoreTarget = episode.id == restoreEpisodeId
            IrisEpisodeCard(
                sc = sc,
                episode = episode,
                progress = progress?.takeIf { it.isInProgress() }?.progressPercentage,
                watched = watched,
                blur = blurUnwatchedEpisodes && !watched,
                focusRequester = requester,
                upFocusRequester = upFocusRequester,
                downFocusRequester = downFocusRequester,
                leftFocusRequester = if (episode.id == deduped.firstOrNull()?.id) leftFocusRequester else null,
                isFocusEnabled = restoreEpisodeId.isNullOrBlank() || isRestoreTarget,
                onFocused = {
                    focusedId.value = episode.id
                    onEpisodeFocused(episode)
                    if (isRestoreTarget) onRestoreFocusHandled()
                },
                onClick = { onEpisodeClick(episode) },
                onLongClick = { optionsEpisode = episode }
            )
        }
    }

    optionsEpisode?.let { selected ->
        val sel = selected.season?.let { s -> selected.episode?.let { e -> s to e } }
        val first = deduped.minByOrNull { it.episode ?: Int.MAX_VALUE }
        EpisodeOptionsOverlay(
            episode = selected,
            imdbRating = sel?.let { episodeRatings[it] },
            isWatched = sel != null && (episodeProgressMap[sel]?.isCompleted() == true || watchedEpisodes.contains(sel)),
            isRewatched = sel != null && rewatchedEpisodes.contains(sel),
            hasActiveRewatch = rewatchedEpisodes.isNotEmpty(),
            blurUnwatchedEpisodes = blurUnwatchedEpisodes,
            style = episodeOptionsOverlayStyle,
            isPending = episodeWatchedPendingKeys.contains("${selected.id}:${selected.season ?: -1}:${selected.episode ?: -1}"),
            isSeasonFullyWatched = isSeasonFullyWatched,
            hasPreviousEpisodes = selected.episode != null && first?.episode != null && selected.episode > first.episode,
            hasProgress = sel?.let { episodeProgressMap[it] }?.let { !it.isCompleted() && it.position > 0 } ?: false,
            onDismiss = { optionsEpisode = null },
            onNavigateEpisode = { step -> adjacentEpisode(deduped, selected, step)?.let { optionsEpisode = it } },
            isPlayEnabled = canPlayEpisode(selected),
            onPlay = { onEpisodeClick(selected); optionsEpisode = null },
            onStartFromBeginning = { onEpisodeStartFromBeginningClick(selected); optionsEpisode = null },
            onOpenEpisodeComments = { onOpenEpisodeComments(selected); optionsEpisode = null },
            showOpenEpisodeComments = showOpenEpisodeComments,
            onPlayManually = { onEpisodeManualPlayClick(selected); optionsEpisode = null },
            showPlayManually = showManualPlayOption && canPlayEpisode(selected),
            onToggleWatched = { onToggleEpisodeWatched(selected); optionsEpisode = null },
            onMarkRewatched = { onMarkEpisodeRewatched(selected); optionsEpisode = null },
            onUnmarkRewatched = { onUnmarkEpisodeRewatched(selected); optionsEpisode = null },
            onMarkSeasonWatched = { onMarkSeasonWatched(selectedSeason); optionsEpisode = null },
            onMarkSeasonUnwatched = { onMarkSeasonUnwatched(selectedSeason); optionsEpisode = null },
            onMarkPreviousEpisodesWatched = { onMarkPreviousEpisodesWatched(selected); optionsEpisode = null },
            ratingMedia = ratingMedia(selected)
        )
    }
}

/**
 * La carte d'episode de la maquette 07 : l'image en haut avec sa barre de progression, puis
 * « Épisode 4 », le titre, et a droite la coche (vu) ou la duree. Au focus, le bouton rond.
 */
@Composable
private fun IrisEpisodeCard(
    sc: IrisScale,
    episode: Video,
    progress: Float?,
    watched: Boolean,
    blur: Boolean,
    focusRequester: FocusRequester,
    upFocusRequester: FocusRequester?,
    downFocusRequester: FocusRequester?,
    leftFocusRequester: FocusRequester?,
    isFocusEnabled: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(14))
    val unavailable = remember(episode.id, episode.available, episode.released) { episode.isFlaggedUnavailable() }
    val runtime = remember(episode.runtime) { episode.runtime?.takeIf { it > 0 }?.let { irisRuntime(it) } }
    val number = episode.episode
    Column(
        Modifier
            .focusRequester(focusRequester)
            .focusProperties {
                canFocus = isFocusEnabled
                if (upFocusRequester != null) up = upFocusRequester
                if (downFocusRequester != null) down = downFocusRequester
                if (leftFocusRequester != null) left = leftFocusRequester
            }
            .onPreviewKeyEvent { e ->
                // La touche Menu ouvre les options, comme chez Arc.
                val n = e.nativeKeyEvent
                if (n.keyCode == AndroidKeyEvent.KEYCODE_MENU && n.action == AndroidKeyEvent.ACTION_DOWN) {
                    onLongClick(); true
                } else false
            }
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .irisFocusable(onClick, onLongClick)
            .graphicsLayer { val s = 1f + 0.04f * p; scaleX = s; scaleY = s }
            .width(sc.d(EPISODE_CARD_WIDTH))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(14), sc.d(24))
            .clip(shape)
            .background(IrisColors.card)
            .border(if (focused) sc.d(3) * theme.border else sc.d(1),
                if (focused) theme.focusBorder else IrisColors.cardBorder, shape)
            .alpha(if (unavailable && !focused) .55f else 1f)
    ) {
        Box(Modifier.fillMaxWidth().height(sc.d(EPISODE_STILL_HEIGHT)).background(Color(0xFF1C1C1C))) {
            if (!episode.thumbnail.isNullOrBlank()) {
                AsyncImage(
                    model = episode.thumbnail,
                    contentDescription = episode.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().then(if (blur) Modifier.blur(sc.d(18)) else Modifier)
                )
            } else {
                Icon(IrisIcons.Film, null, Modifier.align(Alignment.Center).size(sc.d(40)), tint = IrisColors.t3)
            }
            if (progress != null && progress > 0f) {
                Box(
                    Modifier.align(Alignment.BottomStart).padding(horizontal = sc.d(14), vertical = sc.d(12))
                        .fillMaxWidth(.72f).height(sc.d(5)).clip(RoundedCornerShape(sc.d(3)))
                        .background(Color.White.copy(alpha = .28f))
                ) {
                    Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight()
                        .background(Brush.horizontalGradient(listOf(theme.accentDark, theme.accentLight))))
                }
            }
            if (focused && !unavailable) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(sc.d(12)).size(sc.d(46))
                        .background(Color.Black.copy(alpha = .55f), CircleShape)
                        .border(sc.d(2), theme.accent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(IrisIcons.Play, null, Modifier.padding(start = sc.d(3)).size(sc.d(20)), tint = theme.accent)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().height(sc.d(EPISODE_TEXT_HEIGHT)).padding(horizontal = sc.d(18)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (number != null) stringResource(R.string.iris_detail_episode_number, number)
                    else stringResource(R.string.episodes_episode),
                    color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(18),
                    lineHeight = sc.s(24), letterSpacing = sc.s(0), maxLines = 1
                )
                val title = episode.title.takeIf { it.isNotBlank() }
                if (title != null) Text(title, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(20),
                    lineHeight = sc.s(26), fontWeight = FontWeight.Medium, letterSpacing = sc.s(0),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(sc.d(10)))
            when {
                watched -> Box(
                    Modifier.size(sc.d(30)).border(sc.d(2), theme.accent, CircleShape),
                    contentAlignment = Alignment.Center
                ) { Icon(IrisIcons.Check, null, Modifier.size(sc.d(16)), tint = theme.accent) }
                unavailable -> Text(stringResource(R.string.iris_detail_episode_upcoming), color = IrisColors.t3,
                    fontFamily = IrisFont, fontSize = sc.s(17), letterSpacing = sc.s(0), maxLines = 1)
                runtime != null -> Text(runtime, color = IrisColors.t2, fontFamily = IrisFont,
                    fontSize = sc.s(18), letterSpacing = sc.s(0), maxLines = 1)
            }
        }
    }
}
