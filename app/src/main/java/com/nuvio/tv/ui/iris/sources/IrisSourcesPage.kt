package com.nuvio.tv.ui.iris.sources

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.core.formatcheck.FormatCheckStore
import com.nuvio.tv.core.formatcheck.FormatCheckStreamRules
import com.nuvio.tv.core.formatcheck.FormatFamily
import com.nuvio.tv.core.formatcheck.StreamAction
import com.nuvio.tv.core.iris.IrisAudioVersion
import com.nuvio.tv.core.party.PartyFingerprint
import com.nuvio.tv.domain.model.DebridStreamResolution
import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.ui.components.SourceChipStatus
import com.nuvio.tv.ui.iris.IrisButton
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisDetailChrome
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisIcons
import kotlinx.coroutines.launch
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.IrisText
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.detail.IrisVersionTone
import com.nuvio.tv.ui.iris.irisFocusProgress
import com.nuvio.tv.ui.iris.irisFocusable
import com.nuvio.tv.ui.iris.irisHalo
import com.nuvio.tv.ui.iris.rememberIrisScale
import com.nuvio.tv.ui.iris.s
import com.nuvio.tv.ui.navigation.sourceSelectionRestoreTarget
import com.nuvio.tv.ui.screens.stream.LargeFileNote
import com.nuvio.tv.ui.screens.stream.StreamScreenUiState
import com.nuvio.tv.ui.screens.stream.partyMatchLabel

/**
 * LA PAGE DES SOURCES D'IRIS (maquettes 09 et 10) -- notre page, pas celle d'Arc retouchee.
 *
 * Ce qui vient d'Arc et n'est pas refait : la recherche des flux, leur ordre, le filtre par
 * addon, la resolution du lien, le choix du lecteur, la reprise. La page recoit l'etat de son
 * ecran et lui rend des actions ; elle ne lance rien elle-meme.
 *
 * Ce qui est a nous : la mise en page, les deux lectures (Cinema : une ligne par version ;
 * Precision : toutes les lignes, numerotees, avec filtres), et ce qu'on ecrit sur une ligne.
 *
 * « Mes preferences » (maquette 10) est a droite en Precision : voir [SourcesPreferences].
 *
 * CE QUE LES MAQUETTES MONTRENT ET QUI N'EST PAS ICI, volontairement : le badge « Recommande »,
 * les panneaux « Ma configuration » et « Recommandation » (la
 * recommandation de source est mise de cote), les vignettes par version (les maquettes notent
 * elles-memes « retirer les images repetees »), les onglets de fiche (ce n'est pas cette page),
 * et le tri (l'ordre reste celui d'Arc).
 */
