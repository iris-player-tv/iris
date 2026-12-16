package com.nuvio.tv.ui.iris.player

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.MetaCastMember
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.IrisWordmark
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.rememberIrisScale
import com.nuvio.tv.ui.iris.s
import com.nuvio.tv.ui.screens.player.PlayerViewModel
import com.nuvio.tv.ui.screens.player.formatSeekTime
import com.nuvio.tv.ui.util.localizeEpisodeTitle
import java.util.Date
import kotlinx.coroutines.delay

/*
 * L'ecran de pause prolongee d'Iris. Il remplace le DESSIN de PauseOverlay d'Arc, rien d'autre :
 *  - quand il s'affiche, et comment on en sort, restent a Arc. C'est le conteneur du lecteur qui
 *    lit la telecommande (OK / Lecture = reprise, toute autre touche = retour aux commandes) ;
 *    cet ecran ne prend ni le focus ni aucune touche ;
 *  - la protection OLED est le voile global de MainActivity (ScreensaverOverlay), pose au-dessus
 *    de tout : elle s'applique ici exactement comme avant ;
 *  - les donnees sont celles qu'Arc passait deja a son ecran (titre, logo, episode, synopsis,
 *    distribution), plus le temps du lecteur pour la barre.
 *
 * Mesures : la maquette validee « pause prolongee » (photo de la tele, 14/12), ramenee a 1920.
 *
 * Contemplatif : rien n'est focalisable, rien ne bouge apres l'apparition (un fondu lent), aucun
 * flou -- deux degrades noirs fixes sur l'image figee du film.
 */
@Composable
internal fun IrisPauseScreen(
    visible: Boolean,
    viewModel: PlayerViewModel,
    title: String,
    logo: String?,
    episodeTitle: String?,
    season: Int?,
    episode: Int?,
    year: String?,
    type: String?,
    description: String?,
    cast: List<MetaCastMember>,
    showClock: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(700)),
        exit = fadeOut(tween(220)),
        modifier = modifier
    ) {
        val sc = rememberIrisScale()
        // Les genres du titre : Arc les a deja lus dans la fiche, au lancement de la lecture.
        val genres = remember(title) { viewModel.controller.metaGenres.filter { it.isNotBlank() }.take(2) }
        Box(Modifier.fillMaxSize()) {
            // Les degrades : la moitie gauche porte le texte, le bas porte la distribution, un
            // voile leger en haut pour le logo et l'heure. Fixes, dessines une fois, sans flou.
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                0f to Color.Black.copy(alpha = .95f),
                .28f to Color.Black.copy(alpha = .86f),
                .46f to Color.Black.copy(alpha = .52f),
                .62f to Color.Black.copy(alpha = .14f),
                1f to Color.Transparent
            )))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                0f to Color.Black.copy(alpha = .50f),
                .15f to Color.Transparent,
                .62f to Color.Transparent,
                .84f to Color.Black.copy(alpha = .58f),
                1f to Color.Black.copy(alpha = .90f)
            )))

            IrisPauseHeader(sc, showClock, Modifier.align(Alignment.TopStart))

            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .padding(start = sc.d(86), end = sc.d(86), bottom = sc.d(74))
            ) {
                IrisPauseIdentity(sc, viewModel, title, logo, episodeTitle, season, episode, year, type, description, genres)
                Spacer(sc, 44)
                IrisPauseProgress(sc, viewModel)
                if (cast.isNotEmpty()) {
                    Spacer(sc, 78)
                    IrisPauseCast(sc, cast)
                }
            }
        }
    }
}

@Composable
private fun Spacer(sc: IrisScale, px: Int) = androidx.compose.foundation.layout.Spacer(Modifier.height(sc.d(px)))

/** En haut : le logo Iris, un filet, « EN PAUSE » ; l'heure a droite. */
@Composable
private fun IrisPauseHeader(sc: IrisScale, showClock: Boolean, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().padding(start = sc.d(86), end = sc.d(86), top = sc.d(96)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IrisWordmark(sc, height = 50)
        Box(Modifier.padding(horizontal = sc.d(30)).width(sc.d(1.5f)).height(sc.d(36))
            .background(Color.White.copy(alpha = .45f)))
        Text(
            stringResource(R.string.iris_pause_label).uppercase(), color = IrisColors.t1.copy(alpha = .92f),
            fontFamily = IrisFont, fontSize = sc.s(23), fontWeight = FontWeight.Medium,
            letterSpacing = sc.s(3.2f), maxLines = 1
        )
        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
        if (showClock) IrisPauseClock(sc)
    }
}

