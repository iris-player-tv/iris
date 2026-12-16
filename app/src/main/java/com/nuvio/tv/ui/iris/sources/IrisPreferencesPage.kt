package com.nuvio.tv.ui.iris.sources

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.core.iris.IrisAudioVersion
import com.nuvio.tv.core.iris.IrisAudioWish
import com.nuvio.tv.core.iris.IrisHdrWish
import com.nuvio.tv.core.iris.IrisLanguagePreferences
import com.nuvio.tv.core.iris.IrisTitleKind
import com.nuvio.tv.core.iris.IrisTitlePrefs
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
import com.nuvio.tv.ui.v2.components.V2Wordmark

/** Les valeurs proposees, dans l'ordre ou les fleches les font defiler. */
internal val IRIS_PREF_HEIGHTS = listOf(0, 720, 1080, 2160)
internal val IRIS_PREF_SIZES = listOf(0, 10, 15, 20, 25, 30, 40, 50, 60, 80)

@Composable
internal fun irisMinQualityLabel(height: Int): String = when {
    height <= 0 -> stringResource(R.string.iris_prefs_none)
    height >= 2160 -> "4K"
    else -> "${height}p"
}

@Composable
internal fun irisHdrLabel(wish: IrisHdrWish): String = when (wish) {
    IrisHdrWish.ANY -> stringResource(R.string.iris_prefs_any)
    IrisHdrWish.ANY_HDR -> stringResource(R.string.iris_prefs_hdr_any)
    IrisHdrWish.DOLBY_VISION -> "Dolby Vision"
    IrisHdrWish.HDR10 -> "HDR10"
    IrisHdrWish.SDR -> "SDR"
}

@Composable
internal fun irisAudioLabel(wish: IrisAudioWish): String = when (wish) {
    IrisAudioWish.ANY -> stringResource(R.string.iris_prefs_any)
    IrisAudioWish.SURROUND -> stringResource(R.string.iris_prefs_audio_surround)
    IrisAudioWish.ATMOS_TRUEHD -> "Atmos / TrueHD"
    IrisAudioWish.DOLBY_DIGITAL -> "Dolby Digital"
    IrisAudioWish.DTS -> "DTS"
}

@Composable
internal fun irisSizeLabel(gb: Int): String =
    if (gb <= 0) stringResource(R.string.iris_prefs_unlimited) else stringResource(R.string.iris_prefs_gb, gb)

@Composable
internal fun irisKindLabel(kind: IrisTitleKind): String = stringResource(
    when (kind) {
        IrisTitleKind.MOVIE -> R.string.iris_prefs_kind_movie
        IrisTitleKind.SERIES -> R.string.iris_prefs_kind_series
        IrisTitleKind.ANIME -> R.string.iris_prefs_kind_anime
    }
)

/** La valeur voisine, en bouclant. */
internal fun <T> List<T>.stepFrom(current: T, delta: Int): T =
    get((indexOf(current).coerceAtLeast(0) + delta).mod(size))

/**
 * « MES PREFERENCES » EN DETAIL -- maquette du 15/12, ouverte depuis le panneau de Precision.
 *
 * A gauche le genre (films, series, animes : chacun ses reglages), au centre l'ordre des
 * langues, a droite qualite, HDR, audio et taille. Rien n'est ecrit avant « Enregistrer » ;
 * Retour (le bouton ou la touche) ferme sans rien changer.
 *
 * A la telecommande :
 *  - une langue : OK la prend, Haut / Bas la deplacent, OK ou Retour la posent ;
 *    « Deplacer » prend la derniere langue visitee ;
 *  - un reglage de droite : Gauche / Droite changent la valeur, OK passe a la suivante ;
 *    Bas mene aux boutons du bas.
 */
