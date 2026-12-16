package com.nuvio.tv.ui.iris.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.data.local.V2AppearancePreferenceStore
import com.nuvio.tv.domain.model.CustomThemeColors
import com.nuvio.tv.ui.iris.IRIS_FOCUS_IN_MS
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisEasing
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.IrisTheme
import com.nuvio.tv.ui.iris.IrisWordmark
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.irisFocusProgress
import com.nuvio.tv.ui.iris.irisFocusable
import com.nuvio.tv.ui.iris.irisHalo
import com.nuvio.tv.ui.iris.s
import com.nuvio.tv.ui.screens.settings.HexColorDialog
import com.nuvio.tv.ui.screens.settings.ThemeSettingsEvent
import com.nuvio.tv.ui.screens.settings.ThemeSettingsViewModel
import com.nuvio.tv.ui.v2.appearance.LocalV2Appearance
import kotlinx.coroutines.launch

/** Une ligne a chevron de la page « General » : elle ouvre une page de reglages d'Arc. */
internal class IrisGeneralRow(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val focus: FocusRequester,
    val onClick: () -> Unit
)

/**
 * LA PAGE « GENERAL » D'IRIS (maquette 13) : l'intro, le theme de couleur, puis des lignes a
 * chevron.
 *
 * Tout ce qui s'y regle EXISTE deja : les deux interrupteurs sont ceux de l'intro d'Arc
 * (`introAnimationEnabled`, `introSoundEnabled`), l'accent passe par le theme personnalise
 * d'Arc, la couleur du logo par `irisLogoColor`. Rien n'est invente :
 *  - la « Duree » de la maquette n'est pas un reglage (la specification la veut automatique) :
 *    elle est ecrite, pas proposee ;
 *  - le « Style d'interface » Cinema / Classique n'est pas une option validee : sa place est
 *    tenue par la couleur du logo, qui est un vrai reglage ;
 *  - « Affichage », « Audio », « Sous-titres » vivent dans Lecture et Apparence, et le
 *    « Controle parental » n'existe pas : les lignes a chevron menent aux pages d'Arc qui
 *    n'ont pas d'entree dans le rail.
 *
 * Mesures : celles de la maquette (1672 px de large) ramenees au referentiel 1920.
 */
