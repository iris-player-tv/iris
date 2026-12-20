package com.nuvio.tv.ui.iris.search

import android.content.Intent
import android.speech.RecognizerIntent
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreInterceptKeyBeforeSoftKeyboard
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.CatalogRow
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.ui.iris.IrisCard
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.irisFocusProgress
import com.nuvio.tv.ui.iris.irisFocusable
import com.nuvio.tv.ui.iris.irisHalo
import com.nuvio.tv.ui.iris.s
import com.nuvio.tv.ui.iris.universes.IrisFilterChip
import com.nuvio.tv.ui.iris.universes.IrisSaga
import com.nuvio.tv.ui.iris.universes.IrisUniversesViewModel
import com.nuvio.tv.ui.iris.universes.extractSagas
import com.nuvio.tv.ui.iris.universes.irisFold
import com.nuvio.tv.ui.iris.universes.irisSagaName
import com.nuvio.tv.ui.screens.scout.ask.AskAccessViewModel
import com.nuvio.tv.ui.screens.scout.ask.askLineWanted
import com.nuvio.tv.ui.iris.universes.sagaLine
import com.nuvio.tv.ui.screens.search.SearchEvent
import com.nuvio.tv.ui.screens.search.SearchViewModel
import java.util.Locale

/**
 * LA RECHERCHE D'IRIS -- la moitie basse de la maquette 11.
 *
 * Posee sur le SearchViewModel d'Arc, sans rien lui retirer : meme recherche en direct dans les
 * catalogues des addons, meme historique, meme anti-rebond. Iris change le dessin et ajoute deux
 * choses : les resultats ranges par type (Films, Series, Animes) et les SAGAS du profil qui
 * correspondent (« Univers »), qu'aucun addon ne renvoie.
 *
 * ECART ASSUME avec la maquette (tache, pas decision) : pas de filtre « Personnes » ni de
 * « Recherches populaires », faute de source de donnees. « Decouvrir » (l'ecran d'Arc) en tient lieu.
 */
private enum class Kind { ALL, MOVIE, SERIES, ANIME, UNIVERSE }

private data class Hit(val item: MetaPreview, val addonBaseUrl: String, val kind: Kind)

private val ANIME_IDS = listOf("kitsu:", "mal:", "anilist:", "anidb:")

private fun kindOf(item: MetaPreview, row: CatalogRow): Kind {
    val raw = item.rawType.lowercase(Locale.ROOT)
    val rowType = row.apiType.lowercase(Locale.ROOT)
    return when {
        "anime" in raw || "anime" in rowType || ANIME_IDS.any { item.id.startsWith(it) } -> Kind.ANIME
        item.type == ContentType.MOVIE -> Kind.MOVIE
        item.type == ContentType.SERIES -> Kind.SERIES
        else -> Kind.ALL
    }
}

private const val MIN_QUERY = 2

