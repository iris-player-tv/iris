@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, kotlinx.coroutines.FlowPreview::class)

package com.nuvio.tv.ui.iris.universes

import com.nuvio.tv.ui.iris.IRIS_ROWS_CACHE_WINDOW
import com.nuvio.tv.ui.iris.IrisRowPrefetch
import com.nuvio.tv.ui.iris.irisVisibleCards
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.size.Scale
import com.nuvio.tv.R
import com.nuvio.tv.core.iris.IrisSagaProgress
import com.nuvio.tv.domain.model.CollectionFolder
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.IrisText
import com.nuvio.tv.ui.iris.LocalIrisHeroActions
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.irisFocusProgress
import com.nuvio.tv.ui.iris.irisFocusable
import com.nuvio.tv.ui.iris.irisHalo
import com.nuvio.tv.ui.iris.s
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.launch

/**
 * L'UNIVERS -- maquettes 18 et 19 (dessin des cartes : maquette 04).
 *
 * En haut, la saga EN COURS : celle dont on a lance ou vu un film en dernier, d'apres
 * l'historique actif. Sans historique, la premiere saga du profil, avec « Commencer ».
 * En dessous, « Toutes mes sagas » : « Commencées » d'abord, puis une rangee par dossier du
 * profil (« Action et aventure »…). Descendre dans ces rangees fait monter un en-tete fixe et
 * le fond suit la saga qui a le focus.
 *
 * Rien n'est charge en masse : une carte demande sa saga quand elle est composee.
 */
private val NoAutoScroll = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}

private class SagaRowModel(val key: String, val title: String, val sagas: List<IrisSaga>)

private class RowRegistry {
    val focus = HashMap<String, () -> Unit>()
}

/** Ou commencent les rangees quand on parcourt : sous l'en-tete « Toutes mes sagas ». */
private const val BROWSE_TOP = 296
private const val UNIVERSE_BATCH_MS = 300L
private const val UNIVERSE_BACKDROP_SETTLE_MS = 280L
private const val UNIVERSE_WARM_AHEAD = 8
private const val UNIVERSE_WARM_BEHIND = 2
private const val UNIVERSE_WARM_ROW = 6

/**
 * Prepare des tuiles avant qu'elles n'entrent a l'ecran, comme l'accueil le fait pour ses
 * affiches : les infos de la saga sont demandees, et l'image est chargee et decodee a la taille
 * de la tuile. Sans ca, chaque tuile arrivait vide puis se remplissait sous les yeux.
 */
private class SagaWarmer(private val context: android.content.Context) {
    private val asked = HashSet<String>()
    fun warm(
        sagas: List<IrisSaga>, infos: Map<String, IrisSagaInfo>, logos: Map<String, IrisSagaLogo>,
        onRequest: (IrisSaga) -> Unit, width: Int, height: Int
    ) {
        sagas.forEach { saga ->
            val info = infos[saga.key]
            if (info == null) {
                onRequest(saga)
                return@forEach
            }
            logos[saga.key]?.url?.takeIf { it.isNotEmpty() && asked.add(it) }?.let { logo ->
                context.imageLoader.enqueue(ImageRequest.Builder(context).data(logo).build())
            }
            val url = info.backdrop?.replace("/w1280/", "/w780/") ?: return@forEach
            if (asked.add(url)) {
                context.imageLoader.enqueue(
                    ImageRequest.Builder(context).data(url).size(width, height).scale(Scale.FILL).build()
                )
            }
        }
    }
}

