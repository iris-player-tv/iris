package com.nuvio.tv.ui.iris.library

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.LibraryEntry
import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.ui.iris.IrisCard
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.IrisText
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.rememberIrisScale
import com.nuvio.tv.ui.iris.s
import com.nuvio.tv.ui.iris.universes.IrisFilterChip
import com.nuvio.tv.ui.iris.universes.IrisSagaCard
import com.nuvio.tv.core.iris.IrisSagaProgress
import com.nuvio.tv.ui.iris.universes.IrisUniversesViewModel
import com.nuvio.tv.ui.iris.universes.extractSagas
import com.nuvio.tv.ui.iris.universes.irisToday
import com.nuvio.tv.ui.iris.universes.sagaProgress
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Les onglets de la maquette 12 (« Animés » n'y est pas : un anime est une serie). */
private enum class LibraryTab { ALL, MOVIES, SERIES, SAGAS, SAVED, HISTORY }

/**
 * LA BIBLIOTHEQUE D'IRIS (maquette 12, specification 12-bibliotheque.md).
 *
 * En-tete, onglets, puis des rangees avec leur libelle a gauche : Reprendre, Ma liste, Mes
 * series, Mes univers. L'historique est un onglet, pas une rangee. Une rangee sans donnee
 * disparait ; une progression qu'on ne connait pas n'est pas dessinee.
 *
 * Le fond est l'image du premier titre a reprendre, s'il y en a un, sinon le noir.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun IrisLibraryScreen(
    onResume: (WatchProgress) -> Unit,
    onOpenDetail: (id: String, type: String) -> Unit,
    onOpenSaga: (sagaKey: String) -> Unit,
    viewModel: IrisLibraryViewModel = hiltViewModel(),
    universes: IrisUniversesViewModel = hiltViewModel()
) {
    val resume by viewModel.resume.collectAsStateWithLifecycle()
    val saved by viewModel.saved.collectAsStateWithLifecycle()
    val series by viewModel.series.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val collections by universes.collections.collectAsStateWithLifecycle()
    val infos by universes.infos.collectAsStateWithLifecycle()
    val extras by universes.extras.collectAsStateWithLifecycle()
    val imdb by universes.imdb.collectAsStateWithLifecycle()
    val watched by universes.watched.collectAsStateWithLifecycle()
    val started by universes.started.collectAsStateWithLifecycle()
    val titleLogos by viewModel.logos.collectAsStateWithLifecycle()
    val sagaLogos by universes.logos.collectAsStateWithLifecycle()
    // La « typo » des titres sur toutes les cartes : on demande les logos qui manquent.
    LaunchedEffect(resume, saved, series) {
        viewModel.requestLogos(
            resume.orEmpty().filter { it.logo.isNullOrBlank() }.map { it.contentId to it.contentType } +
                series.orEmpty().filter { it.logo.isNullOrBlank() }.map { it.id to it.type } +
                saved.orEmpty().filter { it.logo.isNullOrBlank() }.map { it.id to it.type }
        )
    }
    // Iris : les logos de la Bibliotheque passent par le controle des logos quebecois.
    val guardContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(resume, saved, series, titleLogos) {
        resume.orEmpty().forEach { com.nuvio.tv.ui.iris.IrisLogoGuard.check(guardContext, it.contentId, it.contentType, it.logo ?: titleLogos[it.contentId]) }
        series.orEmpty().forEach { com.nuvio.tv.ui.iris.IrisLogoGuard.check(guardContext, it.id, it.type, it.logo ?: titleLogos[it.id]) }
        saved.orEmpty().forEach { com.nuvio.tv.ui.iris.IrisLogoGuard.check(guardContext, it.id, it.type, it.logo ?: titleLogos[it.id]) }
    }
    val today = remember { irisToday() }
    var tabName by rememberSaveable { mutableStateOf(LibraryTab.ALL.name) }
    val tab = LibraryTab.valueOf(tabName)
    val tabFocus = remember { LibraryTab.entries.associateWith { FocusRequester() } }
    var focusedBackdrop by remember { mutableStateOf<String?>(null) }
    val setBackdrop: (String?) -> Unit = { url -> if (!url.isNullOrBlank()) focusedBackdrop = url }
    // Premier focus : la premiere carte a reprendre, comme la maquette (une seule fois).
    val firstFocus = remember { FocusRequester() }
    var firstFocusDone by rememberSaveable { mutableStateOf(false) }
    val hasResume = !resume.isNullOrEmpty()
    LaunchedEffect(hasResume) {
        if (!hasResume || firstFocusDone) return@LaunchedEffect
        repeat(3) { withFrameNanos { } }
        if (runCatching { firstFocus.requestFocus() }.isSuccess) firstFocusDone = true
    }

    val sagas = remember(collections) { collections?.let(::extractSagas).orEmpty() }
    val progress: Map<String, IrisSagaProgress> = remember(sagas, infos, watched, started, imdb, extras) {
        buildMap {
            sagas.forEach { saga ->
                val info = infos[saga.key] ?: return@forEach
                sagaProgress(info, watched, started, imdb, extras, today)?.let { put(saga.key, it) }
            }
        }
    }
    // Les sagas commencees d'abord, puis les autres dans l'ordre des collections.
    val orderedSagas = remember(sagas, progress) {
        sagas.sortedBy { saga ->
            val p = progress[saga.key]
            when {
                p?.started == true && p.finished != true -> 0
                p?.finished == true -> 2
                else -> 1
            }
        }
    }
    // Une saga affichee sans infos les demande ; le magasin les garde ensuite.
    LaunchedEffect(orderedSagas.map { it.key }) {
        orderedSagas.take(SAGA_REQUEST_MAX).forEach { if (infos[it.key] == null) universes.request(it) }
        universes.requestLogos(orderedSagas.take(SAGA_REQUEST_MAX))
    }

    val isMovie: (String) -> Boolean = { it.equals("movie", ignoreCase = true) }
    val resumeShown = resume.orEmpty().filter {
        when (tab) {
            LibraryTab.MOVIES -> isMovie(it.contentType)
            LibraryTab.SERIES -> !isMovie(it.contentType)
            else -> true
        }
    }
    val savedShown = saved.orEmpty().filter {
        when (tab) {
            LibraryTab.MOVIES -> isMovie(it.type)
            LibraryTab.SERIES -> !isMovie(it.type)
            else -> true
        }
    }

    IrisText {
        BoxWithConstraints(Modifier.fillMaxSize().background(IrisColors.bg)) {
            val sc = rememberIrisScale(maxWidth.value, maxHeight.value)
            // Le fond suit la carte qui a le focus (maquette 12 : Dune en focus, Dune au fond).
            // Avant tout focus : le titre repris le plus recemment.
            val initialBackdrop = resume?.firstOrNull()?.let { it.backdrop ?: it.poster }
                ?: saved?.firstOrNull()?.let { it.background ?: it.landscapePoster }
            val backdrop = focusedBackdrop ?: initialBackdrop

            // Le fond : une image connue, en haut a droite, fondue vers le noir.
            Crossfade(backdrop, animationSpec = tween(400), label = "libraryBackdrop",
                modifier = Modifier.align(Alignment.TopEnd)) { url ->
                if (!url.isNullOrBlank()) Box(Modifier.width(sc.d(1300)).height(sc.d(620))) {
                    AsyncImage(
                        model = url, contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                        0f to IrisColors.bg, .35f to IrisColors.bg.copy(alpha = .75f), 1f to IrisColors.bg.copy(alpha = .15f)
                    )))
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                        0f to IrisColors.bg.copy(alpha = .55f), .45f to Color.Transparent,
                        .80f to IrisColors.bg.copy(alpha = .85f), 1f to IrisColors.bg
                    )))
                }
            }

            val listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = sc.d(104), bottom = sc.d(60)),
                verticalArrangement = Arrangement.spacedBy(sc.d(0))
            ) {
                item(key = "header") {
                    Column(Modifier.padding(start = sc.d(66))) {
                        Text(
                            stringResource(R.string.iris_library_title), color = IrisColors.t1, fontFamily = IrisFont,
                            fontSize = sc.s(60), fontWeight = FontWeight.Bold, letterSpacing = sc.s(-1), maxLines = 1
                        )
                        Text(
                            stringResource(R.string.iris_library_subtitle), color = IrisColors.t2, fontFamily = IrisFont,
                            fontSize = sc.s(25), letterSpacing = sc.s(0), maxLines = 1
                        )
                        Spacer(Modifier.height(sc.d(26)))
                        // Un onglet change au CLIC, pas au passage du focus : en remontant depuis
                        // les cartes, le focus revient sur l'onglet choisi sans en changer.
                        Row(
                            Modifier.focusRestorer { tabFocus[tab] ?: FocusRequester.Default },
                            horizontalArrangement = Arrangement.spacedBy(sc.d(12))
                        ) {
                            LibraryTab.entries.forEach { t ->
                                IrisFilterChip(
                                    sc = sc,
                                    label = stringResource(tabLabel(t)),
                                    count = null,
                                    selected = t == tab,
                                    icon = tabIcon(t),
                                    modifier = Modifier.focusRequester(tabFocus.getValue(t)),
                                    onClick = { tabName = t.name }
                                )
                            }
                        }
                        Spacer(Modifier.height(sc.d(38)))
                    }
                }

                val showResume = tab in setOf(LibraryTab.ALL, LibraryTab.MOVIES, LibraryTab.SERIES)
                if (showResume && resumeShown.isNotEmpty()) {
                    item(key = "resume") {
                        LabeledRow(sc, IrisIcons.Resume, stringResource(R.string.iris_library_resume), stringResource(R.string.iris_library_resume_sub)) {
                            items(resumeShown, key = { "r:" + it.contentId + ":" + it.videoId }) { p ->
                                IrisCard(
                                    sc = sc, width = 300, height = 160,
                                    modifier = if (p === resumeShown.first() && tab == LibraryTab.ALL) Modifier.focusRequester(firstFocus) else Modifier,
                                    onFocused = { setBackdrop(p.backdrop ?: p.poster) },
                                    image = p.backdrop ?: p.poster,
                                    title = p.name,
                                    titleLogo = p.logo?.takeIf { it.isNotBlank() } ?: titleLogos[p.contentId],
                                    subtitle = resumeLine(p),
                                    progress = p.progressPercentage.coerceIn(0f, 1f),
                                    caption = true,
                                    onClick = { onResume(p) }
                                )
                            }
                        }
                    }
                }

                val showSaved = tab in setOf(LibraryTab.ALL, LibraryTab.MOVIES, LibraryTab.SERIES)
                if (showSaved && savedShown.isNotEmpty()) {
                    item(key = "saved") {
                        LabeledRow(sc, IrisIcons.Bookmark, stringResource(R.string.iris_library_saved), stringResource(R.string.iris_library_saved_sub)) {
                            items(savedShown, key = { "s:" + it.type + ":" + it.id }) { e -> SavedCard(sc, e, titleLogos[e.id], onOpenDetail, setBackdrop) }
                        }
                    }
                }

                val seriesShown = series.orEmpty()
                if (tab in setOf(LibraryTab.ALL, LibraryTab.SERIES) && seriesShown.isNotEmpty()) {
                    item(key = "series") {
                        LabeledRow(sc, IrisIcons.Tv, stringResource(R.string.iris_library_series), stringResource(R.string.iris_library_series_sub)) {
                            items(seriesShown, key = { "f:" + it.id }) { s ->
                                IrisCard(
                                    sc = sc, width = 300, height = 160,
                                    image = s.image, title = s.name,
                                    titleLogo = s.logo?.takeIf { it.isNotBlank() } ?: titleLogos[s.id],
                                    onFocused = { setBackdrop(s.image) },
                                    subtitle = seriesLine(s),
                                    progress = if (s.watched != null && s.total != null) s.watched.toFloat() / s.total else null,
                                    cornerLabel = if (s.watched != null && s.total != null && s.watched >= s.total) "✓" else null,
                                    caption = true,
                                    onClick = { onOpenDetail(s.id, s.type) }
                                )
                            }
                        }
                    }
                }

                if (tab in setOf(LibraryTab.ALL, LibraryTab.SAGAS) && orderedSagas.isNotEmpty()) {
                    val chunks = if (tab == LibraryTab.SAGAS) orderedSagas.chunked(GRID_CHUNK) else listOf(orderedSagas)
                    chunks.forEachIndexed { index, chunk ->
                        item(key = "sagas$index") {
                            LabeledRow(
                                sc, IrisIcons.Layers,
                                if (index == 0) stringResource(R.string.iris_library_universes) else null,
                                if (index == 0) stringResource(R.string.iris_library_universes_sub) else null
                            ) {
                                items(chunk, key = { "u:" + it.key }) { saga ->
                                    IrisSagaCard(
                                        sc = sc, saga = saga, info = infos[saga.key], progress = progress[saga.key],
                                        today = today, width = 300, height = 168,
                                        logo = sagaLogos[saga.key]?.url?.takeIf { it.isNotEmpty() },
                                        onFocused = { setBackdrop(infos[saga.key]?.backdrop) },
                                        onClick = { onOpenSaga(saga.key) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (tab == LibraryTab.SAVED) {
                    saved.orEmpty().chunked(GRID_CHUNK).forEachIndexed { index, chunk ->
                        item(key = "savedAll$index") {
                            LabeledRow(
                                sc, IrisIcons.Bookmark,
                                if (index == 0) stringResource(R.string.iris_library_saved) else null,
                                if (index == 0) stringResource(R.string.iris_library_saved_sub) else null
                            ) {
                                items(chunk, key = { "sa:" + it.type + ":" + it.id }) { e -> SavedCard(sc, e, titleLogos[e.id], onOpenDetail, setBackdrop) }
                            }
                        }
                    }
                }

                if (tab == LibraryTab.HISTORY) {
                    history.orEmpty().chunked(GRID_CHUNK).forEachIndexed { index, chunk ->
                        item(key = "history$index") {
                            LabeledRow(
                                sc, IrisIcons.History,
                                if (index == 0) stringResource(R.string.iris_library_history) else null,
                                if (index == 0) stringResource(R.string.iris_library_history_sub) else null
                            ) {
                                items(chunk, key = { "h:" + it.id + ":" + it.season + ":" + it.episode }) { w ->
                                    IrisCard(
                                        sc = sc, width = 178, height = 266,
                                        image = w.image, title = w.title,
                                        subtitle = historyLine(w),
                                        caption = true,
                                        onClick = { onOpenDetail(w.id, w.type) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Rien a montrer : on le dit, sans confondre « pas encore charge » et « vide ».
                val loaded = when (tab) {
                    LibraryTab.ALL -> resume != null && saved != null && series != null && collections != null
                    LibraryTab.MOVIES -> resume != null && saved != null
                    LibraryTab.SERIES -> resume != null && saved != null && series != null
                    LibraryTab.SAGAS -> collections != null
                    LibraryTab.SAVED -> saved != null
                    LibraryTab.HISTORY -> history != null
                }
                val empty = when (tab) {
                    LibraryTab.ALL -> resumeShown.isEmpty() && savedShown.isEmpty() && seriesShown.isEmpty() && orderedSagas.isEmpty()
                    LibraryTab.MOVIES -> resumeShown.isEmpty() && savedShown.isEmpty()
                    LibraryTab.SERIES -> resumeShown.isEmpty() && savedShown.isEmpty() && seriesShown.isEmpty()
                    LibraryTab.SAGAS -> orderedSagas.isEmpty()
                    LibraryTab.SAVED -> saved.orEmpty().isEmpty()
                    LibraryTab.HISTORY -> history.orEmpty().isEmpty()
                }
                if (loaded && empty) {
                    item(key = "empty") {
                        Column(Modifier.padding(start = sc.d(66), top = sc.d(40))) {
                            Text(
                                stringResource(R.string.iris_library_empty), color = IrisColors.t1, fontFamily = IrisFont,
                                fontSize = sc.s(30), fontWeight = FontWeight.SemiBold, letterSpacing = sc.s(0)
                            )
                            Spacer(Modifier.height(sc.d(8)))
                            Text(
                                stringResource(emptyHint(tab)), color = IrisColors.t2, fontFamily = IrisFont,
                                fontSize = sc.s(22), letterSpacing = sc.s(0)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Une rangee de la maquette 12 : l'icone et le libelle a gauche, les cartes a droite. */
@Composable
private fun LabeledRow(
    sc: IrisScale,
    icon: ImageVector,
    title: String?,
    subtitle: String?,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit
) {
    val theme = LocalIrisTheme.current
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = sc.d(18)), verticalAlignment = Alignment.Top) {
            Box(Modifier.width(sc.d(318)).padding(start = sc.d(60), end = sc.d(20))) {
                if (title != null) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(icon, null, Modifier.padding(top = sc.d(2)).size(sc.d(34)), tint = theme.accent)
                        Spacer(Modifier.width(sc.d(16)))
                        Column {
                            Text(
                                title, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(27),
                                fontWeight = FontWeight.SemiBold, letterSpacing = sc.s(0), maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (subtitle != null) {
                                Spacer(Modifier.height(sc.d(6)))
                                Text(
                                    subtitle, color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(17),
                                    lineHeight = sc.s(23), letterSpacing = sc.s(0), maxLines = 3
                                )
                            }
                        }
                    }
                }
            }
            LazyRow(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = sc.d(14), end = sc.d(68), top = sc.d(10), bottom = sc.d(10)),
                horizontalArrangement = Arrangement.spacedBy(sc.d(16)),
                content = content
            )
        }
        Box(Modifier.padding(start = sc.d(60), end = sc.d(68)).fillMaxWidth().height(sc.d(1)).background(Color.White.copy(alpha = .07f)))
    }
}

