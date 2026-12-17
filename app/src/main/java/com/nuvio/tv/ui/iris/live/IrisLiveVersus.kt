package com.nuvio.tv.ui.iris.live

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.s
import java.util.Locale

/**
 * Le visuel d'un match sans image officielle (maquette C, validee le 17/12/2026) : fond coupe en
 * diagonale aux couleurs des deux equipes, fines rayures, trait lumineux entre les deux, halo
 * derriere chaque ecusson, « VS » au centre et l'ecusson de la competition au-dessus.
 * Tout vient de TheSportsDB (couleurs officielles, ecussons PNG) : rien n'est dessine a la main.
 *
 * Sans equipes reconnues (catch, golf, F1…), la meme scene autour du seul logo de la competition,
 * aux couleurs d'IRIS. Le cadre fait 1280 x 660 a l'echelle 1080p ; il se pose a droite du texte.
 */
@Composable
internal fun IrisLiveVersus(
    sc: IrisScale,
    art: IrisMatchArt?,
    homeName: String?,
    awayName: String?,
    competitionLogo: String?,
    modifier: Modifier = Modifier
) {
    val accent = LocalIrisTheme.current.accent
    val versus = art?.homeBadge != null && art.awayBadge != null
    // Equipes inconnues de TheSportsDB : leurs noms en grand a la place des ecussons.
    val named = !versus && homeName != null && awayName != null
    val (homeBg, homeLight) = if (versus) teamPair(art!!.homeColors, Color(0xFF1B2230)) else Color(0xFF141414) to accent
    val (awayBg, awayLight) = if (versus) teamPair(art!!.awayColors, Color(0xFF2A1F12)) else Color(0xFF241A0B) to accent
    val league = art?.leagueBadge ?: competitionLogo

    Box(modifier.width(sc.d(1280)).height(sc.d(660))) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Le trait part en haut a 58 % et descend a 34 % : la coupe de la maquette.
            val top = w * .58f
            val bottom = w * .34f
            val left = Path().apply { moveTo(0f, 0f); lineTo(top, 0f); lineTo(bottom, h); lineTo(0f, h); close() }
            val right = Path().apply { moveTo(top, 0f); lineTo(w, 0f); lineTo(w, h); lineTo(bottom, h); close() }
            drawPath(left, Brush.linearGradient(listOf(homeBg, mix(homeBg, Color.Black, .25f)), Offset(0f, 0f), Offset(top, h)))
            drawPath(right, Brush.linearGradient(listOf(mix(awayBg, Color.Black, .25f), awayBg), Offset(bottom, 0f), Offset(w, h)))
            // Fines rayures obliques, paralleles au trait.
            val dx = top - bottom
            var x = -dx
            val step = 46f * sc.d(1).toPx()
            while (x < w + dx) {
                drawLine(Color.White.copy(alpha = .035f), Offset(x + dx, 0f), Offset(x, h), strokeWidth = 2f)
                x += step
            }
            // Halos derriere les ecussons.
            val r = 230f * sc.d(1).toPx()
            val cy = 340f * sc.d(1).toPx()
            if (versus || named) {
                drawCircle(Brush.radialGradient(listOf(homeLight.copy(alpha = .45f), Color.Transparent), Offset(380f * sc.d(1).toPx(), cy), r), r, Offset(380f * sc.d(1).toPx(), cy))
                drawCircle(Brush.radialGradient(listOf(awayLight.copy(alpha = .30f), Color.Transparent), Offset(950f * sc.d(1).toPx(), cy), r), r, Offset(950f * sc.d(1).toPx(), cy))
            } else {
                drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = .30f), Color.Transparent), Offset(w * .55f, cy), r * 1.2f), r * 1.2f, Offset(w * .55f, cy))
            }
            // Le trait lumineux, coupe sous la barre de navigation.
            clipRect(top = 110f * sc.d(1).toPx()) {
                val brush = Brush.linearGradient(listOf(awayLight, homeLight), Offset(top, 0f), Offset(bottom, h))
                drawLine(brush, Offset(top, 0f), Offset(bottom, h), strokeWidth = 18f * sc.d(1).toPx(), alpha = .18f, cap = StrokeCap.Round)
                drawLine(brush, Offset(top, 0f), Offset(bottom, h), strokeWidth = 5f * sc.d(1).toPx(), alpha = .9f)
            }
        }
        if (versus) {
            Crest(sc, art!!.homeBadge!!, 230, homeName)
            Crest(sc, art.awayBadge!!, 800, awayName)
            Text(
                "VS", color = Color.White, fontFamily = IrisFont, fontSize = sc.s(64), fontWeight = FontWeight.Bold,
                letterSpacing = sc.s(2), textAlign = TextAlign.Center,
                modifier = Modifier.offset(sc.d(590), sc.d(300)).width(sc.d(150))
            )
            if (league != null) AsyncImage(
                model = league, contentDescription = null, contentScale = ContentScale.Fit,
                modifier = Modifier.offset(sc.d(625), sc.d(110)).size(sc.d(80))
            )
        } else if (named) {
            listOf(homeName!! to 190, awayName!! to 760).forEach { (name, x) ->
                Box(Modifier.offset(sc.d(x), sc.d(220)).width(sc.d(380)).height(sc.d(240)), contentAlignment = Alignment.Center) {
                    Text(
                        name, color = Color.White, fontFamily = IrisFont, fontSize = sc.s(46), fontWeight = FontWeight.Bold,
                        lineHeight = sc.s(54), letterSpacing = sc.s(-0.5f), textAlign = TextAlign.Center, maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                "VS", color = Color.White.copy(alpha = .9f), fontFamily = IrisFont, fontSize = sc.s(56), fontWeight = FontWeight.Bold,
                letterSpacing = sc.s(2), textAlign = TextAlign.Center,
                modifier = Modifier.offset(sc.d(590), sc.d(305)).width(sc.d(150))
            )
            if (league != null) AsyncImage(
                model = league, contentDescription = null, contentScale = ContentScale.Fit,
                modifier = Modifier.offset(sc.d(625), sc.d(110)).size(sc.d(80))
            )
        } else if (league != null) {
            AsyncImage(
                model = league, contentDescription = null, contentScale = ContentScale.Fit,
                modifier = Modifier.offset(sc.d(554), sc.d(190)).size(sc.d(300))
            )
        }
    }
}