@Composable
internal fun IrisPreferencesPage(sc: IrisScale, onClose: () -> Unit) {
    val context = LocalContext.current
    var draft by remember { mutableStateOf(IrisLanguagePreferences.titlePrefs.value) }
    var genre by remember { mutableStateOf(IrisLanguagePreferences.kind) }
    var moving by remember { mutableStateOf<IrisAudioVersion?>(null) }
    var lastLanguage by remember { mutableStateOf<IrisAudioVersion?>(null) }
    val genreFocus = remember { IrisTitleKind.entries.associateWith { FocusRequester() } }
    val languageFocus = remember { IrisAudioVersion.entries.associateWith { FocusRequester() } }

    val prefs = draft[genre] ?: IrisTitlePrefs()
    val order = IrisLanguagePreferences.mainOrder(prefs)
    fun update(next: IrisTitlePrefs) { draft = draft + (genre to next) }
    fun move(version: IrisAudioVersion, delta: Int) {
        val index = order.indexOf(version)
        val target = index + delta
        if (index < 0 || target !in order.indices) return
        val list = order.toMutableList()
        list.removeAt(index)
        list.add(target, version)
        update(prefs.copy(order = list))
    }

    LaunchedEffect(Unit) {
        repeat(2) { withFrameNanos { } }
        runCatching { genreFocus.getValue(genre).requestFocus() }
    }
    BackHandler { if (moving != null) moving = null else onClose() }

    val panel = RoundedCornerShape(sc.d(20))
    val panelBg = Color(0xFF0C0A08).copy(alpha = .86f)
    val panelBorder = Color.White.copy(alpha = .12f)
    val theme = LocalIrisTheme.current

    Box(Modifier.fillMaxSize()) {
        // En-tete : le logo, le fil d'Ariane, le titre en degrade d'accent.
        V2Wordmark(Modifier.offset(x = sc.d(62), y = sc.d(26)).height(sc.d(56)))
        Box(Modifier.offset(x = sc.d(204), y = sc.d(36)).width(sc.d(1.5f)).height(sc.d(44)).background(Color.White.copy(alpha = .35f)))
        Row(Modifier.offset(x = sc.d(256), y = sc.d(38)), verticalAlignment = Alignment.CenterVertically) {
            PrefsText(sc, stringResource(R.string.iris_prefs_crumb_sources), 27, IrisColors.t1.copy(alpha = .9f))
            Icon(IrisIcons.ChevronRight, null, Modifier.padding(horizontal = sc.d(18)).size(sc.d(24)), tint = IrisColors.t2)
            PrefsText(sc, stringResource(R.string.iris_prefs_breadcrumb), 27, IrisColors.t1.copy(alpha = .9f))
        }
        Text(
            text = stringResource(R.string.iris_prefs_title),
            modifier = Modifier.offset(x = sc.d(64), y = sc.d(98)),
            style = TextStyle(
                brush = Brush.verticalGradient(listOf(theme.accentLight, theme.accent, theme.accentDark)),
                fontFamily = IrisFont, fontWeight = FontWeight.Medium, fontSize = sc.s(80), letterSpacing = sc.s(0)
            ),
            maxLines = 1
        )
        PrefsText(
            sc, stringResource(R.string.iris_prefs_subtitle), 27, IrisColors.t1.copy(alpha = .88f),
            modifier = Modifier.offset(x = sc.d(70), y = sc.d(200))
        )

        // A gauche : le genre.
        Column(
            Modifier.offset(x = sc.d(54), y = sc.d(300)).width(sc.d(397)),
            verticalArrangement = Arrangement.spacedBy(sc.d(22))
        ) {
            IrisTitleKind.entries.forEach { kind ->
                GenreTile(
                    sc, kind, selected = kind == genre, focusRequester = genreFocus.getValue(kind),
                    onFocused = { if (genre != kind) { genre = kind; moving = null } }
                )
            }
        }

        // Au centre : l'ordre des langues.
        Column(
            Modifier.offset(x = sc.d(486), y = sc.d(277)).width(sc.d(727)).height(sc.d(633))
                .clip(panel).background(panelBg).border(sc.d(1.5f), panelBorder, panel)
                .padding(horizontal = sc.d(40), vertical = sc.d(34))
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(IrisIcons.Languages, null, Modifier.padding(top = sc.d(4)).size(sc.d(40)), tint = IrisColors.t1)
                Spacer(Modifier.width(sc.d(22)))
                Column {
                    PrefsText(sc, stringResource(R.string.iris_prefs_order_title), 34, IrisColors.t1, FontWeight.SemiBold)
                    PrefsText(sc, stringResource(R.string.iris_prefs_order_hint), 22, IrisColors.t2)
                }
            }
            Spacer(Modifier.height(sc.d(26)))
            Column(verticalArrangement = Arrangement.spacedBy(sc.d(12))) {
                order.forEach { version ->
                    key(version) {
                        LanguageRow(
                            sc = sc,
                            version = version,
                            moving = moving == version,
                            focusRequester = languageFocus.getValue(version),
                            onFocused = { lastLanguage = version },
                            onLeft = { if (moving == version) moving = null },
                            onClick = { moving = if (moving == version) null else version },
                            onMove = { delta -> move(version, delta) }
                        )
                    }
                }
            }
        }

        // A droite : qualite, HDR, audio, taille.
        Column(
            Modifier.offset(x = sc.d(1238), y = sc.d(293)).width(sc.d(635)),
            verticalArrangement = Arrangement.spacedBy(sc.d(24))
        ) {
            StepperRow(sc, IrisIcons.Monitor, null, stringResource(R.string.iris_prefs_min_quality), irisMinQualityLabel(prefs.minHeight)) {
                update(prefs.copy(minHeight = IRIS_PREF_HEIGHTS.stepFrom(prefs.minHeight, it)))
            }
            StepperRow(sc, null, "HDR", stringResource(R.string.iris_prefs_hdr), irisHdrLabel(prefs.hdr)) {
                update(prefs.copy(hdr = IrisHdrWish.entries.toList().stepFrom(prefs.hdr, it)))
            }
            StepperRow(sc, IrisIcons.AudioLines, null, stringResource(R.string.iris_prefs_audio), irisAudioLabel(prefs.audio)) {
                update(prefs.copy(audio = IrisAudioWish.entries.toList().stepFrom(prefs.audio, it)))
            }
            StepperRow(sc, IrisIcons.Database, null, stringResource(R.string.iris_prefs_max_size), irisSizeLabel(prefs.maxGb)) {
                update(prefs.copy(maxGb = IRIS_PREF_SIZES.stepFrom(prefs.maxGb, it)))
            }
        }

        // En bas : les actions.
        Row(
            Modifier.offset(x = sc.d(52), y = sc.d(954)),
            horizontalArrangement = Arrangement.spacedBy(sc.d(26))
        ) {
            IrisButton(sc, stringResource(R.string.iris_prefs_back), IrisIcons.Undo, false, onClick = onClose, height = 70, fontSize = 25)
            IrisButton(sc, stringResource(R.string.iris_prefs_save), IrisIcons.CircleCheck, false, height = 70, fontSize = 25, onClick = {
                draft.forEach { (kind, value) -> IrisLanguagePreferences.setTitlePrefs(context, kind, value) }
                onClose()
            })
            IrisButton(sc, stringResource(R.string.iris_prefs_move), IrisIcons.ArrowUpDown, false, height = 70, fontSize = 25, onClick = {
                val target = lastLanguage ?: order.first()
                moving = target
                runCatching { languageFocus.getValue(target).requestFocus() }
            })
            IrisButton(sc, stringResource(R.string.iris_prefs_reset_genre), IrisIcons.RotateCcw, false, height = 70, fontSize = 25, onClick = {
                moving = null
                update(IrisTitlePrefs())
            })
        }
    }
}