@Composable
internal fun IrisSettingsGeneral(
    sc: IrisScale,
    firstFocus: FocusRequester,
    rows: List<IrisGeneralRow>,
    themeViewModel: ThemeSettingsViewModel = hiltViewModel()
) {
    val appearance = LocalV2Appearance.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Column(
        // La marge est DANS la zone qui defile : les halos y debordent sans etre rognes.
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(sc.d(24))
    ) {
        if (appearance != null) {
            IntroCard(
                sc = sc,
                firstFocus = firstFocus,
                intro = appearance.introAnimationEnabled,
                sound = appearance.introSoundEnabled,
                onIntro = { scope.launch {
                    V2AppearancePreferenceStore.update(context) { it.copy(introAnimationEnabled = !it.introAnimationEnabled) }
                } },
                onSound = { scope.launch {
                    V2AppearancePreferenceStore.update(context) { it.copy(introSoundEnabled = !it.introSoundEnabled) }
                } }
            )
            Spacer(Modifier.height(sc.d(29)))
        }
        Row(Modifier.fillMaxWidth().height(sc.d(273)), horizontalArrangement = Arrangement.spacedBy(sc.d(24))) {
            ThemeCard(
                sc = sc,
                firstFocus = firstFocus.takeIf { appearance == null },
                onPick = { rgb -> themeViewModel.onEvent(ThemeSettingsEvent.SaveCustomTheme(accentColors(rgb))) },
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            if (appearance != null) {
                LogoCard(
                    sc = sc,
                    logoColor = appearance.irisLogoColor,
                    onPick = { rgb -> scope.launch {
                        V2AppearancePreferenceStore.update(context) {
                            it.copy(irisLogoColor = rgb?.let { value -> 0xFF000000L or value.toLong() })
                        }
                    } },
                    modifier = Modifier.width(sc.d(560)).fillMaxHeight()
                )
            }
        }
        Spacer(Modifier.height(sc.d(25)))
        rows.forEachIndexed { index, row ->
            if (index > 0) Spacer(Modifier.height(sc.d(14)))
            LinkRow(sc, row)
        }
    }
}

private fun Color.rgb(): Int = toArgb() and 0xFFFFFF
private fun opaque(rgb: Int): Color = Color(rgb or 0xFF000000.toInt())

/** L'accent et ses teintes claire et foncee, au format du theme personnalise d'Arc. */
private fun accentColors(rgb: Int): CustomThemeColors {
    val derived = IrisTheme(accent = opaque(rgb))
    return CustomThemeColors(derived.accentLight.rgb(), rgb, derived.accentDark.rgb())
}

private val CardFill = Color(0xFF111111)
private val CardEdge = Color.White.copy(alpha = .07f)

/** Le fond d'une carte : aplat sombre, lisere a peine visible, rayon 22. */
private fun Modifier.irisSettingsCard(sc: IrisScale, radius: Int = 22): Modifier {
    val shape = RoundedCornerShape(sc.d(radius))
    return clip(shape).background(CardFill.copy(alpha = .92f)).border(sc.d(1.5f), CardEdge, shape)
}

@Composable
private fun T(
    sc: IrisScale,
    text: String,
    size: Int,
    color: Color = IrisColors.t1,
    weight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier
) {
    Text(
        text, modifier = modifier, color = color, fontFamily = IrisFont, fontSize = sc.s(size),
        fontWeight = weight, letterSpacing = sc.s(0), maxLines = 1, softWrap = false,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun CardHeading(sc: IrisScale, icon: ImageVector, title: String, hint: String, modifier: Modifier = Modifier) {
    val theme = LocalIrisTheme.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(sc.d(42)), tint = theme.accentLight)
        Spacer(Modifier.width(sc.d(24)))
        Column {
            T(sc, title, 29, weight = FontWeight.Bold)
            Spacer(Modifier.height(sc.d(4)))
            T(sc, hint, 21, IrisColors.t2)
        }
    }
}

/** Carte « Intro IRIS » : 119 de haut. Deux interrupteurs independants, la duree est automatique. */
@Composable
private fun IntroCard(
    sc: IrisScale,
    firstFocus: FocusRequester,
    intro: Boolean,
    sound: Boolean,
    onIntro: () -> Unit,
    onSound: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().height(sc.d(119)).irisSettingsCard(sc).padding(start = sc.d(30), end = sc.d(22)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CardHeading(
            sc, IrisIcons.Film,
            stringResource(R.string.iris_settings_intro_title),
            stringResource(R.string.iris_settings_intro_hint),
            Modifier.weight(1f)
        )
        Divider(sc)
        Spacer(Modifier.width(sc.d(14)))
        SwitchField(sc, stringResource(R.string.iris_settings_intro_enable), intro, onIntro, Modifier.focusRequester(firstFocus))
        Spacer(Modifier.width(sc.d(6)))
        SwitchField(sc, stringResource(R.string.iris_settings_intro_sound), sound, onSound)
        Spacer(Modifier.width(sc.d(14)))
        Divider(sc)
        Spacer(Modifier.width(sc.d(28)))
        T(sc, stringResource(R.string.iris_settings_intro_duration), 21, IrisColors.t3)
        Spacer(Modifier.width(sc.d(12)))
    }
}

@Composable
private fun Divider(sc: IrisScale) {
    Box(Modifier.width(sc.d(1.5f)).height(sc.d(54)).background(Color.White.copy(alpha = .12f)))
}

/** Un libelle et son interrupteur : c'est l'ensemble qui prend le focus, OK bascule. */
@Composable
private fun SwitchField(sc: IrisScale, label: String, checked: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(16))
    Row(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .irisFocusable(onToggle)
            .height(sc.d(68))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(16), sc.d(18))
            .clip(shape)
            .background(if (focused) Color.White.copy(alpha = .07f) else Color.Transparent)
            .border(sc.d(if (focused) 2.5f else 0f) * theme.border, if (focused) theme.focusBorder else Color.Transparent, shape)
            .padding(horizontal = sc.d(18)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        T(sc, label, 23, weight = FontWeight.Medium)
        Spacer(Modifier.width(sc.d(20)))
        IrisSwitch(sc, checked)
    }
}

