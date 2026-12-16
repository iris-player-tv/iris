package com.nuvio.tv.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.data.local.V2AppearancePreferenceStore
import com.nuvio.tv.domain.model.CustomThemeColors
import com.nuvio.tv.domain.model.formatHexColor
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisTheme
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.irisHalo
import com.nuvio.tv.ui.v2.appearance.LocalV2Appearance
import com.nuvio.tv.ui.v2.components.V2Wordmark
import kotlinx.coroutines.launch

/**
 * Les reglages d'apparence d'Iris, en un seul bloc, avec leur apercu.
 *
 * Rien n'est double :
 *  - l'ACCENT ecrit le theme personnalise d'Arc (`AppTheme.CUSTOM`), qui existait deja. Toute
 *    l'application le suit donc, pas seulement les ecrans d'Iris ;
 *  - la couleur du LOGO et le HALO etaient deja la : ils sont deplaces ici, avec une couleur
 *    HEX en plus pour le logo ;
 *  - l'epaisseur des BORDURES est le seul reglage nouveau.
 *
 * L'apercu lit le theme en cours : chaque changement s'y voit tout de suite, et s'applique en
 * meme temps a tout Iris (le theme est fourni a la racine de l'application).
 */
@Composable
internal fun IrisAppearanceSettings(viewModel: ThemeSettingsViewModel = hiltViewModel()) {
    val appearance = LocalV2Appearance.current ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalIrisTheme.current
    SettingsGroupCard(title = stringResource(R.string.iris_appearance_title)) {
        IrisAppearancePreview(theme)
        IrisColorRow(
            title = stringResource(R.string.iris_accent_title),
            subtitle = stringResource(R.string.iris_accent_hint),
            selected = theme.accent.rgb(),
            linkedLabel = null,
            onPick = { rgb ->
                if (rgb != null) viewModel.onEvent(ThemeSettingsEvent.SaveCustomTheme(irisThemeColors(rgb)))
            }
        )
        IrisColorRow(
            title = stringResource(R.string.iris_logo_color_title),
            subtitle = stringResource(R.string.iris_logo_color_hint),
            selected = appearance.irisLogoColor?.let { (it and 0xFFFFFF).toInt() },
            linkedLabel = stringResource(R.string.iris_logo_color_linked),
            onPick = { rgb ->
                scope.launch {
                    V2AppearancePreferenceStore.update(context) {
                        it.copy(irisLogoColor = rgb?.let { value -> 0xFF000000L or value.toLong() })
                    }
                }
            }
        )
        SliderSettingsItem(
            title = stringResource(R.string.iris_halo_title),
            subtitle = stringResource(R.string.iris_halo_hint),
            value = appearance.irisHaloPercent,
            valueText = "${appearance.irisHaloPercent}%",
            minValue = 0, maxValue = 100, step = 5,
            onValueChange = { value -> scope.launch {
                V2AppearancePreferenceStore.update(context) { it.copy(irisHaloPercent = value) }
            } },
            onFocused = {}
        )
        SliderSettingsItem(
            title = stringResource(R.string.iris_border_title),
            subtitle = stringResource(R.string.iris_border_hint),
            value = appearance.irisBorderPercent,
            valueText = "${appearance.irisBorderPercent}%",
            minValue = 50, maxValue = 200, step = 25,
            onValueChange = { value -> scope.launch {
                V2AppearancePreferenceStore.update(context) { it.copy(irisBorderPercent = value) }
            } },
            onFocused = {}
        )
        SliderSettingsItem(
            title = stringResource(R.string.iris_scale_title),
            subtitle = stringResource(R.string.iris_scale_hint),
            value = appearance.irisScalePercent,
            valueText = "${appearance.irisScalePercent}%",
            minValue = 70, maxValue = 110, step = 5,
            onValueChange = { value -> scope.launch {
                V2AppearancePreferenceStore.update(context) { it.copy(irisScalePercent = value) }
            } },
            onFocused = {}
        )
    }
}

private const val LINKED = -1
private const val CUSTOM = -2

private fun Color.rgb(): Int = toArgb() and 0xFFFFFF
private fun opaque(rgb: Int): Color = Color(rgb or 0xFF000000.toInt())

/** L'accent choisi, avec ses teintes claire et foncee, au format du theme personnalise d'Arc. */
private fun irisThemeColors(rgb: Int): CustomThemeColors {
    val derived = IrisTheme(accent = opaque(rgb))
    return CustomThemeColors(derived.accentLight.rgb(), rgb, derived.accentDark.rgb())
}

