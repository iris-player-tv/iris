package com.nuvio.tv.ui.iris.voice

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.ui.iris.IrisButton
import com.nuvio.tv.ui.iris.IrisCard
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.iris.IrisLogoGuard
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.irisFocusProgress
import com.nuvio.tv.ui.iris.irisFocusable
import com.nuvio.tv.ui.iris.irisHalo
import com.nuvio.tv.ui.iris.rememberIrisScale
import com.nuvio.tv.ui.iris.s
import kotlinx.coroutines.delay

/** Le panneau vocal (maquettes voix-1 a voix-4), en bas de l'ecran, par-dessus la page. */
@Composable
internal fun IrisVoicePanel(state: IrisVoiceState, viewModel: IrisVoiceViewModel, onRetry: () -> Unit, onClose: () -> Unit) {
    val first = remember { FocusRequester() }
    // Chaque etat prend le focus sur son action principale ; l'ecoute, sur le panneau lui-meme.
    LaunchedEffect(state::class, (state as? IrisVoiceState.Found)?.target, (state as? IrisVoiceState.Several)?.titles) {
        repeat(2) { withFrameNanos { } }
        runCatching { first.requestFocus() }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sc = rememberIrisScale(maxWidth.value, maxHeight.value)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            0f to Color.Black.copy(alpha = .55f), .4f to Color.Black.copy(alpha = .6f), .72f to Color.Black.copy(alpha = .95f), 1f to Color.Black
        )))
        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = sc.d(72)).width(sc.d(1400))
                .clip(RoundedCornerShape(sc.d(28))).background(IrisColors.panel)
                .border(sc.d(2), IrisColors.border, RoundedCornerShape(sc.d(28)))
                .padding(horizontal = sc.d(40), vertical = sc.d(34))
        ) {
            when (state) {
                IrisVoiceState.Closed -> Unit
                is IrisVoiceState.Listening -> Listening(sc, state.words, viewModel, Modifier.focusRequester(first).focusable())
                is IrisVoiceState.Searching -> Heard(sc, on = true, small = stringResource(R.string.iris_voice_searching), big = "« ${state.phrase} »",
                    modifier = Modifier.focusRequester(first).focusable())
                is IrisVoiceState.Found -> Found(sc, state, viewModel, first)
                is IrisVoiceState.Several -> Several(sc, state, viewModel, first)
                is IrisVoiceState.Message -> Message(sc, state, viewModel, first, onRetry, onClose)
            }
        }
    }
}

@Composable
private fun Line(sc: IrisScale, text: String, size: Int, color: Color, weight: FontWeight = FontWeight.Normal, modifier: Modifier = Modifier, lines: Int = 1) {
    Text(text, color = color, fontFamily = IrisFont, fontSize = sc.s(size), lineHeight = sc.s(size * 1.25f), fontWeight = weight,
        letterSpacing = sc.s(0), maxLines = lines, overflow = TextOverflow.Ellipsis, modifier = modifier)
}

/** Le rond du micro : dore quand on ecoute, eteint sinon. */
@Composable
private fun Mic(sc: IrisScale, on: Boolean) {
    val theme = LocalIrisTheme.current
    Box(
        Modifier.size(sc.d(92))
            .irisHalo(theme.accent, { if (on) theme.halo else 0f }, sc.d(46), sc.d(34))
            .clip(CircleShape)
            .then(
                if (on) Modifier.background(Brush.verticalGradient(0f to theme.accentLight, .45f to theme.accent, 1f to theme.accentDark))
                else Modifier.background(IrisColors.card).border(sc.d(2), IrisColors.cardBorder, CircleShape)
            ),
        contentAlignment = Alignment.Center
    ) { Icon(IrisIcons.Mic, null, Modifier.size(sc.d(44)), tint = if (on) IrisColors.onAccent else IrisColors.t2) }
}

@Composable
private fun Heard(sc: IrisScale, on: Boolean, small: String, big: String, modifier: Modifier = Modifier, bigColor: Color = IrisColors.t1, end: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Mic(sc, on)
        Column(Modifier.padding(start = sc.d(34)).weight(1f)) {
            Line(sc, small, 22, IrisColors.t2)
            Line(sc, big, 38, bigColor, FontWeight.SemiBold, Modifier.padding(top = sc.d(4)))
        }
        end()
    }
}

