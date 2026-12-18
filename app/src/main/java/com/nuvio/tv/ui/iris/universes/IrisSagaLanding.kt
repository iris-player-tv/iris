package com.nuvio.tv.ui.iris.universes

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.core.iris.IrisFilmState
import com.nuvio.tv.core.iris.IrisSagaProgress
import com.nuvio.tv.core.iris.IrisSagaProgressCalc
import com.nuvio.tv.ui.iris.IrisButton
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.irisFocusProgress
import com.nuvio.tv.ui.iris.irisFocusable
import com.nuvio.tv.ui.iris.irisHalo
import com.nuvio.tv.ui.iris.s
import kotlinx.coroutines.launch

/**
 * LA SAGA EN COURS -- maquette 18 (et 04 pour le dessin des cartes).
 *
 * Mesures, dans le referentiel 1920 x 1080 : titre a y = 122, ligne d'infos a 222, boutons a
 * 275, « Ordre de visionnage » a 420, cartes de films 440 x 400 a y = 478 (la rangee s'arrete
 * a x = 1488), panneau « Chapitre en cours » a x = 1512, y = 300, 340 de large.
 *
 * Le fond n'est pas ici : c'est l'ecran qui le dessine (il change quand on descend dans
 * « Toutes mes sagas »).
 */
internal const val LANDING_HEIGHT = 950