@Composable
private fun GenreTile(
    sc: IrisScale,
    kind: IrisTitleKind,
    selected: Boolean,
    focusRequester: FocusRequester,
    onFocused: () -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(20))
    val icon = when (kind) {
        IrisTitleKind.MOVIE -> IrisIcons.Clapperboard
        IrisTitleKind.SERIES -> IrisIcons.Monitor
        IrisTitleKind.ANIME -> IrisIcons.Tv
    }
    Row(
        Modifier
            .focusRequester(focusRequester)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .focusable()
            .graphicsLayer { val s = 1f + 0.02f * p; scaleX = s; scaleY = s }
            .fillMaxWidth().height(sc.d(116))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(20), sc.d(24))
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    0f to Color(0xFF0C0A08).copy(alpha = .92f),
                    1f to (if (selected) theme.accent.copy(alpha = .16f) else Color.White.copy(alpha = .05f))
                )
            )
            .border(
                sc.d(if (focused) 3f else if (selected) 2f else 1.5f) * theme.border,
                when {
                    focused -> theme.focusBorder
                    selected -> theme.accent.copy(alpha = .6f)
                    else -> Color.White.copy(alpha = .14f)
                },
                shape
            )
            .padding(horizontal = sc.d(30)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(sc.d(44)), tint = if (selected || focused) theme.accent else IrisColors.t1)
        Spacer(Modifier.width(sc.d(26)))
        PrefsText(sc, irisKindLabel(kind), 34, IrisColors.t1, FontWeight.SemiBold)
    }
}