@Composable
private fun ColumnScope.Listening(sc: IrisScale, words: String, viewModel: IrisVoiceViewModel, modifier: Modifier) {
    Heard(
        sc, on = true, small = stringResource(R.string.iris_voice_listening),
        big = words.ifBlank { stringResource(R.string.iris_voice_speak) },
        bigColor = if (words.isBlank()) IrisColors.t3 else IrisColors.t1,
        modifier = modifier
    ) { Wave(sc, viewModel) }
    Spacer(Modifier.height(sc.d(30)))
    Box(Modifier.fillMaxWidth().height(sc.d(1)).background(IrisColors.border))
    Row(
        Modifier.fillMaxWidth().padding(top = sc.d(26)), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(sc.d(14))
    ) {
        Line(sc, stringResource(R.string.iris_voice_you_can_say), 21, IrisColors.t2)
        listOf(R.string.iris_voice_hint_1, R.string.iris_voice_hint_2, R.string.iris_voice_hint_3).forEach { hint ->
            val shape = RoundedCornerShape(sc.d(14))
            Box(
                Modifier.clip(shape).background(IrisColors.card).border(sc.d(1), IrisColors.cardBorder, shape)
                    .padding(horizontal = sc.d(20), vertical = sc.d(10))
            ) { Line(sc, stringResource(hint), 21, IrisColors.t1) }
        }
        Spacer(Modifier.weight(1f))
        Line(sc, stringResource(R.string.iris_voice_back), 21, IrisColors.t3)
    }
}

/** Les barres suivent la voix. Seul le dessin change a chaque niveau, pas la mise en page. */
@Composable
private fun Wave(sc: IrisScale, viewModel: IrisVoiceViewModel) {
    val theme = LocalIrisTheme.current
    val level by viewModel.level.collectAsStateWithLifecycle()
    val shown by androidx.compose.animation.core.animateFloatAsState(level, androidx.compose.animation.core.tween(90), label = "irisVoice")
    Row(Modifier.padding(start = sc.d(40)).height(sc.d(76)), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sc.d(7))) {
        WAVE.forEach { height ->
            Box(
                Modifier.width(sc.d(7)).height(sc.d(height))
                    .graphicsLayer { scaleY = .16f + .84f * shown }
                    .clip(RoundedCornerShape(sc.d(4)))
                    .background(Brush.verticalGradient(listOf(theme.accentLight, theme.accentDark)))
            )
        }
    }
}

private val WAVE = listOf(18, 34, 52, 30, 64, 76, 48, 70, 40, 58, 26, 44, 20, 12)