/** Une couleur : les six du Design System, une valeur HEX, et « comme le theme » si c'est permis. */
@Composable
private fun IrisColorRow(
    title: String,
    subtitle: String,
    selected: Int?,
    linkedLabel: String?,
    onPick: (Int?) -> Unit
) {
    val scope = rememberCoroutineScope()
    var choosing by remember { mutableStateOf(false) }
    var typing by remember { mutableStateOf(false) }
    val rowFocus = remember { FocusRequester() }
    val custom = stringResource(R.string.iris_color_custom)
    val presets = remember { (IrisTheme.presets + IrisTheme.arcPresets).map { (name, argb) -> (argb and 0xFFFFFF).toInt() to name } }
    val refocus: () -> Unit = {
        scope.launch {
            repeat(2) { withFrameNanos { } }
            runCatching { rowFocus.requestFocus() }
        }
    }
    SettingsActionRow(
        title = title,
        subtitle = subtitle,
        value = when (selected) {
            null -> linkedLabel
            else -> presets.firstOrNull { it.first == selected }?.second ?: "$custom ${formatHexColor(selected)}"
        },
        onClick = { choosing = true },
        modifier = Modifier.focusRequester(rowFocus)
    )
    if (choosing) {
        val options = buildList {
            if (linkedLabel != null) add(SettingsPickerOption(LINKED, linkedLabel))
            presets.forEach { (rgb, name) ->
                add(SettingsPickerOption(rgb, name, leading = {
                    Box(Modifier.size(18.dp).clip(CircleShape).background(opaque(rgb)))
                }))
            }
            add(SettingsPickerOption(CUSTOM, custom))
        }
        SettingsSingleChoiceDialog(
            title = title,
            options = options,
            selectedValue = when {
                selected == null -> LINKED
                presets.any { it.first == selected } -> selected
                else -> CUSTOM
            },
            onOptionSelected = { value ->
                choosing = false
                when (value) {
                    CUSTOM -> typing = true
                    LINKED -> { onPick(null); refocus() }
                    else -> { onPick(value); refocus() }
                }
            },
            onDismiss = { choosing = false; refocus() }
        )
    }
    if (typing) {
        HexColorDialog(
            initialColor = selected ?: IrisTheme.Gold.rgb(),
            onConfirm = { rgb -> typing = false; onPick(rgb); refocus() },
            onDismiss = { typing = false; refocus() }
        )
    }
}

/**
 * L'apercu : le logo, l'onglet courant, le bouton principal et une carte, dessines en focus
 * avec les memes primitives que les vrais composants (halo, bordure, degrade). Les mesures
 * sont celles d'Iris, ramenees a l'echelle des reglages.
 */
@Composable
private fun IrisAppearancePreview(theme: IrisTheme) {
    val focusBorder = 1.5.dp * theme.border
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(14.dp)).background(Color.Black)
            .padding(horizontal = 28.dp, vertical = 26.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(26.dp)
    ) {
        V2Wordmark(Modifier.height(38.dp))
        val pill = RoundedCornerShape(percent = 50)
        Box(
            Modifier.height(30.dp)
                .irisHalo(theme.accent, { theme.halo * .35f }, 15.dp, 8.dp)
                .clip(pill).background(Color(0xFF0C0A08))
                .border(1.dp * theme.border, theme.accent.copy(alpha = .8f), pill)
                .padding(horizontal = 15.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(stringResource(R.string.iris_nav_home), color = IrisColors.t1, fontFamily = IrisFont,
                fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        val button = RoundedCornerShape(9.dp)
        Box(
            Modifier.height(34.dp)
                .irisHalo(theme.accent, { theme.halo }, 9.dp, 12.dp)
                .clip(button)
                .background(Brush.verticalGradient(listOf(
                    lerp(theme.accent, theme.accentLight, .55f), theme.accent, lerp(theme.accent, theme.accentDark, .45f)
                )))
                .border(focusBorder, theme.focusBorder, button)
                .padding(horizontal = 22.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(stringResource(R.string.iris_hero_play_movie), color = IrisColors.onAccent, fontFamily = IrisFont,
                fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        val card = RoundedCornerShape(7.dp)
        Box(
            Modifier.size(104.dp, 58.dp)
                .irisHalo(theme.accent, { theme.halo }, 7.dp, 12.dp)
                .clip(card).background(IrisColors.card)
                .border(focusBorder, theme.focusBorder, card)
        )
    }
}
