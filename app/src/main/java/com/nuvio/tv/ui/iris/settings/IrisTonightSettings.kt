package com.nuvio.tv.ui.iris.settings

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.irisFocusProgress
import com.nuvio.tv.ui.iris.irisFocusable
import com.nuvio.tv.ui.iris.irisHalo
import com.nuvio.tv.ui.iris.s
import com.nuvio.tv.ui.iris.tonight.IrisEnvie
import com.nuvio.tv.ui.iris.tonight.IrisEnvieHome

/**
 * « CE SOIR, ON REGARDE QUOI ? » -- les envies de l'accueil (maquette du 15/12), dans le
 * panneau des parametres, ouverte depuis une ligne a chevron de « General ».
 *
 * A gauche les envies de l'accueil, dans l'ordre de la rangee ; a droite les autres, qui
 * restent dans « Toutes mes envies ». Chaque changement est ecrit tout de suite.
 *
 * A la telecommande :
 *  - OK sur une envie : la retire de l'accueil, ou l'y ajoute (six au plus) ;
 *  - Droite depuis une envie de l'accueil : sa poignee ; OK la prend, Haut / Bas la
 *    deplacent, OK ou Retour la posent ;
 *  - Retour hors deplacement : revient a « General » (gere par la page des parametres).
 *
 * Les positions sont celles de la maquette, ramenees a l'origine du panneau (395, 129) et
 * alignees sur le titre « Parametres ».
 */
