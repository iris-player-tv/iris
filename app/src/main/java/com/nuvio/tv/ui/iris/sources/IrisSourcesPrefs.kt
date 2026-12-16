package com.nuvio.tv.ui.iris.sources

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.core.iris.IrisLanguagePreferences
import com.nuvio.tv.core.iris.IrisTitlePrefs
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.irisFocusable
import com.nuvio.tv.ui.iris.s

/**
 * « MES PREFERENCES » -- le panneau de droite de la maquette 10, en mode Precision.
 *
 * Cinq reglages, comme la maquette : langue, qualite minimale, HDR, audio, taille max. Ils
 * valent pour le GENRE du titre ouvert (film, serie ou anime), chacun garde les siens.
 * Le panneau les resume ; OK ouvre la page complete ([IrisPreferencesPage]).
 *
 * Ils ne filtrent pas la liste affichee (Precision montre tout, c'est son role) : ils decident
 * du lien que la fiche recommande et que la lecture automatique lance, et de l'ordre Cinema.
 */
@Composable
internal fun SourcesPreferences(
    sc: IrisScale,
    leftFocus: FocusRequester?,
    onOpen: () -> Unit,
    focusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) {
    val kind = IrisLanguagePreferences.kind
    val all by IrisLanguagePreferences.titlePrefs.collectAsState()
    val prefs = all[kind] ?: IrisTitlePrefs()
    val first = IrisLanguagePreferences.mainOrder(prefs).first()

    val shape = RoundedCornerShape(sc.d(18))
    Column(
        modifier
            .clip(shape)
            .background(Color(0xFF0C0A08).copy(alpha = .86f))
            .border(sc.d(1.5f), Color.White.copy(alpha = .10f), shape)
            .focusGroup()
            .padding(horizontal = sc.d(20), vertical = sc.d(18)),
        verticalArrangement = Arrangement.spacedBy(sc.d(6))
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Tune, null, Modifier.size(sc.d(26)), tint = IrisColors.t1)
            Spacer(Modifier.width(sc.d(12)))
            PrefsText(sc, stringResource(R.string.iris_prefs_title), 23, IrisColors.t1, FontWeight.SemiBold)
            Spacer(Modifier.width(sc.d(10)))
            PrefsText(sc, "· ${irisKindLabel(kind)}", 18, IrisColors.t3)
        }
        PrefsDivider(sc)
        PreferenceRow(sc, stringResource(R.string.iris_prefs_language), first.label, leftFocus, onOpen, focusRequester)
        PreferenceRow(sc, stringResource(R.string.iris_prefs_min_quality), irisMinQualityLabel(prefs.minHeight), leftFocus, onOpen)
        PreferenceRow(sc, stringResource(R.string.iris_prefs_hdr), irisHdrLabel(prefs.hdr), leftFocus, onOpen)
        PreferenceRow(sc, stringResource(R.string.iris_prefs_audio), irisAudioLabel(prefs.audio), leftFocus, onOpen)
        PreferenceRow(sc, stringResource(R.string.iris_prefs_max_size), irisSizeLabel(prefs.maxGb), leftFocus, onOpen)
    }
}

@Composable
private fun PrefsDivider(sc: IrisScale) {
    Spacer(Modifier.height(sc.d(4)))
    androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(sc.d(1)).background(Color.White.copy(alpha = .10f)))
    Spacer(Modifier.height(sc.d(4)))
}

@Composable
private fun PreferenceRow(
    sc: IrisScale,
    label: String,
    value: String,
    leftFocus: FocusRequester?,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val pill = RoundedCornerShape(sc.d(10))
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .focusProperties { if (leftFocus != null) left = leftFocus }
            .onFocusChanged { focused = it.isFocused }
            .irisFocusable(onClick)
            .height(sc.d(50)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PrefsText(sc, label, 19, IrisColors.t1, modifier = Modifier.weight(1f))
        Row(
            Modifier
                .width(sc.d(200)).height(sc.d(40)).clip(pill)
                .background(if (focused) Color.White.copy(alpha = .10f) else Color.White.copy(alpha = .04f))
                .border(
                    sc.d(if (focused) 2.5f else 1.5f) * theme.border,
                    if (focused) theme.focusBorder else Color.White.copy(alpha = .14f), pill
                )
                .padding(start = sc.d(14), end = sc.d(8)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PrefsText(sc, value, 18, IrisColors.t1, modifier = Modifier.weight(1f))
            Icon(Icons.Default.ExpandMore, null, Modifier.size(sc.d(22)), tint = IrisColors.t2)
        }
    }
}

@Composable
internal fun PrefsText(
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