@Composable
fun IrisSearchScreen(
    viewModel: SearchViewModel,
    onNavigateToDetail: (itemId: String, itemType: String, addonBaseUrl: String) -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenScout: () -> Unit,
    onOpenSaga: (sagaKey: String) -> Unit,
    onAskScout: (question: String) -> Unit = {},
    universes: IrisUniversesViewModel = hiltViewModel(),
    ask: AskAccessViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // « Demande à Scout » : seulement avec une cle d'IA (meme regle que la recherche d'Arc).
    val askKey by ask.hasKey.collectAsStateWithLifecycle()
    val collections by universes.collections.collectAsStateWithLifecycle()
    val infos by universes.infos.collectAsStateWithLifecycle()
    val sagas = remember(collections) { collections?.let(::extractSagas).orEmpty() }
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val fieldFocus = remember { FocusRequester() }
    val resultsFocus = remember { FocusRequester() }
    var chosenKind by rememberSaveable { mutableStateOf(Kind.ALL) }

    val query = state.query
    val folded = irisFold(query.trim())
    val active = query.trim().length >= MIN_QUERY

    val hits = remember(state.catalogRows, query) {
        val seen = HashSet<String>()
        // Une phrase qui decrit un film : seule la recherche IA de Catalogue FR, des qu'elle a repondu ;
        // les autres addons n'y trouvent que des titres aux mots communs. Un titre : tout le monde.
        val ai = state.catalogRows.filter { it.catalogId in com.nuvio.tv.core.iris.IrisSearchPhrase.AI_CATALOGS }
        val rows = if (com.nuvio.tv.core.iris.IrisSearchPhrase.isDescription(query) && ai.any { it.items.isNotEmpty() }) ai
            else state.catalogRows
        rows.flatMap { row ->
            row.items.mapNotNull { item ->
                if (!seen.add(item.id)) null else Hit(item, row.addonBaseUrl, kindOf(item, row))
            }
        }
    }
    val sagaHits: List<IrisSaga> = remember(sagas, infos, folded, active) {
        if (!active) emptyList() else sagas.filter { saga ->
            val name = saga.title ?: infos[saga.key]?.name ?: return@filter false
            folded in irisFold(name)
        }.take(20)
    }
    val counts = remember(hits, sagaHits) {
        mapOf(
            Kind.ALL to hits.size + sagaHits.size,
            Kind.MOVIE to hits.count { it.kind == Kind.MOVIE },
            Kind.SERIES to hits.count { it.kind == Kind.SERIES },
            Kind.ANIME to hits.count { it.kind == Kind.ANIME },
            Kind.UNIVERSE to sagaHits.size
        )
    }
    // Un filtre qui se vide (nouvelle recherche) rend la main a « Tout ».
    val kind = if (chosenKind != Kind.ALL && (counts[chosenKind] ?: 0) == 0) Kind.ALL else chosenKind

    val voiceUnavailable = stringResource(R.string.search_voice_unavailable)
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val words = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!words.isNullOrBlank()) {
            viewModel.onEvent(SearchEvent.QueryChanged(words))
            viewModel.onEvent(SearchEvent.SubmitSearch)
        }
    }
    // La commande vocale ouvre la page avec ses mots.
    val asked by com.nuvio.tv.ui.iris.voice.IrisVoice.pendingSearch.collectAsStateWithLifecycle()
    LaunchedEffect(asked) {
        val words = asked ?: return@LaunchedEffect
        com.nuvio.tv.ui.iris.voice.IrisVoice.pendingSearch.value = null
        viewModel.onEvent(SearchEvent.QueryChanged(words))
        viewModel.onEvent(SearchEvent.SubmitSearch)
    }
    val startVoice = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
        runCatching { voice.launch(intent) }.onFailure {
            Toast.makeText(context, voiceUnavailable, Toast.LENGTH_SHORT).show()
        }
        Unit
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(IrisColors.bg)) {
        val sc = com.nuvio.tv.ui.iris.rememberIrisScale(maxWidth.value, maxHeight.value)
        Row(Modifier.fillMaxSize().padding(top = sc.d(126))) {
            // La colonne de gauche : le titre et les facons de chercher.
            Column(Modifier.padding(start = sc.d(68)).width(sc.d(300))) {
                Text(
                    stringResource(R.string.iris_nav_search),
                    color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(52),
                    fontWeight = FontWeight.Bold, maxLines = 1,
                    modifier = Modifier.padding(bottom = sc.d(26))
                )
                Column(verticalArrangement = Arrangement.spacedBy(sc.d(8))) {
                    IrisRailItem(sc, IrisIcons.Search, stringResource(R.string.iris_search_rail_text), selected = true) {
                        runCatching { fieldFocus.requestFocus() }
                    }
                    IrisRailItem(sc, IrisIcons.Mic, stringResource(R.string.iris_search_rail_voice), selected = false, onClick = startVoice)
                    IrisRailItem(sc, IrisIcons.History, stringResource(R.string.iris_search_rail_history), selected = false) {
                        viewModel.onEvent(SearchEvent.QueryChanged(""))
                        runCatching { resultsFocus.requestFocus() }
                    }
                    IrisRailItem(sc, IrisIcons.Compass, stringResource(R.string.iris_search_rail_discover), selected = false, onClick = onOpenDiscover)
                    if (BuildConfig.SCOUT_ENABLED) {
                        IrisRailItem(sc, IrisIcons.Sparkles, stringResource(R.string.iris_search_rail_scout), selected = false, onClick = onOpenScout)
                    }
                }
            }
            Column(Modifier.padding(start = sc.d(52), end = sc.d(68)).fillMaxSize()) {
                IrisSearchField(
                    sc = sc,
                    query = query,
                    focusRequester = fieldFocus,
                    onQueryChanged = { viewModel.onEvent(SearchEvent.QueryChanged(it)) },
                    onSubmit = {
                        viewModel.onEvent(SearchEvent.SubmitSearch)
                        keyboard?.hide()
                    },
                    onMoveDown = {
                        keyboard?.hide()
                        viewModel.onEvent(SearchEvent.RememberSearchFromTextInput)
                        runCatching { resultsFocus.requestFocus() }
                    }
                )
                if (!active) {
                    RecentSearches(sc, state.recentSearches, resultsFocus,
                        onPick = {
                            viewModel.onEvent(SearchEvent.QueryChanged(it))
                            viewModel.onEvent(SearchEvent.SubmitSearch)
                        },
                        onClear = { viewModel.onEvent(SearchEvent.ClearRecentSearches) }
                    )
                } else {
                    val shownHits = when (kind) {
                        Kind.ALL -> hits
                        Kind.UNIVERSE -> emptyList()
                        else -> hits.filter { it.kind == kind }
                    }
                    val shownSagas = if (kind == Kind.ALL || kind == Kind.UNIVERSE) sagaHits else emptyList()
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = sc.d(22), bottom = sc.d(56)),
                        horizontalArrangement = Arrangement.spacedBy(sc.d(20)),
                        verticalArrangement = Arrangement.spacedBy(sc.d(22))
                    ) {
                        item(key = "__chips__", span = { GridItemSpan(maxLineSpan) }) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(sc.d(12)),
                                contentPadding = PaddingValues(vertical = sc.d(8))
                            ) {
                                val chips = listOf(
                                    Kind.ALL to R.string.iris_search_all,
                                    Kind.MOVIE to R.string.iris_search_movies,
                                    Kind.SERIES to R.string.iris_search_series,
                                    Kind.ANIME to R.string.iris_search_anime,
                                    Kind.UNIVERSE to R.string.iris_search_universes
                                ).filter { (k, _) -> k == Kind.ALL || (counts[k] ?: 0) > 0 }
                                items(chips, key = { it.first.name }) { (k, label) ->
                                    IrisFilterChip(
                                        sc = sc,
                                        label = stringResource(label),
                                        count = counts[k] ?: 0,
                                        selected = k == kind,
                                        icon = null,
                                        onClick = { chosenKind = k },
                                        modifier = if (k == Kind.ALL) Modifier.focusRequester(resultsFocus) else Modifier
                                    )
                                }
                            }
                        }
                        val searching = state.isSearching || state.updatingRowKeys.isNotEmpty()
                        val noResults = shownHits.isEmpty() && shownSagas.isEmpty() && !searching
                        if (askKey && askLineWanted(query, noResults)) {
                            item(key = "__ask__", span = { GridItemSpan(maxLineSpan) }) {
                                androidx.compose.foundation.layout.Row(
                                    Modifier.padding(vertical = sc.d(4)),
                                    horizontalArrangement = Arrangement.spacedBy(sc.d(12))
                                ) {
                                    IrisFilterChip(
                                        sc = sc,
                                        label = stringResource(R.string.iris_search_ask_scout, query.trim()),
                                        count = null,
                                        selected = false,
                                        icon = IrisIcons.Sparkles,
                                        onClick = { onAskScout(query.trim()) }
                                    )
                                    // L'episode decrit : seulement sur demande (une question a l'IA par appui, pas a
                                    // chaque recherche). Le resultat s'affiche dans la carte de la commande vocale.
                                    IrisFilterChip(
                                        sc = sc,
                                        label = stringResource(R.string.iris_search_ask_episode),
                                        count = null,
                                        selected = false,
                                        icon = IrisIcons.Sparkles,
                                        onClick = { com.nuvio.tv.ui.iris.voice.IrisVoice.typed.value = query.trim() }
                                    )
                                }
                            }
                        }
                        if (shownHits.isEmpty() && shownSagas.isEmpty()) {
                            item(key = "__status__", span = { GridItemSpan(maxLineSpan) }) {
                                val text = when {
                                    state.error != null -> state.error ?: ""
                                    state.isSearching || state.updatingRowKeys.isNotEmpty() ->
                                        stringResource(R.string.iris_search_searching)
                                    else -> stringResource(R.string.iris_search_no_result, query.trim())
                                }
                                Text(text, color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(24),
                                    modifier = Modifier.padding(top = sc.d(24)))
                            }
                        }
                        items(shownSagas, key = { "saga:" + it.key }) { saga ->
                            LaunchedEffect(saga.key) { universes.request(saga) }
                            val info = infos[saga.key]
                            val line = info?.let { sagaLine(it) }
                            IrisCard(
                                sc = sc,
                                width = 338,
                                height = 190,
                                image = info?.backdrop?.replace("/w1280/", "/w780/"),
                                title = irisSagaName(saga.title ?: info?.name ?: ""),
                                subtitle = listOfNotNull(stringResource(R.string.iris_search_universe_kind), line).joinToString(" · "),
                                caption = true,
                                onClick = { onOpenSaga(saga.key) }
                            )
                        }
                        items(shownHits, key = { "hit:" + it.item.id }) { hit ->
                            val item = hit.item
                            IrisCard(
                                sc = sc,
                                width = 338,
                                height = 190,
                                image = item.background ?: item.poster,
                                title = item.name,
                                titleLogo = item.logo,
                                subtitle = listOfNotNull(
                                    item.releaseInfo?.takeIf { it.isNotBlank() },
                                    when (hit.kind) {
                                        Kind.MOVIE -> stringResource(R.string.iris_search_kind_movie)
                                        Kind.SERIES -> stringResource(R.string.iris_search_kind_series)
                                        Kind.ANIME -> stringResource(R.string.iris_search_kind_anime)
                                        else -> null
                                    }
                                ).joinToString(" · "),
                                caption = true,
                                onClick = { onNavigateToDetail(item.id, item.apiType, hit.addonBaseUrl) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Le champ de saisie. La mecanique du clavier est celle d'Arc (SearchInputField) : OK ouvre le
 * clavier, et son RELACHEMENT ne doit pas atteindre le clavier, qui taperait une lettre ; Entree
 * lance la recherche ; Bas referme le clavier et descend dans les resultats.
 */
@Composable
private fun IrisSearchField(
    sc: IrisScale,
    query: String,
    focusRequester: FocusRequester,
    onQueryChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onMoveDown: () -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    var swallowOkRelease by remember { mutableStateOf(false) }
    // Le clavier ne s'ouvre plus au simple passage du curseur (demande du proprietaire, 19/12) : le
    // champ reste en lecture seule tant qu'on n'a pas appuye sur OK, et le redevient en le quittant.
    var editing by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(editing) { if (editing) keyboard?.show() }
    val shape = RoundedCornerShape(sc.d(38))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sc.d(14))) {
        BasicTextField(
            value = query,
            onValueChange = onQueryChanged,
            singleLine = true,
            readOnly = !editing,
            textStyle = TextStyle(color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(30), fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(theme.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }, onDone = { onSubmit() }),
            modifier = Modifier
                .weight(1f)
                .height(sc.d(76))
                .focusRequester(focusRequester)
                .onFocusChanged {
                    focused = it.isFocused
                    if (!it.isFocused) editing = false
                }
                .onPreInterceptKeyBeforeSoftKeyboard { e ->
                    val n = e.nativeKeyEvent
                    if (n.keyCode != KeyEvent.KEYCODE_DPAD_CENTER) return@onPreInterceptKeyBeforeSoftKeyboard false
                    if (n.action == KeyEvent.ACTION_DOWN && n.repeatCount == 0) {
                        swallowOkRelease = false
                        return@onPreInterceptKeyBeforeSoftKeyboard false
                    }
                    val swallow = swallowOkRelease
                    if (n.action == KeyEvent.ACTION_UP) swallowOkRelease = false
                    swallow
                }
                .onPreviewKeyEvent { e ->
                    val n = e.nativeKeyEvent
                    when (n.keyCode) {
                        KeyEvent.KEYCODE_DPAD_CENTER -> {
                            if (n.action == KeyEvent.ACTION_DOWN && n.repeatCount == 0) swallowOkRelease = true
                            if (!editing && n.action == KeyEvent.ACTION_DOWN) {
                                editing = true
                                true
                            } else false
                        }
                        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                            if (n.action == KeyEvent.ACTION_DOWN) onSubmit()
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_DOWN -> {
                            if (n.action == KeyEvent.ACTION_DOWN) onMoveDown()
                            true
                        }
                        else -> false
                    }
                }
                .clip(shape)
                .background(Color.White.copy(alpha = if (focused) .10f else .06f))
                .border(
                    if (focused) sc.d(3) * theme.border else sc.d(1.5f),
                    if (focused) theme.focusBorder else Color.White.copy(alpha = .14f),
                    shape
                ),
            decorationBox = { inner ->
                Row(
                    Modifier.fillMaxSize().padding(horizontal = sc.d(28)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(sc.d(18))
                ) {
                    Icon(IrisIcons.Search, null, Modifier.size(sc.d(32)), tint = IrisColors.t2)
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(stringResource(R.string.iris_search_placeholder), color = IrisColors.t3,
                                fontFamily = IrisFont, fontSize = sc.s(28), maxLines = 1)
                        }
                        inner()
                    }
                }
            }
        )
        if (query.isNotEmpty()) {
            IrisRoundButton(sc, IrisIcons.Close) {
                runCatching { focusRequester.requestFocus() }
                onQueryChanged("")
            }
        }
    }
}

@Composable
private fun RecentSearches(
    sc: IrisScale,
    recent: List<String>,
    firstFocus: FocusRequester,
    onPick: (String) -> Unit,
    onClear: () -> Unit
) {
    Column(Modifier.padding(top = sc.d(34))) {
        if (recent.isEmpty()) {
            Text(stringResource(R.string.iris_search_hint), color = IrisColors.t2, fontFamily = IrisFont,
                fontSize = sc.s(24), lineHeight = sc.s(34))
            return@Column
        }
        Text(stringResource(R.string.iris_search_rail_history), color = IrisColors.t1, fontFamily = IrisFont,
            fontSize = sc.s(28), fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = sc.d(16)))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(sc.d(12)), contentPadding = PaddingValues(vertical = sc.d(8))) {
            items(recent, key = { it }) { q ->
                IrisFilterChip(
                    sc = sc, label = q, count = null, selected = false, icon = IrisIcons.History,
                    onClick = { onPick(q) },
                    modifier = if (q == recent.first()) Modifier.focusRequester(firstFocus) else Modifier
                )
            }
            item(key = "__clear__") {
                IrisFilterChip(sc = sc, label = stringResource(R.string.iris_search_clear_history), count = null,
                    selected = false, icon = IrisIcons.Close, onClick = onClear)
            }
        }
    }
}

