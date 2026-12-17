package com.nuvio.tv.ui.iris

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
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.LaunchedEffect
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.nuvio.tv.R

/**
 * Les briques d'Iris. TOUTES les pages s'en servent : accueil, fiches, univers, bibliotheque,
 * recherche, parametres. Regles communes :
 *  - toute mesure est en PIXELS DU REFERENTIEL 1920 x 1080 et passe par IrisScale ;
 *  - toute couleur vient d'IrisColors (fixe) ou de LocalIrisTheme (accent, logo, halo) ;
 *  - tout element interactif est focalisable et porte le meme focus : bordure 3 px, halo,
 *    agrandissement (1.04 pour une carte, 1.02 pour un bouton), 180 ms / 120 ms.
 */

/**
 * Le logo (v2) : le croissant, teinte par la couleur du logo, et le lettrage en blanc casse --
 * deux couches vectorielles de meme viewport, superposees a taille egale. Seul le croissant
 * suit la couleur ; on ne teinte jamais le logo entier.
 *
 * Hauteur 74 : la largeur (158) est celle de l'ancien logo, donc les onglets ne bougent pas, et
 * les lettres gardent leur taille. Le croissant depasse la barre de 5 px en haut et en bas,
 * d'ou `requiredHeight` : il se centre sans agrandir la barre.
 */
@Composable
fun IrisWordmark(sc: IrisScale, modifier: Modifier = Modifier, height: Int = 74) {
    Box(modifier.requiredHeight(sc.d(height)).width(sc.d(height * 2.14f))) {
        Icon(
            painter = painterResource(R.drawable.iris_crescent_mask),
            contentDescription = "Iris",
            tint = LocalIrisTheme.current.logo,
            modifier = Modifier.matchParentSize()
        )
        Icon(
            painter = painterResource(R.drawable.iris_wordmark_mask),
            contentDescription = null,
            tint = IrisColors.t1,
            modifier = Modifier.matchParentSize()
        )
    }
}

/**
 * Bouton : hauteur 64, rayon 18, icone 28, ecart 14. Mesure sur la maquette : le libelle est en
 * 22 (« Choisir ma version » y fait 181 px de large), le bouton principal a 44 px de marge
 * interne et les secondaires 30 -- c'est ce qui donne au principal sa largeur d'avance.
 */
@Composable
fun IrisButton(
    sc: IrisScale,
    label: String,
    icon: ImageVector?,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** 64 partout ; 72 sur la fiche, ou la maquette 02 dessine des boutons plus hauts. */
    height: Int = 64,
    fontSize: Int = 22,
    onFocused: () -> Unit = {}
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(18))
    val tall = height > 64
    val outline = when {
        focused -> theme.focusBorder
        primary -> theme.accentLight
        else -> theme.accent.copy(alpha = .28f)
    }
    Row(
        modifier
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .irisFocusable(onClick)
            .graphicsLayer { val s = 1f + 0.02f * p; scaleX = s; scaleY = s }
            .height(sc.d(height)).widthIn(min = sc.d(176))
            // Le bouton primaire garde un leger halo au repos : c'est lui qui appelle l'oeil.
            .irisHalo(theme.accent, { theme.halo * (if (primary) 0.45f + 0.55f * p else p) }, sc.d(18), sc.d(24))
            .clip(shape)
            .then(
                if (primary) Modifier.background(
                    Brush.verticalGradient(
                        0f to lerp(theme.accent, theme.accentLight, .55f),
                        .5f to theme.accent,
                        1f to lerp(theme.accent, theme.accentDark, .45f)
                    )
                ) else Modifier.background(Color(0xFF0C0A08).copy(alpha = .82f))
            )
            .border(sc.d(if (focused) 3f else if (primary) 2f else 1.5f) * theme.border, outline, shape)
            .padding(horizontal = sc.d(if (primary) 44 else if (tall) 36 else 30)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(sc.d(14), Alignment.CenterHorizontally)
    ) {
        val content = if (primary) IrisColors.onAccent else IrisColors.t1
        if (icon != null) Icon(icon, null, Modifier.size(sc.d(if (tall) 32 else 28)), tint = content)
        Text(label, color = content, fontFamily = IrisFont, fontSize = sc.s(fontSize),
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium,
            letterSpacing = sc.s(0), maxLines = 1, softWrap = false)
    }
}