@Composable
private fun Found(sc: IrisScale, state: IrisVoiceState.Found, viewModel: IrisVoiceViewModel, first: FocusRequester) {
    val target = state.target
    val title = target.title
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().height(sc.d(281))) {
        val shape = RoundedCornerShape(sc.d(18))
        AsyncImage(
            model = target.image, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(sc.d(500), sc.d(281)).clip(shape).background(IrisColors.card).border(sc.d(1), IrisColors.cardBorder, shape)
        )
        Column(Modifier.padding(start = sc.d(40)).weight(1f)) {
            Line(sc, "« ${state.phrase} »", 20, IrisColors.t3)
            LaunchedEffect(target.logo) { IrisLogoGuard.check(context, title.id, title.type, target.logo) }
            val logo = IrisLogoGuard.corrected(target.logo)
            var noLogo by remember(logo) { mutableStateOf(logo.isNullOrBlank()) }
            if (noLogo) Line(sc, title.name, 38, IrisColors.t1, FontWeight.SemiBold, Modifier.padding(top = sc.d(14)))
            else AsyncImage(
                model = logo, contentDescription = title.name, contentScale = ContentScale.Fit, alignment = Alignment.CenterStart,
                onError = { noLogo = true }, modifier = Modifier.padding(top = sc.d(14)).size(sc.d(420), sc.d(66))
            )
            val episode = target.episode
            val season = target.season
            if (episode != null && season != null) {
                val code = stringResource(R.string.iris_voice_episode, season, episode)
                Line(sc, listOfNotNull(code, target.episodeName).joinToString("   "), 28, IrisColors.t1, FontWeight.SemiBold, Modifier.padding(top = sc.d(14)))
            }
            val seen = target.resume?.seenMinutes()
            val facts = listOfNotNull(
                when {
                    seen != null -> stringResource(R.string.iris_voice_resume_at, clock(seen))
                    target.upNext -> stringResource(R.string.iris_voice_up_next)
                    else -> null
                },
                title.year.takeIf { episode == null },
                target.minutes?.takeIf { it > 0 }?.let(::clock)
            )
            if (facts.isNotEmpty()) Line(sc, facts.joinToString(" · "), 22, IrisColors.t2, modifier = Modifier.padding(top = sc.d(4)))
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(sc.d(16)), verticalAlignment = Alignment.CenterVertically) {
                PlayIn(sc, target, first) { viewModel.play(target) }
                if (episode != null) IrisButton(sc, stringResource(R.string.iris_voice_other_episode), null, false, { viewModel.openDetail(title, season, episode) }, height = 68)
                IrisButton(sc, stringResource(R.string.iris_voice_details), null, false, { viewModel.openDetail(title) }, height = 68)
            }
        }
    }
}

/**
 * « Lancer | dans 3 s ». Le compte ne tourne que tant que le focus y reste : aller sur un autre
 * bouton l'arrete pour de bon, on a pris la main.
 */
@Composable
private fun PlayIn(sc: IrisScale, target: IrisVoiceTarget, first: FocusRequester, onPlay: () -> Unit) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    var left by remember(target) { mutableIntStateOf(COUNT_SECONDS) }
    var counting by remember(target) { mutableStateOf(true) }
    LaunchedEffect(target, focused, counting) {
        if (!focused || !counting) return@LaunchedEffect
        while (left > 0) {
            delay(1_000)
            left--
        }
        onPlay()
    }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(18))
    Row(
        Modifier.focusRequester(first)
            .onFocusChanged {
                if (focused && !it.isFocused) counting = false
                focused = it.isFocused
            }
            .irisFocusable({ counting = false; onPlay() })
            .graphicsLayer { val s = 1f + 0.02f * p; scaleX = s; scaleY = s }
            .height(sc.d(68))
            .irisHalo(theme.accent, { theme.halo * (0.45f + 0.55f * p) }, sc.d(18), sc.d(24))
            .clip(shape)
            .background(Brush.verticalGradient(0f to theme.accentLight, .45f to theme.accent, 1f to theme.accentDark))
            .border(sc.d(if (focused) 3 else 2) * theme.border, if (focused) theme.focusBorder else theme.accentLight, shape)
            .padding(horizontal = sc.d(30)),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sc.d(14))
    ) {
        Icon(IrisIcons.Play, null, Modifier.size(sc.d(26)), tint = IrisColors.onAccent)
        Line(sc, stringResource(if (target.resume != null) R.string.iris_voice_resume else R.string.iris_voice_play), 24, IrisColors.onAccent, FontWeight.SemiBold)
        if (counting) {
            Box(Modifier.width(sc.d(1.5f)).height(sc.d(32)).background(IrisColors.onAccent.copy(alpha = .35f)))
            Line(sc, stringResource(R.string.iris_voice_in_seconds, left.coerceAtLeast(1)), 22, IrisColors.onAccent.copy(alpha = .8f), FontWeight.Medium)
        }
    }
}

private const val COUNT_SECONDS = 3