/** L'interrupteur de la maquette : 71 x 41, piste doree et bouton blanc quand il est allume. */
@Composable
private fun IrisSwitch(sc: IrisScale, checked: Boolean) {
    val theme = LocalIrisTheme.current
    val t by animateFloatAsState(if (checked) 1f else 0f, tween(IRIS_FOCUS_IN_MS, easing = IrisEasing), label = "irisSwitch")
    Box(
        Modifier.size(sc.d(71), sc.d(41)).drawBehind {
            val r = size.height / 2f
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(
                        lerp(Color(0xFF2A2A2A), theme.accentDark, t),
                        lerp(Color(0xFF2A2A2A), theme.accentLight, t)
                    )
                ),
                cornerRadius = CornerRadius(r, r)
            )
            val knob = r - size.height * 0.1f
            drawCircle(
                color = lerp(Color(0xFF9C9C9C), Color.White, t),
                radius = knob,
                center = Offset(r + (size.width - 2f * r) * t, r)
            )
        }
    )
}

/** Les libelles courts des six accents du Design System, dans l'ordre de `IrisTheme.presets`. */
private val PresetLabels = listOf(
    R.string.iris_settings_color_gold,
    R.string.iris_settings_color_blue,
    R.string.iris_settings_color_violet,
    R.string.iris_settings_color_red,
    R.string.iris_settings_color_green,
    R.string.iris_settings_color_white,
    R.string.iris_settings_color_arc_gold,
    R.string.iris_settings_color_jade,
    R.string.iris_settings_color_rose_gold,
    R.string.iris_settings_color_arctic,
    R.string.iris_settings_color_graphite
)

/** Carte « Theme de couleur » : les six accents de la palette normative, et une valeur HEX. */
@Composable
private fun ThemeCard(
    sc: IrisScale,
    firstFocus: FocusRequester?,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalIrisTheme.current
    val scope = rememberCoroutineScope()
    val current = theme.accent.rgb()
    val presets = remember { (IrisTheme.presets + IrisTheme.arcPresets).map { (_, argb) -> (argb and 0xFFFFFF).toInt() } }
    var typing by remember { mutableStateOf(false) }
    val customFocus = remember { FocusRequester() }
    Column(modifier.irisSettingsCard(sc).padding(horizontal = sc.d(22))) {
        Spacer(Modifier.height(sc.d(20)))
        CardHeading(
            sc, IrisIcons.Palette,
            stringResource(R.string.iris_settings_theme_title),
            stringResource(R.string.iris_settings_theme_hint),
            Modifier.padding(start = sc.d(6))
        )
        Spacer(Modifier.height(sc.d(18)))
        // Iris (16/12) : onze couleurs au lieu de six. Les vignettes gardent la taille de la
        // maquette (7,3 parts de la carte) et la rangee defile ; la suivante depasse au repos.
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().height(sc.d(137))) {
            val gap = sc.d(10)
            val cell = (maxWidth - gap * 6) / 7.3f
            Row(
                Modifier.fillMaxSize().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                presets.forEachIndexed { index, rgb ->
                    Row(Modifier.width(cell).fillMaxHeight()) {
                        Swatch(
                            sc = sc,
                            label = stringResource(PresetLabels.getOrElse(index) { R.string.iris_settings_color_custom }),
                            color = opaque(rgb),
                            rainbow = false,
                            selected = rgb == current,
                            onClick = { onPick(rgb) },
                            modifier = if (index == 0 && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier
                        )
                    }
                }
                Row(Modifier.width(cell * 1.3f).fillMaxHeight()) {
                    Swatch(
                        sc = sc,
                        label = stringResource(R.string.iris_settings_color_custom),
                        color = theme.accent,
                        rainbow = true,
                        selected = current !in presets,
                        onClick = { typing = true },
                        modifier = Modifier.focusRequester(customFocus)
                    )
                }
            }
        }
    }
    if (typing) {
        val refocus: () -> Unit = {
            scope.launch {
                repeat(2) { withFrameNanos { } }
                runCatching { customFocus.requestFocus() }
            }
        }
        HexColorDialog(
            initialColor = current,
            onConfirm = { rgb -> typing = false; onPick(rgb); refocus() },
            onDismiss = { typing = false; refocus() }
        )
    }
}