@Composable
private fun SavedCard(sc: IrisScale, e: LibraryEntry, fetchedLogo: String?, onOpenDetail: (String, String) -> Unit, onBackdrop: (String?) -> Unit) {
    IrisCard(
        sc = sc, width = 178, height = 156,
        onFocused = { onBackdrop(e.background ?: e.landscapePoster) },
        image = e.background ?: e.landscapePoster ?: e.poster,
        title = e.name, titleLogo = e.logo?.takeIf { it.isNotBlank() } ?: fetchedLogo,
        caption = true,
        onClick = { onOpenDetail(e.id, e.type) }
    )
}

@Composable
private fun resumeLine(p: WatchProgress): String {
    val left = remainingLabel(p.remainingTime)
    val episode = if (p.season != null && p.episode != null) "S${p.season} E${p.episode}" else null
    return listOfNotNull(episode, left?.let { stringResource(R.string.iris_library_left, it) }).joinToString(" · ")
}

private fun remainingLabel(ms: Long): String? {
    if (ms <= 0L) return null
    val minutes = (ms / 60_000L).toInt().coerceAtLeast(1)
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "${h} h %02d".format(m) else "$m min"
}

@Composable
private fun seriesLine(s: IrisFollowedSeries): String? = when {
    s.season != null && s.watched != null && s.total != null ->
        stringResource(R.string.iris_library_series_count, s.season, s.watched, s.total)
    s.season != null && s.episode != null -> stringResource(R.string.iris_library_series_last, s.season, s.episode)
    else -> null
}

