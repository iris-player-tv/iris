@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.nuvio.tv.ui.iris.tonight

import androidx.compose.animation.Crossfade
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.nuvio.tv.ui.components.AutoScrollingText
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.ScoutPick
import com.nuvio.tv.ui.iris.IrisButton
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.IrisText
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.irisFocusProgress
import com.nuvio.tv.ui.iris.irisFocusable
import com.nuvio.tv.ui.iris.irisHalo
import com.nuvio.tv.ui.iris.s
import com.nuvio.tv.ui.screens.scout.ask.AskAccessViewModel
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

private val TonightNoAutoScroll = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}

private val clock: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

internal fun irisEndsAt(minutes: Int?): String? =
    minutes?.takeIf { it > 0 }?.let { runCatching { LocalTime.now().plusMinutes(it.toLong()).format(clock) }.getOrNull() }

/**
 * LA PAGE « CE SOIR » -- maquette 16. Une seule page pour les neuf envies : les puces changent
 * la selection sans ouvrir d'ecran. En haut, la proposition (logo, infos, raison, heure de
 * fin, synopsis, Regarder / Fiche / Autre chose) ; en bas, la selection de l'envie, deja vus
 * ecartes. Pas de « Plus comme ça » ici : la fiche a deja sa rangee Similaires.
 */
