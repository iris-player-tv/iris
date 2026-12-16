package com.nuvio.tv.ui.iris.sources

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.core.iris.IrisAudioVersion
import com.nuvio.tv.core.iris.IrisVersionReader
import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.ui.iris.IrisButton
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.rememberIrisScale
import com.nuvio.tv.ui.iris.s
import com.nuvio.tv.ui.iris.IrisFont

/**
 * LES DEUX SELECTEURS DE SOURCES (maquettes 09 et 10) -- un seul ecran, deux lectures.
 *
 *  - CINEMA : une ligne par VERSION (VFF, VFQ, VOSTFR...). On choisit ce qu'on va entendre,
 *    pas un fichier. La ligne montree est la mieux classee de sa version.
 *  - PRECISION : toutes les lignes, dans l'ordre d'Arc, avec ses filtres par addon.
 *
 * L'ecran, la liste, les cartes, la resolution du lien et la lecture restent ceux d'Arc :
 * Iris ne fait que choisir QUELLES lignes montrer, et ecrire la version sur chacune.
 */
enum class IrisSourceMode { CINEMA, PRECISION }

/**
 * Le mode choisi aux boutons Cinema / Precision, garde d'une seance a l'autre. Seul un appui sur
 * ces boutons l'ecrit : « Voir toutes les versions » ouvre Precision pour cette fois seulement.
 */
object IrisSourceModeStore {
    private const val FILE = "iris_sources"
    private const val KEY = "mode"

    fun read(context: android.content.Context): IrisSourceMode {
        val saved = context.getSharedPreferences(FILE, android.content.Context.MODE_PRIVATE).getString(KEY, null)
        return IrisSourceMode.entries.firstOrNull { it.name == saved } ?: IrisSourceMode.CINEMA
    }

    fun write(context: android.content.Context, mode: IrisSourceMode) {
        context.getSharedPreferences(FILE, android.content.Context.MODE_PRIVATE).edit().putString(KEY, mode.name).apply()
    }
}

/** L'ordre d'affichage des versions : celui de la preference de langue, « non precisee » en dernier. */
private fun versionRank(version: IrisAudioVersion?): Int = com.nuvio.tv.core.iris.IrisLanguagePreferences.rank(version)

/**
 * Cinema : la PREMIERE ligne de chaque version. « Premiere » = la mieux classee par Arc, dont
 * l'ordre (cache, langue, resolution, qualite) n'est pas refait ici.
 */
fun irisCinemaSelection(streams: List<Stream>): List<Stream> {
    val best = LinkedHashMap<IrisAudioVersion?, Stream>()
    streams.forEach { stream -> best.getOrPut(IrisVersionReader.of(stream)) { stream } }
    // Aucune source ne dit sa langue : regrouper ne montrerait qu'une ligne. On montre tout.
    if (best.keys.all { it == null }) return streams
    return best.entries.sortedBy { versionRank(it.key) }.map { it.value }
}

/** Combien de lignes par version, dans l'ordre d'affichage. */
fun irisVersionCounts(streams: List<Stream>): List<Pair<IrisAudioVersion?, Int>> =
    streams.groupingBy { IrisVersionReader.of(it) }.eachCount().entries
        .sortedBy { versionRank(it.key) }.map { it.key to it.value }

/** La pastille de version sur une ligne de source. Rien quand la source ne dit pas la langue. */
@Composable
fun IrisVersionBadge(stream: Stream, modifier: Modifier = Modifier) {
    val version = remember(stream) { IrisVersionReader.of(stream) } ?: return
    val verified = remember(stream) { IrisVersionReader.isVerified(stream) }
    val theme = LocalIrisTheme.current
    // Seule une VF de France porte l'accent : c'est elle qu'on cherche du regard.
    val accent = version == IrisAudioVersion.VFF
    val shape = RoundedCornerShape(5.dp)
    Box(
        modifier
            .clip(shape)
            .background(if (accent) theme.accent.copy(alpha = .16f) else IrisColors.card)
            .border(1.dp, if (accent) theme.accent else IrisColors.cardBorder, shape)
            .padding(horizontal = 7.dp, vertical = 1.dp)
    ) {
        Text(
            // La coche = pistes lues dans le fichier. Sans elle, la version est declaree par le nom.
            text = if (verified) version.label + " \u2713" else version.label,
            color = if (accent) theme.accent else IrisColors.t1,
            fontFamily = IrisFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}

/** Le panneau de gauche : ce qui existe, version par version, et le choix du mode. */
@Composable
fun IrisSourceModeSwitch(
    mode: IrisSourceMode,
    onMode: (IrisSourceMode) -> Unit,
    streams: List<Stream>,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    val sc = rememberIrisScale()
    val counts = remember(streams) { irisVersionCounts(streams) }
    val unknown = stringResource(R.string.iris_sources_unknown_version)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(sc.d(14))
    ) {
        if (counts.isNotEmpty()) {
            Text(
                text = stringResource(R.string.iris_sources_available).uppercase(),
                color = LocalIrisTheme.current.accent.copy(alpha = .85f),
                fontFamily = IrisFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = sc.s(16),
                letterSpacing = sc.s(1.5f)
            )
            Text(
                text = counts.joinToString("  ·  ") { (version, n) -> "$n ${version?.label ?: unknown}" },
                color = IrisColors.t1,
                fontFamily = IrisFont,
                fontSize = sc.s(21),
                textAlign = TextAlign.Center,
                maxLines = 2
            )
            Spacer(Modifier.height(sc.d(6)))
        }
        Row(
            modifier = Modifier.focusRequester(focusRequester),
            horizontalArrangement = Arrangement.spacedBy(sc.d(14))
        ) {
            IrisButton(
                sc = sc,
                label = stringResource(R.string.iris_sources_cinema),
                icon = Icons.Default.Movie,
                primary = mode == IrisSourceMode.CINEMA,
                onClick = { onMode(IrisSourceMode.CINEMA) }
            )
            IrisButton(
                sc = sc,
                label = stringResource(R.string.iris_sources_precision),
                icon = Icons.Default.Tune,
                primary = mode == IrisSourceMode.PRECISION,
                onClick = { onMode(IrisSourceMode.PRECISION) }
            )
        }
    }
}

/** En bas de la liste Cinema : ouvrir toutes les lignes (= passer en Precision). */
@Composable
fun IrisSeeAllVersions(total: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val sc = rememberIrisScale()
    Box(modifier.padding(vertical = sc.d(8)), contentAlignment = Alignment.Center) {
        IrisButton(
            sc = sc,
            label = pluralStringResource(R.plurals.iris_sources_see_all, total, total),
            icon = Icons.Default.ExpandMore,
            primary = false,
            onClick = onClick
        )
    }
}