@Composable
fun IrisSourcesPage(
    state: StreamScreenUiState,
    mode: IrisSourceMode,
    onMode: (IrisSourceMode) -> Unit,
    resumeText: String?,
    partyFingerprint: PartyFingerprint?,
    focusedIndex: Int,
    restoreFocus: Boolean,
    onRestoreHandled: () -> Unit,
    onPlay: (Stream, Int) -> Unit,
    onAddonFilter: (String?) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onExpand: () -> Unit,
    footer: (@Composable () -> Unit)? = null,
    identity: com.nuvio.tv.core.iris.IrisIdentityTarget? = null
) {
    // La barre du haut passe sur cette page (maquettes 09 et 10), et seulement sur elle : pas
    // sur l'ecran de recherche automatique ni sur les questions qui la precedent.
    DisposableEffect(Unit) {
        IrisDetailChrome.sourcesNav = true
        onDispose { IrisDetailChrome.sourcesNav = false }
    }
    val sc = rememberIrisScale()
    val context = LocalContext.current
    val cinema = mode == IrisSourceMode.CINEMA

    val lines = remember(state.filteredStreams, identity) { IrisSourceLines.build(state.filteredStreams, identity) }
    // Arc sert ses listes par pages de cent. Les deux lectures comptent les versions : il leur
    // faut toutes les lignes, sinon une version rangee plus loin manquerait au decompte.
    LaunchedEffect(state.filteredStreams.size) { onExpand() }

    var versionFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var resolutionFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val cinemaRows = remember(lines) { irisCinemaRows(lines) }
    val precisionLines = remember(lines, versionFilter, resolutionFilter) {
        lines.filter {
            (versionFilter == null || versionKey(it.version) == versionFilter) &&
                (resolutionFilter == null || it.resolution.name == resolutionFilter)
        }
    }
    val rowCount = if (cinema) cinemaRows.size else precisionLines.size
    // La liste n'existe a l'ecran que dans cet etat : on ne vise jamais son focus autrement.
    val listShown = !state.isLoading && state.error == null && rowCount > 0

    val formatRules by remember { FormatCheckStore.rules(context) }.collectAsState(initial = emptyMap())
    val smallBox = remember { LargeFileNote.isSmallBox(context) }

    val modeFocus = remember { FocusRequester() }
    val listFocus = remember { FocusRequester() }
    val filtersFocus = remember { FocusRequester() }
    val firstRowFocus = remember { FocusRequester() }
    val restoreRowFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()
    var listHasFocus by remember { mutableStateOf(false) }
    var pageHasFocus by remember { mutableStateOf(false) }
    var firstRowHasFocus by remember { mutableStateOf(false) }
    var initialFocusDone by remember { mutableStateOf(restoreFocus) }
    var focusFirstRow by remember { mutableStateOf(false) }
    var lastMode by remember { mutableStateOf(mode) }

    // Changer de lecture change la liste : on repart du haut.
    LaunchedEffect(mode) {
        if (lastMode != mode) {
            lastMode = mode
            runCatching { listState.scrollToItem(0) }
        }
    }
    // Premiere arrivee : le focus va sur la premiere ligne des qu'elle existe. Avant, il attend
    // sur le choix du mode, pour que la telecommande ait toujours prise sur quelque chose.
    LaunchedEffect(state.isLoading, rowCount > 0) {
        if (initialFocusDone) return@LaunchedEffect
        if (state.isLoading || rowCount == 0) {
            repeat(3) { withFrameNanos { } }
            if (!pageHasFocus) runCatching { modeFocus.requestFocus() }
            return@LaunchedEffect
        }
        initialFocusDone = true
        repeat(30) {
            withFrameNanos { }
            if (firstRowHasFocus) return@LaunchedEffect
            runCatching { firstRowFocus.requestFocus() }
        }
    }
    // « Voir toutes les versions » : le bouton disparait avec la liste Cinema, le focus se pose
    // sur la premiere ligne de la liste complete.
    LaunchedEffect(focusFirstRow, mode) {
        if (!focusFirstRow) return@LaunchedEffect
        runCatching { listState.scrollToItem(0) }
        repeat(20) {
            withFrameNanos { }
            if (firstRowHasFocus) {
                focusFirstRow = false
                return@LaunchedEffect
            }
            runCatching { firstRowFocus.requestFocus() }
        }
        focusFirstRow = false
    }
    // Retour du lecteur : on retrouve la ligne qu'on avait lancee.
    LaunchedEffect(restoreFocus, focusedIndex, rowCount) {
        if (!restoreFocus) return@LaunchedEffect
        val target = sourceSelectionRestoreTarget(focusedIndex, rowCount)
        if (target == null) {
            onRestoreHandled()
            return@LaunchedEffect
        }
        repeat(2) { withFrameNanos { } }
        try {
            listState.scrollToItem(target)
            withFrameNanos { }
            restoreRowFocus.requestFocus()
        } catch (_: Exception) {
        }
        onRestoreHandled()
    }
    // Un filtre dont la valeur n'existe plus (autre addon choisi) ne doit pas vider la liste.
    LaunchedEffect(lines) {
        if (lines.isEmpty()) return@LaunchedEffect
        if (versionFilter != null && lines.none { versionKey(it.version) == versionFilter }) versionFilter = null
        if (resolutionFilter != null && lines.none { it.resolution.name == resolutionFilter }) resolutionFilter = null
    }

    val restoreIndex = if (restoreFocus) sourceSelectionRestoreTarget(focusedIndex, rowCount) else null
    fun rowRequester(index: Int): FocusRequester? = when {
        restoreIndex == index -> restoreRowFocus
        index == 0 -> firstRowFocus
        else -> null
    }
    val lastRepeat = remember { java.util.concurrent.atomic.AtomicLong(0L) }

    // Le detail d'une ligne (bouton ⓘ, maquette 09) : un panneau par-dessus la liste.
    var infoLine by remember { mutableStateOf<IrisSourceLine?>(null) }
    var infoIndex by remember { mutableStateOf(0) }
    var infoReturn by remember { mutableStateOf<FocusRequester?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    // « Mes preferences » en detail : une page par-dessus celle-ci, sans la barre du haut.
    var prefsOpen by rememberSaveable { mutableStateOf(false) }
    var prefsReturn by remember { mutableStateOf(false) }
    val prefsFocus = remember { FocusRequester() }
    LaunchedEffect(prefsOpen) {
        IrisDetailChrome.sourcesNav = !prefsOpen
        if (!prefsOpen && prefsReturn) {
            prefsReturn = false
            repeat(20) {
                withFrameNanos { }
                if (runCatching { prefsFocus.requestFocus() }.getOrDefault(false)) return@LaunchedEffect
            }
        }
    }

    IrisText {
        Box(Modifier.fillMaxSize().onFocusChanged { pageHasFocus = it.hasFocus }) {
            SourcesBackdrop(sc, state.backdrop ?: state.poster)
            if (prefsOpen) {
                IrisPreferencesPage(sc, onClose = { prefsReturn = true; prefsOpen = false })
                return@Box
            }
            Column(Modifier.fillMaxSize().padding(top = sc.d(118))) {
                SourcesHeader(sc, state, resumeText, Modifier.padding(start = sc.d(68), end = sc.d(40)))
                Spacer(Modifier.height(sc.d(16)))
                Row(
                    Modifier.fillMaxWidth().padding(start = sc.d(68), end = sc.d(40)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Le filet d'accent a la largeur exacte du titre, quelle que soit la langue.
                    Column(Modifier.width(IntrinsicSize.Max)) {
                        Label(sc, stringResource(R.string.iris_sources_title), 28, LocalIrisTheme.current.accent, FontWeight.Medium)
                        Spacer(Modifier.height(sc.d(10)))
                        Box(Modifier.fillMaxWidth().height(sc.d(4)).clip(RoundedCornerShape(sc.d(2))).background(LocalIrisTheme.current.accent))
                    }
                    Spacer(Modifier.weight(1f))
                    val toList: FocusRequester? = if (listShown) listFocus else null
                    IrisRoundAction(
                        sc = sc, icon = Icons.Default.Refresh,
                        onClick = {
                            initialFocusDone = false
                            onRefresh()
                        },
                        modifier = Modifier.focusProperties { if (toList != null) down = toList }
                    )
                    Spacer(Modifier.width(sc.d(14)))
                    IrisButton(
                        sc = sc, label = stringResource(R.string.iris_sources_cinema), icon = Icons.Default.Movie,
                        primary = cinema, onClick = {
                            IrisSourceModeStore.write(context, IrisSourceMode.CINEMA)
                            onMode(IrisSourceMode.CINEMA)
                        }, height = 56,
                        modifier = Modifier
                            .then(if (cinema) Modifier.focusRequester(modeFocus) else Modifier)
                            .focusProperties { if (toList != null) down = toList }
                    )
                    Spacer(Modifier.width(sc.d(12)))
                    IrisButton(
                        sc = sc, label = stringResource(R.string.iris_sources_precision), icon = Icons.Default.Tune,
                        primary = !cinema, onClick = {
                            IrisSourceModeStore.write(context, IrisSourceMode.PRECISION)
                            onMode(IrisSourceMode.PRECISION)
                        }, height = 56,
                        modifier = Modifier
                            .then(if (!cinema) Modifier.focusRequester(modeFocus) else Modifier)
                            .focusProperties { if (toList != null) down = toList }
                    )
                }
                Spacer(Modifier.height(sc.d(4)))
                Box(Modifier.fillMaxWidth().height(sc.d(1)).background(Color.White.copy(alpha = .12f)))

                Row(Modifier.fillMaxWidth().weight(1f).padding(start = sc.d(48), end = sc.d(40), bottom = sc.d(14))) {
                    if (!cinema) {
                        SourcesFilters(
                            sc = sc,
                            state = state,
                            lines = lines,
                            versionFilter = versionFilter,
                            resolutionFilter = resolutionFilter,
                            onVersion = { versionFilter = if (versionFilter == it) null else it },
                            onResolution = { resolutionFilter = if (resolutionFilter == it) null else it },
                            onAddon = { onAddonFilter(if (state.selectedAddonFilter == it) null else it) },
                            onReset = {
                                versionFilter = null
                                resolutionFilter = null
                                if (state.selectedAddonFilter != null) onAddonFilter(null)
                            },
                            focusRequester = filtersFocus,
                            upFocus = modeFocus,
                            rightFocus = if (listShown) listFocus else null,
                            modifier = Modifier.padding(top = sc.d(20), start = sc.d(20)).width(sc.d(280)).fillMaxHeight()
                        )
                        Spacer(Modifier.width(sc.d(6)))
                    }
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        when {
                            state.isLoading -> SourcesMessage(sc, stringResource(R.string.stream_finding_source), chipsLine(state))
                            state.error != null -> SourcesMessage(sc, state.error, null) {
                                IrisButton(sc = sc, label = stringResource(R.string.action_retry), icon = Icons.Default.Refresh,
                                    primary = true, onClick = onRetry)
                            }
                            lines.isEmpty() -> SourcesMessage(
                                sc, stringResource(R.string.stream_no_streams), stringResource(R.string.stream_no_streams_hint)
                            ) { footer?.let { arcFooter -> Box(Modifier.widthIn(max = sc.d(760))) { arcFooter() } } }
                            rowCount == 0 -> SourcesMessage(sc, stringResource(R.string.iris_sources_no_match), null)
                            else -> Column(Modifier.fillMaxSize()) {
                                if (!cinema) {
                                    Label(
                                        sc, pluralStringResource(R.plurals.iris_sources_found, precisionLines.size, precisionLines.size),
                                        21, IrisColors.t1, FontWeight.Medium,
                                        Modifier.padding(start = sc.d(22), top = sc.d(18))
                                    )
                                }
                                Box(
                                    Modifier.fillMaxSize()
                                        .focusRequester(listFocus).focusRestorer()
                                        .onFocusChanged { listHasFocus = it.hasFocus }
                                        .focusGroup()
                                        // Un appui maintenu ne fait pas defiler plus vite que la liste ne se dessine.
                                        .onKeyEvent { event ->
                                            val native = event.nativeKeyEvent
                                            if (native.action != KeyEvent.ACTION_DOWN || native.repeatCount == 0) return@onKeyEvent false
                                            val now = android.os.SystemClock.uptimeMillis()
                                            if (now - lastRepeat.get() < 112L) true else {
                                                lastRepeat.set(now)
                                                false
                                            }
                                        }
                                ) {
                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.spacedBy(sc.d(if (cinema) 14 else 10)),
                                        contentPadding = PaddingValues(
                                            start = sc.d(20), end = sc.d(20),
                                            top = sc.d(if (cinema) 22 else 14), bottom = sc.d(28)
                                        )
                                    ) {
                                        if (cinema) {
                                            itemsIndexed(cinemaRows, key = { _, row -> row.key }) { index, row ->
                                                RowWithInfo(sc, onInfo = { back -> infoLine = row.line; infoIndex = index; infoReturn = back }) { rowModifier ->
                                                CinemaRow(
                                                    modifier = rowModifier,
                                                    sc = sc,
                                                    row = row,
                                                    grouped = cinemaRows.size < lines.size,
                                                    warning = lineWarning(row.line, formatRules, smallBox, state.runtime),
                                                    partyLabel = partyFingerprint?.let { partyMatchLabel(it, row.line.stream) },
                                                    focusRequester = rowRequester(index),
                                                    upFocus = modeFocus.takeIf { index == 0 },
                                                    onFocused = { if (index == 0) firstRowHasFocus = it },
                                                    onClick = { onPlay(row.line.stream, index) }
                                                )
                                                }
                                            }
                                            if (cinemaRows.size < lines.size) {
                                                item(key = "see_all") {
                                                    Box(Modifier.fillMaxWidth().padding(top = sc.d(4)), contentAlignment = Alignment.Center) {
                                                        IrisButton(
                                                            sc = sc,
                                                            label = pluralStringResource(R.plurals.iris_sources_see_all, lines.size, lines.size),
                                                            icon = Icons.Default.ExpandMore,
                                                            primary = false,
                                                            onClick = {
                                                                focusFirstRow = true
                                                                onMode(IrisSourceMode.PRECISION)
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            itemsIndexed(precisionLines, key = { _, line -> line.key }) { index, line ->
                                                RowWithInfo(sc, onInfo = { back -> infoLine = line; infoIndex = index; infoReturn = back }) { rowModifier ->
                                                PrecisionRow(
                                                    modifier = rowModifier,
                                                    sc = sc,
                                                    number = index + 1,
                                                    line = line,
                                                    runtimeMinutes = state.runtime,
                                                    warning = lineWarning(line, formatRules, smallBox, state.runtime),
                                                    partyLabel = partyFingerprint?.let { partyMatchLabel(it, line.stream) },
                                                    focusRequester = rowRequester(index),
                                                    upFocus = modeFocus.takeIf { index == 0 },
                                                    leftFocus = filtersFocus,
                                                    onFocused = { if (index == 0) firstRowHasFocus = it },
                                                    onClick = { onPlay(line.stream, index) }
                                                )
                                                }
                                            }
                                        }
                                        footer?.let { arcFooter -> item(key = "arc_footer") { arcFooter() } }
                                    }
                                }
                            }
                        }
                    }
                    if (cinema && !state.isLoading && state.error == null && lines.isNotEmpty()) {
                        Spacer(Modifier.width(sc.d(6)))
                        SourcesSummary(sc, lines, Modifier.padding(top = sc.d(22)).width(sc.d(466)))
                    }
                    if (!cinema && !state.isLoading && state.error == null && lines.isNotEmpty()) {
                        Spacer(Modifier.width(sc.d(6)))
                        SourcesPreferences(
                            sc, leftFocus = if (listShown) listFocus else null,
                            onOpen = { prefsOpen = true },
                            focusRequester = prefsFocus,
                            modifier = Modifier.padding(top = sc.d(20)).width(sc.d(440))
                        )
                    }
                }
            }
            infoLine?.let { line ->
                SourceInfoPanel(
                    sc = sc,
                    line = line,
                    runtimeMinutes = state.runtime,
                    warning = lineWarning(line, formatRules, smallBox, state.runtime),
                    onPlay = { infoLine = null; onPlay(line.stream, infoIndex) },
                    onClose = {
                        infoLine = null
                        val back = infoReturn
                        if (back != null) scope.launch {
                            repeat(10) { withFrameNanos { }; if (runCatching { back.requestFocus() }.getOrDefault(false)) return@launch }
                        }
                    }
                )
            }
        }
    }
}

/** ⓘ a droite d'une ligne (maquette 09). Une cible a part : Droite depuis la ligne, Gauche pour revenir. */
@Composable
private fun RowWithInfo(sc: IrisScale, onInfo: (FocusRequester) -> Unit, row: @Composable (Modifier) -> Unit) {
    val infoFocus = remember { FocusRequester() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        row(Modifier.weight(1f))
        Spacer(Modifier.width(sc.d(14)))
        IrisRoundAction(sc, IrisIcons.Info, onClick = { onInfo(infoFocus) }, modifier = Modifier.focusRequester(infoFocus))
    }
}

/**
 * LE DETAIL D'UNE LIGNE : tout ce que la source dit du fichier, sans rien inventer -- le nom complet,
 * ce qu'on en a lu, et le texte brut de l'addon (celui que la ligne resume). Lire ou Retour.
 * Meme carte que les menus du lecteur.
 */
@Composable
private fun SourceInfoPanel(
    sc: IrisScale,
    line: IrisSourceLine,
    runtimeMinutes: Int?,
    warning: String?,
    onPlay: () -> Unit,
    onClose: () -> Unit
) {
    androidx.activity.compose.BackHandler(onBack = onClose)
    val playFocus = remember { FocusRequester() }
    LaunchedEffect(line.key) {
        repeat(10) { withFrameNanos { }; if (runCatching { playFocus.requestFocus() }.getOrDefault(false)) return@LaunchedEffect }
    }
    val unknown = stringResource(R.string.stream_unknown)
    val name = line.release ?: line.stream.getDisplayNameOrNull()?.lineSequence()?.firstOrNull { it.isNotBlank() }?.trim() ?: unknown
    val bitrate = remember(line.key, runtimeMinutes) { IrisSourceLines.megabitsPerSecond(line, runtimeMinutes) }
    val raw = remember(line.key) {
        listOfNotNull(line.stream.name, line.stream.title, line.stream.description)
            .flatMap { it.lines() }.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("\n")
    }
    val facts: List<Pair<String, Pair<String, Color>>> = buildList {
        sizeText(line)?.let { add(stringResource(R.string.iris_player_info_size) to (it to IrisColors.t1)) }
        bitrate?.let { add(stringResource(R.string.iris_player_info_bitrate) to (stringResource(R.string.iris_sources_bitrate, it) to IrisColors.t1)) }
        add(stringResource(R.string.iris_player_info_source) to (line.stream.addonName to IrisColors.t1))
        line.debrid?.let { add(stringResource(R.string.iris_sources_info_debrid) to (it to IrisColors.success)) }
        cacheText(line.cache)?.let { add(stringResource(R.string.iris_sources_info_cache) to it) }
        val (lang, tone) = languageStatus(line)
        add(stringResource(R.string.iris_sources_filter_language) to (lang to toneColor(tone)))
    }
    val shape = RoundedCornerShape(sc.d(24))
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = .62f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.width(sc.d(1080)).clip(shape).background(Color(0xF0101012))
                .border(sc.d(1.5f), Color.White.copy(alpha = .10f), shape)
                .padding(horizontal = sc.d(40), vertical = sc.d(32)),
            verticalArrangement = Arrangement.spacedBy(sc.d(14))
        ) {
            Label(sc, stringResource(R.string.iris_sources_info_title), 22, IrisColors.t2)
            Text(name, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(26), lineHeight = sc.s(34),
                fontWeight = FontWeight.SemiBold, letterSpacing = sc.s(0), maxLines = 3, overflow = TextOverflow.Ellipsis)
            TagsRow(sc, line, max = 10)
            Column(verticalArrangement = Arrangement.spacedBy(sc.d(6))) {
                facts.forEach { (label, value) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Label(sc, label, 20, IrisColors.t2, modifier = Modifier.width(sc.d(220)))
                        Label(sc, value.first, 20, value.second)
                    }
                }
            }
            if (line.suspect) Label(sc, stringResource(R.string.iris_sources_identity_suspect), 19, IrisColors.danger)
            warning?.let { Label(sc, it, 19, IrisColors.warning) }
            if (raw.isNotBlank()) {
                Box(Modifier.fillMaxWidth().height(sc.d(1)).background(Color.White.copy(alpha = .10f)))
                Label(sc, stringResource(R.string.iris_sources_info_addon_text), 18, IrisColors.t3)
                Text(raw, color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(18), lineHeight = sc.s(25),
                    letterSpacing = sc.s(0), maxLines = 8, overflow = TextOverflow.Ellipsis)
            }
            Row(Modifier.padding(top = sc.d(8)), horizontalArrangement = Arrangement.spacedBy(sc.d(16))) {
                // Le panneau garde le focus : rien ne doit filer vers la liste dessous.
                val trapped = Modifier.focusProperties { up = FocusRequester.Cancel; down = FocusRequester.Cancel }
                IrisButton(sc = sc, label = stringResource(R.string.iris_sources_play), icon = IrisIcons.Play,
                    primary = true, onClick = onPlay,
                    modifier = trapped.focusProperties { left = FocusRequester.Cancel }.focusRequester(playFocus))
                IrisButton(sc = sc, label = stringResource(R.string.iris_sources_info_close), icon = IrisIcons.Close,
                    primary = false, onClick = onClose,
                    modifier = trapped.focusProperties { right = FocusRequester.Cancel })
            }
        }
    }
}

private fun versionKey(version: IrisAudioVersion?): String = version?.name ?: "?"

/** Les addons et leur etat pendant la recherche : « Lumio ✓ · AIOStreams … ». */
private fun chipsLine(state: StreamScreenUiState): String? =
    state.sourceChips.takeIf { it.isNotEmpty() }?.joinToString("   ·   ") { chip ->
        chip.name + when (chip.status) {
            SourceChipStatus.LOADING -> "  …"
            SourceChipStatus.SUCCESS -> "  ✓"
            SourceChipStatus.ERROR -> "  ✕"
        }
    }

/** Les avertissements d'Arc, gardes : format que ce boitier lit mal, fichier lourd pour lui. */
@Composable
private fun lineWarning(
    line: IrisSourceLine,
    formatRules: Map<FormatFamily, StreamAction>,
    smallBox: Boolean,
    runtimeMinutes: Int?
): String? {
    val formatWarned = remember(line.key, formatRules) {
        formatRules.isNotEmpty() && FormatCheckStreamRules.actionFor(line.stream, formatRules) == StreamAction.WARN
    }
    val large = remember(line.key, smallBox, runtimeMinutes) {
        smallBox && LargeFileNote.kindFor(line.stream, runtimeMinutes) != null
    }
    return when {
        formatWarned -> stringResource(R.string.format_check_stream_warning)
        large -> stringResource(R.string.stream_large_file_short)
        else -> null
    }
}

@Composable
private fun Label(
    sc: IrisScale,
    text: String,
    size: Int,
    color: Color = IrisColors.t1,
    weight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier,
    maxLines: Int = 1
) {
    Text(
        text = text, modifier = modifier, color = color, fontFamily = IrisFont, fontWeight = weight,
        fontSize = sc.s(size), maxLines = maxLines, overflow = TextOverflow.Ellipsis, letterSpacing = sc.s(0)
    )
}

/** L'image du titre, en haut a droite, fondue dans le noir vers la gauche et vers le bas. */
@Composable
private fun SourcesBackdrop(sc: IrisScale, image: String?) {
    Box(Modifier.fillMaxSize().background(IrisColors.bg)) {
        if (image != null) {
            Box(Modifier.align(Alignment.TopEnd).width(sc.d(1240)).height(sc.d(520))) {
                AsyncImage(
                    model = image, contentDescription = null, modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop, alignment = Alignment.TopCenter
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.horizontalGradient(
                            0f to IrisColors.bg, .22f to IrisColors.bg.copy(alpha = .84f),
                            .5f to IrisColors.bg.copy(alpha = .40f), 1f to IrisColors.bg.copy(alpha = .14f)
                        )
                    )
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to IrisColors.bg.copy(alpha = .60f), .22f to IrisColors.bg.copy(alpha = .12f),
                            .55f to IrisColors.bg.copy(alpha = .46f), .85f to IrisColors.bg.copy(alpha = .93f),
                            1f to IrisColors.bg
                        )
                    )
                )
            }
        }
    }
}