private val Rainbow = listOf(
    Color(0xFFFF5A5A), Color(0xFFFFC24A), Color(0xFF6BE36B), Color(0xFF4FD6E8),
    Color(0xFF6E8BFF), Color(0xFFD56BFF), Color(0xFFFF5A5A)
)

/** Une vignette de couleur : la lueur en haut, le nom en bas, la coche si c'est le choix actuel. */
@Composable
private fun RowScope.Swatch(
    sc: IrisScale,
    label: String,
    color: Color,
    rainbow: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    weight: Float = 1f
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(16))
    Box(
        modifier
            .weight(weight)
            .fillMaxHeight()
            .onFocusChanged { focused = it.isFocused }
            .irisFocusable(onClick)
            .graphicsLayer { val s = 1f + 0.04f * p; scaleX = s; scaleY = s }
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(16), sc.d(20))
            .clip(shape)
            .background(Color(0xFF0C0C0C))
            .border(
                sc.d(if (focused) 3f else if (selected) 2f else 1.5f) * theme.border,
                when {
                    focused -> theme.focusBorder
                    selected -> theme.accent
                    else -> Color.White.copy(alpha = .09f)
                },
                shape
            )
    ) {
        Box(
            Modifier.fillMaxWidth().fillMaxHeight(0.68f).drawBehind {
                if (rainbow) {
                    val radius = size.minDimension * 0.27f
                    val centre = Offset(size.width / 2f, size.height * 0.56f)
                    drawCircle(Brush.sweepGradient(Rainbow, centre), radius, centre, style = Stroke(radius * 0.36f))
                } else {
                    // La lueur de la maquette : un halo de la couleur, pose sur le bas de la zone.
                    val centre = Offset(size.width * 0.5f, size.height * 1.02f)
                    drawRect(
                        Brush.radialGradient(
                            0f to color,
                            0.45f to color.copy(alpha = .55f),
                            1f to Color.Transparent,
                            center = centre,
                            radius = size.width * 0.78f
                        ),
                        size = Size(size.width, size.height)
                    )
                }
            }
        )
        T(
            sc, label, 19,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = sc.d(11), start = sc.d(4), end = sc.d(4))
        )
        if (selected) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = sc.d(8), end = sc.d(8)).size(sc.d(28))
                    .clip(CircleShape).background(theme.accentLight),
                contentAlignment = Alignment.Center
            ) {
                Icon(IrisIcons.Check, null, Modifier.size(sc.d(18)), tint = IrisColors.onAccent)
            }
        }
    }
}

/**
 * Carte « Couleur du logo » : le croissant suit le theme, ou porte sa propre couleur. C'est le
 * reglage `irisLogoColor`, deja present dans Apparence ; ici ses deux etats, en deux vignettes.
 */