@Composable
fun IrisTonightScreen(
    onOpen: (itemId: String, itemType: String, play: Boolean) -> Unit,
    onAskScout: () -> Unit,
    viewModel: IrisTonightViewModel = hiltViewModel(),
    ask: AskAccessViewModel = hiltViewModel()
) {
    val envie by viewModel.envie.collectAsStateWithLifecycle()
    val picks by viewModel.picks.collectAsStateWithLifecycle()
    val details by viewModel.details.collectAsStateWithLifecycle()
    val logos by viewModel.logos.collectAsStateWithLifecycle()
    val hasKey by ask.hasKey.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selectedKey by rememberSaveable(envie) { mutableStateOf<String?>(null) }
    val list = picks.orEmpty()
    val selected = list.firstOrNull { it.key == selectedKey } ?: list.firstOrNull()
    LaunchedEffect(selected?.key) {
        selected?.let {
            viewModel.detail(it)
            viewModel.logo(it)
        }
    }
    val playFocus = remember { FocusRequester() }
    val chipFocus = remember { FocusRequester() }
    val ready = picks != null
    LaunchedEffect(ready, envie) {
        repeat(3) { withFrameNanos { } }
        runCatching { if (list.isNotEmpty() && selectedKey == null) playFocus.requestFocus() else chipFocus.requestFocus() }
    }

    IrisText {
    CompositionLocalProvider(LocalBringIntoViewSpec provides TonightNoAutoScroll) {
    BoxWithConstraints(Modifier.fillMaxSize().background(IrisColors.bg)) {
        val sc = com.nuvio.tv.ui.iris.rememberIrisScale(maxWidth.value, maxHeight.value)
        val theme = LocalIrisTheme.current
        val scope = rememberCoroutineScope()
        val rowState = rememberLazyListState()

        Crossfade(selected?.backdrop, animationSpec = tween(400), label = "tonightBackdrop") { url ->
            Box(Modifier.fillMaxSize()) {
                if (url != null) {
                    AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize())
                }
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                    0f to Color.Black.copy(alpha = .97f), .22f to Color.Black.copy(alpha = .88f),
                    .42f to Color.Black.copy(alpha = .55f), .65f to Color.Black.copy(alpha = .12f), 1f to Color.Transparent
                )))
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = .75f), .14f to Color.Transparent,
                    .58f to Color.Transparent, .70f to Color.Black.copy(alpha = .6f), 1f to Color.Black
                )))
            }
        }

        // --- En-tete et puces ---------------------------------------------------------------
        Text(
            stringResource(R.string.iris_tonight_row).uppercase(),
            color = theme.accent, fontFamily = IrisFont, fontSize = sc.s(21), fontWeight = FontWeight.SemiBold,
            letterSpacing = sc.s(5), maxLines = 1, modifier = Modifier.offset(x = sc.d(68), y = sc.d(42))
        )
        LazyRow(
            modifier = Modifier.offset(y = sc.d(84)).fillMaxWidth().height(sc.d(70)),
            contentPadding = PaddingValues(start = sc.d(68), end = sc.d(68), top = sc.d(8), bottom = sc.d(8)),
            horizontalArrangement = Arrangement.spacedBy(sc.d(10))
        ) {
            itemsIndexed(IrisEnvie.entries.toList(), key = { _, e -> e.code }) { _, e ->
                TonightChip(
                    sc = sc,
                    label = stringResource(e.label),
                    icon = e.icon,
                    selected = e == envie,
                    modifier = if (e == envie) Modifier.focusRequester(chipFocus) else Modifier,
                    onClick = { viewModel.choose(e) }
                )
            }
            if (hasKey) {
                item(key = "__ask__") {
                    TonightChip(sc, stringResource(R.string.iris_tonight_ask_scout), IrisIcons.Sparkles, false, Modifier, onAskScout)
                }
            }
        }

        // --- La proposition -----------------------------------------------------------------
        when {
            picks == null -> Text(
                stringResource(R.string.iris_tonight_loading), color = IrisColors.t2, fontFamily = IrisFont,
                fontSize = sc.s(24), modifier = Modifier.offset(x = sc.d(112), y = sc.d(320))
            )
            selected == null -> Text(
                stringResource(R.string.iris_tonight_empty), color = IrisColors.t2, fontFamily = IrisFont,
                fontSize = sc.s(24), modifier = Modifier.offset(x = sc.d(112), y = sc.d(320))
            )
            else -> {
                val detail = details[selected.key]
                Column(Modifier.offset(x = sc.d(112), y = sc.d(196)).width(sc.d(900))) {
                    Box(Modifier.height(sc.d(150)), contentAlignment = Alignment.BottomStart) {
                        val logo = logos[selected.key]?.takeIf { it.isNotBlank() }
                        var logoFailed by remember(logo) { mutableStateOf(false) }
                        if (logo != null && !logoFailed) {
                            AsyncImage(model = logo, contentDescription = selected.name, contentScale = ContentScale.Fit,
                                alignment = Alignment.BottomStart, onError = { logoFailed = true },
                                modifier = Modifier.size(sc.d(540), sc.d(140)))
                        } else {
                            Text(selected.name, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(64),
                                lineHeight = sc.s(72), fontWeight = FontWeight.Bold, letterSpacing = sc.s(-1.5f),
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    val meta = irisPickMeta(context, selected, detail)
                    if (meta.isNotEmpty()) {
                        Text(meta.joinToString("  •  "), color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(25),
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = sc.d(20)))
                    }
                    IrisReasonLine(
                        sc,
                        irisTonightReason(context, selected, detail).orEmpty(),
                        irisEndsAt(detail?.minutes),
                        Modifier.padding(top = sc.d(18))
                    )
                    if (!selected.overview.isNullOrBlank()) {
                        AutoScrollingText(
                            text = selected.overview,
                            style = TextStyle(fontFamily = IrisFont, fontSize = sc.s(23), lineHeight = sc.s(33)),
                            color = IrisColors.t1.copy(alpha = .9f),
                            maxLines = 3,
                            autoScrollEnabled = true,
                            modifier = Modifier.padding(top = sc.d(20)).width(sc.d(800))
                        )
                    }
                }
                Row(
                    Modifier.offset(x = sc.d(112), y = sc.d(611)),
                    horizontalArrangement = Arrangement.spacedBy(sc.d(20))
                ) {
                    val type = if (selected.tv) "series" else "movie"
                    IrisButton(sc, stringResource(R.string.iris_tonight_watch), IrisIcons.Play, true,
                        onClick = { onOpen("tmdb:${selected.tmdbId}", type, true) },
                        modifier = Modifier.focusRequester(playFocus))
                    IrisButton(sc, stringResource(R.string.iris_tonight_sheet), IrisIcons.Info, false,
                        onClick = { onOpen("tmdb:${selected.tmdbId}", type, false) })
                    if (list.size > 1) {
                        IrisButton(sc, stringResource(R.string.iris_tonight_other), IrisIcons.RotateCw, false,
                            onClick = {
                                val at = list.indexOfFirst { it.key == selected.key }
                                val next = list[(at + 1) % list.size]
                                selectedKey = next.key
                                scope.launch { rowState.animateScrollToItem(list.indexOf(next)) }
                            })
                    }
                }
            }
        }

        // --- La selection -------------------------------------------------------------------
        if (list.isNotEmpty()) {
            Row(
                Modifier.offset(x = sc.d(68), y = sc.d(700)),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(sc.d(14))
            ) {
                Text(stringResource(envie.label), color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(30),
                    fontWeight = FontWeight.Medium, maxLines = 1)
                Text(stringResource(envie.hint) + " · " + stringResource(R.string.iris_tonight_seen_removed),
                    color = IrisColors.t3, fontFamily = IrisFont, fontSize = sc.s(20), maxLines = 1,
                    modifier = Modifier.padding(bottom = sc.d(3)))
            }
            LazyRow(
                state = rowState,
                modifier = Modifier.offset(y = sc.d(745)).fillMaxWidth().height(sc.d(310)),
                contentPadding = PaddingValues(start = sc.d(68), end = sc.d(68)),
                horizontalArrangement = Arrangement.spacedBy(sc.d(16))
            ) {
                itemsIndexed(list, key = { _, p -> p.key }) { index, pick ->
                    LaunchedEffect(pick.key) { viewModel.detail(pick) }
                    TonightPoster(
                        sc = sc,
                        pick = pick,
                        minutes = details[pick.key]?.minutes?.takeIf { !pick.tv },
                        onFocused = {
                            selectedKey = pick.key
                            scope.launch { rowState.animateScrollToItem((index - 1).coerceAtLeast(0)) }
                        },
                        onClick = { onOpen("tmdb:${pick.tmdbId}", if (pick.tv) "series" else "movie", false) }
                    )
                }
            }
        }
    }
    }
    }
}