/** L'en-tete : l'affiche, le titre (ou son logo), l'episode, et ce qu'on sait du titre. */
@Composable
private fun SourcesHeader(sc: IrisScale, state: StreamScreenUiState, resumeText: String?, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(sc.d(200)), verticalAlignment = Alignment.CenterVertically) {
        if (state.poster != null) {
            val shape = RoundedCornerShape(sc.d(12))
            AsyncImage(
                model = state.poster, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.width(sc.d(140)).fillMaxHeight().clip(shape)
                    .background(IrisColors.card).border(sc.d(1.5f), Color.White.copy(alpha = .26f), shape)
            )
            Spacer(Modifier.width(sc.d(30)))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(sc.d(10))) {
            if (state.logo != null && !state.isEpisode) {
                AsyncImage(
                    model = state.logo, contentDescription = state.title, contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    modifier = Modifier.height(sc.d(92)).widthIn(max = sc.d(520))
                )
            } else {
                Label(sc, state.title, 44, IrisColors.t1, FontWeight.SemiBold, Modifier.widthIn(max = sc.d(900)))
            }
            if (state.isEpisode) {
                Label(sc, stringResource(R.string.iris_sources_episode, state.season ?: 0, state.episode ?: 0), 22, IrisColors.t2)
                state.episodeName?.takeIf { it.isNotBlank() }?.let {
                    Label(sc, it, 34, IrisColors.t1, FontWeight.Medium, Modifier.widthIn(max = sc.d(900)))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(sc.d(10)), verticalAlignment = Alignment.CenterVertically) {
                resumeText?.let { IrisPill(sc, it, accent = true, large = true) }
                state.year?.takeIf { it.isNotBlank() }?.let { IrisPill(sc, it, large = true) }
                state.runtime?.takeIf { it > 0 }?.let { minutes ->
                    IrisPill(
                        sc,
                        if (minutes >= 60) stringResource(R.string.iris_sources_runtime_hm, minutes / 60, minutes % 60)
                        else stringResource(R.string.iris_sources_runtime_m, minutes),
                        large = true
                    )
                }
                state.genres?.takeIf { it.isNotBlank() }?.let { genres ->
                    IrisPill(sc, genres.replace(" • ", " · "), large = true, modifier = Modifier.widthIn(max = sc.d(560)))
                }
            }
        }
    }
}