@Composable
internal fun IrisUniversesIndex(
    viewModel: IrisUniversesViewModel,
    onOpenSaga: (sagaKey: String) -> Unit,
    onOpenFolder: (collectionId: String, folderId: String) -> Unit,
    onOpenFilm: (itemId: String, play: Boolean) -> Unit,
    empty: @Composable (IrisScale) -> Unit
) {
    LaunchedEffect(Unit) { viewModel.prepareLanding() }
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    // Les infos arrivent saga par saga et les IMDb film par film : a chaque arrivee, toute la page
    // se redessinait, des dizaines de fois par seconde pendant le chargement. Regroupees ici.
    val infos by remember { viewModel.infos.sample(UNIVERSE_BATCH_MS) }.collectAsStateWithLifecycle(viewModel.infos.value)
    val extras by remember { viewModel.extras.sample(UNIVERSE_BATCH_MS) }.collectAsStateWithLifecycle(viewModel.extras.value)
    val imdb by remember { viewModel.imdb.sample(UNIVERSE_BATCH_MS) }.collectAsStateWithLifecycle(viewModel.imdb.value)
    val logos by remember { viewModel.logos.sample(UNIVERSE_BATCH_MS) }.collectAsStateWithLifecycle(viewModel.logos.value)
    val watched by viewModel.watched.collectAsStateWithLifecycle()
    val started by viewModel.started.collectAsStateWithLifecycle()
    val landing by viewModel.landing.collectAsStateWithLifecycle()
    val fromHistory by viewModel.fromHistory.collectAsStateWithLifecycle()
    val chrono by viewModel.chrono.collectAsStateWithLifecycle()
    val hidden by viewModel.hidden.collectAsStateWithLifecycle()
    val today = remember { irisToday() }

    val sagas = remember(collections) { collections?.let(::extractSagas).orEmpty() }
    val collectionCount = remember(collections) {
        val sagaFolders = collections?.let(::sagaFolderIds).orEmpty()
        collections.orEmpty().sumOf { c -> c.folders.count { f -> (c.id + "/" + f.id) !in sagaFolders && !f.holdsSagas() && !f.isLiveFolder() } }
    }
    val progress: Map<String, IrisSagaProgress> = remember(sagas, infos, watched, started, imdb, extras) {
        buildMap {
            sagas.forEach { saga ->
                val info = infos[saga.key] ?: return@forEach
                sagaProgress(info, watched, started, imdb, extras, today)?.let { put(saga.key, it) }
            }
        }
    }
    // Les rangees ne changent que si la liste des sagas commencees change, pas a chaque info.
    val startedKeys = remember(progress) { progress.filterValues { it.started }.keys }
    // « Ne plus proposer » sort aussi la saga des « Commencées » ; « Plus tard » l'y laisse.
    val dropped = remember(hidden) { hidden.filterValues { it.mode == IrisSagaHide.NEVER }.keys }
    val rows = remember(sagas, startedKeys, fromHistory, dropped) {
        buildList {
            val begun = (fromHistory.mapNotNull { k -> sagas.firstOrNull { it.key == k } } +
                sagas.filter { it.key in startedKeys }).distinctBy { it.key }.filter { it.key !in dropped }
            if (begun.isNotEmpty()) add(SagaRowModel("__started__", "", begun))
            sagas.groupBy { it.shelfId }.forEach { (id, list) -> add(SagaRowModel(id, list.first().shelfTitle, list)) }
        }
    }

    // Tous les logos des l'ouverture, rangee par rangee dans l'ordre d'affichage.
    LaunchedEffect(rows) { viewModel.requestLogos(rows.flatMap { it.sagas }.distinctBy { it.key }) }

    val landingSaga = sagas.firstOrNull { it.key == landing?.key }
    val landingInfo = landingSaga?.let { infos[it.key] }
    LaunchedEffect(landingSaga?.key) { landingSaga?.let(viewModel::request) }
    LaunchedEffect(landingInfo != null, landingSaga?.key) { landingInfo?.let(viewModel::requestExtras) }
    val siblings = remember(sagas, landingSaga, infos, progress) {
        val current = landingSaga ?: return@remember emptyList<Pair<IrisSaga, IrisSagaInfo?>>()
        sagas.filter { it.shelfId == current.shelfId && it.key != current.key }
            .sortedBy { if (progress[it.key]?.finished == true) 1 else 0 }
            .take(2)
            .map { it to infos[it.key] }
    }
    siblings.forEach { (s, i) -> if (i == null) LaunchedEffect(s.key) { viewModel.request(s) } }

    IrisText {
    CompositionLocalProvider(LocalBringIntoViewSpec provides NoAutoScroll) {
    BoxWithConstraints(Modifier.fillMaxSize().background(IrisColors.bg)) {
        val sc = com.nuvio.tv.ui.iris.rememberIrisScale(maxWidth.value, maxHeight.value)
        if (collections == null) return@BoxWithConstraints
        if (sagas.isEmpty()) {
            empty(sc)
            return@BoxWithConstraints
        }
        val scope = rememberCoroutineScope()
        // Les rangees voisines sont construites d'avance, avec toutes leurs tuiles visibles.
        val columnState = rememberLazyListState(cacheWindow = IRIS_ROWS_CACHE_WINDOW)
        val registry = remember { RowRegistry() }
        val primaryFocus = remember { FocusRequester() }
        var browsing by rememberSaveable { mutableStateOf(false) }
        var focusedSagaKey by rememberSaveable { mutableStateOf<String?>(null) }
        var focusedRowKey by rememberSaveable { mutableStateOf<String?>(null) }
        val latestRows by rememberUpdatedState(rows)
        val context = LocalContext.current
        val warmer = remember { SagaWarmer(context) }
        val tileWidth = with(LocalDensity.current) { sc.d(344).roundToPx() }
        val tileHeight = with(LocalDensity.current) { sc.d(194).roundToPx() }
        // Les rangees voisines de celle qu'on parcourt : leurs premieres tuiles sont pretes avant
        // qu'on y descende (une rangee pas encore a l'ecran n'est pas composee).
        LaunchedEffect(focusedRowKey, rows, infos, logos) {
            delay(150)
            val here = rows.indexOfFirst { it.key == focusedRowKey }.coerceAtLeast(0)
            listOf(here - 1, here + 1, here + 2).mapNotNull(rows::getOrNull).forEach { r ->
                warmer.warm(r.sagas.take(UNIVERSE_WARM_ROW), infos, logos, viewModel::request, tileWidth, tileHeight)
            }
        }

        val focusRow: (Int) -> Unit = { index ->
            scope.launch {
                val row = latestRows.getOrNull(index) ?: return@launch
                browsing = true
                // Les rangees commencent a l'element 2 (apres la saga en cours et son titre).
                columnState.animateScrollToItem(index + 2)
                if (registry.focus[row.key] == null) repeat(2) { withFrameNanos { } }
                registry.focus[row.key]?.invoke()
            }
        }
        val backToLanding: () -> Unit = {
            scope.launch {
                browsing = false
                columnState.animateScrollToItem(0)
                repeat(2) { withFrameNanos { } }
                runCatching { primaryFocus.requestFocus() }
            }
        }

        // Premier focus : le bouton principal de la saga en cours.
        val ready = landingSaga != null
        LaunchedEffect(ready) {
            if (!ready) return@LaunchedEffect
            repeat(3) { withFrameNanos { } }
            if (browsing) {
                val index = latestRows.indexOfFirst { it.key == focusedRowKey }.coerceAtLeast(0)
                focusRow(index)
            } else runCatching { primaryFocus.requestFocus() }
        }

        val wanted = if (browsing) focusedSagaKey?.let { infos[it]?.backdrop } ?: landingInfo?.backdrop else landingInfo?.backdrop
        // En parcourant, le fond ne suit que la tuile ou l'on s'arrete : plus de fondu ni d'image
        // 1280 a decoder pour chaque tuile simplement traversee.
        var backdrop by remember { mutableStateOf(wanted) }
        LaunchedEffect(wanted) {
            if (browsing && backdrop != null) delay(UNIVERSE_BACKDROP_SETTLE_MS)
            backdrop = wanted
        }
        Crossfade(backdrop, animationSpec = tween(450), label = "universBackdrop") { url ->
            Box(Modifier.fillMaxSize()) {
                if (url != null) {
                    AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize())
                }
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                    0f to Color.Black.copy(alpha = .95f), .30f to Color.Black.copy(alpha = .72f),
                    .55f to Color.Black.copy(alpha = .25f), .82f to Color.Black.copy(alpha = .15f),
                    1f to Color.Black.copy(alpha = .45f)
                )))
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = .55f), .16f to Color.Transparent,
                    .55f to Color.Black.copy(alpha = .25f), .80f to Color.Black.copy(alpha = .85f), 1f to Color.Black
                )))
            }
        }
        if (landingSaga == null) return@BoxWithConstraints

        val top by animateDpAsState(if (browsing) sc.d(BROWSE_TOP) else sc.d(0), tween(260), label = "universTop")
        LazyColumn(
            state = columnState,
            modifier = Modifier.padding(top = top).fillMaxSize(),
            contentPadding = PaddingValues(bottom = sc.d(560)),
            userScrollEnabled = false
        ) {
            item(key = "__landing__") {
                IrisSagaLanding(
                    sc = sc,
                    saga = landingSaga,
                    info = landingInfo,
                    progress = progress[landingSaga.key],
                    logo = logos[landingSaga.key]?.url,
                    extras = extras,
                    siblings = siblings,
                    primaryFocus = primaryFocus,
                    onPlayFilm = { onOpenFilm(it.itemId, true) },
                    onOpenFilm = { onOpenFilm(it.itemId, false) },
                    onOpenSaga = { onOpenSaga(it.key) },
                    onDown = { focusRow(0) },
                    chrono = landingInfo?.takeIf(IrisChronology::available)?.let { irisChronoOn(landingSaga.key, chrono) },
                    onToggleChrono = { viewModel.setChrono(landingSaga.key, !irisChronoOn(landingSaga.key, chrono)) },
                    onHide = { mode -> viewModel.hideSaga(landingSaga.key, mode) }
                )
            }
            item(key = "__all__") {
                Row(
                    Modifier.padding(start = sc.d(68), bottom = sc.d(10)).height(sc.d(48)),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(sc.d(14))
                ) {
                    Text(stringResource(R.string.iris_universes_all_sagas), color = IrisColors.t1, fontFamily = IrisFont,
                        fontSize = sc.s(30), fontWeight = FontWeight.Medium, maxLines = 1)
                    Text(pluralStringResource(R.plurals.iris_universes_sagas_count, sagas.size, sagas.size) + " · " +
                        stringResource(R.string.iris_universes_browse_hint),
                        color = IrisColors.t3, fontFamily = IrisFont, fontSize = sc.s(21), maxLines = 1,
                        modifier = Modifier.padding(bottom = sc.d(3)))
                }
            }
            itemsIndexed(rows, key = { _, r -> r.key }) { rowIndex, row ->
                SagaShelfRow(
                    sc = sc,
                    row = row,
                    title = if (row.key == "__started__") stringResource(R.string.iris_universes_started) else row.title,
                    infos = infos,
                    progress = progress,
                    today = today,
                    registry = registry,
                    warm = { list -> warmer.warm(list, infos, logos, viewModel::request, tileWidth, tileHeight) },
                    logos = logos,
                    onRequest = viewModel::request,
                    onSagaFocused = { saga ->
                        focusedSagaKey = saga.key
                        focusedRowKey = row.key
                        if (!browsing || columnState.firstVisibleItemIndex != rowIndex + 2) {
                            browsing = true
                            scope.launch { columnState.animateScrollToItem(rowIndex + 2) }
                        }
                    },
                    onVertical = { delta ->
                        val target = rowIndex + delta
                        when {
                            target < 0 -> { backToLanding(); true }
                            target >= latestRows.size -> true
                            else -> { focusRow(target); true }
                        }
                    },
                    onOpen = { onOpenSaga(it.key) }
                )
            }
        }

        if (browsing) {
            Column(Modifier.offset(x = sc.d(68), y = sc.d(112))) {
                Text(stringResource(R.string.iris_nav_universes).uppercase(), color = LocalIrisTheme.current.accent,
                    fontFamily = IrisFont, fontSize = sc.s(21), fontWeight = FontWeight.SemiBold,
                    letterSpacing = sc.s(5), maxLines = 1)
                Text(stringResource(R.string.iris_universes_all_sagas), color = IrisColors.t1, fontFamily = IrisFont,
                    fontSize = sc.s(54), lineHeight = sc.s(64), fontWeight = FontWeight.SemiBold, maxLines = 1,
                    modifier = Modifier.padding(top = sc.d(6)))
                val meta = buildList {
                    add(pluralStringResource(R.plurals.iris_universes_sagas_count, sagas.size, sagas.size))
                    if (collectionCount > 0) add(pluralStringResource(R.plurals.iris_universes_collections_count, collectionCount, collectionCount))
                    add(stringResource(R.string.iris_universes_by_folders))
                }
                Text(meta.joinToString("  •  "), color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(25),
                    maxLines = 1, modifier = Modifier.padding(top = sc.d(8)))
            }
        }
    }
    }
    }
}

