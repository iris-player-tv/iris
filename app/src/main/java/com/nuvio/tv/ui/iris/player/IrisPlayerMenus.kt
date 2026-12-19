package com.nuvio.tv.ui.iris.player

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.core.player.thumbnail.SeekThumbnails
import com.nuvio.tv.data.local.PlayerControlAction
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.irisFocusProgress
import com.nuvio.tv.ui.iris.irisFocusable
import com.nuvio.tv.ui.iris.irisHalo
import com.nuvio.tv.ui.iris.s
import com.nuvio.tv.ui.screens.player.AspectMode
import com.nuvio.tv.ui.screens.player.PLAYBACK_SPEEDS
import com.nuvio.tv.ui.screens.player.PlayerChapter
import com.nuvio.tv.ui.screens.player.PlayerEvent
import com.nuvio.tv.ui.screens.player.PlayerUiState
import com.nuvio.tv.ui.screens.player.PlayerViewModel
import com.nuvio.tv.ui.screens.player.TrackInfo
import com.nuvio.tv.ui.screens.player.aspectModeLabel
import com.nuvio.tv.ui.screens.player.chapterLabel
import com.nuvio.tv.ui.screens.player.expandSourceFilteredStreamsIfNeeded
import com.nuvio.tv.ui.screens.player.findCurrentStreamIndex
import com.nuvio.tv.ui.screens.player.formatSeekTime
import com.nuvio.tv.ui.screens.player.loadSourceStreams
import com.nuvio.tv.ui.screens.player.nextAspectMode
import com.nuvio.tv.ui.screens.player.playerControlIcon
import com.nuvio.tv.ui.screens.player.playerControlLabel
import com.nuvio.tv.ui.screens.player.seekThumbnailPainter
import java.util.Locale

/*
 * Les menus du lecteur d'Iris (maquette 11b). Ils sont a nous : leur dessin, leur pile, leur
 * fermeture par Retour. Ce qu'ils montrent et ce qu'ils declenchent est a Arc : les pistes, les
 * sous-titres, le format, les sources, les infos de flux, la vitesse. On n'ouvre JAMAIS le panneau
 * d'Arc pour ces six-la : ouvrir son drapeau ferait disparaitre nos commandes et dessinerait le sien.
 * Les actions rares (episodes, statistiques, moteur, lecteur externe, regarder ensemble, signaler,
 * style et synchro des sous-titres) ouvrent en revanche l'ecran d'Arc, tel quel.
 */

internal enum class IrisPanel { MENU, AUDIO, VIDEO, SUBTITLES, MORE_SUBTITLES, ASPECT, INFO, SOURCES, SETTINGS, SPEED }

internal class IrisMenuRow(
    val label: String,
    val icon: ImageVector? = null,
    val value: String? = null,
    val sub: String? = null,
    val checked: Boolean = false,
    val chevron: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit = {}
)

/** Ce que les menus demandent a l'overlay : empiler, tout fermer, passer la main a Arc. */
internal class IrisMenuNav(
    val push: (IrisPanel) -> Unit,
    val closeAll: () -> Unit,
    val arcAction: (PlayerControlAction) -> Unit,
    val arcEvent: (PlayerEvent) -> Unit,
    val interaction: () -> Unit
)

