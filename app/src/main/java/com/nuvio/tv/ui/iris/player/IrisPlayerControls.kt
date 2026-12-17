package com.nuvio.tv.ui.iris.player

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.data.local.PlayerControlAction
import com.nuvio.tv.data.local.PlayerControlLayout
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.IrisWordmark
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.irisFocusProgress
import com.nuvio.tv.ui.iris.irisFocusable
import com.nuvio.tv.ui.iris.irisHalo
import com.nuvio.tv.ui.iris.rememberIrisScale
import com.nuvio.tv.ui.iris.s
import com.nuvio.tv.ui.screens.player.PlayerBadge
import com.nuvio.tv.ui.screens.player.PlayerControlsProgressBarHost
import com.nuvio.tv.ui.screens.player.PlayerCustomFocusState
import com.nuvio.tv.ui.screens.player.PlayerEvent
import com.nuvio.tv.ui.screens.player.PlayerUiState
import com.nuvio.tv.ui.screens.player.PlayerViewModel
import com.nuvio.tv.ui.screens.player.ScrubGlide
import com.nuvio.tv.ui.screens.player.formatSeekTime
import com.nuvio.tv.ui.screens.player.rememberCurrentChapter
import com.nuvio.tv.ui.screens.player.rememberPlayerBadges
import com.nuvio.tv.ui.v2.player.V2PlayerActions
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale

/** L'aiguillage du lecteur : true = notre overlay (maquette 11b), false = celui d'Arc. */
const val IRIS_PLAYER_ENABLED = true

/*
 * L'overlay du lecteur d'Iris (maquette 11b). C'est NOTRE dessin ; tout ce qu'il declenche est a
 * Arc : la lecture, les sauts de 10 s, les chapitres, l'episode suivant, la barre de progression
 * (glisse, tampon, reperes de chapitres : seule sa peinture est a nous), et les choix faits dans
 * les menus. Le moteur n'est pas touche, ExoPlayer comme MPV.
 *
 * Chaque bouton ouvre SON menu (audio, sous-titres, format) ; « … » ouvre le menu complet. Un
 * seul menu a la fois. Aucune mention VFF / VFQ n'est inventee : les pastilles sont celles qu'Arc
 * lit dans le flux.
 */

private fun callbackOf(action: PlayerControlAction, a: V2PlayerActions): () -> Unit = when (action) {
    PlayerControlAction.PLAY_PAUSE -> a.playPause
    PlayerControlAction.RESTART -> a.seekToStart
    PlayerControlAction.EPISODES -> a.episodes
    PlayerControlAction.CHAPTERS -> a.chapters
    PlayerControlAction.NEXT_EPISODE -> a.playNext
    PlayerControlAction.STATS -> a.stats
    PlayerControlAction.AUDIO -> a.audio
    PlayerControlAction.SUBTITLES -> a.subtitles
    PlayerControlAction.SOURCES -> a.sources
    PlayerControlAction.MORE -> a.more
    PlayerControlAction.SPEED -> a.speed
    PlayerControlAction.ASPECT -> a.aspect
    PlayerControlAction.EXTERNAL -> a.external
    PlayerControlAction.ENGINE -> a.engine
    PlayerControlAction.REPORT -> a.report
    PlayerControlAction.WATCH_PARTY -> a.party
    PlayerControlAction.INFO -> a.info
}

private enum class IrisCtlStyle { SQUARE, BARE, PRIMARY }