private val HISTORY_DATE = SimpleDateFormat("d MMM", Locale.FRANCE)

private fun historyLine(w: IrisHistoryEntry): String {
    val date = runCatching { HISTORY_DATE.format(Date(w.at)) }.getOrNull()
    val episode = if (w.season != null && w.episode != null) "S${w.season} E${w.episode}" else null
    return listOfNotNull(episode, date).joinToString(" · ")
}

private fun tabLabel(t: LibraryTab): Int = when (t) {
    LibraryTab.ALL -> R.string.iris_library_tab_all
    LibraryTab.MOVIES -> R.string.iris_library_tab_movies
    LibraryTab.SERIES -> R.string.iris_library_tab_series
    LibraryTab.SAGAS -> R.string.iris_library_tab_sagas
    LibraryTab.SAVED -> R.string.iris_library_saved
    LibraryTab.HISTORY -> R.string.iris_library_history
}

private fun tabIcon(t: LibraryTab): ImageVector = when (t) {
    LibraryTab.ALL -> IrisIcons.LayoutGrid
    LibraryTab.MOVIES -> IrisIcons.Film
    LibraryTab.SERIES -> IrisIcons.Tv
    LibraryTab.SAGAS -> IrisIcons.Layers
    LibraryTab.SAVED -> IrisIcons.Bookmark
    LibraryTab.HISTORY -> IrisIcons.History
}

private fun emptyHint(t: LibraryTab): Int = when (t) {
    LibraryTab.HISTORY -> R.string.iris_library_empty_history
    LibraryTab.SAGAS -> R.string.iris_library_empty_sagas
    LibraryTab.SAVED -> R.string.iris_library_empty_saved
    else -> R.string.iris_library_empty_hint
}

private const val GRID_CHUNK = 8
private const val SAGA_REQUEST_MAX = 12