/** La pastille de raison (etincelle + texte en accent), puis l'heure de fin estimee. */
@Composable
internal fun IrisReasonLine(sc: IrisScale, reason: String, endsAt: String?, modifier: Modifier = Modifier) {
    if (reason.isBlank() && endsAt == null) return
    val theme = LocalIrisTheme.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sc.d(16))) {
        if (reason.isNotBlank()) {
            val shape = RoundedCornerShape(sc.d(10))
            Row(
                Modifier.height(sc.d(48)).clip(shape).background(theme.accent.copy(alpha = .08f))
                    .border(sc.d(1.5f), theme.accent.copy(alpha = .45f), shape).padding(horizontal = sc.d(16)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(sc.d(12))
            ) {
                Icon(IrisIcons.Sparkles, null, Modifier.size(sc.d(22)), tint = theme.accent)
                Text(reason, color = theme.accent, fontFamily = IrisFont, fontSize = sc.s(22), fontWeight = FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (endsAt != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sc.d(8))) {
                Icon(IrisIcons.Clock, null, Modifier.size(sc.d(22)), tint = IrisColors.t2)
                Text(stringResource(R.string.iris_ends_at, endsAt), color = IrisColors.t2, fontFamily = IrisFont,
                    fontSize = sc.s(22), maxLines = 1)
            }
        }
    }
}

@Composable
private fun TonightChip(
    sc: IrisScale,
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(25))
    Row(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .irisFocusable(onClick)
            .graphicsLayer { val k = 1f + 0.03f * p; scaleX = k; scaleY = k }
            .height(sc.d(50))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(25), sc.d(16))
            .clip(shape)
            .background(
                if (selected) Brush.verticalGradient(listOf(theme.accentLight, theme.accent, theme.accentDark))
                else Brush.verticalGradient(listOf(Color(0xD90C0A08), Color(0xD90C0A08)))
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
            .padding(horizontal = sc.d(18)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(sc.d(9))
    ) {
        val ink = if (selected) IrisColors.onAccent else IrisColors.t1
        Icon(icon, null, Modifier.size(sc.d(22)), tint = ink)
        Text(label, color = ink, fontFamily = IrisFont, fontSize = sc.s(20),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1, softWrap = false)
    }
}

/** Affiche 208 x 298, « 2017 · 2 h 44 » incruste en bas (l'affiche porte deja le titre). */
@Composable
private fun TonightPoster(sc: IrisScale, pick: ScoutPick, minutes: Int?, onFocused: () -> Unit, onClick: () -> Unit) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(14))
    Box(
        Modifier
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .irisFocusable(onClick)
            .graphicsLayer { val k = 1f + 0.04f * p; scaleX = k; scaleY = k }
            .size(sc.d(208), sc.d(298))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(14), sc.d(24))
            .clip(shape)
            .background(IrisColors.card)
            .border(if (focused) sc.d(3) * theme.border else sc.d(1), if (focused) theme.focusBorder else IrisColors.cardBorder, shape)
    ) {
        val image = pick.poster ?: pick.backdrop
        if (image != null) {
            AsyncImage(model = image, contentDescription = pick.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(pick.name, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(20), maxLines = 3,
                modifier = Modifier.align(Alignment.Center).padding(sc.d(14)))
        }
        val line = listOfNotNull(pick.released?.take(4)?.takeIf { it.length == 4 }, minutes?.let(::irisMinutes)).joinToString(" · ")
        if (line.isNotBlank()) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                .62f to Color.Transparent, 1f to Color.Black.copy(alpha = .88f)
            )))
            Text(line, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(18), maxLines = 1,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = sc.d(14), bottom = sc.d(12)))
        }
    }
}