/** La pastille des maquettes : un trait fin, le texte dedans. En accent pour la version. */
@Composable
private fun IrisPill(sc: IrisScale, text: String, modifier: Modifier = Modifier, accent: Boolean = false, large: Boolean = false) {
    val theme = LocalIrisTheme.current
    val shape = RoundedCornerShape(sc.d(if (large) 19 else 16))
    Box(
        modifier
            .height(sc.d(if (large) 38 else 32))
            .clip(shape)
            .background(if (accent) theme.accent.copy(alpha = .14f) else Color.Black.copy(alpha = .30f))
            .border(sc.d(1.5f), if (accent) theme.accent else Color.White.copy(alpha = .30f), shape)
            .padding(horizontal = sc.d(if (large) 17 else 14)),
        contentAlignment = Alignment.Center
    ) {
        val ink = if (accent) theme.accent else IrisColors.t1
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sc.d(6))) {
            // Le double D devant Dolby Vision et Atmos, comme les pastilles du bandeau (maquette 01).
            if (text == "Dolby Vision" || text == "Atmos") {
                Icon(IrisIcons.DolbyMark, null, Modifier.width(sc.d(if (large) 26 else 24)).height(sc.d(if (large) 14 else 13)), tint = ink)
            }
            Label(sc, text, if (large) 19 else 17, ink, if (accent) FontWeight.SemiBold else FontWeight.Medium)
        }
    }
}