@Composable
internal fun IrisPlayerControls(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    layout: PlayerControlLayout,
    available: Set<PlayerControlAction>,
    focus: PlayerCustomFocusState,
    progressFocus: FocusRequester,
    hasSeekTimeline: Boolean,
    @Suppress("UNUSED_PARAMETER") playerBadges: List<PlayerBadge>,
    onSkipAnchorChanged: (Dp) -> Unit,
    actions: V2PlayerActions,
    onSeekBackward: () -> Unit,
    onSeekForward: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onBack: () -> Unit,
    reportCodeVisible: Boolean
) {
    val sc = rememberIrisScale()
    val theme = LocalIrisTheme.current
    val playing = state.isPlaying || state.isExoBufferingWithPlayIntent
    val chapters = state.chapters
    val hasChapters = chapters.isNotEmpty()
    val nextIsEpisode = PlayerControlAction.NEXT_EPISODE in available && state.nextEpisode != null
    val showSubs = PlayerControlAction.SUBTITLES in available
    val showAspect = PlayerControlAction.ASPECT in available
    val showAudio = PlayerControlAction.AUDIO in available

    val playF = focus.target(PlayerControlAction.PLAY_PAUSE)
    val subsF = focus.target(PlayerControlAction.SUBTITLES)
    val chaptersF = focus.target(PlayerControlAction.CHAPTERS)
    val prevF = focus.target(PlayerControlAction.RESTART)
    val nextF = focus.target(PlayerControlAction.NEXT_EPISODE)
    val aspectF = focus.target(PlayerControlAction.ASPECT)
    val audioF = focus.target(PlayerControlAction.AUDIO)
    val moreF = focus.target(PlayerControlAction.MORE)
    val statsF = focus.target(PlayerControlAction.STATS)
    val statsOn by remember(viewModel) {
        viewModel.uiState.map { it.showPlaybackStatsOverlay }.distinctUntilChanged()
    }.collectAsState(false)
    val back10 = remember { FocusRequester() }
    val fwd10 = remember { FocusRequester() }
    val chapterFocus = remember { FocusRequester() }
    val drawn = buildSet {
        add(PlayerControlAction.PLAY_PAUSE); add(PlayerControlAction.RESTART); add(PlayerControlAction.MORE)
        add(PlayerControlAction.STATS)
        if (showSubs) add(PlayerControlAction.SUBTITLES)
        if (hasChapters) add(PlayerControlAction.CHAPTERS)
        if (nextIsEpisode || hasChapters) add(PlayerControlAction.NEXT_EPISODE)
        if (showAspect) add(PlayerControlAction.ASPECT)
        if (showAudio) add(PlayerControlAction.AUDIO)
    }

    // Les menus et la rangee des chapitres : leur etat est a nous, pas aux drapeaux d'Arc.
    var stack by remember { mutableStateOf(listOf<IrisPanel>()) }
    var returnTo by remember { mutableStateOf<IrisPanel?>(null) }
    var opener by remember { mutableStateOf<FocusRequester?>(null) }
    var chaptersOpen by remember { mutableStateOf(false) }
    var pendingFocus by remember { mutableStateOf<FocusRequester?>(null) }
    LaunchedEffect(pendingFocus) {
        val target = pendingFocus ?: return@LaunchedEffect
        withFrameNanos { }; withFrameNanos { }
        runCatching { target.requestFocus() }
        pendingFocus = null
    }
    fun openPanel(panel: IrisPanel, from: FocusRequester) {
        actions.interaction()
        opener = from
        returnTo = null
        chaptersOpen = false
        stack = listOf(panel)
    }
    fun closeAll() {
        stack = emptyList()
        returnTo = null
        pendingFocus = opener ?: playF
    }
    fun pop(): Boolean {
        if (stack.isEmpty()) return false
        val top = stack.last()
        stack = stack.dropLast(1)
        if (stack.isEmpty()) pendingFocus = opener ?: playF else returnTo = top
        return true
    }
    fun invoke(action: PlayerControlAction) {
        actions.interaction()
        focus.pendingReturn = action
        callbackOf(action, actions)()
    }
    val nav = IrisMenuNav(
        push = { panel -> returnTo = null; stack = stack + panel },
        closeAll = { closeAll() },
        // Les actions rares ouvrent l'ecran d'Arc ; au retour, le focus revient sur « … ».
        arcAction = { action ->
            stack = emptyList()
            actions.interaction()
            focus.pendingReturn = PlayerControlAction.MORE
            callbackOf(action, actions)()
        },
        arcEvent = { event ->
            stack = emptyList()
            actions.interaction()
            focus.pendingReturn = PlayerControlAction.MORE
            viewModel.onEvent(event)
        },
        interaction = actions.interaction
    )
    DisposableEffect(Unit) {
        IrisPlayerBack.handler = {
            when {
                stack.isNotEmpty() -> pop()
                chaptersOpen -> { chaptersOpen = false; pendingFocus = chaptersF; true }
                else -> false
            }
        }
        onDispose { IrisPlayerBack.handler = null }
    }

    // Le contrat de focus d'Arc : PlayerScreen demande « restore » a l'ouverture et au retour
    // d'un de ses ecrans ; on rend le focus au bouton qui l'avait, sinon a Pause.
    LaunchedEffect(Unit) { focus.restore(layout, available) }
    LaunchedEffect(focus.requestGeneration) {
        if (focus.requestGeneration == 0) return@LaunchedEffect
        withFrameNanos { }; withFrameNanos { }
        val wanted = (focus.requested ?: focus.lastFocused)?.takeIf { it in drawn } ?: PlayerControlAction.PLAY_PAUSE
        if (runCatching { focus.target(wanted).requestFocus() }.getOrNull() != true) {
            runCatching { playF.requestFocus() }
        }
        focus.requestGeneration = 0
    }
    val onFocusedAction: (PlayerControlAction) -> Unit = {
        focus.lastFocused = it
        actions.interaction()
    }
    val density = LocalDensity.current
    val root = LocalView.current
    val progressStyle = IrisProgressStyle(
        playedBrush = Brush.horizontalGradient(listOf(theme.accentDark, theme.accent, theme.accentLight)),
        track = sc.d(7), trackFocused = sc.d(10),
        marker = sc.d(22), markerFocused = sc.d(30),
        markerColor = theme.accentLight
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.fillMaxSize()) {
            // Les deux voiles : lisibilite du haut, des commandes et des chapitres en bas.
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(sc.d(300))
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .82f), Color.Transparent))))
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(sc.d(if (chaptersOpen) 640 else 480))
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .9f)))))

            IrisPlayerTopBar(sc, state, viewModel, playing, Modifier.align(Alignment.TopStart))
            IrisPlayerTitle(sc, state, viewModel, Modifier.align(Alignment.TopStart)
                .padding(start = sc.d(74), top = sc.d(150)))

            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .padding(horizontal = sc.d(72)).padding(bottom = sc.d(if (chaptersOpen) 34 else 48))
                    .onGloballyPositioned { c ->
                        // Le bouton « Passer l'intro » et les sous-titres se calent au-dessus.
                        if (root.height > 0) onSkipAnchorChanged(with(density) {
                            (root.height - c.positionInRoot().y).toDp() + 8.dp
                        })
                    }
            ) {
                if (hasSeekTimeline) {
                    IrisSeekRow(sc, viewModel) {
                        CompositionLocalProvider(LocalIrisProgressStyle provides progressStyle) {
                            PlayerControlsProgressBarHost(
                                viewModel, progressFocus,
                                downFocusRequester = playF,
                                onUpKey = actions.hide,
                                onFocused = actions.interaction,
                                onClick = actions.playPause
                            )
                        }
                    }
                    Spacer(Modifier.height(sc.d(22)))
                }
                // La rangee de commandes : deux a gauche, le transport au centre, trois a droite.
                Box(
                    Modifier.fillMaxWidth().height(sc.d(116))
                        .onPreviewKeyEvent { e ->
                            val n = e.nativeKeyEvent
                            if (n.action != AndroidKeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                            when (n.keyCode) {
                                AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                                    actions.interaction()
                                    if (hasSeekTimeline) runCatching { progressFocus.requestFocus() } else actions.hide()
                                    true
                                }
                                AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                                    // Bas : vers les chapitres s'ils sont ouverts, sinon range les commandes.
                                    if (chaptersOpen) runCatching { chapterFocus.requestFocus() } else actions.hide()
                                    true
                                }
                                else -> false
                            }
                        }
                ) {
                    Row(Modifier.align(Alignment.CenterStart), horizontalArrangement = Arrangement.spacedBy(sc.d(22)),
                        verticalAlignment = Alignment.CenterVertically) {
                        if (showSubs) IrisCtlButton(sc, IrisIcons.SubtitleBubble, subsF, IrisCtlStyle.SQUARE,
                            onFocused = { onFocusedAction(PlayerControlAction.SUBTITLES) },
                            onClick = { openPanel(IrisPanel.SUBTITLES, subsF) })
                        if (hasChapters) IrisCtlButton(sc, IrisIcons.Bookmark, chaptersF, IrisCtlStyle.SQUARE,
                            active = chaptersOpen,
                            onFocused = { onFocusedAction(PlayerControlAction.CHAPTERS) },
                            onClick = {
                                actions.interaction()
                                stack = emptyList()
                                chaptersOpen = !chaptersOpen
                            })
                    }
                    Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(sc.d(44)),
                        verticalAlignment = Alignment.CenterVertically) {
                        // Precedent : chapitre precedent s'il y en a, sinon retour au debut.
                        IrisCtlButton(sc, IrisIcons.SkipBack, prevF, IrisCtlStyle.BARE,
                            onFocused = { onFocusedAction(PlayerControlAction.RESTART) },
                            onClick = {
                                actions.interaction()
                                if (hasChapters) viewModel.onEvent(PlayerEvent.OnPreviousChapter) else actions.seekToStart()
                            })
                        IrisCtlButton(sc, IrisIcons.RotateCcw, back10, IrisCtlStyle.BARE, badge = "10",
                            onFocused = { onFocusedAction(PlayerControlAction.PLAY_PAUSE) },
                            onClick = { actions.interaction(); onSeekBackward() })
                        IrisCtlButton(sc, if (playing) IrisIcons.Pause else IrisIcons.Play, playF, IrisCtlStyle.PRIMARY,
                            onFocused = { onFocusedAction(PlayerControlAction.PLAY_PAUSE) },
                            onClick = { invoke(PlayerControlAction.PLAY_PAUSE) })
                        IrisCtlButton(sc, IrisIcons.RotateCw, fwd10, IrisCtlStyle.BARE, badge = "10",
                            onFocused = { onFocusedAction(PlayerControlAction.PLAY_PAUSE) },
                            onClick = { actions.interaction(); onSeekForward() })
                        // Suivant : l'episode suivant s'il existe, sinon le chapitre suivant.
                        if (nextIsEpisode || hasChapters) IrisCtlButton(sc, IrisIcons.SkipForward, nextF, IrisCtlStyle.BARE,
                            onFocused = { onFocusedAction(PlayerControlAction.NEXT_EPISODE) },
                            onClick = {
                                if (nextIsEpisode) invoke(PlayerControlAction.NEXT_EPISODE)
                                else { actions.interaction(); viewModel.onEvent(PlayerEvent.OnNextChapter) }
                            })
                    }
                    Row(Modifier.align(Alignment.CenterEnd), horizontalArrangement = Arrangement.spacedBy(sc.d(22)),
                        verticalAlignment = Alignment.CenterVertically) {
                        if (showAspect) IrisCtlButton(sc, IrisIcons.Aspect, aspectF, IrisCtlStyle.SQUARE,
                            active = stack.firstOrNull() == IrisPanel.ASPECT,
                            onFocused = { onFocusedAction(PlayerControlAction.ASPECT) },
                            onClick = { openPanel(IrisPanel.ASPECT, aspectF) })
                        if (showAudio) IrisCtlButton(sc, IrisIcons.Volume, audioF, IrisCtlStyle.SQUARE,
                            active = stack.firstOrNull() == IrisPanel.AUDIO,
                            onFocused = { onFocusedAction(PlayerControlAction.AUDIO) },
                            onClick = { openPanel(IrisPanel.AUDIO, audioF) })
                        IrisCtlButton(sc, IrisIcons.Ellipsis, moreF, IrisCtlStyle.SQUARE,
                            active = stack.firstOrNull() == IrisPanel.MENU,
                            onFocused = { onFocusedAction(PlayerControlAction.MORE) },
                            onClick = { openPanel(IrisPanel.MENU, moreF) })
                        // Les statistiques de lecture en un appui, sans passer par « … ».
                        IrisCtlButton(sc, IrisIcons.Gauge, statsF, IrisCtlStyle.SQUARE,
                            active = statsOn,
                            onFocused = { onFocusedAction(PlayerControlAction.STATS) },
                            onClick = { invoke(PlayerControlAction.STATS) })
                    }
                }
                if (chaptersOpen && hasChapters) {
                    val current = rememberCurrentChapter(viewModel, chapters)
                    Spacer(Modifier.height(sc.d(22)))
                    IrisChaptersRow(
                        sc, chapters, current?.let { chapters.indexOf(it) } ?: 0, state.backdrop,
                        firstFocus = chapterFocus, upFocus = chaptersF,
                        onInteraction = actions.interaction,
                        onSelect = { chapter ->
                            viewModel.onEvent(PlayerEvent.OnSelectChapter(chapter.startMs))
                            chaptersOpen = false
                            pendingFocus = playF
                        }
                    )
                }
                val reportId = state.playbackIssueReportId
                if (reportCodeVisible && !reportId.isNullOrBlank()) {
                    Text(reportId, color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(18),
                        maxLines = 1, modifier = Modifier.padding(top = sc.d(8)))
                }
            }

            val top = stack.lastOrNull()
            if (top != null) {
                key(stack.size, top) {
                    IrisPanelHost(
                        sc, top, returnTo, state, viewModel, available, playing, nav,
                        Modifier.align(Alignment.TopEnd).padding(top = sc.d(150), end = sc.d(60))
                    )
                }
            }
        }
    }
}