@Composable
private fun Crest(sc: IrisScale, badge: String, x: Int, name: String?) {
    AsyncImage(
        model = badge, contentDescription = name, contentScale = ContentScale.Fit,
        modifier = Modifier.offset(sc.d(x), sc.d(190)).size(sc.d(300))
    )
    if (name != null) Text(
        name.uppercase(Locale.FRANCE), color = IrisColors.t1.copy(alpha = .85f), fontFamily = IrisFont,
        fontSize = sc.s(21), fontWeight = FontWeight.SemiBold, letterSpacing = sc.s(3), textAlign = TextAlign.Center,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.offset(sc.d(x - 40), sc.d(510)).width(sc.d(380))
    )
}

/**
 * Le fond et la lumiere d'une equipe : la plus sombre de ses couleurs en fond (assombrie pour que
 * l'ecusson ressorte), la plus claire en lumiere. Une equipe noire et blanche garde un fond lisible.
 */
private fun teamPair(hex: List<String>, fallback: Color): Pair<Color, Color> {
    val colors = hex.mapNotNull { runCatching { Color(("FF$it").toLong(16)) }.getOrNull() }
    if (colors.isEmpty()) return fallback to Color.White
    val dark = colors.minBy { it.luminance() }
    val light = colors.maxBy { it.luminance() }
    val bg = when {
        dark.luminance() < .012f -> mix(light, Color.Black, .78f)
        dark.luminance() > .2f -> mix(dark, Color.Black, .55f)
        else -> mix(dark, Color.Black, .15f)
    }
    return bg to if (light == dark) mix(dark, Color.White, .4f) else light
}

private fun mix(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = 1f
)