/** L'heure, rafraichie a chaque changement de minute (comme l'horloge d'Arc). */
@Composable
private fun IrisPauseClock(sc: IrisScale) {
    val context = LocalContext.current
    val formatter = remember(context) { DateFormat.getTimeFormat(context) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            now = current
            delay((60_000L - current % 60_000L).coerceAtLeast(1_000L))
        }
    }
    Text(formatter.format(Date(now)), color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(40),
        fontWeight = FontWeight.Normal, letterSpacing = sc.s(0.5f), maxLines = 1)
}

/**
 * Le vrai logo du titre (sa typographie, ses couleurs), sinon le titre ecrit ; le titre de
 * l'episode en caracteres a empattements, le synopsis en trois lignes, puis les metadonnees,
 * dont le temps restant a l'accent.
 */
@Composable
private fun IrisPauseIdentity(
    sc: IrisScale,
    viewModel: PlayerViewModel,
    title: String,
    logo: String?,
    episodeTitle: String?,
    season: Int?,
    episode: Int?,
    year: String?,
    type: String?,
    description: String?,
    genres: List<String>
) {
    val theme = LocalIrisTheme.current
    val context = LocalContext.current
    val isSeries = type in listOf("series", "tv", "anime") && season != null && episode != null
    Column(Modifier.width(sc.d(880))) {
        var logoFailed by remember(logo) { mutableStateOf(false) }
        if (!logo.isNullOrBlank() && !logoFailed) {
            AsyncImage(
                model = logo,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomStart,
                onError = { logoFailed = true },
                modifier = Modifier.sizeIn(maxWidth = sc.d(760), maxHeight = sc.d(150))
            )
        } else {
            Text(title, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(72),
                lineHeight = sc.s(80), fontWeight = FontWeight.SemiBold, letterSpacing = sc.s(-0.5f),
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        val epTitle = episodeTitle?.takeIf { it.isNotBlank() && isSeries }?.localizeEpisodeTitle(context)
        if (epTitle != null) {
            Text(epTitle, color = IrisColors.t1, fontFamily = FontFamily.Serif, fontSize = sc.s(48),
                lineHeight = sc.s(58), fontWeight = FontWeight.Normal, letterSpacing = sc.s(0.2f),
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = sc.d(16)))
        }
        if (!description.isNullOrBlank()) {
            Text(description, color = IrisColors.t1.copy(alpha = .9f), fontFamily = IrisFont, fontSize = sc.s(27),
                lineHeight = sc.s(40), letterSpacing = sc.s(0), maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = sc.d(if (epTitle != null) 22 else 28)))
        }
        val timeline by viewModel.playbackTimeline.collectAsState()
        val remaining = (timeline.duration - timeline.playbackPosition).takeIf { timeline.duration > 0 && !timeline.isLive }
        val parts = buildList {
            if (isSeries) add(stringResource(R.string.iris_pause_episode_line, season!!, episode!!))
            if (genres.isNotEmpty()) add(genres.joinToString(" • "))
            year?.takeIf { it.isNotBlank() }?.let { add(it) }
        }
        val remainingLabel = remaining?.let { formatRemaining(it) }?.let { stringResource(R.string.iris_pause_remaining, it) }
        if (parts.isNotEmpty() || remainingLabel != null) {
            Row(Modifier.padding(top = sc.d(28)), verticalAlignment = Alignment.CenterVertically) {
                val all = parts + listOfNotNull(remainingLabel)
                all.forEachIndexed { i, part ->
                    if (i > 0) Box(Modifier.padding(horizontal = sc.d(20)).width(sc.d(1.5f)).height(sc.d(24))
                        .background(Color.White.copy(alpha = .35f)))
                    val accent = part == remainingLabel && i == all.lastIndex
                    Text(part, color = if (accent) theme.accent else IrisColors.t2, fontFamily = IrisFont,
                        fontSize = sc.s(23), fontWeight = if (accent) FontWeight.SemiBold else FontWeight.Normal,
                        letterSpacing = sc.s(0), maxLines = 1)
                }
            }
        }
    }
}