@Composable
internal fun IrisPanelHost(
    sc: IrisScale,
    panel: IrisPanel,
    returnTo: IrisPanel?,
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    available: Set<PlayerControlAction>,
    playing: Boolean,
    nav: IrisMenuNav,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val select: (PlayerEvent) -> Unit = { e -> viewModel.onEvent(e); nav.closeAll() }
    var onFocusIndex: (Int) -> Unit = {}
    val title: String?
    val rows: List<IrisMenuRow>
    when (panel) {
        IrisPanel.MENU -> {
            title = null
            rows = buildList {
                add(IrisMenuRow(stringResource(R.string.iris_player_menu_audio), IrisIcons.Volume,
                    value = audioValue(state), chevron = true) { nav.push(IrisPanel.AUDIO) })
                // Seulement quand le fichier a plusieurs pistes video (ExoPlayer ; MPV n'est pas concerne).
                val videoTracks = irisVideoTracks(viewModel.exoPlayer)
                if (videoTracks.size > 1) {
                    add(IrisMenuRow(stringResource(R.string.iris_player_menu_video), IrisIcons.Film,
                        value = videoTracks.firstOrNull { it.selected }?.label, chevron = true) { nav.push(IrisPanel.VIDEO) })
                }
                add(IrisMenuRow(stringResource(R.string.iris_player_menu_subtitles), IrisIcons.Captions,
                    value = subtitleValue(state, stringResource(R.string.iris_player_subs_off)), chevron = true) {
                    nav.push(IrisPanel.SUBTITLES)
                })
                add(IrisMenuRow(stringResource(R.string.iris_player_menu_aspect), IrisIcons.Aspect,
                    value = aspectValue(state) { context.getString(it) }, chevron = true) { nav.push(IrisPanel.ASPECT) })
                add(IrisMenuRow(stringResource(R.string.iris_player_menu_info), IrisIcons.Info, chevron = true) {
                    nav.push(IrisPanel.INFO)
                })
                if (PlayerControlAction.SOURCES in available) {
                    add(IrisMenuRow(stringResource(R.string.iris_player_menu_source), IrisIcons.Layers,
                        value = sourceValue(state), chevron = true) { nav.push(IrisPanel.SOURCES) })
                }
                add(IrisMenuRow(stringResource(R.string.iris_player_menu_settings), IrisIcons.Settings, chevron = true) {
                    nav.push(IrisPanel.SETTINGS)
                })
            }
        }
        IrisPanel.SETTINGS -> {
            title = stringResource(R.string.iris_player_menu_settings)
            val arcRows = listOf(
                PlayerControlAction.EPISODES, PlayerControlAction.RESTART, PlayerControlAction.STATS,
                PlayerControlAction.ENGINE, PlayerControlAction.EXTERNAL, PlayerControlAction.WATCH_PARTY,
                PlayerControlAction.REPORT
            ).filter { it in available }
            val arcLabels = arcRows.map { playerControlLabel(it) }
            rows = buildList {
                if (PlayerControlAction.SPEED in available) {
                    add(IrisMenuRow(stringResource(R.string.iris_player_speed), IrisIcons.Gauge,
                        value = speedLabel(state.playbackSpeed), chevron = true) { nav.push(IrisPanel.SPEED) })
                }
                arcRows.forEachIndexed { i, action ->
                    add(IrisMenuRow(arcLabels[i], playerControlIcon(action, playing)) { nav.arcAction(action) })
                }
            }
        }
        IrisPanel.AUDIO -> {
            title = stringResource(R.string.iris_player_menu_audio)
            val tracks = state.serverAudioTracks.ifEmpty { state.audioTracks }
            val selected = state.serverAudioTracks.firstOrNull { it.isSelected }?.index ?: state.selectedAudioTrackIndex
            val version = streamVersion(state)
            rows = tracks.map { t ->
                IrisMenuRow(trackName(t, version), sub = trackDetail(t), checked = t.isSelected || t.index == selected) {
                    select(PlayerEvent.OnSelectAudioTrack(t.index))
                }
            }
        }
        IrisPanel.VIDEO -> {
            title = stringResource(R.string.iris_player_menu_video)
            val player = viewModel.exoPlayer
            rows = irisVideoTracks(player, stringResource(R.string.iris_player_video_unsupported)).map { t ->
                IrisMenuRow(t.label, sub = t.detail, checked = t.selected) {
                    player?.let { selectIrisVideoTrack(it, t) }
                    nav.closeAll()
                }
            }
        }
        IrisPanel.SUBTITLES -> {
            title = stringResource(R.string.iris_player_menu_subtitles)
            val tracks = state.serverSubtitleTracks.ifEmpty { state.subtitleTracks }
            val addon = state.selectedAddonSubtitle
            val noneSelected = addon == null && tracks.none { it.isSelected || it.index == state.selectedSubtitleTrackIndex }
            val loadingLabel = stringResource(R.string.iris_player_subs_loading)
            val insideLabel = stringResource(R.string.iris_player_subs_inside)
            val moreLabel = stringResource(R.string.iris_player_subs_more, state.addonSubtitles.size)
            val tucked = irisSubtitlesTuckedAway(tracks.map { it.language }, state.addonSubtitles)
            rows = buildList {
                add(IrisMenuRow(stringResource(R.string.iris_player_subs_off), checked = noneSelected) {
                    select(PlayerEvent.OnDisableSubtitlesQuietly)
                })
                tracks.forEach { t ->
                    add(IrisMenuRow(t.name, sub = listOfNotNull(insideLabel.takeIf { tucked }, trackDetail(t)).joinToString("  ·  ").ifBlank { null },
                        checked = addon == null && (t.isSelected || t.index == state.selectedSubtitleTrackIndex)) {
                        select(PlayerEvent.OnSelectSubtitleTrack(t.index, openPanel = false))
                    })
                }
                if (tucked) add(IrisMenuRow(moreLabel, value = addon?.getDisplayLanguage(), chevron = true) { nav.push(IrisPanel.MORE_SUBTITLES) })
                else state.addonSubtitles.forEach { sub -> add(internetSubtitleRow(sub, addon, select)) }
                if (state.isLoadingAddonSubtitles) add(IrisMenuRow(loadingLabel, enabled = false))
                add(IrisMenuRow(stringResource(R.string.iris_player_subs_style), IrisIcons.Palette) {
                    nav.arcEvent(PlayerEvent.OnOpenSubtitleStylePanel)
                })
                add(IrisMenuRow(stringResource(R.string.iris_player_subs_sync), IrisIcons.Sliders) {
                    nav.arcEvent(PlayerEvent.OnShowSubtitleTimingDialog)
                })
            }
        }
        IrisPanel.MORE_SUBTITLES -> {
            title = stringResource(R.string.iris_player_subs_more, state.addonSubtitles.size)
            rows = state.addonSubtitles.map { sub -> internetSubtitleRow(sub, state.selectedAddonSubtitle, select) }
        }
        IrisPanel.ASPECT -> {
            title = stringResource(R.string.iris_player_menu_aspect)
            rows = if (state.tunnelingEnabled) {
                // En lecture tunnelisee, Arc ne connait que deux etats : image d'origine ou remplie.
                listOf(false to AspectMode.ORIGINAL, true to AspectMode.FULL_SCREEN).map { (fill, mode) ->
                    IrisMenuRow(aspectModeLabel(mode) { context.getString(it) }, checked = state.tunneledSurfaceFill == fill) {
                        if (state.tunneledSurfaceFill != fill) viewModel.onEvent(PlayerEvent.OnToggleAspectRatio)
                        nav.closeAll()
                    }
                }
            } else {
                AspectMode.entries.map { mode ->
                    IrisMenuRow(aspectModeLabel(mode) { context.getString(it) }, checked = state.aspectMode == mode) {
                        // Arc ne sait que passer au mode suivant : on avance jusqu'a celui choisi.
                        var current = state.aspectMode
                        var guard = 0
                        while (current != mode && guard++ < AspectMode.entries.size) {
                            viewModel.onEvent(PlayerEvent.OnToggleAspectRatio)
                            current = nextAspectMode(current)
                        }
                        nav.closeAll()
                    }
                }
            }
        }
        IrisPanel.INFO -> {
            title = stringResource(R.string.iris_player_menu_info)
            val d = state.streamInfoData
            val labels = listOf(
                stringResource(R.string.iris_player_info_source), stringResource(R.string.iris_player_info_file),
                stringResource(R.string.iris_player_info_size), stringResource(R.string.iris_player_info_video),
                stringResource(R.string.iris_player_info_bitrate), stringResource(R.string.iris_player_info_audio),
                stringResource(R.string.iris_player_menu_subtitles), stringResource(R.string.iris_player_info_engine)
            )
            val values = listOf(
                d?.addonName ?: state.currentStreamAddonName,
                d?.filename,
                d?.fileSize?.let(::formatSize),
                d?.let { videoLine(it.videoCodec, it.videoWidth, it.videoHeight, it.videoFrameRate) },
                (d?.videoBitrate ?: d?.fileBitrate)?.takeIf { it > 0 }?.let { String.format(Locale.getDefault(), "%.1f Mb/s", it / 1_000_000f) },
                d?.let { listOfNotNull(it.audioCodec, it.audioChannels, it.audioLanguage).filter { s -> s.isNotBlank() }.joinToString(" · ").ifBlank { null } },
                d?.let { listOfNotNull(it.subtitleName ?: it.subtitleLanguage, it.subtitleCodec).filter { s -> s.isNotBlank() }.joinToString(" · ").ifBlank { null } },
                d?.playerEngine
            )
            rows = labels.indices.mapNotNull { i ->
                val v = values[i]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                // Le nom de fichier est long : il passe sous le libelle, sur deux lignes.
                if (i == 1) IrisMenuRow(labels[i], sub = v) else IrisMenuRow(labels[i], value = v)
            }
        }
        IrisPanel.SOURCES -> {
            title = stringResource(R.string.iris_player_menu_source)
            LaunchedEffect(Unit) { viewModel.controller.loadSourceStreams(forceRefresh = false) }
            val streams = state.sourceFilteredStreams
            val currentIndex = remember(streams, state.currentStreamUrl) {
                findCurrentStreamIndex(
                    streams, state.currentStreamInfoHash, state.currentStreamFileIdx, state.currentStreamAddonName,
                    state.currentStreamUrl, state.currentStreamName, state.currentStreamDescription,
                    viewModel.playerStreamFilename()
                )
            }
            val loading = stringResource(R.string.iris_player_sources_loading)
            val none = stringResource(R.string.iris_player_sources_none)
            rows = when {
                streams.isEmpty() && state.isLoadingSourceStreams -> listOf(IrisMenuRow(loading, enabled = false))
                streams.isEmpty() -> listOf(IrisMenuRow(state.sourceStreamsError ?: none, enabled = false))
                else -> streams.mapIndexed { i, stream ->
                    val lines = listOfNotNull(stream.name, stream.title, stream.description)
                        .flatMap { it.lines() }.map { it.trim() }.filter { it.isNotEmpty() }
                    IrisMenuRow(
                        label = stream.addonName.ifBlank { lines.firstOrNull() ?: "" },
                        sub = lines.joinToString("  ").ifBlank { null },
                        value = stream.behaviorHints?.videoSize?.takeIf { it > 0 }?.let(::formatSize),
                        checked = i == currentIndex
                    ) { select(PlayerEvent.OnSourceStreamSelected(stream)) }
                }
            }
            onFocusIndex = { i -> if (i >= streams.size - 4) viewModel.controller.expandSourceFilteredStreamsIfNeeded() }
        }
        IrisPanel.SPEED -> {
            title = stringResource(R.string.iris_player_speed)
            rows = PLAYBACK_SPEEDS.map { speed ->
                IrisMenuRow(speedLabel(speed), checked = speed == state.playbackSpeed) {
                    select(PlayerEvent.OnSetPlaybackSpeed(speed))
                }
            }
        }
    }
    val moreLabel = stringResource(R.string.iris_player_subs_more, state.addonSubtitles.size)
    val initial = when {
        panel == IrisPanel.MENU && returnTo != null -> rows.indexOfFirst { it.label == menuLabelOf(returnTo) }
        panel == IrisPanel.SUBTITLES && returnTo == IrisPanel.MORE_SUBTITLES -> rows.indexOfFirst { it.label == moreLabel }
        else -> rows.indexOfFirst { it.checked }
    }.coerceAtLeast(0)
    IrisMenuPanel(sc, title, rows, initial, nav.interaction, onFocusIndex, modifier)
}