/** Ligne de la colonne de gauche : 300 x 66, rayon 16 ; la ligne active porte un filet dore. */
@Composable
private fun IrisRailItem(sc: IrisScale, icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(16))
    Row(
        Modifier
            .onFocusChanged { focused = it.isFocused }
            .irisFocusable(onClick)
            .graphicsLayer { val k = 1f + 0.02f * p; scaleX = k; scaleY = k }
            .fillMaxWidth().height(sc.d(66))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(16), sc.d(18))
            .clip(shape)
            .background(Color.White.copy(alpha = if (focused) .10f else if (selected) .05f else 0f))
            .border(
                when {
                    focused -> sc.d(3) * theme.border
                    selected -> sc.d(1.5f)
                    else -> sc.d(0)
                },
                when {
                    focused -> theme.focusBorder
                    selected -> theme.accent
                    else -> Color.Transparent
                },
                shape
            )
            .padding(horizontal = sc.d(20)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(sc.d(18))
    ) {
        Icon(icon, null, Modifier.size(sc.d(30)), tint = if (selected || focused) theme.accent else IrisColors.t1)
        Text(label, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(22),
            fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun IrisRoundButton(sc: IrisScale, icon: ImageVector, onClick: () -> Unit) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    Box(
        Modifier
            .onFocusChanged { focused = it.isFocused }
            .irisFocusable(onClick)
            .graphicsLayer { val k = 1f + 0.04f * p; scaleX = k; scaleY = k }
            .size(sc.d(64))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(32), sc.d(16))
            .clip(RoundedCornerShape(sc.d(32)))
            .background(Color.White.copy(alpha = if (focused) .14f else .07f))
            .border(if (focused) sc.d(3) * theme.border else sc.d(1), if (focused) theme.focusBorder else Color.White.copy(alpha = .14f), RoundedCornerShape(sc.d(32))),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, Modifier.size(sc.d(28)), tint = IrisColors.t1)
    }
}