@Composable
private fun LanguageRow(
    sc: IrisScale,
    version: IrisAudioVersion,
    moving: Boolean,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onLeft: () -> Unit,
    onClick: () -> Unit,
    onMove: (Int) -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused || moving)
    val shape = RoundedCornerShape(sc.d(14))
    // La langue prise suit la telecommande : le focus reste sur elle a chaque deplacement.
    LaunchedEffect(moving) { if (moving) runCatching { focusRequester.requestFocus() } }
    Row(
        Modifier
            .focusRequester(focusRequester)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused() else onLeft()
            }
            .onPreviewKeyEvent { event ->
                if (!moving) return@onPreviewKeyEvent false
                val delta = when (event.key) {
                    Key.DirectionUp -> -1
                    Key.DirectionDown -> 1
                    Key.DirectionLeft, Key.DirectionRight -> 0
                    else -> return@onPreviewKeyEvent false
                }
                if (event.type == KeyEventType.KeyDown && delta != 0) {
                    onMove(delta)
                    runCatching { focusRequester.requestFocus() }
                }
                true
            }
            .irisFocusable(onClick)
            .graphicsLayer { val s = 1f + (if (moving) 0.03f else 0.015f) * p; scaleX = s; scaleY = s }
            .fillMaxWidth().height(sc.d(78))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(14), sc.d(22))
            .clip(shape)
            .background(if (moving) theme.accent.copy(alpha = .10f) else Color.White.copy(alpha = if (focused) .08f else .03f))
            .border(
                sc.d(if (moving || focused) 3f else 1.5f) * theme.border,
                if (moving || focused) theme.focusBorder else Color.White.copy(alpha = .16f),
                shape
            )
            .padding(start = sc.d(26), end = sc.d(22)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(IrisIcons.Grip, null, Modifier.size(sc.d(30)), tint = if (moving || focused) theme.accent else IrisColors.t2)
        Spacer(Modifier.width(sc.d(30)))
        PrefsText(sc, version.label, 34, IrisColors.t1, FontWeight.SemiBold, Modifier.weight(1f))
        if (moving) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(IrisIcons.ChevronUp, null, Modifier.size(sc.d(30)), tint = theme.accent)
                Icon(IrisIcons.ChevronDown, null, Modifier.size(sc.d(30)), tint = IrisColors.t1)
            }
        }
    }
}

/** Un reglage de droite : Gauche / Droite changent la valeur, OK passe a la suivante. */
@Composable
private fun StepperRow(
    sc: IrisScale,
    icon: ImageVector?,
    badge: String?,
    label: String,
    value: String,
    onStep: (Int) -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(20))
    val pill = RoundedCornerShape(sc.d(12))
    Row(
        Modifier
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                val delta = when (event.key) {
                    Key.DirectionLeft -> -1
                    Key.DirectionRight -> 1
                    else -> return@onPreviewKeyEvent false
                }
                if (event.type == KeyEventType.KeyDown) onStep(delta)
                true
            }
            .irisFocusable({ onStep(1) })
            .graphicsLayer { val s = 1f + 0.015f * p; scaleX = s; scaleY = s }
            .fillMaxWidth().height(sc.d(128))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(20), sc.d(24))
            .clip(shape)
            .background(Color(0xFF0C0A08).copy(alpha = .86f))
            .border(
                sc.d(if (focused) 3f else 1.5f) * theme.border,
                if (focused) theme.focusBorder else Color.White.copy(alpha = .12f),
                shape
            )
            .padding(start = sc.d(30), end = sc.d(16)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(sc.d(60)), contentAlignment = Alignment.Center) {
            if (icon != null) {
                Icon(icon, null, Modifier.size(sc.d(44)), tint = IrisColors.t1)
            } else if (badge != null) {
                val tag = RoundedCornerShape(sc.d(7))
                Box(
                    Modifier.border(sc.d(2f), theme.accent, tag).padding(horizontal = sc.d(6), vertical = sc.d(2)),
                    contentAlignment = Alignment.Center
                ) { PrefsText(sc, badge, 19, theme.accentLight, FontWeight.Bold) }
            }
        }
        Spacer(Modifier.width(sc.d(24)))
        PrefsText(sc, label, 27, IrisColors.t1, FontWeight.Medium, Modifier.weight(1f))
        Row(
            Modifier.width(sc.d(270)).height(sc.d(66)).clip(pill)
                .background(Color.White.copy(alpha = if (focused) .08f else .03f))
                .border(sc.d(1.5f), Color.White.copy(alpha = .16f), pill)
                .padding(horizontal = sc.d(10)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(IrisIcons.ChevronLeft, null, Modifier.size(sc.d(26)), tint = IrisColors.t1)
            Text(
                text = value, modifier = Modifier.weight(1f), color = theme.accentLight, fontFamily = IrisFont,
                fontWeight = FontWeight.Medium, fontSize = sc.s(if (value.length > 14) 21 else 26),
                lineHeight = sc.s(26), textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                letterSpacing = sc.s(0)
            )
            Icon(IrisIcons.ChevronRight, null, Modifier.size(sc.d(26)), tint = IrisColors.t1)
        }
    }
}