private fun internetSubtitleRow(
    sub: com.nuvio.tv.domain.model.Subtitle,
    selected: com.nuvio.tv.domain.model.Subtitle?,
    select: (PlayerEvent) -> Unit
) = IrisMenuRow(
    sub.getDisplayLanguage(),
    sub = listOfNotNull(sub.label?.takeIf { it.isNotBlank() }, sub.addonName.takeIf { it.isNotBlank() }).joinToString("  ·  ").ifBlank { null },
    checked = selected != null && selected.id == sub.id && selected.url == sub.url
) { select(PlayerEvent.OnSelectAddonSubtitle(sub, openPanel = false)) }

@Composable
private fun menuLabelOf(panel: IrisPanel): String? = when (panel) {
    IrisPanel.AUDIO -> stringResource(R.string.iris_player_menu_audio)
    IrisPanel.VIDEO -> stringResource(R.string.iris_player_menu_video)
    IrisPanel.SUBTITLES -> stringResource(R.string.iris_player_menu_subtitles)
    IrisPanel.ASPECT -> stringResource(R.string.iris_player_menu_aspect)
    IrisPanel.INFO -> stringResource(R.string.iris_player_menu_info)
    IrisPanel.SOURCES -> stringResource(R.string.iris_player_menu_source)
    IrisPanel.SETTINGS -> stringResource(R.string.iris_player_menu_settings)
    else -> null
}

