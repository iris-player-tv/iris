package com.nuvio.tv.ui.iris.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.MetaTrailer
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.irisFocusProgress
import com.nuvio.tv.ui.iris.irisFocusable
import com.nuvio.tv.ui.iris.irisHalo
import com.nuvio.tv.ui.iris.s
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime

/*
 * LES CARTES DES ONGLETS DE LA FICHE (maquettes validees le 17/12 : distribution, saga,
 * bandes-annonces, avis). Seul le dessin est ici : rangees, focus et retours restent ceux
 * d'Arc, dans ses sections, qui appellent ces cartes quand Iris est actif.
 */

/** Une carte focalisable d'Iris : agrandissement, halo et bord dore au focus. */
@Composable
private fun IrisFocusBox(
    sc: IrisScale,
    width: Int,
    height: Int,
    radius: Int,
    modifier: Modifier,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    content: @Composable BoxScope.(focused: Boolean) -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(radius))
    Box(
        modifier
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .irisFocusable(onClick)
            .graphicsLayer { val k = 1f + 0.04f * p; scaleX = k; scaleY = k }
            .size(sc.d(width), sc.d(height))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(radius), sc.d(24))
            .clip(shape)
            .background(IrisColors.card)
            .border(if (focused) sc.d(3) * theme.border else sc.d(1), if (focused) theme.focusBorder else IrisColors.border, shape)
    ) { content(focused) }
}

@Composable
private fun IrisLine(sc: IrisScale, text: String, size: Int, color: Color, weight: FontWeight = FontWeight.Normal, lines: Int = 1) {
    Text(text, color = color, fontFamily = IrisFont, fontSize = sc.s(size), lineHeight = sc.s(size * 1.35f),
        fontWeight = weight, letterSpacing = sc.s(0), maxLines = lines, overflow = TextOverflow.Ellipsis)
}