@Composable
internal fun IrisTonightSettings(sc: IrisScale, firstFocus: FocusRequester) {
    val context = LocalContext.current
    val theme = LocalIrisTheme.current
    val home by IrisEnvieHome.list.collectAsState()
    val others = IrisEnvie.entries.filter { it !in home }
    var moving by remember { mutableStateOf<IrisEnvie?>(null) }
    // Apres un ajout ou un retrait, la ligne qui doit reprendre le focus.
    var refocus by remember { mutableStateOf<Pair<IrisEnvie, Boolean>?>(null) }
    val rowFocus = remember { IrisEnvie.entries.associateWith { FocusRequester() } }
    val gripFocus = remember { IrisEnvie.entries.associateWith { FocusRequester() } }
    val full = home.size >= IrisEnvieHome.MAX

    fun save(next: List<IrisEnvie>) = IrisEnvieHome.save(context, next)
    fun move(envie: IrisEnvie, delta: Int) {
        val index = home.indexOf(envie)
        val target = index + delta
        if (index < 0 || target !in home.indices) return
        save(home.toMutableList().apply { removeAt(index); add(target, envie) })
    }
    fun remove(envie: IrisEnvie) {
        if (home.size <= 1) return
        val index = home.indexOf(envie)
        val next = home - envie
        save(next)
        refocus = next.getOrNull(index.coerceAtMost(next.lastIndex))?.let { it to false }
    }
    fun add(envie: IrisEnvie) {
        if (full) return
        val index = others.indexOf(envie)
        val rest = others - envie
        save(home + envie)
        refocus = (rest.getOrNull(index.coerceAtMost(rest.lastIndex)) ?: envie).let { it to false }
    }

    LaunchedEffect(refocus) {
        val (envie, grip) = refocus ?: return@LaunchedEffect
        repeat(2) { withFrameNanos { } }
        runCatching { (if (grip) gripFocus else rowFocus).getValue(envie).requestFocus() }
        refocus = null
    }
    BackHandler(enabled = moving != null) { moving = null }

    val panel = RoundedCornerShape(sc.d(20))
    val panelBg = Color(0xFF0C0A08).copy(alpha = .86f)
    val panelBorder = Color.White.copy(alpha = .12f)
    val left = 34

    Box(Modifier.fillMaxSize()) {
        // L'en-tete : fil d'Ariane, titre, sous-titre, et le compteur a droite.
        Row(Modifier.offset(x = sc.d(left), y = sc.d(40)), verticalAlignment = Alignment.CenterVertically) {
            T(sc, stringResource(R.string.iris_settings_tab_general), 22, IrisColors.t2)
            T(sc, "/", 22, IrisColors.t3, modifier = Modifier.padding(horizontal = sc.d(12)))
            T(sc, stringResource(R.string.iris_envies_crumb), 22, IrisColors.t2)
        }
        T(
            sc, stringResource(R.string.iris_tonight_row), 40, IrisColors.t1, FontWeight.SemiBold,
            Modifier.offset(x = sc.d(left), y = sc.d(74))
        )
        T(
            sc, stringResource(R.string.iris_envies_hint), 25, IrisColors.t2,
            modifier = Modifier.offset(x = sc.d(left), y = sc.d(128))
        )
        Box(
            Modifier.offset(x = sc.d(left + 1304), y = sc.d(91)).size(sc.d(154), sc.d(50))
                .clip(RoundedCornerShape(sc.d(12)))
                .background(theme.accent.copy(alpha = .10f))
                .border(sc.d(1.5f), theme.accent.copy(alpha = .35f), RoundedCornerShape(sc.d(12))),
            contentAlignment = Alignment.Center
        ) {
            T(sc, "${home.size} / ${IrisEnvieHome.MAX}", 24, theme.accent, FontWeight.SemiBold)
        }

        // A gauche : les envies de l'accueil.
        Column(
            Modifier.offset(x = sc.d(left), y = sc.d(191)).width(sc.d(886)).height(sc.d(618))
                .clip(panel).background(panelBg).border(sc.d(1.5f), panelBorder, panel)
                .padding(horizontal = sc.d(23), vertical = sc.d(20))
        ) {
            T(sc, stringResource(R.string.iris_envies_on_home), 29, IrisColors.t1, FontWeight.SemiBold, Modifier.padding(start = sc.d(4)))
            Spacer(Modifier.height(sc.d(6)))
            T(
                sc, pluralStringResource(R.plurals.iris_envies_on_home_sub, home.size, home.size), 20, IrisColors.t2,
                modifier = Modifier.padding(start = sc.d(4))
            )
            Spacer(Modifier.height(sc.d(20)))
            // Sept lignes dans le panneau de 618 : 62 de haut, 6 d'ecart (70 / 9 tenaient pour six).
            Column(verticalArrangement = Arrangement.spacedBy(sc.d(6))) {
                home.forEachIndexed { index, envie ->
                    key(envie) {
                        HomeEnvieRow(
                            sc = sc,
                            number = index + 1,
                            envie = envie,
                            moving = moving == envie,
                            rowFocus = rowFocus.getValue(envie).let { if (index == 0) firstFocus else it },
                            extraRowFocus = rowFocus.getValue(envie).takeIf { index == 0 },
                            gripFocus = gripFocus.getValue(envie),
                            onToggle = { remove(envie) },
                            onGrip = { moving = if (moving == envie) null else envie },
                            onGripLeft = { if (moving == envie) moving = null },
                            onMove = { delta -> move(envie, delta) }
                        )
                    }
                }
            }
        }

        // A droite : les autres envies, puis la regle des six.
        Column(
            Modifier.offset(x = sc.d(left + 906), y = sc.d(191)).width(sc.d(552)).height(sc.d(618))
                .clip(panel).background(panelBg).border(sc.d(1.5f), panelBorder, panel)
                .padding(horizontal = sc.d(23), vertical = sc.d(20))
        ) {
            T(sc, stringResource(R.string.iris_envies_others), 29, IrisColors.t1, FontWeight.SemiBold, Modifier.padding(start = sc.d(4)))
            Spacer(Modifier.height(sc.d(6)))
            T(sc, stringResource(R.string.iris_envies_others_sub), 20, IrisColors.t2, modifier = Modifier.padding(start = sc.d(4)))
            Spacer(Modifier.height(sc.d(20)))
            Column(verticalArrangement = Arrangement.spacedBy(sc.d(12))) {
                others.forEach { envie ->
                    key(envie) {
                        OtherEnvieRow(
                            sc = sc,
                            envie = envie,
                            enabled = !full,
                            focusRequester = rowFocus.getValue(envie),
                            onToggle = { add(envie) }
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.fillMaxWidth().height(sc.d(1.5f)).background(Color.White.copy(alpha = .10f)))
            Spacer(Modifier.height(sc.d(24)))
            Row(verticalAlignment = Alignment.Top) {
                Icon(IrisIcons.Info, null, Modifier.padding(top = sc.d(3)).size(sc.d(24)), tint = IrisColors.t2)
                Spacer(Modifier.width(sc.d(14)))
                Column {
                    T(sc, stringResource(R.string.iris_envies_max_title, IrisEnvieHome.MAX), 22, IrisColors.t1, FontWeight.SemiBold)
                    Spacer(Modifier.height(sc.d(8)))
                    Text(
                        stringResource(R.string.iris_envies_max_hint),
                        color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(20), letterSpacing = sc.s(0),
                        lineHeight = sc.s(27), maxLines = 2
                    )
                }
            }
            Spacer(Modifier.height(sc.d(16)))
        }

        // En bas : l'aide de la telecommande.
        Row(
            Modifier.offset(x = sc.d(left), y = sc.d(831)).width(sc.d(1458)).height(sc.d(64))
                .clip(RoundedCornerShape(sc.d(14))).background(panelBg)
                .border(sc.d(1.5f), panelBorder, RoundedCornerShape(sc.d(14)))
                .padding(horizontal = sc.d(23)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            T(sc, "OK", 21, theme.accent, FontWeight.Bold)
            Spacer(Modifier.width(sc.d(14)))
            T(sc, stringResource(R.string.iris_envies_help_ok), 21, IrisColors.t2)
            Spacer(Modifier.width(sc.d(68)))
            Icon(IrisIcons.ArrowUpDown, null, Modifier.size(sc.d(24)), tint = theme.accent)
            Spacer(Modifier.width(sc.d(14)))
            T(sc, stringResource(R.string.iris_envies_help_move), 21, IrisColors.t2)
            Spacer(Modifier.weight(1f))
            T(sc, stringResource(R.string.iris_prefs_back), 21, IrisColors.t2)
            Spacer(Modifier.width(sc.d(52)))
        }
    }
}

@Composable
private fun HomeEnvieRow(
    sc: IrisScale,
    number: Int,
    envie: IrisEnvie,
    moving: Boolean,
    rowFocus: FocusRequester,
    extraRowFocus: FocusRequester?,
    gripFocus: FocusRequester,
    onToggle: () -> Unit,
    onGrip: () -> Unit,
    onGripLeft: () -> Unit,
    onMove: (Int) -> Unit
) {
    val theme = LocalIrisTheme.current
    var rowFocused by remember { mutableStateOf(false) }
    var gripFocused by remember { mutableStateOf(false) }
    val lit = rowFocused || gripFocused || moving
    val p by irisFocusProgress(lit)
    val shape = RoundedCornerShape(sc.d(14))
    // L'envie prise suit la telecommande : sa poignee garde le focus a chaque deplacement.
    LaunchedEffect(moving) { if (moving) runCatching { gripFocus.requestFocus() } }
    Row(
        Modifier
            .graphicsLayer { val s = 1f + (if (moving) 0.02f else 0.01f) * p; scaleX = s; scaleY = s }
            .fillMaxWidth().height(sc.d(62))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(14), sc.d(20))
            .clip(shape)
            .background(if (lit) theme.accent.copy(alpha = if (moving) .12f else .07f) else Color.White.copy(alpha = .03f))
            .border(
                sc.d(if (lit) 2.5f else 1.5f) * theme.border,
                if (lit) theme.focusBorder else Color.White.copy(alpha = .12f),
                shape
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Le corps de la ligne : OK la retire de l'accueil.
        Row(
            Modifier
                .weight(1f).fillMaxSize()
                .focusRequester(rowFocus)
                .let { m -> extraRowFocus?.let { m.focusRequester(it) } ?: m }
                .onFocusChanged { rowFocused = it.isFocused }
                .irisFocusable(onToggle)
                .padding(start = sc.d(26)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            T(sc, number.toString(), 22, IrisColors.t2, modifier = Modifier.width(sc.d(44)))
            Icon(envie.icon, null, Modifier.size(sc.d(30)), tint = theme.accent)
            Spacer(Modifier.width(sc.d(20)))
            Column(Modifier.weight(1f)) {
                T(sc, stringResource(envie.label), 25, IrisColors.t1, FontWeight.SemiBold)
                T(sc, stringResource(envie.hint), 18, IrisColors.t2)
            }
            Box(
                Modifier.size(sc.d(30)).clip(CircleShape).background(theme.accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(IrisIcons.Check, null, Modifier.size(sc.d(18)), tint = IrisColors.onAccent)
            }
            Spacer(Modifier.width(sc.d(22)))
        }
        // La poignee : OK la prend, Haut / Bas deplacent l'envie.
        Box(
            Modifier
                .size(sc.d(64), sc.d(62))
                .focusRequester(gripFocus)
                .onFocusChanged {
                    gripFocused = it.isFocused
                    if (!it.isFocused) onGripLeft()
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
                        runCatching { gripFocus.requestFocus() }
                    }
                    true
                }
                .irisFocusable(onGrip),
            contentAlignment = Alignment.Center
        ) {
            if (moving) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(IrisIcons.ChevronUp, null, Modifier.size(sc.d(24)), tint = theme.accent)
                    Icon(IrisIcons.ChevronDown, null, Modifier.size(sc.d(24)), tint = IrisColors.t1)
                }
            } else {
                Icon(
                    IrisIcons.Grip, null, Modifier.size(sc.d(28)),
                    tint = if (gripFocused) theme.accent else IrisColors.t2
                )
            }
        }
    }
}

@Composable
private fun OtherEnvieRow(
    sc: IrisScale,
    envie: IrisEnvie,
    enabled: Boolean,
    focusRequester: FocusRequester,
    onToggle: () -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(14))
    Row(
        Modifier
            .focusRequester(focusRequester)
            .onFocusChanged { focused = it.isFocused }
            .irisFocusable(onToggle)
            .graphicsLayer { val s = 1f + 0.01f * p; scaleX = s; scaleY = s }
            .fillMaxWidth().height(sc.d(88))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(14), sc.d(20))
            .clip(shape)
            .background(Color.White.copy(alpha = if (focused) .07f else .03f))
            .border(
                sc.d(if (focused) 2.5f else 1.5f) * theme.border,
                if (focused) theme.focusBorder else Color.White.copy(alpha = .12f),
                shape
            )
            .padding(start = sc.d(24), end = sc.d(26)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(envie.icon, null, Modifier.size(sc.d(30)), tint = theme.accent)
        Spacer(Modifier.width(sc.d(18)))
        Column(Modifier.weight(1f)) {
            T(sc, stringResource(envie.label), 25, IrisColors.t1, FontWeight.SemiBold)
            Spacer(Modifier.height(sc.d(2)))
            T(sc, stringResource(envie.hint), 19, IrisColors.t2)
        }
        // Six envies deja a l'accueil : la case reste vide et plus terne, OK ne fait rien.
        Box(
            Modifier.size(sc.d(30)).clip(CircleShape)
                .border(sc.d(2f), IrisColors.t2.copy(alpha = if (enabled) .9f else .35f), CircleShape)
        )
    }
}

@Composable
private fun T(
    sc: IrisScale,
    text: String,
    size: Int,
    color: Color,
    weight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier
) {
    Text(
        text = text, modifier = modifier, color = color, fontFamily = IrisFont, fontWeight = weight,
        fontSize = sc.s(size), maxLines = 1, overflow = TextOverflow.Ellipsis, letterSpacing = sc.s(0)
    )
}