/** La carte des menus : un titre facultatif, une liste, le focus garde a l'interieur. */
@Composable
private fun IrisMenuPanel(
    sc: IrisScale,
    title: String?,
    rows: List<IrisMenuRow>,
    initialIndex: Int,
    onInteraction: () -> Unit,
    onFocusIndex: (Int) -> Unit,
    modifier: Modifier
) {
    val shape = RoundedCornerShape(sc.d(24))
    val listState = rememberLazyListState()
    val first = remember { FocusRequester() }
    var focusedIndex by remember { mutableIntStateOf(initialIndex) }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) {
        if (initialIndex > 0) listState.scrollToItem(initialIndex)
        withFrameNanos { }; withFrameNanos { }
        runCatching { first.requestFocus() }
    }
    Column(
        modifier
            .width(sc.d(600))
            .clip(shape)
            .background(Color(0xF0101012))
            .border(sc.d(1.5f), Color.White.copy(alpha = .10f), shape)
            .padding(sc.d(14))
            .onPreviewKeyEvent { e ->
                val n = e.nativeKeyEvent
                if (n.action != AndroidKeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                onInteraction()
                // Le focus reste dans le menu : ni a gauche, ni a droite, ni au-dela des bords.
                // Haut et Bas sont deplaces ici : sinon le lecteur d'Arc enverrait Haut sur sa barre.
                when (n.keyCode) {
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT, AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> true
                    AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                        if (focusedIndex > 0) focusManager.moveFocus(FocusDirection.Up)
                        true
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (focusedIndex < rows.lastIndex) focusManager.moveFocus(FocusDirection.Down)
                        true
                    }
                    else -> false
                }
            }
    ) {
        if (title != null) {
            Row(Modifier.padding(start = sc.d(14), top = sc.d(6), bottom = sc.d(10)),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(IrisIcons.ChevronRight, null, Modifier.size(sc.d(22)).padding(end = sc.d(2))
                    .graphicsLayer { rotationZ = 180f }, tint = IrisColors.t2)
                Text(title, color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(22),
                    letterSpacing = sc.s(0), maxLines = 1, modifier = Modifier.padding(start = sc.d(8)))
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.heightIn(max = sc.d(560)),
            verticalArrangement = Arrangement.spacedBy(sc.d(4)),
            contentPadding = PaddingValues(vertical = sc.d(2))
        ) {
            itemsIndexed(rows) { i, row ->
                IrisMenuItem(sc, row, if (i == initialIndex) first else null) {
                    focusedIndex = i
                    onFocusIndex(i)
                }
            }
        }
    }
}