@Composable
private fun SagaShelfRow(
    sc: IrisScale,
    row: SagaRowModel,
    title: String,
    infos: Map<String, IrisSagaInfo>,
    progress: Map<String, IrisSagaProgress>,
    today: String,
    registry: RowRegistry,
    warm: (List<IrisSaga>) -> Unit,
    logos: Map<String, IrisSagaLogo>,
    onRequest: (IrisSaga) -> Unit,
    onSagaFocused: (IrisSaga) -> Unit,
    onVertical: (Int) -> Boolean,
    onOpen: (IrisSaga) -> Unit
) {
    val prefetch = remember { IrisRowPrefetch(irisVisibleCards(sc.w.toInt() - 68, 344, 16)) }
    val listState = rememberLazyListState(prefetchStrategy = prefetch)
    var last by rememberSaveable(row.key) { mutableIntStateOf(0) }
    val requesters = remember { HashMap<Int, FocusRequester>() }
    val scope = rememberCoroutineScope()
    val count by rememberUpdatedState(row.sagas.size)
    val focusIndex: (Int) -> Unit = remember {
        { target: Int ->
            scope.launch {
                if (count <= 0) return@launch
                val t = target.coerceIn(0, count - 1)
                if (requesters[t] == null) {
                    listState.scrollToItem(t)
                    repeat(2) { withFrameNanos { } }
                }
                runCatching { (requesters[t] ?: requesters.values.firstOrNull())?.requestFocus() }
            }
            Unit
        }
    }
    DisposableEffect(row.key) {
        val entry: () -> Unit = { focusIndex(last) }
        registry.focus[row.key] = entry
        onDispose { if (registry.focus[row.key] === entry) registry.focus.remove(row.key) }
    }
    // Autour du focus de la rangee : les huit tuiles suivantes et les deux d'avant.
    // Lu hors composition : bouger le focus ne redessine pas la rangee.
    val currentWarm by rememberUpdatedState(warm)
    val currentInfos by rememberUpdatedState(infos)
    val currentSagas by rememberUpdatedState(row.sagas)
    LaunchedEffect(row.key) {
        snapshotFlow { Triple(last, currentInfos, currentSagas) }.collectLatest { (at, _, sagas) ->
            delay(120)
            if (sagas.isEmpty()) return@collectLatest
            val from = (at - UNIVERSE_WARM_BEHIND).coerceAtLeast(0)
            val to = (at + UNIVERSE_WARM_AHEAD).coerceAtMost(sagas.size - 1)
            if (from <= to) currentWarm(sagas.subList(from, to + 1))
        }
    }
    Column(Modifier.padding(bottom = sc.d(26))) {
        Row(
            Modifier.padding(start = sc.d(68), bottom = sc.d(12)),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(sc.d(12))
        ) {
            Text(title, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(30),
                fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(row.sagas.size.toString(), color = IrisColors.t3, fontFamily = IrisFont, fontSize = sc.s(21),
                maxLines = 1, modifier = Modifier.padding(bottom = sc.d(3)))
        }
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionRight -> if (last < count - 1) { focusIndex(last + 1); true } else true
                    Key.DirectionLeft -> { if (last > 0) focusIndex(last - 1); last > 0 }
                    Key.DirectionUp -> onVertical(-1)
                    Key.DirectionDown -> onVertical(1)
                    else -> false
                }
            },
            contentPadding = PaddingValues(start = sc.d(68), end = sc.d(68)),
            horizontalArrangement = Arrangement.spacedBy(sc.d(16))
        ) {
            itemsIndexed(row.sagas, key = { _, s -> s.key }) { index, saga ->
                val requester = remember { FocusRequester() }
                DisposableEffect(index) {
                    requesters[index] = requester
                    onDispose { if (requesters[index] === requester) requesters.remove(index) }
                }
                val info = infos[saga.key]
                if (info == null) LaunchedEffect(saga.key) { onRequest(saga) }
                // Saga connue mais IMDb pas encore appris : on redemande (sans reseau si deja vus).
                else if (progress[saga.key]?.known == false) LaunchedEffect(saga.key) { onRequest(saga) }
                IrisSagaCard(
                    sc = sc,
                    saga = saga,
                    info = info,
                    logo = logos[saga.key]?.url?.takeIf { it.isNotEmpty() },
                    progress = progress[saga.key],
                    today = today,
                    modifier = Modifier.focusRequester(requester),
                    onFocused = {
                        last = index
                        scope.launch { listState.animateScrollToItem((index - 1).coerceAtLeast(0)) }
                        onSagaFocused(saga)
                    },
                    onClick = { onOpen(saga) }
                )
            }
        }
    }
}