@Composable
private fun LogoCard(
    sc: IrisScale,
    logoColor: Long?,
    onPick: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalIrisTheme.current
    val scope = rememberCoroutineScope()
    var typing by remember { mutableStateOf(false) }
    val customFocus = remember { FocusRequester() }
    val own = logoColor?.let { Color(it.toInt()) }
    Column(modifier.irisSettingsCard(sc).padding(horizontal = sc.d(22))) {
        Spacer(Modifier.height(sc.d(20)))
        CardHeading(
            sc, IrisIcons.Layers,
            stringResource(R.string.iris_settings_logo_title),
            stringResource(R.string.iris_settings_logo_hint),
            Modifier.padding(start = sc.d(6))
        )
        Spacer(Modifier.height(sc.d(18)))
        Row(Modifier.fillMaxWidth().height(sc.d(137)), horizontalArrangement = Arrangement.spacedBy(sc.d(18))) {
            LogoTile(sc, stringResource(R.string.iris_settings_logo_linked), theme.accent, own == null, { onPick(null) })
            LogoTile(
                sc, stringResource(R.string.iris_settings_logo_custom), own ?: IrisColors.t2, own != null,
                { typing = true }, Modifier.focusRequester(customFocus)
            )
        }
    }
    if (typing) {
        val refocus: () -> Unit = {
            scope.launch {
                repeat(2) { withFrameNanos { } }
                runCatching { customFocus.requestFocus() }
            }
        }
        HexColorDialog(
            initialColor = (own ?: theme.accent).rgb(),
            onConfirm = { rgb -> typing = false; onPick(rgb); refocus() },
            onDismiss = { typing = false; refocus() }
        )
    }
}

@Composable
private fun RowScope.LogoTile(
    sc: IrisScale,
    label: String,
    crescent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(16))
    Box(
        modifier
            .weight(1f)
            .fillMaxHeight()
            .onFocusChanged { focused = it.isFocused }
            .irisFocusable(onClick)
            .graphicsLayer { val s = 1f + 0.03f * p; scaleX = s; scaleY = s }
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(16), sc.d(20))
            .clip(shape)
            .background(Color(0xFF0C0C0C))
            .border(
                sc.d(if (focused) 3f else if (selected) 2f else 1.5f) * theme.border,
                when {
                    focused -> theme.focusBorder
                    selected -> theme.accent
                    else -> Color.White.copy(alpha = .09f)
                },
                shape
            )
    ) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(0.68f), contentAlignment = Alignment.Center) {
            // Le vrai logo, avec le croissant dans la couleur que ce choix lui donnerait.
            CompositionLocalProvider(LocalIrisTheme provides theme.copy(logo = crescent)) {
                IrisWordmark(sc, height = 58)
            }
        }
        T(
            sc, label, 19,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = sc.d(11), start = sc.d(6), end = sc.d(6))
        )
        if (selected) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = sc.d(8), end = sc.d(8)).size(sc.d(28))
                    .clip(CircleShape).background(theme.accentLight),
                contentAlignment = Alignment.Center
            ) {
                Icon(IrisIcons.Check, null, Modifier.size(sc.d(18)), tint = IrisColors.onAccent)
            }
        }
    }
}

/** Ligne a chevron : 92 de haut, icone, titre, explication, chevron a droite. */
@Composable
private fun LinkRow(sc: IrisScale, row: IrisGeneralRow) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(18))
    Row(
        Modifier
            .fillMaxWidth()
            .focusRequester(row.focus)
            .onFocusChanged { focused = it.isFocused }
            .irisFocusable(row.onClick)
            .height(sc.d(92))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(18), sc.d(20))
            .clip(shape)
            .background(if (focused) Color(0xFF1A1712) else CardFill.copy(alpha = .92f))
            .border(sc.d(if (focused) 3f else 1.5f) * theme.border, if (focused) theme.focusBorder else CardEdge, shape)
            .padding(start = sc.d(40), end = sc.d(30)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(row.icon, null, Modifier.size(sc.d(42)), tint = theme.accentLight)
        Spacer(Modifier.width(sc.d(42)))
        Column(Modifier.weight(1f)) {
            T(sc, row.title, 26, weight = FontWeight.Bold)
            Spacer(Modifier.height(sc.d(4)))
            T(sc, row.subtitle, 21, IrisColors.t2)
        }
        Icon(IrisIcons.ChevronRight, null, Modifier.size(sc.d(30)), tint = IrisColors.t1)
    }
}