@Composable
private fun IrisMenuItem(sc: IrisScale, row: IrisMenuRow, focusRequester: FocusRequester?, onFocused: () -> Unit) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(14))
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .irisFocusable({ if (row.enabled) row.onClick() })
            .heightIn(min = sc.d(if (row.sub != null) 84 else 68))
            .irisHalo(theme.accent, { theme.halo * 0.6f * p }, sc.d(14), sc.d(14))
            .clip(shape)
            .background(if (focused) Color.White.copy(alpha = .07f) else Color.Transparent)
            .then(if (focused) Modifier.border(sc.d(2.5f) * theme.border, theme.focusBorder, shape) else Modifier)
            .padding(horizontal = sc.d(20), vertical = sc.d(10)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(sc.d(18))
    ) {
        val ink = when {
            !row.enabled -> IrisColors.t3
            focused -> theme.accentLight
            else -> IrisColors.t1
        }
        if (row.icon != null) Icon(row.icon, null, Modifier.size(sc.d(32)), tint = ink)
        Column(Modifier.weight(1f)) {
            Text(row.label, color = if (row.enabled) IrisColors.t1 else IrisColors.t3, fontFamily = IrisFont,
                fontSize = sc.s(25), fontWeight = if (row.checked) FontWeight.SemiBold else FontWeight.Normal,
                letterSpacing = sc.s(0), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (row.sub != null) Text(row.sub, color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(19),
                lineHeight = sc.s(25), letterSpacing = sc.s(0), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (row.value != null) Text(row.value, color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(21),
            letterSpacing = sc.s(0), maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = sc.d(270)))
        if (row.checked) Icon(IrisIcons.Check, null, Modifier.size(sc.d(26)), tint = theme.accent)
        if (row.chevron) Icon(IrisIcons.ChevronRight, null, Modifier.size(sc.d(24)), tint = IrisColors.t2)
    }
}

/**
 * La rangee des chapitres, sous les commandes (maquette 11b). Les vignettes sont celles qu'Arc
 * fabrique deja pour la barre ; sans vignette, le fond du titre. Les titres sont ceux du fichier.
 */
@Composable
internal fun IrisChaptersRow(
    sc: IrisScale,
    chapters: List<PlayerChapter>,
    currentIndex: Int,
    backdrop: String?,
    firstFocus: FocusRequester,
    upFocus: FocusRequester,
    onInteraction: () -> Unit,
    onSelect: (PlayerChapter) -> Unit
) {
    val listState = rememberLazyListState()
    val start = currentIndex.coerceIn(0, (chapters.size - 1).coerceAtLeast(0))
    var focusedIndex by remember { mutableIntStateOf(start) }
    LaunchedEffect(Unit) {
        if (start > 0) listState.scrollToItem(start)
        withFrameNanos { }; withFrameNanos { }
        runCatching { firstFocus.requestFocus() }
    }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = sc.d(14))) {
            Icon(IrisIcons.ChevronRight, null, Modifier.size(sc.d(24)).graphicsLayer { rotationZ = -90f }, tint = IrisColors.t1)
            Text(stringResource(R.string.iris_player_chapters), color = IrisColors.t1, fontFamily = IrisFont,
                fontSize = sc.s(25), letterSpacing = sc.s(0), modifier = Modifier.padding(start = sc.d(12)))
        }
        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(sc.d(22)),
            modifier = Modifier.onPreviewKeyEvent { e ->
                val n = e.nativeKeyEvent
                if (n.action != AndroidKeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                onInteraction()
                when (n.keyCode) {
                    AndroidKeyEvent.KEYCODE_DPAD_DOWN -> true
                    AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                        runCatching { upFocus.requestFocus() }
                        true
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> focusedIndex <= 0
                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> focusedIndex >= chapters.lastIndex
                    else -> false
                }
            }
        ) {
            itemsIndexed(chapters) { i, chapter ->
                IrisChapterCard(sc, chapter, i == currentIndex, backdrop,
                    if (i == start) firstFocus else null, upFocus,
                    onFocused = { focusedIndex = i }, onClick = { onSelect(chapter) })
            }
        }
    }
}

