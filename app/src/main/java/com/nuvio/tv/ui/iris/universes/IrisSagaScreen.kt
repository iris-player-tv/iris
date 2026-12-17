@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.nuvio.tv.ui.iris.universes

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisText

private val SagaNoAutoScroll = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}

/**
 * Une saga ouverte depuis la recherche, « Dans le même esprit » ou une carte de l'Univers :
 * le MEME dessin que la saga en cours (maquette 18), sans les rangees du dessous.
 */
@Composable
fun IrisSagaScreen(
    onOpenFilm: (itemId: String, play: Boolean) -> Unit,
    onOpenSaga: (sagaKey: String) -> Unit,
    viewModel: IrisUniversesViewModel = hiltViewModel()
) {
    val key = viewModel.sagaKey ?: return
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val infos by viewModel.infos.collectAsStateWithLifecycle()
    val extras by viewModel.extras.collectAsStateWithLifecycle()
    val imdb by viewModel.imdb.collectAsStateWithLifecycle()
    val watched by viewModel.watched.collectAsStateWithLifecycle()
    val started by viewModel.started.collectAsStateWithLifecycle()
    val chrono by viewModel.chrono.collectAsStateWithLifecycle()
    val logos by viewModel.logos.collectAsStateWithLifecycle()
    val today = remember { irisToday() }

    val sagas = remember(collections) { collections?.let(::extractSagas).orEmpty() }
    // Une saga absente des collections (lien direct) reste ouvrable : son identifiant suffit.
    val saga = sagas.firstOrNull { it.key == key } ?: remember(key) {
        val id = key.drop(1).toIntOrNull() ?: 0
        IrisSaga(key, id, key.startsWith("l"), null, "", "")
    }
    val info = infos[key]
    LaunchedEffect(key) { viewModel.request(saga) }
    LaunchedEffect(info != null) { info?.let(viewModel::requestExtras) }
    val progress = info?.let { sagaProgress(it, watched, started, imdb, extras, today) }
    val siblings = remember(sagas, saga, infos) {
        sagas.filter { it.shelfId == saga.shelfId && it.shelfId.isNotEmpty() && it.key != saga.key }
            .take(2).map { it to infos[it.key] }
    }
    siblings.forEach { (s, i) -> if (i == null) LaunchedEffect(s.key) { viewModel.request(s) } }

    val primaryFocus = remember { FocusRequester() }
    LaunchedEffect(info != null) {
        if (info == null) return@LaunchedEffect
        repeat(3) { withFrameNanos { } }
        runCatching { primaryFocus.requestFocus() }
    }

    IrisText {
    CompositionLocalProvider(LocalBringIntoViewSpec provides SagaNoAutoScroll) {
    BoxWithConstraints(Modifier.fillMaxSize().background(IrisColors.bg)) {
        val sc = com.nuvio.tv.ui.iris.rememberIrisScale(maxWidth.value, maxHeight.value)
        Crossfade(info?.backdrop, animationSpec = tween(450), label = "sagaBackdrop") { url ->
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
        IrisSagaLanding(
            sc = sc,
            saga = saga,
            info = info,
            progress = progress,
            logo = logos[saga.key]?.url,
            extras = extras,
            siblings = siblings,
            primaryFocus = primaryFocus,
            onPlayFilm = { onOpenFilm(it.itemId, true) },
            onOpenFilm = { onOpenFilm(it.itemId, false) },
            onOpenSaga = { onOpenSaga(it.key) },
            onDown = null,
            chrono = info?.takeIf(IrisChronology::available)?.let { irisChronoOn(saga.key, chrono) },
            onToggleChrono = { viewModel.setChrono(saga.key, !irisChronoOn(saga.key, chrono)) }
        )
    }
    }
    }
}