/**
 * Une tuile d'envie (maquette 15) : 240 x 190, l'icone dans un carre en haut a gauche, le nom
 * et une ligne en bas. « Toutes mes envies » porte les icones des autres en grille.
 */
@Composable
fun IrisEnvieTile(
    sc: IrisScale,
    title: String,
    subtitle: String?,
    image: String?,
    icon: ImageVector?,
    icons: List<ImageVector>,
    modifier: Modifier = Modifier,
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
            .size(sc.d(240), sc.d(190))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(14), sc.d(24))
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF1E1C1A), Color(0xFF0E0D0C))))
            .border(if (focused) sc.d(3) * theme.border else sc.d(1), if (focused) theme.focusBorder else IrisColors.cardBorder, shape)
    ) {
        if (!image.isNullOrBlank()) {
            AsyncImage(model = image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            0f to Color.Black.copy(alpha = .15f), .45f to Color.Black.copy(alpha = .30f), 1f to Color.Black.copy(alpha = .92f)
        )))
        if (icon != null) {
            Box(
                Modifier.padding(sc.d(18)).size(sc.d(44)).clip(RoundedCornerShape(sc.d(10)))
                    .background(Color.Black.copy(alpha = .55f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, Modifier.size(sc.d(26)), tint = if (focused) theme.accent else IrisColors.t1)
            }
        } else if (icons.isNotEmpty()) {
            Column(Modifier.padding(sc.d(16)), verticalArrangement = Arrangement.spacedBy(sc.d(8))) {
                icons.take(6).chunked(3).forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(sc.d(8))) {
                        line.forEach { mini ->
                            Box(
                                Modifier.size(sc.d(40)).clip(RoundedCornerShape(sc.d(9))).background(Color.White.copy(alpha = .08f)),
                                contentAlignment = Alignment.Center
                            ) { Icon(mini, null, Modifier.size(sc.d(22)), tint = IrisColors.t2) }
                        }
                    }
                }
            }
        }
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = sc.d(18)).padding(bottom = sc.d(14))) {
            Text(title, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(25), lineHeight = sc.s(30),
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(17), lineHeight = sc.s(21),
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