@Composable
private fun IrisChapterCard(
    sc: IrisScale,
    chapter: PlayerChapter,
    current: Boolean,
    backdrop: String?,
    focusRequester: FocusRequester?,
    upFocus: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(16))
    var painter by remember(chapter.startMs) { mutableStateOf<Painter?>(null) }
    if (painter == null) {
        val tick by SeekThumbnails.tick
        LaunchedEffect(chapter.startMs, tick) {
            painter = seekThumbnailPainter(SeekThumbnails.tileFor(chapter.startMs))
        }
    }
    Box(
        Modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .focusProperties { up = upFocus }
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .irisFocusable(onClick)
            .width(sc.d(342)).height(sc.d(130))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(16), sc.d(18))
            .clip(shape)
            .background(IrisColors.card)
            .border(
                if (focused) sc.d(3) * theme.border else sc.d(1.5f),
                if (focused) theme.focusBorder else Color.White.copy(alpha = .14f),
                shape
            )
    ) {
        val thumb = painter
        if (thumb != null) {
            Image(thumb, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else if (backdrop != null) {
            AsyncImage(model = backdrop, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize())
        }
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .82f)))))
        Column(Modifier.align(Alignment.BottomStart).padding(start = sc.d(18), bottom = sc.d(12), end = sc.d(40))) {
            Text(chapterLabel(chapter), color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(21),
                fontWeight = FontWeight.Medium, letterSpacing = sc.s(0), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(formatSeekTime(chapter.startMs), color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(18),
                letterSpacing = sc.s(0), maxLines = 1)
        }
        if (current) Icon(IrisIcons.Play, null, Modifier.align(Alignment.BottomEnd)
            .padding(end = sc.d(14), bottom = sc.d(14)).size(sc.d(22)), tint = IrisColors.t1)
    }
}