/** Un bouton rond, icone seule : actualiser. */
@Composable
private fun IrisRoundAction(sc: IrisScale, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(18))
    Box(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .irisFocusable(onClick)
            .size(sc.d(56))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(18), sc.d(22))
            .clip(shape)
            .background(Color(0xFF0C0A08).copy(alpha = .82f))
            .border(sc.d(if (focused) 3f else 1.5f) * theme.border, if (focused) theme.focusBorder else theme.accent.copy(alpha = .28f), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, Modifier.size(sc.d(26)), tint = IrisColors.t1)
    }
}

/** La surface d'une ligne : une seule cible de focus, bordure et halo d'Iris. Pas d'agrandissement. */
@Composable
private fun SourceRowSurface(
    sc: IrisScale,
    height: Int,
    focusRequester: FocusRequester?,
    upFocus: FocusRequester?,
    leftFocus: FocusRequester?,
    onFocused: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.(Boolean) -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(18))
    Row(
        modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .focusProperties {
                if (upFocus != null) up = upFocus
                if (leftFocus != null) left = leftFocus
            }
            .onFocusChanged {
                focused = it.isFocused
                onFocused(it.isFocused)
            }
            .irisFocusable(onClick)
            .height(sc.d(height))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(18), sc.d(20))
            .clip(shape)
            .background(if (focused) lerp(Color(0xFF0E0C0A), theme.accent, .07f) else Color(0xFF0E0C0A).copy(alpha = .88f))
            .border(sc.d(if (focused) 3f else 1.5f) * theme.border, if (focused) theme.focusBorder else Color.White.copy(alpha = .10f), shape)
            .padding(start = sc.d(26), end = sc.d(26)),
        verticalAlignment = Alignment.CenterVertically
    ) { content(focused) }
}