/** « 28 min », « 1 h 05 » : le temps qu'il reste, arrondi a la minute superieure. */
private fun formatRemaining(ms: Long): String {
    val minutes = ((ms.coerceAtLeast(0L) + 59_999L) / 60_000L)
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "$h h ${m.toString().padStart(2, '0')}" else "$m min"
}

/**
 * L'icone de pause (un repere, pas un bouton), le temps ecoule, la barre a l'accent avec son
 * curseur, le temps restant.
 */
@Composable
private fun IrisPauseProgress(sc: IrisScale, viewModel: PlayerViewModel) {
    val theme = LocalIrisTheme.current
    val timeline by viewModel.playbackTimeline.collectAsState()
    val duration = timeline.duration
    if (duration <= 0L || timeline.isLive) return
    val position = timeline.playbackPosition.coerceIn(0L, duration)
    val fraction = position.toFloat() / duration
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(sc.d(64)).border(sc.d(2.5f), theme.accent, CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(IrisIcons.Pause, null, Modifier.size(sc.d(24)), tint = theme.accent) }
        Text(formatSeekTime(position), color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(24),
            letterSpacing = sc.s(0), maxLines = 1, modifier = Modifier.padding(start = sc.d(30)))
        Box(
            Modifier.padding(horizontal = sc.d(30)).width(sc.d(540)).height(sc.d(20)),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(Modifier.fillMaxWidth().height(sc.d(5)).clip(RoundedCornerShape(sc.d(3)))
                .background(Color.White.copy(alpha = .26f))) {
                Box(Modifier.fillMaxWidth(fraction).fillMaxHeight()
                    .background(Brush.horizontalGradient(listOf(theme.accentDark, theme.accent, theme.accentLight))))
            }
            // Le curseur, pose au bout du remplissage.
            Box(Modifier.fillMaxWidth(fraction.coerceAtLeast(.001f)), contentAlignment = Alignment.CenterEnd) {
                Box(Modifier.size(sc.d(18)).background(theme.accentLight, CircleShape))
            }
        }
        Text("−" + formatSeekTime(duration - position), color = IrisColors.t2, fontFamily = IrisFont,
            fontSize = sc.s(24), letterSpacing = sc.s(0), maxLines = 1)
    }
}

/**
 * La distribution, en cartes : le portrait a gauche, le nom sur deux lignes a droite. Rien
 * n'est focalisable -- on la lit comme un generique, ce n'est pas une rangee de navigation.
 */
@Composable
private fun IrisPauseCast(sc: IrisScale, cast: List<MetaCastMember>) {
    val shown = remember(cast) {
        (cast.filter { !it.photo.isNullOrBlank() } + cast.filter { it.photo.isNullOrBlank() }).take(5)
    }
    val shape = RoundedCornerShape(sc.d(16))
    Row(horizontalArrangement = Arrangement.spacedBy(sc.d(32))) {
        shown.forEach { member ->
            Row(
                // 5 cartes entre les marges de 86 : (1748 - 4 x 32) / 5 = 324, comme sur la photo.
                Modifier.width(sc.d(324)).height(sc.d(136)).clip(shape)
                    .background(Color(0xFF101010).copy(alpha = .78f))
                    .border(sc.d(1.5f), Color.White.copy(alpha = .14f), shape),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.width(sc.d(124)).fillMaxHeight().background(IrisColors.card),
                    contentAlignment = Alignment.Center
                ) {
                    if (!member.photo.isNullOrBlank()) {
                        AsyncImage(model = member.photo, contentDescription = member.name,
                            contentScale = ContentScale.Crop, alignment = Alignment.TopCenter,
                            modifier = Modifier.fillMaxSize())
                    } else {
                        Text(initials(member.name), color = IrisColors.t2, fontFamily = IrisFont,
                            fontSize = sc.s(34), fontWeight = FontWeight.Medium, maxLines = 1)
                    }
                }
                Text(twoLines(member.name), color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(27),
                    lineHeight = sc.s(34), fontWeight = FontWeight.Normal, letterSpacing = sc.s(0),
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = sc.d(28), end = sc.d(16)))
            }
        }
    }
}

/** « Simon Baker » -> « Simon » / « Baker », comme sur la maquette. */
private fun twoLines(name: String): String {
    val i = name.trim().indexOf(' ')
    return if (i > 0) name.trim().substring(0, i) + "\n" + name.trim().substring(i + 1) else name
}

private fun initials(name: String): String =
    name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