/** La rubrique en capitales or (« EQUIPE », « AVEC »), comme la maquette 02. */
@Composable
private fun IrisCapLabel(sc: IrisScale, text: String?) {
    Box(Modifier.height(sc.d(40))) {
        if (!text.isNullOrBlank()) Text(text.uppercase(), color = LocalIrisTheme.current.accent, fontFamily = IrisFont,
            fontSize = sc.s(17), letterSpacing = sc.s(3), fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

// ---------------------------------------------------------------------------------------------
// DISTRIBUTION : portrait arrondi 186 x 248, nom et role dessous.

const val IRIS_PERSON_WIDTH = 186

@Composable
fun IrisPersonCard(
    sc: IrisScale,
    name: String,
    role: String?,
    photo: String?,
    groupLabel: String?,
    modifier: Modifier,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    Column(Modifier.width(sc.d(IRIS_PERSON_WIDTH))) {
        IrisCapLabel(sc, groupLabel)
        IrisFocusBox(sc, IRIS_PERSON_WIDTH, 248, 18, modifier, onFocused, onClick) {
            if (!photo.isNullOrBlank()) {
                val context = LocalContext.current
                AsyncImage(
                    model = remember(photo) { ImageRequest.Builder(context).data(photo).build() },
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    IrisLine(sc, name.firstOrNull()?.uppercase() ?: "?", 56, IrisColors.t2, FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(sc.d(16)))
        IrisLine(sc, name, 21, IrisColors.t1, FontWeight.SemiBold)
        if (!role.isNullOrBlank()) IrisLine(sc, role, 18, IrisColors.t2)
    }
}

/** Le filet entre l'equipe et les acteurs, a hauteur des portraits. */
@Composable
fun IrisPersonDivider(sc: IrisScale) {
    Column {
        Spacer(Modifier.height(sc.d(44)))
        Box(Modifier.width(sc.d(1)).height(sc.d(300)).background(Color.White.copy(alpha = .14f)))
    }
}

// ---------------------------------------------------------------------------------------------
// BANDES-ANNONCES : vignette 16:9, ▶ dore au focus, pastille de langue + titre + genre.

/** VF / VOST lus dans le nom (TMDB marque les deux « fr ») ; sinon la langue de la video. */
fun irisTrailerLanguage(trailer: MetaTrailer): String? {
    val name = trailer.name.orEmpty().uppercase()
    return when {
        "VOST" in name -> "VOST"
        Regex("""\bVF[FQI]?\b""").containsMatchIn(name) -> "VF"
        trailer.lang.isNullOrBlank() -> null
        trailer.lang.equals("fr", true) -> "VF"
        else -> trailer.lang!!.uppercase()
    }
}

/** VF d'abord, VOST ensuite, le reste apres -- l'ordre d'origine a l'interieur de chaque groupe. */
fun irisTrailerOrder(trailer: MetaTrailer): Int = when (irisTrailerLanguage(trailer)) {
    "VF" -> 0
    "VOST" -> 1
    else -> 2
}

/** Le titre sans la mention de langue entre crochets, deja portee par la pastille. */
fun irisTrailerTitle(raw: String): String =
    raw.replace(Regex("""\s*[\[(](VF[FQI]?|VOST(FR)?|VO)[\])]\s*""", RegexOption.IGNORE_CASE), " ").trim().ifBlank { raw }

@Composable
fun irisTrailerKind(type: String?): String? = when (type?.lowercase()) {
    null, "" -> null
    "trailer" -> stringResource(R.string.iris_trailer_kind_trailer)
    "teaser" -> stringResource(R.string.iris_trailer_kind_teaser)
    "clip" -> stringResource(R.string.iris_trailer_kind_clip)
    "featurette", "behind the scenes" -> stringResource(R.string.iris_trailer_kind_featurette)
    else -> type
}

@Composable
fun IrisTrailerCard(
    sc: IrisScale,
    title: String,
    language: String?,
    kind: String?,
    image: String?,
    youtube: Boolean,
    modifier: Modifier,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    val theme = LocalIrisTheme.current
    Column(Modifier.width(sc.d(400))) {
        IrisFocusBox(sc, 400, 225, 16, modifier, onFocused, onClick) { focused ->
            if (!image.isNullOrBlank()) {
                val context = LocalContext.current
                AsyncImage(
                    model = remember(image) { ImageRequest.Builder(context).data(image).build() },
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                Modifier.align(Alignment.Center).size(sc.d(76)).clip(CircleShape)
                    .background(
                        if (focused) Brush.linearGradient(listOf(theme.accentLight, theme.accentDark))
                        else Brush.linearGradient(listOf(Color.Black.copy(alpha = .62f), Color.Black.copy(alpha = .62f)))
                    )
                    .border(sc.d(2), if (focused) theme.accent else Color.White.copy(alpha = .5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(IrisIcons.Play, contentDescription = null, tint = if (focused) IrisColors.onAccent else Color.White,
                    modifier = Modifier.padding(start = sc.d(4)).size(sc.d(32)))
            }
            if (youtube) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(sc.d(12)).clip(RoundedCornerShape(sc.d(8)))
                        .background(Color.Black.copy(alpha = .8f)).padding(horizontal = sc.d(9), vertical = sc.d(3))
                ) { IrisLine(sc, "YouTube", 16, IrisColors.t1) }
            }
        }
        Spacer(Modifier.height(sc.d(16)))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sc.d(12))) {
            if (!language.isNullOrBlank()) {
                val gold = language == "VF"
                val pill = RoundedCornerShape(sc.d(9))
                Box(
                    Modifier.height(sc.d(30)).border(sc.d(1.5f), if (gold) theme.accent else Color.White.copy(alpha = .28f), pill)
                        .padding(horizontal = sc.d(12)),
                    contentAlignment = Alignment.Center
                ) { IrisLine(sc, language, 17, if (gold) theme.accent else IrisColors.t1, FontWeight.SemiBold) }
            }
            IrisLine(sc, title, 20, IrisColors.t1, FontWeight.SemiBold)
        }
        if (!kind.isNullOrBlank()) {
            Spacer(Modifier.height(sc.d(6)))
            IrisLine(sc, kind, 17, IrisColors.t2)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// AVIS : carte 560 x 270 -- initiale, pseudo, date, note sur 10, quatre lignes de texte.
// Un avis a revelations reste masque : OK ouvre le lecteur d'avis d'Arc, qui le devoile.

@Composable
fun IrisCommentCard(
    sc: IrisScale,
    author: String,
    createdAt: String?,
    rating: Int?,
    text: String,
    spoiler: Boolean,
    review: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val theme = LocalIrisTheme.current
    IrisFocusBox(sc, 560, 270, 18, modifier, {}, onClick) {
        Column(Modifier.fillMaxSize().padding(horizontal = sc.d(28), vertical = sc.d(24))) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(sc.d(48)).clip(CircleShape).background(Color(0xFF2A2218)),
                    contentAlignment = Alignment.Center
                ) { IrisLine(sc, author.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?", 22, theme.accent, FontWeight.Bold) }
                Spacer(Modifier.width(sc.d(16)))
                Column(Modifier.weight(1f)) {
                    IrisLine(sc, author, 20, IrisColors.t1, FontWeight.SemiBold)
                    val ago = irisAgo(createdAt)
                    val sub = listOfNotNull(ago, if (review) stringResource(R.string.detail_comments_badge_review) else null).joinToString(" · ")
                    if (sub.isNotBlank()) IrisLine(sc, sub, 16, IrisColors.t3)
                }
                if (rating != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(IrisIcons.Star, contentDescription = null, tint = theme.accent, modifier = Modifier.size(sc.d(20)))
                        Spacer(Modifier.width(sc.d(6)))
                        IrisLine(sc, rating.toString(), 21, IrisColors.t1, FontWeight.SemiBold)
                        IrisLine(sc, "/10", 17, IrisColors.t3)
                    }
                }
            }
            Spacer(Modifier.height(sc.d(18)))
            if (spoiler) {
                val shape = RoundedCornerShape(sc.d(12))
                Box(
                    Modifier.fillMaxWidth().height(sc.d(120)).clip(shape).background(Color.White.copy(alpha = .05f))
                        .border(sc.d(1), Color.White.copy(alpha = .18f), shape),
                    contentAlignment = Alignment.Center
                ) { IrisLine(sc, stringResource(R.string.iris_comment_spoiler), 19, IrisColors.t2) }
            } else {
                IrisLine(sc, text, 20, IrisColors.t1, lines = 4)
            }
        }
    }
}

/** « il y a 3 jours » a partir de la date Trakt ; null si illisible. */
@Composable
private fun irisAgo(raw: String?): String? {
    val instant = raw?.trim()?.takeIf { it.isNotBlank() }?.let {
        runCatching { Instant.parse(it) }.getOrNull() ?: runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull()
    } ?: return null
    val days = Duration.between(instant, Instant.now()).toDays().coerceAtLeast(0)
    return when {
        days < 1 -> stringResource(R.string.iris_ago_today)
        days < 14 -> androidx.compose.ui.res.pluralStringResource(R.plurals.iris_ago_days, days.toInt(), days.toInt())
        days < 60 -> androidx.compose.ui.res.pluralStringResource(R.plurals.iris_ago_weeks, (days / 7).toInt(), (days / 7).toInt())
        days < 730 -> androidx.compose.ui.res.pluralStringResource(R.plurals.iris_ago_months, (days / 30).toInt(), (days / 30).toInt())
        else -> androidx.compose.ui.res.pluralStringResource(R.plurals.iris_ago_years, (days / 365).toInt(), (days / 365).toInt())
    }
}

// ---------------------------------------------------------------------------------------------
// SAGA : le nom, « 3 films · 1 vu » et la barre de progression, au-dessus des cartes.

@Composable
fun IrisSagaHeader(sc: IrisScale, name: String, total: Int, seen: Int, modifier: Modifier = Modifier) {
    val theme = LocalIrisTheme.current
    Column(modifier) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(sc.d(22))) {
            IrisLine(sc, name, 30, IrisColors.t1, FontWeight.SemiBold)
            val films = androidx.compose.ui.res.pluralStringResource(R.plurals.iris_saga_films, total, total)
            val seenText = androidx.compose.ui.res.pluralStringResource(R.plurals.iris_saga_count_seen, seen, seen)
            IrisLine(sc, "$films · $seenText", 21, IrisColors.t2)
        }
        Spacer(Modifier.height(sc.d(14)))
        Box(Modifier.width(sc.d(540)).height(sc.d(6)).clip(RoundedCornerShape(sc.d(4))).background(Color.White.copy(alpha = .16f))) {
            if (total > 0 && seen > 0) Box(
                Modifier.fillMaxWidth((seen.toFloat() / total).coerceIn(0f, 1f)).height(sc.d(6))
                    .background(Brush.horizontalGradient(listOf(theme.accentDark, theme.accentLight)))
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// BAS DE LA FICHE (maquette validee le 17/12) : guide parental en cartes a jauge, tuiles claires
// pour la production et la chaine.

/** Le titre d'une rubrique du bas de fiche, en capitales or. */
@Composable
fun IrisSectionCap(sc: IrisScale, text: String, aside: String? = null) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(sc.d(20))) {
        Text(text.uppercase(), color = LocalIrisTheme.current.accent, fontFamily = IrisFont,
            fontSize = sc.s(17), letterSpacing = sc.s(3), fontWeight = FontWeight.SemiBold, maxLines = 1)
        if (!aside.isNullOrBlank()) IrisLine(sc, aside, 18, IrisColors.t3)
    }
}

/** Une carte du guide parental : theme, jauge a 3 crans, niveau. Pas focalisable. [level] 0..3. */
@Composable
fun IrisParentalCard(sc: IrisScale, label: String, severity: String, level: Int) {
    val theme = LocalIrisTheme.current
    val tone = when {
        level >= 3 -> Color(0xFFFF7A59)
        level == 2 -> theme.accent
        level == 1 -> theme.accentLight
        else -> IrisColors.t3
    }
    val shape = RoundedCornerShape(sc.d(18))
    Column(
        Modifier.width(sc.d(282)).height(sc.d(128)).clip(shape).background(IrisColors.card)
            .border(sc.d(1), IrisColors.border, shape).padding(horizontal = sc.d(24), vertical = sc.d(22))
    ) {
        IrisLine(sc, label, 21, IrisColors.t1, FontWeight.SemiBold)
        Spacer(Modifier.height(sc.d(18)))
        Row(horizontalArrangement = Arrangement.spacedBy(sc.d(6))) {
            repeat(3) { i ->
                Box(Modifier.weight(1f).height(sc.d(8)).clip(RoundedCornerShape(sc.d(4)))
                    .background(if (i < level) tone else Color.White.copy(alpha = .12f)))
            }
        }
        Spacer(Modifier.height(sc.d(10)))
        IrisLine(sc, severity, 18, tone, FontWeight.SemiBold)
    }
}

const val IRIS_COMPANY_WIDTH = 282

/** Tuile claire d'un studio ou d'une chaine : logo d'origine, nom dessous. */
@Composable
fun IrisCompanyTile(
    sc: IrisScale,
    name: String,
    logo: String?,
    modifier: Modifier,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    var failed by remember(logo) { mutableStateOf(false) }
    Column(Modifier.width(sc.d(IRIS_COMPANY_WIDTH))) {
        IrisFocusBox(sc, IRIS_COMPANY_WIDTH, 150, 18, modifier, onFocused, onClick) {
            Box(
                Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFF4F1EC), Color(0xFFE4E0D9)))),
                contentAlignment = Alignment.Center
            ) {
                if (!logo.isNullOrBlank() && !failed) {
                    val context = LocalContext.current
                    AsyncImage(
                        model = remember(logo) { ImageRequest.Builder(context).data(logo).build() },
                        contentDescription = name,
                        onError = { failed = true },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.width(sc.d(200)).height(sc.d(72))
                    )
                } else {
                    Box(Modifier.padding(horizontal = sc.d(20))) {
                        IrisLine(sc, name, 24, Color(0xFF1A1A1A), FontWeight.Bold)
                    }
                }
            }
        }
        Spacer(Modifier.height(sc.d(14)))
        IrisLine(sc, name, 20, IrisColors.t1, FontWeight.SemiBold)
    }
}