/** « Lire » : plein quand sa ligne a le focus, au trait sinon. La ligne entiere est le bouton. */
@Composable
private fun PlayPill(sc: IrisScale, active: Boolean, large: Boolean) {
    val theme = LocalIrisTheme.current
    val shape = RoundedCornerShape(sc.d(16))
    Row(
        Modifier
            .height(sc.d(if (large) 56 else 50)).width(sc.d(if (large) 156 else 132))
            .clip(shape)
            .then(
                if (active) Modifier.background(
                    Brush.verticalGradient(
                        0f to lerp(theme.accent, theme.accentLight, .55f), .5f to theme.accent,
                        1f to lerp(theme.accent, theme.accentDark, .45f)
                    )
                ) else Modifier.background(Color(0xFF0C0A08).copy(alpha = .82f))
            )
            .border(sc.d(1.5f), if (active) theme.accentLight else Color.White.copy(alpha = .34f), shape),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(sc.d(10), Alignment.CenterHorizontally)
    ) {
        val ink = if (active) IrisColors.onAccent else IrisColors.t1
        Icon(IrisIcons.Play, null, Modifier.size(sc.d(if (large) 22 else 20)), tint = ink)
        Label(sc, stringResource(R.string.iris_sources_play), if (large) 23 else 21, ink, FontWeight.SemiBold)
    }
}

@Composable
private fun TagsRow(sc: IrisScale, line: IrisSourceLine, max: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(sc.d(9)), verticalAlignment = Alignment.CenterVertically) {
        line.version?.let { version ->
            // La coche = pistes lues dans le fichier. Sans elle, la version est declaree par le nom.
            IrisPill(sc, if (line.verified) version.label + " ✓" else version.label, accent = true)
        }
        line.tags.take(max).forEach { IrisPill(sc, it) }
    }
}

@Composable
private fun sizeText(line: IrisSourceLine): String? = IrisSourceLines.sizeNumber(line)?.let { (number, gigabytes) ->
    stringResource(if (gigabytes) R.string.iris_sources_size_gb else R.string.iris_sources_size_mb, number)
}

@Composable
private fun cacheText(cache: IrisCacheState): Pair<String, Color>? = when (cache) {
    IrisCacheState.CACHED -> stringResource(R.string.iris_sources_cached) to IrisColors.success
    IrisCacheState.NOT_CACHED -> stringResource(R.string.iris_sources_not_cached) to IrisColors.warning
    IrisCacheState.UNKNOWN -> null
}

/** Ce qu'il faut savoir de la langue de cette ligne, la plus grave d'abord. */
@Composable
private fun languageStatus(line: IrisSourceLine): Pair<String, IrisVersionTone> {
    val (res, tone) = when (line.version) {
        IrisAudioVersion.VFF ->
            if (line.verified) R.string.iris_version_vff_verified to IrisVersionTone.OK
            else R.string.iris_version_vff_declared to IrisVersionTone.INFO
        IrisAudioVersion.VFF_VFQ -> R.string.iris_version_both_dubs to IrisVersionTone.WARN
        IrisAudioVersion.VFQ -> R.string.iris_version_vfq to IrisVersionTone.WARN
        IrisAudioVersion.VFI -> R.string.iris_version_vfi to IrisVersionTone.INFO
        IrisAudioVersion.VF -> R.string.iris_version_vf_unknown to IrisVersionTone.INFO
        IrisAudioVersion.MULTI -> R.string.iris_version_multi to IrisVersionTone.INFO
        IrisAudioVersion.VOSTFR -> R.string.iris_version_vostfr to IrisVersionTone.INFO
        null -> R.string.iris_version_unknown to IrisVersionTone.INFO
    }
    return stringResource(res) to tone
}

private fun toneColor(tone: IrisVersionTone): Color = when (tone) {
    IrisVersionTone.OK -> IrisColors.success
    IrisVersionTone.INFO -> IrisColors.t2
    IrisVersionTone.WARN -> IrisColors.warning
}

/** CINEMA : « Version VFF », ses pastilles, sa taille, et ce qu'on sait de sa langue. */
@Composable
private fun CinemaRow(
    modifier: Modifier = Modifier,
    sc: IrisScale,
    row: IrisCinemaRow,
    grouped: Boolean,
    warning: String?,
    partyLabel: String?,
    focusRequester: FocusRequester?,
    upFocus: FocusRequester?,
    onFocused: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    val line = row.line
    val unknownName = stringResource(R.string.stream_unknown)
    val title = when {
        row.version != null -> stringResource(R.string.iris_sources_version_title, row.version.label)
        grouped -> stringResource(R.string.iris_sources_version_unknown_title)
        else -> line.release ?: line.stream.getDisplayNameOrNull()?.lineSequence()?.firstOrNull() ?: unknownName
    }
    SourceRowSurface(sc, 160, focusRequester, upFocus, null, onFocused, onClick, modifier) { focused ->
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(sc.d(9))) {
            Label(sc, title, 30, IrisColors.t1, FontWeight.SemiBold)
            TagsRow(sc, line, max = 6)
            val size = sizeText(line)
            val cache = cacheText(line.cache)
            val files = if (grouped && row.count > 1) pluralStringResource(R.plurals.iris_sources_files, row.count, row.count) else null
            val info: List<Pair<String, Color>> = listOfNotNull(
                size?.let { it to IrisColors.t2 },
                cache,
                line.stream.addonName to IrisColors.t2,
                files?.let { it to IrisColors.t3 },
                partyLabel?.let { it to IrisColors.t2 }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(sc.d(10)), verticalAlignment = Alignment.CenterVertically) {
                info.forEachIndexed { index, item ->
                    if (index > 0) Label(sc, "·", 19, IrisColors.t3)
                    Label(sc, item.first, 19, item.second)
                }
            }
            if (line.suspect) {
                Label(sc, stringResource(R.string.iris_sources_identity_suspect), 18, IrisColors.danger)
            } else if (warning != null) {
                Label(sc, warning, 18, IrisColors.warning)
            } else {
                val (text, tone) = languageStatus(line)
                Label(sc, text, 18, toneColor(tone))
            }
        }
        Spacer(Modifier.width(sc.d(24)))
        PlayPill(sc, active = focused, large = true)
    }
}