@Composable
private fun Several(sc: IrisScale, state: IrisVoiceState.Several, viewModel: IrisVoiceViewModel, first: FocusRequester) {
    Row(Modifier.fillMaxWidth().padding(bottom = sc.d(26)), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Line(sc, "« ${state.phrase} »", 22, IrisColors.t3)
            Line(sc, stringResource(if (state.sure) R.string.iris_voice_which else R.string.iris_voice_did_you_mean), 32, IrisColors.t1,
                FontWeight.SemiBold, Modifier.padding(top = sc.d(4)))
        }
        Line(sc, stringResource(R.string.iris_voice_back), 22, IrisColors.t3)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(sc.d(22))) {
        state.titles.forEachIndexed { index, title ->
            Column(Modifier.width(sc.d(424))) {
                IrisCard(
                    sc = sc, width = 424, height = 239, image = title.image, title = title.name, titleLogo = title.logo,
                    caption = !title.logo.isNullOrBlank(),
                    modifier = if (index == 0) Modifier.focusRequester(first) else Modifier,
                    onClick = { viewModel.pick(state.phrase, title) }
                )
                Line(sc, title.name, 22, IrisColors.t1, FontWeight.SemiBold, Modifier.padding(top = sc.d(18)))
                val seen = title.seen
                val kind = stringResource(if (title.isSeries) R.string.iris_search_kind_series else R.string.iris_search_kind_movie)
                val where = if (title.isSeries && seen?.season != null && seen.episode != null) {
                    stringResource(R.string.iris_voice_you_are_at, seen.season, seen.episode)
                } else title.year
                Line(sc, listOfNotNull(kind, where).joinToString(" · "), 20, IrisColors.t2, modifier = Modifier.padding(top = sc.d(4)))
            }
        }
    }
}

@Composable
private fun Message(
    sc: IrisScale, state: IrisVoiceState.Message, viewModel: IrisVoiceViewModel, first: FocusRequester, onRetry: () -> Unit, onClose: () -> Unit
) {
    val title = state.title
    val name = title?.name.orEmpty()
    val big = when (state.kind) {
        IrisVoiceState.Kind.NOT_FOUND -> stringResource(R.string.iris_voice_not_found)
        IrisVoiceState.Kind.SILENCE -> stringResource(R.string.iris_voice_silence)
        IrisVoiceState.Kind.CAUGHT_UP -> stringResource(R.string.iris_voice_caught_up, name)
        IrisVoiceState.Kind.MISSING_EPISODE -> stringResource(R.string.iris_voice_missing_episode, name)
    }
    val next = state.detail?.let(::shortDate)
    val small = when {
        state.kind == IrisVoiceState.Kind.CAUGHT_UP && next != null -> stringResource(R.string.iris_voice_next_on, next)
        state.phrase.isNotBlank() -> stringResource(R.string.iris_voice_i_heard, state.phrase)
        else -> stringResource(R.string.iris_voice_closer)
    }
    Heard(sc, on = false, small = small, big = big)
    Row(Modifier.fillMaxWidth().padding(top = sc.d(30)), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sc.d(16))) {
        if (title != null) {
            IrisButton(sc, stringResource(R.string.iris_voice_open_details), null, true, { viewModel.openDetail(title) }, Modifier.focusRequester(first), height = 68)
            IrisButton(sc, stringResource(R.string.iris_voice_retry), null, false, onRetry, height = 68)
        } else {
            IrisButton(sc, stringResource(R.string.iris_voice_retry), null, true, onRetry, Modifier.focusRequester(first), height = 68)
            if (state.kind == IrisVoiceState.Kind.NOT_FOUND) {
                IrisButton(sc, stringResource(R.string.iris_voice_open_search), null, false, { viewModel.openSearch(state.phrase) }, height = 68)
            } else IrisButton(sc, stringResource(R.string.iris_voice_close), null, false, onClose, height = 68)
        }
        Spacer(Modifier.weight(1f))
        Line(sc, stringResource(R.string.iris_voice_back), 21, IrisColors.t3)
    }
}

/** 24 min, 1 h 12. */
private fun clock(minutes: Int): String = if (minutes >= 60) "${minutes / 60} h ${"%02d".format(minutes % 60)}" else "$minutes min"

/** « 2027-01-09T… » → « 9 janvier », dans la langue de l'appli ; null si la date ne se lit pas. */
private fun shortDate(raw: String): String? = runCatching {
    java.time.LocalDate.parse(raw.take(10)).format(java.time.format.DateTimeFormatter.ofPattern("d MMMM", java.util.Locale.getDefault()))
}.getOrNull()