/** Haut de l'ecran : IRIS et « En pause » a gauche ; les pastilles du flux et l'heure a droite. */
@Composable
private fun IrisPlayerTopBar(
    sc: IrisScale,
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    playing: Boolean,
    modifier: Modifier
) {
    // Les pastilles se lisent dans le flux comme chez Arc, mais toujours dessinees par Iris,
    // meme quand le compte a choisi un pack d'images.
    val badges = rememberPlayerBadges(viewModel, state.copy(playerBadgeFilters = emptyList(), showPlayerBadges = true))
    val pills = remember(badges) {
        badges.mapNotNull { (it as? PlayerBadge.BuiltIn)?.res?.let(::pillFor) }.distinctBy { it.first }.take(6)
    }
    val showClock = state.osdClockEnabled && !state.isLive
    var clock by remember { mutableStateOf(nowHm()) }
    if (showClock) LaunchedEffect(Unit) {
        while (true) { clock = nowHm(); delay(5_000) }
    }
    Row(
        modifier.fillMaxWidth().padding(start = sc.d(60), end = sc.d(60), top = sc.d(40)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IrisWordmark(sc, height = 46)
        if (!playing) {
            Box(Modifier.padding(horizontal = sc.d(26)).width(sc.d(1.5f)).height(sc.d(36))
                .background(Color.White.copy(alpha = .28f)))
            Icon(IrisIcons.Pause, null, Modifier.size(sc.d(24)), tint = IrisColors.t1)
            Text(stringResource(R.string.iris_pause_label), color = IrisColors.t1, fontFamily = IrisFont,
                fontSize = sc.s(24), letterSpacing = sc.s(0), maxLines = 1, modifier = Modifier.padding(start = sc.d(12)))
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(sc.d(14)), verticalAlignment = Alignment.CenterVertically) {
            pills.forEach { (label, tone) -> IrisPill(sc, label, tone) }
        }
        if (showClock) {
            Box(Modifier.padding(horizontal = sc.d(28)).width(sc.d(1.5f)).height(sc.d(44))
                .background(Color.White.copy(alpha = .28f)))
            Text(clock, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(38),
                letterSpacing = sc.s(0), maxLines = 1)
        }
    }
}

/** Le vrai logo du titre (sinon son nom), et la ligne episode / annee en dessous. */
@Composable
private fun IrisPlayerTitle(sc: IrisScale, state: PlayerUiState, viewModel: PlayerViewModel, modifier: Modifier) {
    val timeline by viewModel.playbackTimeline.collectAsState()
    val title = state.contentName ?: state.title
    val episodeLine = state.currentSeason?.let { s ->
        state.currentEpisode?.let { e -> stringResource(R.string.iris_player_episode_line, s, e) }
    }
    val meta = buildList {
        if (episodeLine != null) {
            add(episodeLine)
            state.currentEpisodeTitle?.takeIf { it.isNotBlank() && it != title }?.let { add(it) }
        } else {
            state.releaseYear?.takeIf { it.isNotBlank() }?.let { add(it) }
            formatHoursMinutes(timeline.duration)?.let { add(it) }
        }
    }.joinToString("  ·  ")
    var logoFailed by remember(state.logo) { mutableStateOf(false) }
    Column(modifier.widthIn(max = sc.d(640))) {
        if (!state.logo.isNullOrBlank() && !logoFailed) {
            AsyncImage(
                model = state.logo, contentDescription = title,
                contentScale = ContentScale.Fit, alignment = Alignment.CenterStart,
                onError = { logoFailed = true },
                modifier = Modifier.width(sc.d(520)).height(sc.d(160))
            )
        } else {
            Text(title, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(60), lineHeight = sc.s(68),
                fontWeight = FontWeight.Bold, letterSpacing = sc.s(0), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (meta.isNotBlank()) Text(meta, color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(24),
            letterSpacing = sc.s(0), maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = sc.d(16)))
    }
}

private enum class PillTone { ACCENT, VISION, ATMOS, PLAIN }

private fun pillFor(res: Int): Pair<String, PillTone>? = when (res) {
    R.drawable.badge_res_2160 -> "4K" to PillTone.ACCENT
    R.drawable.badge_res_1080 -> "1080p" to PillTone.PLAIN
    R.drawable.badge_res_720 -> "720p" to PillTone.PLAIN
    R.drawable.badge_res_480 -> "SD" to PillTone.PLAIN
    R.drawable.badge_dv -> "VISION" to PillTone.VISION
    R.drawable.badge_atmos -> "ATMOS" to PillTone.ATMOS
    R.drawable.badge_remux -> "REMUX" to PillTone.PLAIN
    R.drawable.badge_webdl -> "WEB-DL" to PillTone.PLAIN
    R.drawable.badge_webrip -> "WEBRip" to PillTone.PLAIN
    R.drawable.badge_bluray -> "Blu-ray" to PillTone.PLAIN
    R.drawable.badge_hdr10_plus -> "HDR10+" to PillTone.PLAIN
    R.drawable.badge_hdr10 -> "HDR10" to PillTone.PLAIN
    R.drawable.badge_hdr -> "HDR" to PillTone.PLAIN
    R.drawable.badge_truehd -> "TrueHD" to PillTone.PLAIN
    R.drawable.badge_dts_x -> "DTS:X" to PillTone.PLAIN
    R.drawable.badge_dts_hd_ma -> "DTS-HD MA" to PillTone.PLAIN
    R.drawable.badge_dts_hd -> "DTS-HD" to PillTone.PLAIN
    R.drawable.badge_dts -> "DTS" to PillTone.PLAIN
    R.drawable.badge_ddp -> "DD+" to PillTone.PLAIN
    R.drawable.badge_dd -> "DD" to PillTone.PLAIN
    else -> null
}

/** Une pastille de la maquette : 4K en or, Dolby Vision en violet, Dolby Atmos en bleu. */
@Composable
private fun IrisPill(sc: IrisScale, label: String, tone: PillTone) {
    val theme = LocalIrisTheme.current
    val (line, ink) = when (tone) {
        PillTone.ACCENT -> theme.accent to theme.accentLight
        PillTone.VISION -> Color(0xFFB45CF2) to Color(0xFFE6C2FF)
        PillTone.ATMOS -> Color(0xFF5A78F2) to Color(0xFFCCD7FF)
        PillTone.PLAIN -> Color.White.copy(alpha = .78f) to Color.White
    }
    val shape = RoundedCornerShape(sc.d(12))
    Row(
        Modifier.height(sc.d(56)).clip(shape)
            .background(if (tone == PillTone.ACCENT) theme.accent.copy(alpha = .14f) else Color.Black.copy(alpha = .4f))
            .border(sc.d(2), line, shape)
            .padding(horizontal = sc.d(16)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (tone == PillTone.VISION || tone == PillTone.ATMOS) {
            Icon(IrisIcons.DolbyMark, null, Modifier.size(sc.d(26)), tint = ink)
            Column(Modifier.padding(start = sc.d(6)), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Dolby", color = ink, fontFamily = IrisFont, fontSize = sc.s(21), lineHeight = sc.s(22),
                    fontWeight = FontWeight.SemiBold, letterSpacing = sc.s(0), maxLines = 1)
                Text(label, color = ink, fontFamily = IrisFont, fontSize = sc.s(10), lineHeight = sc.s(12),
                    fontWeight = FontWeight.SemiBold, letterSpacing = sc.s(1.6f), maxLines = 1)
            }
        } else {
            Text(label, color = ink, fontFamily = IrisFont, fontSize = sc.s(if (tone == PillTone.ACCENT) 30 else 25),
                fontWeight = FontWeight.Bold, letterSpacing = sc.s(0), maxLines = 1)
        }
    }
}

private fun nowHm(): String {
    val c = Calendar.getInstance()
    return String.format(Locale.ROOT, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
}

private fun formatHoursMinutes(ms: Long): String? {
    if (ms <= 0) return null
    val totalMinutes = ms / 60_000
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return if (h > 0) "$h h ${m.toString().padStart(2, '0')}" else "$m min"
}

/** Le temps ecoule a gauche, la barre d'Arc (peinte par Iris) au milieu, la duree a droite. */
@Composable
private fun IrisSeekRow(sc: IrisScale, viewModel: PlayerViewModel, bar: @Composable () -> Unit) {
    val timeline by viewModel.playbackTimeline.collectAsState()
    val shown = if (ScrubGlide.active) ScrubGlide.positionMs else timeline.currentPosition
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(formatSeekTime(shown), color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(25),
            letterSpacing = sc.s(0), maxLines = 1, modifier = Modifier.widthIn(min = sc.d(112)))
        Box(Modifier.weight(1f).padding(horizontal = sc.d(26))) { bar() }
        Text(formatSeekTime(timeline.duration), color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(25),
            letterSpacing = sc.s(0), maxLines = 1)
    }
}

/**
 * Un bouton de la rangee. SQUARE : les carres a bordure des cotes ; BARE : les icones nues du
 * transport ; PRIMARY : le grand anneau dore de lecture / pause. `active` = son menu est ouvert.
 */
@Composable
private fun IrisCtlButton(
    sc: IrisScale,
    icon: ImageVector,
    focusRequester: FocusRequester,
    style: IrisCtlStyle,
    badge: String? = null,
    active: Boolean = false,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val lit = focused || active
    val shape = if (style == IrisCtlStyle.SQUARE) RoundedCornerShape(sc.d(16)) else CircleShape
    val width = when (style) { IrisCtlStyle.SQUARE -> 78; IrisCtlStyle.BARE -> 76; IrisCtlStyle.PRIMARY -> 108 }
    val height = when (style) { IrisCtlStyle.SQUARE -> 66; IrisCtlStyle.BARE -> 76; IrisCtlStyle.PRIMARY -> 108 }
    Box(
        Modifier
            .focusRequester(focusRequester)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .irisFocusable(onClick)
            .graphicsLayer { val s = 1f + 0.06f * p; scaleX = s; scaleY = s }
            .width(sc.d(width)).height(sc.d(height))
            .irisHalo(theme.accent, {
                theme.halo * (if (style == IrisCtlStyle.PRIMARY) 0.45f + 0.55f * p else p)
            }, if (style == IrisCtlStyle.SQUARE) sc.d(16) else sc.d(height / 2), sc.d(24))
            .clip(shape)
            .background(
                when {
                    style == IrisCtlStyle.BARE && !focused -> Color.Transparent
                    focused -> Color.Black.copy(alpha = .6f)
                    else -> Color.Black.copy(alpha = .38f)
                }
            )
            .then(
                when {
                    focused -> Modifier.border(sc.d(3) * theme.border, theme.focusBorder, shape)
                    style == IrisCtlStyle.PRIMARY -> Modifier.border(sc.d(3.5f), theme.accent, shape)
                    active -> Modifier.border(sc.d(2), theme.accent, shape)
                    style == IrisCtlStyle.SQUARE -> Modifier.border(sc.d(1.5f), Color.White.copy(alpha = .2f), shape)
                    else -> Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        val ink = if (lit || style == IrisCtlStyle.PRIMARY) theme.accentLight else IrisColors.t1
        val iconSize = when (style) {
            IrisCtlStyle.SQUARE -> 34
            IrisCtlStyle.BARE -> if (badge != null) 50 else 40
            IrisCtlStyle.PRIMARY -> 46
        }
        Icon(icon, null, Modifier.size(sc.d(iconSize)), tint = ink)
        if (badge != null) Text(badge, color = ink, fontFamily = IrisFont, fontSize = sc.s(16),
            fontWeight = FontWeight.SemiBold, letterSpacing = sc.s(0), maxLines = 1,
            modifier = Modifier.padding(top = sc.d(2)))
    }
}