// ---- Les valeurs affichees a droite des lignes du menu ----

internal fun trackDetail(t: TrackInfo): String? {
    val codec = (t.codecDetail ?: t.codec)?.takeIf { it.isNotBlank() }
    // Le nom fourni par le lecteur contient souvent deja le codec (« Audio 1 (AAC Mono) ») :
    // le repeter donnait « Audio 1 (AAC Mono) (AAC Mono) ».
    if (codec != null && t.name.contains(codec, ignoreCase = true)) return null
    return listOfNotNull(codec, channelsLabel(t.channelCount)).joinToString(" ").ifBlank { null }
}

private fun channelsLabel(count: Int?): String? = when (count) {
    null, 0 -> null
    1 -> "Mono"
    2 -> "2.0"
    6 -> "5.1"
    8 -> "7.1"
    else -> "${count}ch"
}

private fun audioValue(state: PlayerUiState): String? {
    val tracks = state.serverAudioTracks.ifEmpty { state.audioTracks }
    val t = tracks.firstOrNull { it.isSelected } ?: tracks.firstOrNull { it.index == state.selectedAudioTrackIndex }
        ?: return null
    val detail = trackDetail(t)
    val name = trackName(t, streamVersion(state))
    return if (detail != null) "$name ($detail)" else name
}

/** La version annoncee par le lien lance (la meme lecture que la page des sources). */
private fun streamVersion(state: PlayerUiState): com.nuvio.tv.core.iris.IrisAudioVersion? {
    val text = listOfNotNull(state.currentStreamName, state.currentStreamDescription).joinToString("\n")
    if (text.isBlank()) return null
    val verified = com.nuvio.tv.core.iris.IrisVersionReader.tracksVerified(state.currentStreamAddonName, text)
    return com.nuvio.tv.core.iris.IrisVersionReader.read(text, flagsAreTracks = verified)
}

/**
 * Le nom d'une piste, precede de VFF / VFQ / VFI quand c'est une piste francaise et qu'on sait
 * laquelle. La piste qui se nomme elle-meme (« VFQ », « Quebec », langue fr-CA) a raison sur le
 * nom du fichier ; sinon on reprend l'etiquette du lien -- sauf pour un fichier VFF + VFQ, ou
 * rien ne dit quelle piste est laquelle : on n'invente pas.
 */
internal fun trackName(t: TrackInfo, version: com.nuvio.tv.core.iris.IrisAudioVersion?): String {
    val lang = t.language?.lowercase().orEmpty()
    val own = listOfNotNull(t.title, t.name).joinToString(" ")
    val french = lang.startsWith("fr") || FRENCH_WORD.containsMatchIn(own)
    if (!french) return t.name
    val tag = when {
        lang == "fr-ca" || lang == "fr_ca" || QUEBEC_WORD.containsMatchIn(own) -> "VFQ"
        FRANCE_WORD.containsMatchIn(own) -> "VFF"
        VFI_WORD.containsMatchIn(own) -> "VFI"
        version == com.nuvio.tv.core.iris.IrisAudioVersion.VFF -> "VFF"
        version == com.nuvio.tv.core.iris.IrisAudioVersion.VFQ -> "VFQ"
        version == com.nuvio.tv.core.iris.IrisAudioVersion.VFI -> "VFI"
        else -> null
    } ?: return t.name
    return if (t.name.contains(tag, ignoreCase = true)) t.name else "$tag · ${t.name}"
}