/** PRECISION : le numero, le nom du fichier, ses pastilles, puis taille, debit, addon, debrideur, cache. */
@Composable
private fun PrecisionRow(
    modifier: Modifier = Modifier,
    sc: IrisScale,
    number: Int,
    line: IrisSourceLine,
    runtimeMinutes: Int?,
    warning: String?,
    partyLabel: String?,
    focusRequester: FocusRequester?,
    upFocus: FocusRequester?,
    leftFocus: FocusRequester?,
    onFocused: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    val unknownName = stringResource(R.string.stream_unknown)
    val name = remember(line.key, unknownName) {
        line.release ?: line.stream.getDisplayNameOrNull()?.lineSequence()?.firstOrNull { it.isNotBlank() }?.trim() ?: unknownName
    }
    val bitrate = remember(line.key, runtimeMinutes) { IrisSourceLines.megabitsPerSecond(line, runtimeMinutes) }
    SourceRowSurface(sc, 114, focusRequester, upFocus, leftFocus, onFocused, onClick, modifier) { focused ->
        Label(
            sc, number.toString(), 30, if (focused) LocalIrisTheme.current.accent else IrisColors.t2, FontWeight.Medium,
            Modifier.width(sc.d(58))
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(sc.d(7))) {
            Label(sc, name, 23, IrisColors.t1, FontWeight.SemiBold)
            TagsRow(sc, line, max = 7)
            Row(horizontalArrangement = Arrangement.spacedBy(sc.d(22)), verticalAlignment = Alignment.CenterVertically) {
                sizeText(line)?.let { Label(sc, it, 17, IrisColors.t2) }
                bitrate?.let { Label(sc, stringResource(R.string.iris_sources_bitrate, it), 17, IrisColors.t2) }
                Label(sc, line.stream.addonName, 17, IrisColors.t2)
                line.debrid?.let { Label(sc, it, 17, IrisColors.success) }
                cacheText(line.cache)?.let { (text, color) -> Label(sc, text, 17, color) }
                partyLabel?.let { Label(sc, it, 17, IrisColors.t2) }
                warning?.let { Label(sc, it, 17, IrisColors.warning) }
                if (line.suspect) Label(sc, stringResource(R.string.iris_sources_identity_suspect), 17, IrisColors.danger)
            }
        }
        Spacer(Modifier.width(sc.d(20)))
        PlayPill(sc, active = focused, large = false)
    }
}

/** Un message au centre : recherche en cours, erreur, rien trouve. */
@Composable
private fun SourcesMessage(sc: IrisScale, title: String, detail: String?, action: (@Composable () -> Unit)? = null) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = sc.d(40)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(sc.d(18), Alignment.CenterVertically)
    ) {
        Label(sc, title, 30, IrisColors.t1, FontWeight.Medium, maxLines = 3)
        if (detail != null) Label(sc, detail, 21, IrisColors.t2, maxLines = 2)
        if (action != null) action()
    }
}

/** CINEMA, a droite : ce qui existe, version par version, et ce que ca implique. Rien a focaliser. */
@Composable
private fun SourcesSummary(sc: IrisScale, lines: List<IrisSourceLine>, modifier: Modifier = Modifier) {
    val counts = remember(lines) { IrisSourceLines.versionCounts(lines) }
    val cached = remember(lines) { lines.count { it.cache == IrisCacheState.CACHED } }
    val cacheKnown = remember(lines) { lines.count { it.cache != IrisCacheState.UNKNOWN } }
    val best = remember(lines) { lines.maxByOrNull { it.resolution.value }?.resolution ?: DebridStreamResolution.UNKNOWN }
    val hasVff = remember(counts) { counts.any { it.first == IrisAudioVersion.VFF || it.first == IrisAudioVersion.VFF_VFQ } }
    val anyVersionKnown = remember(counts) { counts.any { it.first != null } }
    val unknown = stringResource(R.string.iris_sources_unknown_version)
    val shape = RoundedCornerShape(sc.d(18))
    Column(
        modifier
            .clip(shape)
            .background(Color(0xFF0C0A08).copy(alpha = .86f))
            .border(sc.d(1.5f), Color.White.copy(alpha = .10f), shape)
            .padding(sc.d(22)),
        verticalArrangement = Arrangement.spacedBy(sc.d(16))
    ) {
        Label(sc, stringResource(R.string.iris_sources_available), 26, IrisColors.t1, FontWeight.SemiBold)
        counts.take(6).chunked(3).forEach { chunk ->
            Row(horizontalArrangement = Arrangement.spacedBy(sc.d(12))) {
                chunk.forEach { (version, n) ->
                    val tile = RoundedCornerShape(sc.d(12))
                    Column(
                        Modifier.weight(1f).height(sc.d(96)).clip(tile)
                            .background(Color.White.copy(alpha = .04f))
                            .border(sc.d(1.5f), Color.White.copy(alpha = .10f), tile),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(sc.d(4), Alignment.CenterVertically)
                    ) {
                        Label(sc, n.toString(), 30, IrisColors.t1, FontWeight.SemiBold)
                        Label(sc, version?.label ?: unknown, if (version == null) 15 else 18, IrisColors.t2, FontWeight.Medium)
                    }
                }
                repeat(3 - chunk.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Box(Modifier.fillMaxWidth().height(sc.d(1)).background(Color.White.copy(alpha = .10f)))
        if (cacheKnown > 0) {
            val ok = cached > 0
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sc.d(14))) {
                Icon(Icons.Default.Bolt, null, Modifier.size(sc.d(30)), tint = if (ok) IrisColors.success else IrisColors.warning)
                Column(verticalArrangement = Arrangement.spacedBy(sc.d(2))) {
                    Label(
                        sc, stringResource(if (ok) R.string.iris_sources_instant else R.string.iris_sources_none_cached), 22,
                        if (ok) IrisColors.success else IrisColors.warning, FontWeight.Medium
                    )
                    if (ok) {
                        Label(
                            sc,
                            if (cached == lines.size) stringResource(R.string.iris_sources_all_cached)
                            else stringResource(R.string.iris_sources_some_cached, cached, lines.size),
                            17, IrisColors.t2
                        )
                    }
                }
            }
        }
        IrisSourceLines.resolutionLabel(best)?.let { label ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(sc, stringResource(R.string.iris_sources_best_quality), 20, IrisColors.t1, modifier = Modifier.weight(1f))
                Label(sc, label, 20, IrisColors.t1, FontWeight.Medium)
            }
        }
        val noVff = if (anyVersionKnown && !hasVff) stringResource(R.string.iris_sources_note_no_vff) else null
        val noUhd = if (best != DebridStreamResolution.UNKNOWN && best.value < 2160) stringResource(R.string.iris_sources_note_no_uhd) else null
        val notes = listOfNotNull(noVff, noUhd)
        if (notes.isNotEmpty()) {
            val theme = LocalIrisTheme.current
            val note = RoundedCornerShape(sc.d(14))
            Column(
                Modifier.fillMaxWidth().clip(note).background(theme.accent.copy(alpha = .06f))
                    .border(sc.d(1.5f), theme.accent.copy(alpha = .55f), note).padding(sc.d(18)),
                verticalArrangement = Arrangement.spacedBy(sc.d(8))
            ) {
                Label(sc, stringResource(R.string.iris_sources_note_title), 22, theme.accent, FontWeight.Medium)
                notes.forEach { Label(sc, it, 19, IrisColors.t1, maxLines = 2) }
            }
        }
    }
}