/**
 * Carte de saga, 344 x 194 (maquette 19) : nom, « 5 films · 2003 – 2017 · 1 annoncé », puis
 * l'etat -- en cours (« 2 / 5 vus » + barre), « Saga terminée », « À découvrir » (zero VERIFIE),
 * ou rien quand on ne sait pas encore.
 */
/**
 * Le logo Marvel Studios de TMDB a « STUDIOS » en noir : sur le degrade sombre de la tuile, il
 * disparaissait. Ce filtre passe le noir en blanc et garde le bloc rouge rouge (R' = 1,
 * G' = G - R + 1, B' = B - R + 1 : le noir et le blanc donnent du blanc, le rouge reste rouge).
 */
private val MARVEL_LOGO_FILTER = androidx.compose.ui.graphics.ColorFilter.colorMatrix(
    androidx.compose.ui.graphics.ColorMatrix(
        floatArrayOf(
            0f, 0f, 0f, 0f, 255f,
            -1f, 1f, 0f, 0f, 255f,
            -1f, 0f, 1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

@Composable
internal fun IrisSagaCard(
    sc: IrisScale,
    saga: IrisSaga,
    info: IrisSagaInfo?,
    progress: IrisSagaProgress?,
    today: String,
    modifier: Modifier = Modifier,
    logo: String? = null,
    width: Int = 344,
    height: Int = 194,
    onFocused: () -> Unit = {},
    onClick: () -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(14))
    Box(
        modifier
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .irisFocusable(onClick)
            .graphicsLayer { val k = 1f + 0.04f * p; scaleX = k; scaleY = k }
            .size(sc.d(width), sc.d(height))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(14), sc.d(24))
            .clip(shape)
            .background(IrisColors.card)
            .border(if (focused) sc.d(3) * theme.border else sc.d(1), if (focused) theme.focusBorder else IrisColors.cardBorder, shape)
    ) {
        val image = info?.backdrop?.replace("/w1280/", "/w780/")
        if (image != null) {
            AsyncImage(model = image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            .25f to Color.Transparent, .58f to Color.Black.copy(alpha = .58f), 1f to Color.Black.copy(alpha = .94f)
        )))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = sc.d(17)).padding(bottom = sc.d(13))) {
            val name = irisSagaName(saga.title ?: info?.name ?: "")
            // Le titre dans la typo de la saga, en francais. Tant que le logo n'est pas affiche
            // (chargement, echec), le nom reste en texte a sa place.
            var logoShown by remember(logo) { mutableStateOf(false) }
            Box(contentAlignment = Alignment.BottomStart) {
                if (logo != null) {
                    AsyncImage(
                        model = logo, contentDescription = name, contentScale = ContentScale.Fit,
                        alignment = Alignment.BottomStart,
                        colorFilter = if (saga.key == MCU_SAGA_KEY) MARVEL_LOGO_FILTER else null,
                        onSuccess = { logoShown = true }, onError = { logoShown = false },
                        modifier = Modifier.padding(bottom = sc.d(4)).size(sc.d(200), sc.d(64))
                    )
                }
                if (!logoShown) {
                    Text(name, color = IrisColors.t1, fontFamily = IrisFont,
                        fontSize = sc.s(21), lineHeight = sc.s(26), fontWeight = FontWeight.SemiBold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
            }
            if (info != null) {
                val released = info.films.count { it.isReleased(today) }
                val announced = info.films.size - released
                val years = info.films.filter { it.isReleased(today) }.mapNotNull { it.year }
                val parts = buildList {
                    add(pluralStringResource(R.plurals.iris_saga_films, released, released))
                    val first = years.minOrNull()
                    val last = years.maxOrNull()
                    if (first != null) add(if (last == null || last == first) "$first" else "$first – $last")
                    if (announced > 0) add(pluralStringResource(R.plurals.iris_saga_announced_count, announced, announced))
                }
                Text(parts.joinToString(" · "), color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(16),
                    lineHeight = sc.s(21), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            when {
                progress == null -> Unit
                progress.finished -> Row(Modifier.padding(top = sc.d(4)), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(sc.d(6))) {
                    Icon(IrisIcons.Check, null, Modifier.size(sc.d(16)), tint = IrisColors.success)
                    Text(stringResource(R.string.iris_saga_finished), color = IrisColors.success, fontFamily = IrisFont,
                        fontSize = sc.s(16), maxLines = 1)
                }
                progress.started -> Column(Modifier.padding(top = sc.d(4))) {
                    Text(stringResource(R.string.iris_saga_seen_count, progress.seen, progress.released), color = theme.accent,
                        fontFamily = IrisFont, fontSize = sc.s(16), fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Box(Modifier.padding(top = sc.d(6)).fillMaxWidth().height(sc.d(4)).clip(RoundedCornerShape(sc.d(2)))
                        .background(Color.White.copy(alpha = .2f))) {
                        Box(Modifier.fillMaxWidth(progress.fraction.coerceIn(0f, 1f)).fillMaxHeight()
                            .background(Brush.horizontalGradient(listOf(theme.accentDark, theme.accentLight))))
                    }
                }
                progress.untouched -> Text(stringResource(R.string.iris_saga_discover), color = IrisColors.t3,
                    fontFamily = IrisFont, fontSize = sc.s(16), maxLines = 1, modifier = Modifier.padding(top = sc.d(4)))
                else -> Unit
            }
        }
    }
}

/** « 6 films · 1977 – 2019 » : seulement ce que TMDB sait (recherche). */
@Composable
internal fun sagaLine(info: IrisSagaInfo): String {
    val films = pluralStringResource(R.plurals.iris_saga_films, info.films.size, info.films.size)
    val first = info.firstYear
    val last = info.lastYear
    return when {
        first == null -> films
        last == null || last == first -> "$films · $first"
        else -> "$films · $first – $last"
    }
}

/**
 * Filtre « pilule » de la maquette 04 : selectionne = fond dore et texte sombre, sinon un
 * filet discret. Le focus ajoute la bordure claire et le halo, comme partout dans Iris.
 */
@Composable
internal fun IrisFilterChip(
    sc: IrisScale,
    label: String,
    count: Int?,
    selected: Boolean,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {}
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(16))
    Row(
        modifier
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .irisFocusable(onClick)
            .graphicsLayer { val k = 1f + 0.03f * p; scaleX = k; scaleY = k }
            .height(sc.d(58))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(16), sc.d(18))
            .clip(shape)
            .background(
                if (selected) Brush.verticalGradient(listOf(theme.accentLight, theme.accent, theme.accentDark))
                else Brush.verticalGradient(listOf(Color(0xE60C0A08), Color(0xE60C0A08)))
            )
            .border(
                if (focused) sc.d(3) * theme.border else sc.d(1.5f),
                when {
                    focused -> theme.focusBorder
                    selected -> theme.accentLight
                    else -> Color.White.copy(alpha = .16f)
                },
                shape
            )
            .padding(horizontal = sc.d(26)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(sc.d(12))
    ) {
        val ink = if (selected) IrisColors.onAccent else IrisColors.t1
        if (icon != null) Icon(icon, null, Modifier.size(sc.d(26)), tint = ink)
        Text(
            if (count != null) "$label ($count)" else label,
            color = ink, fontFamily = IrisFont, fontSize = sc.s(21),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1, softWrap = false
        )
    }
}

private val LIVE_FOLDER_TYPES = setOf("tv", "channel", "events")

internal fun CollectionFolder.isLiveFolder(): Boolean =
    catalogSources.isNotEmpty() && catalogSources.all { it.type.lowercase() in LIVE_FOLDER_TYPES }