private val FRENCH_WORD = Regex("\\b(fran[cç]ais|french|vf[fqi]?)\\b", RegexOption.IGNORE_CASE)
private val QUEBEC_WORD = Regex("\\b(vfq|qu[eé]b[eé]c(ois)?|canad(a|ien))\\b", RegexOption.IGNORE_CASE)
private val FRANCE_WORD = Regex("\\b(vff|truefrench|france)\\b", RegexOption.IGNORE_CASE)
private val VFI_WORD = Regex("\\bvfi\\b", RegexOption.IGNORE_CASE)

private fun subtitleValue(state: PlayerUiState, off: String): String {
    state.selectedAddonSubtitle?.let { return it.getDisplayLanguage() }
    val tracks = state.serverSubtitleTracks.ifEmpty { state.subtitleTracks }
    return tracks.firstOrNull { it.isSelected || it.index == state.selectedSubtitleTrackIndex }?.name ?: off
}

private fun aspectValue(state: PlayerUiState, getString: (Int) -> String): String =
    if (state.tunnelingEnabled) {
        aspectModeLabel(if (state.tunneledSurfaceFill) AspectMode.FULL_SCREEN else AspectMode.ORIGINAL, getString)
    } else aspectModeLabel(state.aspectMode, getString)

private val SOURCE_KINDS = listOf(
    Regex("""\bremux\b""", RegexOption.IGNORE_CASE) to "REMUX",
    Regex("""\bweb[ ._-]?dl\b""", RegexOption.IGNORE_CASE) to "WEB-DL",
    Regex("""\bweb[ ._-]?rip\b""", RegexOption.IGNORE_CASE) to "WEBRip",
    Regex("""\bblu[ ._-]?ray\b|\bbdrip\b""", RegexOption.IGNORE_CASE) to "Blu-ray",
    Regex("""\bhdtv\b""", RegexOption.IGNORE_CASE) to "HDTV"
)

private fun sourceValue(state: PlayerUiState): String? {
    val text = listOfNotNull(state.streamInfoData?.filename, state.currentStreamName, state.currentStreamDescription)
        .joinToString(" ")
    val kind = SOURCE_KINDS.firstOrNull { it.first.containsMatchIn(text) }?.second
    val size = state.streamInfoData?.fileSize?.takeIf { it > 0 }?.let(::formatSize)
    return listOfNotNull(kind, size).joinToString(" · ").ifBlank { null }
}

internal fun formatSize(bytes: Long): String {
    val gb = bytes / 1_000_000_000.0
    return if (gb >= 1) String.format(Locale.getDefault(), "%.1f Go", gb)
    else String.format(Locale.getDefault(), "%.0f Mo", bytes / 1_000_000.0)
}

private fun speedLabel(speed: Float): String =
    if (speed % 1f == 0f) "${speed.toInt()}×" else String.format(Locale.getDefault(), "%s×", speed.toString().trimEnd('0'))

private fun videoLine(codec: String?, width: Int?, height: Int?, fps: Float?): String? {
    val w = width ?: 0
    val h = height ?: 0
    val res = when {
        w >= 3200 || h >= 2000 -> "4K"
        w >= 1800 || h >= 1000 -> "1080p"
        w >= 1200 || h >= 700 -> "720p"
        w > 0 && h > 0 -> "${w}×$h"
        else -> null
    }
    val rate = fps?.takeIf { it > 0f }?.let { String.format(Locale.getDefault(), "%.3f i/s", it).replace(Regex("[.,]?0+ i/s$"), " i/s") }
    return listOfNotNull(codec?.takeIf { it.isNotBlank() }, res, rate).joinToString(" · ").ifBlank { null }
}