/** PRECISION, a gauche : la source (le filtre d'Arc), la langue et la qualite. Un choix par groupe. */
@Composable
private fun SourcesFilters(
    sc: IrisScale,
    state: StreamScreenUiState,
    lines: List<IrisSourceLine>,
    versionFilter: String?,
    resolutionFilter: String?,
    onVersion: (String) -> Unit,
    onResolution: (String) -> Unit,
    onAddon: (String) -> Unit,
    onReset: () -> Unit,
    focusRequester: FocusRequester,
    upFocus: FocusRequester,
    rightFocus: FocusRequester?,
    modifier: Modifier = Modifier
) {
    val addons = remember(state.availableAddons, state.sourceChips) {
        buildList {
            addAll(state.availableAddons)
            state.sourceChips.forEach { if (it.name !in this) add(it.name) }
        }
    }
    val chipStatus = remember(state.sourceChips) { state.sourceChips.associate { it.name to it.status } }
    val versions = remember(lines) { IrisSourceLines.versionCounts(lines) }
    val resolutions = remember(lines) { IrisSourceLines.resolutionCounts(lines) }
    val unknown = stringResource(R.string.iris_sources_unknown_version)
    val other = stringResource(R.string.iris_sources_other_quality)
    val shape = RoundedCornerShape(sc.d(18))
    val showAddons = addons.size > 1
    val showVersions = versions.size > 1
    val showResolutions = resolutions.size > 1
    // Le premier element de la colonne remonte vers le choix du mode.
    val firstGroup = when {
        showAddons -> 0
        showVersions -> 1
        showResolutions -> 2
        else -> 3
    }
    // Ou le focus se pose en entrant dans la colonne pour la premiere fois. La colonne n'est
    // pas paresseuse : ce premier filtre est toujours compose, la cible existe toujours.
    val firstItem = remember { FocusRequester() }
    Column(
        modifier
            .clip(shape)
            .background(Color(0xFF0C0A08).copy(alpha = .86f))
            .border(sc.d(1.5f), Color.White.copy(alpha = .10f), shape)
            .focusRequester(focusRequester).focusRestorer(firstItem).focusGroup()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = sc.d(14), vertical = sc.d(18)),
        verticalArrangement = Arrangement.spacedBy(sc.d(4))
    ) {
        Label(sc, stringResource(R.string.iris_sources_filters), 25, IrisColors.t1, FontWeight.SemiBold, Modifier.padding(start = sc.d(10), bottom = sc.d(6)))
        if (showAddons) {
            FilterGroupTitle(sc, stringResource(R.string.iris_sources_filter_source))
            addons.forEachIndexed { index, addon ->
                val mark = when (chipStatus[addon]) {
                    SourceChipStatus.LOADING -> "…"
                    SourceChipStatus.ERROR -> "✕"
                    else -> null
                }
                FilterItem(
                    sc, addon, mark, state.selectedAddonFilter == addon,
                    upFocus.takeIf { firstGroup == 0 && index == 0 }, rightFocus,
                    firstItem.takeIf { firstGroup == 0 && index == 0 }
                ) { onAddon(addon) }
            }
        }
        if (showVersions) {
            FilterGroupTitle(sc, stringResource(R.string.iris_sources_filter_language))
            versions.forEachIndexed { index, entry ->
                val key = versionKey(entry.first)
                FilterItem(
                    sc, entry.first?.label ?: unknown.replaceFirstChar { it.uppercase() }, "(${entry.second})",
                    versionFilter == key, upFocus.takeIf { firstGroup == 1 && index == 0 }, rightFocus,
                    firstItem.takeIf { firstGroup == 1 && index == 0 }
                ) { onVersion(key) }
            }
        }
        if (showResolutions) {
            FilterGroupTitle(sc, stringResource(R.string.iris_sources_filter_quality))
            resolutions.forEachIndexed { index, entry ->
                FilterItem(
                    sc, IrisSourceLines.resolutionLabel(entry.first) ?: other, "(${entry.second})",
                    resolutionFilter == entry.first.name, upFocus.takeIf { firstGroup == 2 && index == 0 }, rightFocus,
                    firstItem.takeIf { firstGroup == 2 && index == 0 }
                ) { onResolution(entry.first.name) }
            }
        }
        Spacer(Modifier.height(sc.d(10)))
        FilterItem(
            sc, stringResource(R.string.iris_sources_filter_reset), null, false,
            upFocus.takeIf { firstGroup == 3 }, rightFocus, firstItem.takeIf { firstGroup == 3 }, onReset
        )
    }
}

@Composable
private fun FilterGroupTitle(sc: IrisScale, text: String) {
    Label(sc, text, 20, IrisColors.t1, FontWeight.SemiBold, Modifier.padding(start = sc.d(10), top = sc.d(14), bottom = sc.d(4)))
}

@Composable
private fun FilterItem(
    sc: IrisScale,
    label: String,
    count: String?,
    selected: Boolean,
    upFocus: FocusRequester?,
    rightFocus: FocusRequester?,
    selfFocus: FocusRequester?,
    onClick: () -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(sc.d(10))
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (selfFocus != null) Modifier.focusRequester(selfFocus) else Modifier)
            .focusProperties {
                if (upFocus != null) up = upFocus
                if (rightFocus != null) right = rightFocus
            }
            .onFocusChanged { focused = it.isFocused }
            .irisFocusable(onClick)
            .height(sc.d(44))
            .clip(shape)
            .background(if (focused) Color.White.copy(alpha = .09f) else Color.Transparent)
            .border(sc.d(if (focused) 2.5f else 0f) * theme.border, if (focused) theme.focusBorder else Color.Transparent, shape)
            .padding(horizontal = sc.d(10)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val box = RoundedCornerShape(sc.d(5))
        Box(
            Modifier.size(sc.d(22)).clip(box)
                .background(if (selected) theme.accent else Color.Transparent)
                .border(sc.d(1.5f), if (selected) theme.accent else Color.White.copy(alpha = .45f), box),
            contentAlignment = Alignment.Center
        ) {
            if (selected) Icon(IrisIcons.Check, null, Modifier.size(sc.d(16)), tint = IrisColors.onAccent)
        }
        Spacer(Modifier.width(sc.d(14)))
        Label(sc, label, 20, if (selected) theme.accent else IrisColors.t1, if (selected) FontWeight.Medium else FontWeight.Normal, Modifier.weight(1f))
        if (count != null) Label(sc, count, 18, IrisColors.t3)
    }
}