/**
 * Pastille : hauteur 32, marge 9, rayon 6, texte 18/600. `accent` = bordure et texte dores.
 * « Dolby Vision » et « Atmos » portent le double D devant leur nom, comme sur la maquette 01.
 */
@Composable
fun IrisBadges(sc: IrisScale, badges: List<Pair<String, Boolean>>, modifier: Modifier = Modifier) {
    if (badges.isEmpty()) return
    val theme = LocalIrisTheme.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(sc.d(8))) {
        badges.forEach { (label, accent) ->
            val shape = RoundedCornerShape(sc.d(6))
            Box(
                Modifier.height(sc.d(32)).clip(shape)
                    .background(Color.Black.copy(alpha = .75f))
                    .border(sc.d(1), if (accent) theme.accent else Color.White.copy(alpha = .3f), shape)
                    .padding(horizontal = sc.d(9)),
                contentAlignment = Alignment.Center
            ) {
                val ink = if (accent) theme.accent else IrisColors.t1
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sc.d(6))) {
                    if (label == "Dolby Vision" || label == "Atmos") {
                        Icon(IrisIcons.DolbyMark, null, Modifier.width(sc.d(26)).height(sc.d(14)), tint = ink)
                    }
                    Text(label, color = ink,
                        fontFamily = IrisFont, fontSize = sc.s(18), fontWeight = FontWeight.SemiBold,
                        letterSpacing = sc.s(0.1f), maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/** Titre de section : 28/500 (l'image de la maquette est en 500, pas en 600), 14 sous le titre. */
@Composable
fun IrisSectionTitle(sc: IrisScale, text: String, modifier: Modifier = Modifier) {
    Text(text, color = IrisColors.t1, fontFamily = IrisFont,
        fontSize = sc.s(28), fontWeight = FontWeight.Medium, letterSpacing = sc.s(0),
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(bottom = sc.d(14)))
}

/**
 * Tuile de colonne laterale, mesuree sur la maquette : 372 x 80, rayon 16, un voile clair a 6 %
 * SANS bordure marquee (un filet a peine visible). L'icone fait 40, au trait, dans SA couleur
 * (orange, cyan, violet, jaune) : c'est elle qui porte la hierarchie, pas l'accent. Le texte
 * commence a 94 px du bord ; titre 24 en 500, detail 19 en gris clair.
 */
@Composable
fun IrisTile(
    sc: IrisScale,
    icon: ImageVector,
    name: String,
    detail: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    tint: Color? = null
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(16))
    Row(
        modifier.fillMaxWidth().height(sc.d(80))
            .then(
                if (onClick != null) Modifier.onFocusChanged { focused = it.isFocused }.irisFocusable(onClick)
                else Modifier
            )
            .graphicsLayer { val s = 1f + 0.02f * p; scaleX = s; scaleY = s }
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(16), sc.d(20))
            .clip(shape)
            .background(Color.White.copy(alpha = if (focused) .10f else .06f))
            .border(
                if (focused) sc.d(3) * theme.border else sc.d(1),
                if (focused) theme.focusBorder else Color.White.copy(alpha = .07f),
                shape
            )
            .padding(start = sc.d(22), end = sc.d(18)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(sc.d(32))
    ) {
        Icon(icon, null, Modifier.size(sc.d(40)), tint = tint ?: theme.accent)
        Column {
            Text(name, color = IrisColors.t1, fontFamily = IrisFont,
                fontSize = sc.s(24), lineHeight = sc.s(30), fontWeight = FontWeight.Medium,
                letterSpacing = sc.s(0), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(19),
                lineHeight = sc.s(26), letterSpacing = sc.s(0),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * LA carte d'Iris. Une seule, pour toutes les rangees de toutes les pages : seuls la taille et
 * ce qu'on incruste changent. Rayon 14, bordure 1 px #353535, focus 3 px + halo + 1.04.
 *
 * `caption` : le titre, la sous-ligne et la barre de progression sont incrustes en bas de
 * l'image, sur un degrade -- c'est le dessin de « Reprendre ma séance ». Sans `caption`,
 * l'image est seule : c'est le cas des vignettes de La Régie, qui portent deja leur titre et
 * leurs mentions (VFF, 4K, note) DESSINES dans l'image. Les recouvrir les rendrait illisibles.
 */
@Composable
fun IrisCard(
    sc: IrisScale,
    width: Int,
    height: Int,
    image: String?,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    progress: Float? = null,
    cornerLabel: String? = null,
    caption: Boolean = false,
    loading: Boolean = false,
    emoji: String? = null,
    titleLogo: String? = null,
    imageBias: Float = 0f,
    fit: Boolean = false,
    imageExtras: Map<String, String> = emptyMap(),
    captionOnFallback: Boolean = false,
    focusGif: String? = null,
    /** Le numero en haut a gauche (l'ordre d'une saga, maquette 17). */
    indexLabel: String? = null,
    /** L'etiquette d'angle en or (« CE FILM ») au lieu du gris. */
    cornerAccent: Boolean = false,
    onFocused: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(14))
    Box(
        modifier
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .irisFocusable(onClick, onLongClick)
            .graphicsLayer { val s = 1f + 0.04f * p; scaleX = s; scaleY = s }
            .size(sc.d(width), sc.d(height))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(14), sc.d(24))
            .clip(shape)
            .background(IrisColors.card)
            .border(if (focused) sc.d(3) * theme.border else sc.d(1), if (focused) theme.focusBorder else IrisColors.cardBorder, shape)
    ) {
        var failed by remember(image) { mutableStateOf(false) }
        // Comme Arc : si l'image enrichie n'a pas pu etre servie, c'est l'image de repli, sans
        // titre, qui s'affiche -- alors le titre revient sur la carte.
        var fellBack by remember(image) { mutableStateOf(false) }
        val hasImage = !loading && !image.isNullOrBlank() && !failed
        if (hasImage) {
            val context = LocalContext.current
            val request = remember(image, imageExtras) {
                ImageRequest.Builder(context).data(image).apply {
                    if (imageExtras.isNotEmpty()) memoryCacheKeyExtras(imageExtras)
                }.build()
            }
            AsyncImage(
                model = request,
                contentDescription = title,
                contentScale = if (fit) ContentScale.Fit else ContentScale.Crop,
                alignment = BiasAlignment(0f, imageBias),
                onSuccess = { if (captionOnFallback) fellBack = it.result.request.data != image },
                onError = { failed = true },
                modifier = Modifier.fillMaxSize()
            )
        } else if (!loading) {
            // Pas d'image : le titre (ou l'emoji du dossier) tient lieu de visuel.
            Column(
                Modifier.fillMaxSize().padding(sc.d(16)),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!emoji.isNullOrBlank()) Text(emoji, fontSize = sc.s(48))
                if (!caption) Text(title, color = IrisColors.t1, fontFamily = IrisFont,
                    fontSize = sc.s(22), lineHeight = sc.s(28), letterSpacing = sc.s(0),
                    fontWeight = FontWeight.Medium, textAlign = TextAlign.Center,
                    maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        if (focusGif != null && focused && !loading) IrisFocusGif(focusGif)
        if ((caption || fellBack) && !loading) {
            // Sous un logo de titre, le voile est plus dense : un logo colore (le rouge de
            // « The Batman ») se perdait sur un fond de la meme teinte.
            val logoVeil = !titleLogo.isNullOrBlank()
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                .28f to Color.Transparent, .62f to Color.Black.copy(alpha = if (logoVeil) .74f else .55f),
                1f to Color.Black.copy(alpha = if (logoVeil) .96f else .92f)
            )))
            Column(
                Modifier.align(Alignment.BottomStart)
                    .padding(horizontal = sc.d(18)).padding(bottom = sc.d(14)).fillMaxWidth()
            ) {
                // Le logo du titre quand on l'a (la « typo » du film), sinon le titre en texte.
                // Un logo qui ne charge pas rend la place au texte : jamais de carte sans nom.
                val cardLogo = IrisLogoGuard.corrected(titleLogo)
                var logoFailed by remember(cardLogo) { mutableStateOf(false) }
                if (!cardLogo.isNullOrBlank() && !logoFailed) {
                    AsyncImage(
                        model = cardLogo,
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.BottomStart,
                        onError = { logoFailed = true },
                        modifier = Modifier.padding(bottom = sc.d(6)).size(sc.d(210), sc.d(50))
                    )
                } else {
                    Text(title, color = IrisColors.t1, fontFamily = IrisFont,
                        fontSize = sc.s(22), lineHeight = sc.s(28), fontWeight = FontWeight.Medium,
                        letterSpacing = sc.s(0), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(18),
                        lineHeight = sc.s(24), letterSpacing = sc.s(0),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (progress != null) {
                    Box(
                        Modifier.padding(top = sc.d(8)).fillMaxWidth().height(sc.d(5))
                            .clip(RoundedCornerShape(sc.d(4)))
                            .background(Color.White.copy(alpha = .2f))
                    ) {
                        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight()
                            .background(Brush.horizontalGradient(listOf(theme.accentDark, theme.accentLight))))
                    }
                }
            }
        }
        if (!cornerLabel.isNullOrBlank() && !loading) {
            val badge = RoundedCornerShape(sc.d(6))
            Box(
                Modifier.align(Alignment.TopEnd).padding(sc.d(10)).height(sc.d(28)).clip(badge)
                    .background(Color.Black.copy(alpha = .75f))
                    .border(sc.d(if (cornerAccent) 1.5f else 1f), if (cornerAccent) theme.accent else Color.White.copy(alpha = .3f), badge)
                    .padding(horizontal = sc.d(8)),
                contentAlignment = Alignment.Center
            ) {
                Text(cornerLabel, color = if (cornerAccent) theme.accent else IrisColors.t1, fontFamily = IrisFont,
                    fontSize = sc.s(16), fontWeight = FontWeight.SemiBold, letterSpacing = sc.s(0.1f),
                    maxLines = 1, softWrap = false)
            }
        }
        if (!indexLabel.isNullOrBlank() && !loading) {
            val badge = RoundedCornerShape(sc.d(9))
            Box(
                Modifier.align(Alignment.TopStart).padding(sc.d(12)).size(sc.d(34)).clip(badge)
                    .background(Color.Black.copy(alpha = .78f)),
                contentAlignment = Alignment.Center
            ) {
                Text(indexLabel, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(19),
                    fontWeight = FontWeight.Bold, letterSpacing = sc.s(0), maxLines = 1, softWrap = false)
            }
        }
    }
}

/**
 * Le gif d'une tuile de collection, par-dessus son image fixe, comme dans Arc. Il ne part
 * qu'apres un court arret sur la tuile : un defilement rapide n'ouvre aucun decodeur (le GIF
 * se decode au processeur). Il apparait une fois charge, l'image fixe tient la place avant.
 */
@Composable
private fun BoxScope.IrisFocusGif(url: String) {
    var start by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url) { kotlinx.coroutines.delay(IRIS_FOCUS_GIF_DELAY_MS); start = true }
    if (!start) return
    var loaded by remember(url) { mutableStateOf(false) }
    val alpha by androidx.compose.animation.core.animateFloatAsState(
        if (loaded) 1f else 0f, androidx.compose.animation.core.tween(200), label = "irisFocusGif"
    )
    val context = LocalContext.current
    AsyncImage(
        model = remember(context, url) { ImageRequest.Builder(context).data(url).build() },
        contentDescription = null,
        contentScale = ContentScale.Crop,
        onSuccess = { loaded = true },
        // Une seule image : la transparence s'applique au dessin, sans couche intermediaire.
        modifier = Modifier.matchParentSize().graphicsLayer {
            this.alpha = alpha
            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
        }
    )
}

private const val IRIS_FOCUS_GIF_DELAY_MS = 350L

/** Les trois voiles du hero : horizontal (lisibilite du texte), vertical (fondu vers la page), haut (barre). */
@Composable
fun IrisHeroScrims(sc: IrisScale, modifier: Modifier = Modifier) {
    Box(modifier) {
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
            // Un cran au-dessus du prototype : sur une image claire (Nobody, fond jaune),
            // le synopsis manquait de contraste.
            0f to Color.Black.copy(alpha = .98f),
            .18f to Color.Black.copy(alpha = .92f),
            .35f to Color.Black.copy(alpha = .72f),
            .52f to Color.Black.copy(alpha = .34f),
            .70f to Color.Black.copy(alpha = .06f),
            1f to Color.Transparent
        )))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            0f to Color.Transparent,
            .58f to Color.Transparent,
            // Il finit sur la couleur de la PAGE. Il finissait sur #080808 alors que la page est
            // en #000000 : une marche de huit niveaux, donc une couture horizontale visible sous
            // le hero -- surtout sur une dalle OLED dans le noir.
            .78f to IrisColors.bg.copy(alpha = .45f),
            .92f to IrisColors.bg.copy(alpha = .92f),
            1f to IrisColors.bg
        )))
        Box(Modifier.fillMaxWidth().height(sc.d(150)).background(Brush.verticalGradient(
            listOf(Color.Black.copy(alpha = .7f), Color.Transparent)
        )))
    }
}