@Composable
internal fun IrisSagaLanding(
    sc: IrisScale,
    saga: IrisSaga,
    info: IrisSagaInfo?,
    progress: IrisSagaProgress?,
    /** Le titre de la saga dans sa typo (fanart.tv / TMDB) ; null ou vide : le titre en texte. */
    logo: String?,
    extras: Map<Int, IrisFilmExtra>,
    siblings: List<Pair<IrisSaga, IrisSagaInfo?>>,
    primaryFocus: FocusRequester,
    onPlayFilm: (IrisSagaFilm) -> Unit,
    onOpenFilm: (IrisSagaFilm) -> Unit,
    onOpenSaga: (IrisSaga) -> Unit,
    onDown: (() -> Unit)?,
    modifier: Modifier = Modifier,
    /** null : la saga n'a qu'un ordre. true : l'ordre de l'histoire est affiche. */
    chrono: Boolean? = null,
    onToggleChrono: () -> Unit = {},
    /** Retirer la saga du haut de l'Univers ; null sur la page d'une saga. */
    onHide: ((IrisSagaHide) -> Unit)? = null
) {
    val today = remember { irisToday() }
    val films = info?.films.orEmpty()
    val known = progress?.known == true
    // Le film que l'on lance : celui qu'on a commence, sinon le premier pas vu. Saga finie
    // (ou progression inconnue) : le premier.
    val target = films.firstOrNull { it.tmdbId == progress?.next } ?: films.firstOrNull()
    var focusedId by rememberSaveable(saga.key) { mutableStateOf<Int?>(null) }
    val panelFilm = films.firstOrNull { it.tmdbId == focusedId } ?: target

    val scope = rememberCoroutineScope()
    val rowState = rememberLazyListState()
    val requesters = remember(saga.key) { HashMap<Int, FocusRequester>() }
    val latestFilms by rememberUpdatedState(films)
    val focusFilm: (Int) -> Unit = { index ->
        scope.launch {
            val list = latestFilms
            if (list.isEmpty()) return@launch
            val i = index.coerceIn(0, list.size - 1)
            if (requesters[i] == null) {
                rowState.scrollToItem((i - 2).coerceAtLeast(0))
                repeat(2) { withFrameNanos { } }
            }
            runCatching { requesters[i]?.requestFocus() }
        }
    }
    val orderFocus = remember { FocusRequester() }
    val hideFocus = remember { FocusRequester() }
    val laterFocus = remember { FocusRequester() }
    // « Retirer » ouvre ses deux choix a la place des boutons ; Retour ou « Annuler » les referme.
    var hiding by remember(saga.key) { mutableStateOf(false) }
    LaunchedEffect(hiding) {
        if (!hiding) return@LaunchedEffect
        withFrameNanos { }
        runCatching { laterFocus.requestFocus() }
    }
    val closeHiding: () -> Unit = {
        hiding = false
        scope.launch { withFrameNanos { }; runCatching { hideFocus.requestFocus() } }
    }
    BackHandler(enabled = hiding) { closeHiding() }
    val hide: (IrisSagaHide) -> Unit = { mode ->
        hiding = false
        onHide?.invoke(mode)
        // La saga suivante prend la place : le focus reste sur son bouton principal.
        scope.launch { repeat(2) { withFrameNanos { } }; runCatching { primaryFocus.requestFocus() } }
    }
    // Vers le bas depuis les boutons : la bascule d'ordre si elle existe, sinon les films.
    val buttonsDown = Modifier.onPreviewKeyEvent { e ->
        if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionDown && films.isNotEmpty()) {
            if (chrono != null) runCatching { orderFocus.requestFocus() }
            else focusFilm(films.indexOfFirst { it.tmdbId == panelFilm?.tmdbId }.coerceAtLeast(0))
            true
        } else false
    }

    Box(modifier.fillMaxWidth().height(sc.d(LANDING_HEIGHT))) {
        // --- Titre, infos, boutons ---------------------------------------------------------
        Column(Modifier.offset(x = sc.d(68), y = sc.d(118)).width(sc.d(1400))) {
            val name = irisSagaName(saga.title ?: info?.name ?: "")
            var logoFailed by remember(logo) { mutableStateOf(false) }
            if (!logo.isNullOrEmpty() && !logoFailed) {
                AsyncImage(
                    model = logo, contentDescription = name, contentScale = ContentScale.Fit,
                    alignment = Alignment.BottomStart, onError = { logoFailed = true },
                    modifier = Modifier.size(sc.d(620), sc.d(150))
                )
            } else {
                Text(
                    name,
                    color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(78), lineHeight = sc.s(90),
                    fontWeight = FontWeight.Bold, letterSpacing = sc.s(-1), maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (info != null) {
                SagaMetaLine(sc, info, extras, today, Modifier.padding(top = sc.d(12)))
            }
            Row(Modifier.padding(top = sc.d(26)), horizontalArrangement = Arrangement.spacedBy(sc.d(20))) {
                if (hiding) {
                    IrisButton(
                        sc, stringResource(R.string.iris_saga_hide_later), IrisIcons.Clock, primary = false,
                        onClick = { hide(IrisSagaHide.LATER) },
                        modifier = Modifier.focusRequester(laterFocus).then(buttonsDown)
                    )
                    IrisButton(
                        sc, stringResource(R.string.iris_saga_hide_never), IrisIcons.Close, primary = false,
                        onClick = { hide(IrisSagaHide.NEVER) },
                        modifier = buttonsDown
                    )
                    IrisButton(
                        sc, stringResource(R.string.iris_saga_hide_cancel), IrisIcons.Undo, primary = false,
                        onClick = closeHiding,
                        modifier = buttonsDown
                    )
                } else {
                val label = when {
                    target == null -> stringResource(R.string.iris_saga_begin)
                    progress == null || !progress.started -> stringResource(R.string.iris_saga_begin)
                    progress.finished -> stringResource(R.string.iris_saga_rewatch)
                    progress.states[target.tmdbId] == IrisFilmState.IN_PROGRESS ->
                        stringResource(R.string.iris_saga_resume, target.title)
                    else -> stringResource(R.string.iris_saga_continue, target.title)
                }
                IrisButton(
                    sc, label, IrisIcons.Play, primary = true,
                    onClick = { target?.let(onPlayFilm) },
                    modifier = Modifier.focusRequester(primaryFocus).then(buttonsDown)
                )
                if (target != null) {
                    IrisButton(
                        sc, stringResource(R.string.iris_saga_film_sheet), IrisIcons.Info, primary = false,
                        onClick = { onOpenFilm(target) },
                        modifier = buttonsDown
                    )
                }
                if (onHide != null) {
                    IrisButton(
                        sc, stringResource(R.string.iris_saga_hide), IrisIcons.Close, primary = false,
                        onClick = { hiding = true },
                        modifier = Modifier.focusRequester(hideFocus).then(buttonsDown)
                    )
                }
                }
            }
        }

        // --- Ordre de visionnage ----------------------------------------------------------
        Row(
            Modifier.offset(x = sc.d(68), y = sc.d(418)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(sc.d(18))
        ) {
            Text(stringResource(R.string.iris_saga_watch_order), color = IrisColors.t1, fontFamily = IrisFont,
                fontSize = sc.s(30), fontWeight = FontWeight.Medium, maxLines = 1)
            val theme = LocalIrisTheme.current
            val orderLabel = stringResource(
                when {
                    chrono == true -> R.string.iris_saga_order_chrono
                    saga.list -> R.string.iris_saga_order_list
                    else -> R.string.iris_saga_order_release
                }
            )
            if (chrono == null) {
                Box(
                    Modifier.height(sc.d(44)).clip(RoundedCornerShape(sc.d(22)))
                        .background(Brush.verticalGradient(listOf(theme.accentLight, theme.accent, theme.accentDark)))
                        .padding(horizontal = sc.d(16)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(orderLabel, color = IrisColors.onAccent, fontFamily = IrisFont, fontSize = sc.s(19),
                        fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            } else {
                // La meme pastille, mais on peut s'y poser : OK bascule entre la sortie et l'histoire.
                var focused by remember { mutableStateOf(false) }
                val p by irisFocusProgress(focused)
                val shape = RoundedCornerShape(sc.d(22))
                Row(
                    Modifier
                        .focusRequester(orderFocus)
                        .onFocusChanged { focused = it.isFocused }
                        .onPreviewKeyEvent { e ->
                            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (e.key) {
                                Key.DirectionUp -> { runCatching { (if (hiding) laterFocus else primaryFocus).requestFocus() }; true }
                                Key.DirectionDown -> {
                                    focusFilm(films.indexOfFirst { it.tmdbId == panelFilm?.tmdbId }.coerceAtLeast(0)); true
                                }
                                Key.DirectionLeft, Key.DirectionRight -> true
                                else -> false
                            }
                        }
                        .irisFocusable(onToggleChrono)
                        .graphicsLayer { val k = 1f + 0.04f * p; scaleX = k; scaleY = k }
                        .height(sc.d(44))
                        .irisHalo(theme.accent, { theme.halo * p }, sc.d(22), sc.d(18))
                        .clip(shape)
                        .background(Brush.verticalGradient(listOf(theme.accentLight, theme.accent, theme.accentDark)))
                        .border(sc.d(if (focused) 3f else 0f) * theme.border, theme.focusBorder, shape)
                        .padding(horizontal = sc.d(16)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(sc.d(8))
                ) {
                    Icon(IrisIcons.ArrowUpDown, null, Modifier.size(sc.d(20)), tint = IrisColors.onAccent)
                    Text(orderLabel, color = IrisColors.onAccent, fontFamily = IrisFont, fontSize = sc.s(19),
                        fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }

        // --- Les films ----------------------------------------------------------------------
        LazyRow(
            state = rowState,
            modifier = Modifier.offset(y = sc.d(478)).width(sc.d(sagaPanelX(sc) - 24)).height(sc.d(400))
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.DirectionUp -> {
                            runCatching { (if (chrono != null) orderFocus else if (hiding) laterFocus else primaryFocus).requestFocus() }
                            true
                        }
                        Key.DirectionDown -> if (onDown != null) { onDown(); true } else true
                        else -> false
                    }
                },
            contentPadding = PaddingValues(start = sc.d(72), end = sc.d(40)),
            horizontalArrangement = Arrangement.spacedBy(sc.d(16))
        ) {
            itemsIndexed(films, key = { _, f -> f.tmdbId }) { index, film ->
                val requester = remember { FocusRequester() }
                DisposableEffect(index) {
                    requesters[index] = requester
                    onDispose { if (requesters[index] === requester) requesters.remove(index) }
                }
                SagaFilmCard(
                    sc = sc,
                    index = index,
                    film = film,
                    extra = extras[film.tmdbId],
                    state = if (film.isReleased(today)) progress?.states?.get(film.tmdbId) else IrisFilmState.ANNOUNCED,
                    fraction = progress?.inProgress?.get(film.tmdbId)?.fraction,
                    leftMinutes = progress?.inProgress?.get(film.tmdbId)?.remainingMinutes,
                    known = known,
                    modifier = Modifier.focusRequester(requester),
                    onFocused = {
                        focusedId = film.tmdbId
                        scope.launch { rowState.animateScrollToItem((index - 2).coerceAtLeast(0)) }
                    },
                    onClick = { onOpenFilm(film) }
                )
            }
        }

        // --- Le panneau ---------------------------------------------------------------------
        if (info != null && panelFilm != null) {
            ChapterPanel(
                sc = sc,
                info = info,
                film = panelFilm,
                filmIndex = films.indexOf(panelFilm),
                progress = progress,
                extras = extras,
                siblings = siblings,
                onOpenSaga = onOpenSaga,
                onDown = onDown,
                modifier = Modifier.offset(x = sc.d(sagaPanelX(sc)), y = sc.d(300)).width(sc.d(SAGA_PANEL_WIDTH))
            )
        }
    }
}

/**
 * Le panneau du chapitre est cale sur le BORD DROIT (marge 68), pas a 1512 depuis la gauche :
 * avec une echelle d'interface reduite, l'ecran fait plus de 1920 pixels de maquette et le
 * panneau restait au milieu, laissant un vide a droite (vu sur la tele le 18/12). La rangee des
 * films s'arrete 24 avant lui et montre donc plus de films.
 */
private const val SAGA_PANEL_WIDTH = 340
private fun sagaPanelX(sc: IrisScale): Float = sc.w - 68f - SAGA_PANEL_WIDTH

/** « 5 films • 2003 – 2017 • la saga entière : 12 h 10 » (la duree en gras, si on l'a). */
@Composable
internal fun SagaMetaLine(sc: IrisScale, info: IrisSagaInfo, extras: Map<Int, IrisFilmExtra>, today: String, modifier: Modifier = Modifier) {
    val released = info.films.count { it.isReleased(today) }
    val years = info.films.filter { it.isReleased(today) }.mapNotNull { it.year }
    val total = IrisSagaProgressCalc.totalMinutes(info.refs(extras), today)
    val parts = buildList {
        add(pluralStringResource(R.plurals.iris_saga_films, released, released))
        val first = years.minOrNull()
        val last = years.maxOrNull()
        if (first != null) add(if (last == null || last == first) "$first" else "$first – $last")
    }
    val totalLabel = stringResource(R.string.iris_saga_whole)
    Text(
        buildAnnotatedString {
            append(parts.joinToString("  •  "))
            if (total != null && total > 0) {
                append("  •  $totalLabel ")
                withStyle(SpanStyle(color = IrisColors.t1, fontWeight = FontWeight.SemiBold)) { append(irisDuration(total)) }
            }
        },
        color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(25), maxLines = 1, modifier = modifier
    )
}

/** « 2 h 48 », « 1 h 07 », « 45 min ». */
internal fun irisDuration(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return if (h == 0) "$m min" else "$h h %02d".format(m)
}

@Composable
private fun SagaFilmCard(
    sc: IrisScale,
    index: Int,
    film: IrisSagaFilm,
    extra: IrisFilmExtra?,
    state: IrisFilmState?,
    fraction: Float?,
    leftMinutes: Int?,
    known: Boolean,
    modifier: Modifier,
    onFocused: () -> Unit,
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
            .graphicsLayer { val k = 1f + 0.03f * p; scaleX = k; scaleY = k }
            .size(sc.d(440), sc.d(400))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(14), sc.d(24))
            .clip(shape)
            .background(IrisColors.card)
            .border(if (focused) sc.d(3) * theme.border else sc.d(1), if (focused) theme.focusBorder else IrisColors.cardBorder, shape)
    ) {
        val image = film.backdrop ?: film.poster
        if (image != null) {
            AsyncImage(model = image, contentDescription = film.title, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize())
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            0f to Color.Black.copy(alpha = .25f), .28f to Color.Transparent,
            .52f to Color.Black.copy(alpha = .55f), 1f to Color.Black.copy(alpha = .96f)
        )))
        // Le numero dans l'ordre de visionnage.
        Box(
            Modifier.padding(sc.d(20)).size(sc.d(38)).clip(RoundedCornerShape(sc.d(9)))
                .background(Color.Black.copy(alpha = .72f)),
            contentAlignment = Alignment.Center
        ) {
            Text((index + 1).toString(), color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(19),
                fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = sc.d(24)).padding(bottom = sc.d(22))) {
            var logoFailed by remember(extra?.logo) { mutableStateOf(false) }
            if (extra?.logo != null && !logoFailed) {
                AsyncImage(
                    model = extra.logo, contentDescription = film.title, contentScale = ContentScale.Fit,
                    alignment = Alignment.BottomStart, onError = { logoFailed = true },
                    modifier = Modifier.size(sc.d(330), sc.d(104))
                )
            } else {
                Text(film.title, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(28), lineHeight = sc.s(34),
                    fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            val line = listOfNotNull(
                film.year?.toString() ?: stringResource(R.string.iris_saga_announced),
                extra?.runtime?.let(::irisDuration)
            ).joinToString("  •  ")
            Text(line, color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(22), maxLines = 1,
                modifier = Modifier.padding(top = sc.d(10)))
            Box(Modifier.padding(top = sc.d(14)).height(sc.d(48)), contentAlignment = Alignment.CenterStart) {
                when (state) {
                    IrisFilmState.SEEN -> StatePill(sc, IrisIcons.Check, stringResource(R.string.iris_saga_seen), IrisColors.success)
                    IrisFilmState.IN_PROGRESS -> Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sc.d(12))) {
                            Box(Modifier.weight(1f).height(sc.d(5)).clip(RoundedCornerShape(sc.d(3)))
                                .background(Color.White.copy(alpha = .2f))) {
                                Box(Modifier.fillMaxWidth((fraction ?: 0f).coerceIn(0f, 1f)).fillMaxHeight()
                                    .background(Brush.horizontalGradient(listOf(theme.accentDark, theme.accentLight))))
                            }
                            if (leftMinutes != null) Text(stringResource(R.string.iris_saga_left, irisDuration(leftMinutes)),
                                color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(18), maxLines = 1)
                        }
                    }
                    IrisFilmState.TO_SEE -> if (known) StatePill(sc, IrisIcons.Circle, stringResource(R.string.iris_saga_to_see), IrisColors.t2)
                    IrisFilmState.ANNOUNCED -> StatePill(sc, IrisIcons.Calendar, stringResource(R.string.iris_saga_announced), IrisColors.t2)
                    else -> Unit
                }
            }
            if (state == IrisFilmState.IN_PROGRESS) {
                Row(
                    Modifier.padding(top = sc.d(4)).height(sc.d(42)).clip(RoundedCornerShape(sc.d(12)))
                        .background(Brush.verticalGradient(listOf(theme.accentLight, theme.accent, theme.accentDark)))
                        .padding(horizontal = sc.d(18)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(sc.d(10))
                ) {
                    Icon(IrisIcons.Play, null, Modifier.size(sc.d(18)), tint = IrisColors.onAccent)
                    Text(stringResource(R.string.iris_saga_to_resume), color = IrisColors.onAccent, fontFamily = IrisFont,
                        fontSize = sc.s(19), fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun StatePill(sc: IrisScale, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, ink: Color) {
    val shape = RoundedCornerShape(sc.d(10))
    Row(
        Modifier.height(sc.d(40)).clip(shape).background(ink.copy(alpha = .12f))
            .border(sc.d(1.5f), ink.copy(alpha = .45f), shape).padding(horizontal = sc.d(14)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(sc.d(8))
    ) {
        Icon(icon, null, Modifier.size(sc.d(18)), tint = ink)
        Text(label, color = ink, fontFamily = IrisFont, fontSize = sc.s(19), fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** « Chapitre en cours » : le film qui a le focus, la progression, deux sagas voisines. */
@Composable
private fun ChapterPanel(
    sc: IrisScale,
    info: IrisSagaInfo,
    film: IrisSagaFilm,
    filmIndex: Int,
    progress: IrisSagaProgress?,
    extras: Map<Int, IrisFilmExtra>,
    siblings: List<Pair<IrisSaga, IrisSagaInfo?>>,
    onOpenSaga: (IrisSaga) -> Unit,
    onDown: (() -> Unit)?,
    modifier: Modifier
) {
    val theme = LocalIrisTheme.current
    val shape = RoundedCornerShape(sc.d(18))
    Column(
        modifier.clip(shape).background(IrisColors.panel.copy(alpha = .92f))
            .border(sc.d(1), IrisColors.border, shape)
            .padding(horizontal = sc.d(22), vertical = sc.d(22))
    ) {
        val state = progress?.states?.get(film.tmdbId)
        Text(
            if (state == IrisFilmState.IN_PROGRESS) stringResource(R.string.iris_saga_chapter_current)
            else stringResource(R.string.iris_saga_chapter_n, filmIndex + 1, info.films.size),
            color = theme.accent, fontFamily = IrisFont, fontSize = sc.s(19), fontWeight = FontWeight.SemiBold, maxLines = 1
        )
        Text(film.title, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(26), lineHeight = sc.s(31),
            fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = sc.d(4)))
        if (!film.overview.isNullOrBlank()) {
            Text(film.overview, color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(17), lineHeight = sc.s(25),
                maxLines = 6, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = sc.d(12)))
        }
        if (progress != null && progress.known && progress.released > 0) {
            PanelDivider(sc)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = IrisColors.t1, fontWeight = FontWeight.SemiBold)) {
                            append(stringResource(R.string.iris_saga_my_progress))
                        }
                        append("  ${progress.seen}/${progress.released}")
                    },
                    color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(20), maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Text("${(progress.fraction * 100).toInt()} %", color = IrisColors.t1, fontFamily = IrisFont,
                    fontSize = sc.s(20), fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            Box(Modifier.padding(top = sc.d(10)).fillMaxWidth().height(sc.d(5)).clip(RoundedCornerShape(sc.d(3)))
                .background(Color.White.copy(alpha = .16f))) {
                Box(Modifier.fillMaxWidth(progress.fraction.coerceIn(0f, 1f)).fillMaxHeight()
                    .background(Brush.horizontalGradient(listOf(theme.accentDark, theme.accentLight))))
            }
            val left = IrisSagaProgressCalc.remainingMinutes(info.refs(extras), progress)
            val leftLabel = when {
                progress.finished -> stringResource(R.string.iris_saga_finished)
                left != null -> stringResource(R.string.iris_saga_time_left, irisDuration(left))
                else -> null
            }
            if (leftLabel != null) {
                Row(Modifier.padding(top = sc.d(14)), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(sc.d(10))) {
                    Icon(if (progress.finished) IrisIcons.Check else IrisIcons.Clock, null, Modifier.size(sc.d(20)),
                        tint = if (progress.finished) IrisColors.success else IrisColors.t2)
                    Text(leftLabel, color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(17), lineHeight = sc.s(22), maxLines = 2)
                }
            }
        }
        if (siblings.isNotEmpty()) {
            PanelDivider(sc)
            Text(stringResource(R.string.iris_saga_same_spirit), color = IrisColors.t1, fontFamily = IrisFont,
                fontSize = sc.s(21), fontWeight = FontWeight.SemiBold, maxLines = 1)
            Spacer(Modifier.height(sc.d(8)))
            siblings.forEachIndexed { i, (other, otherInfo) ->
                SiblingEntry(sc, other, otherInfo, onClick = { onOpenSaga(other) },
                    onDown = if (i == siblings.lastIndex) onDown else null)
            }
        }
    }
}

@Composable
private fun PanelDivider(sc: IrisScale) {
    Box(Modifier.padding(vertical = sc.d(16)).fillMaxWidth().height(sc.d(1)).background(IrisColors.border))
}

@Composable
private fun SiblingEntry(sc: IrisScale, saga: IrisSaga, info: IrisSagaInfo?, onClick: () -> Unit, onDown: (() -> Unit)?) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(sc.d(12))
    Row(
        Modifier.fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { e ->
                if (onDown != null && e.type == KeyEventType.KeyDown && e.key == Key.DirectionDown) { onDown(); true } else false
            }
            .irisFocusable(onClick)
            .clip(shape)
            .background(if (focused) Color.White.copy(alpha = .10f) else Color.Transparent)
            .border(if (focused) sc.d(2) * theme.border else sc.d(0), if (focused) theme.focusBorder else Color.Transparent, shape)
            .padding(vertical = sc.d(6), horizontal = sc.d(6)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(sc.d(14))
    ) {
        Box(Modifier.size(sc.d(86), sc.d(50)).clip(RoundedCornerShape(sc.d(8))).background(IrisColors.card)) {
            val image = info?.backdrop?.replace("/w1280/", "/w300/")
            if (image != null) AsyncImage(model = image, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize())
        }
        Column(Modifier.weight(1f)) {
            Text(irisSagaName(saga.title ?: info?.name ?: ""), color = IrisColors.t1, fontFamily = IrisFont,
                fontSize = sc.s(19), lineHeight = sc.s(23), fontWeight = FontWeight.SemiBold, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
            if (info != null) {
                Text(stringResource(R.string.iris_universes_saga) + " • " +
                    pluralStringResource(R.plurals.iris_saga_films, info.films.size, info.films.size),
                    color = IrisColors.t3, fontFamily = IrisFont, fontSize = sc.s(16), maxLines = 1)
            }
        }
        Icon(IrisIcons.ChevronRight, null, Modifier.size(sc.d(20)), tint = IrisColors.t3)
    }
}
