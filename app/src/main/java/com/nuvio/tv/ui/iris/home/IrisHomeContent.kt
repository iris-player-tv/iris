@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.nuvio.tv.ui.iris.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import com.nuvio.tv.ui.iris.IrisLogoGuard
import com.nuvio.tv.ui.iris.tonight.IrisEnvieTile
import com.nuvio.tv.ui.iris.tonight.IrisReasonLine
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.nuvio.tv.ui.components.AutoScrollingText
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.ui.iris.IrisBadges
import com.nuvio.tv.ui.iris.IrisButton
import com.nuvio.tv.ui.iris.IrisCard
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisHeroScrims
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.iris.IrisText
import com.nuvio.tv.ui.iris.IRIS_ROWS_CACHE_WINDOW
import com.nuvio.tv.ui.iris.IrisRowPrefetch
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.irisVisibleCards
import com.nuvio.tv.ui.iris.IrisSectionTitle
import com.nuvio.tv.ui.iris.IrisTile
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.s
import com.nuvio.tv.ui.iris.IrisFont
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * L'ACCUEIL D'IRIS. Le seul.
 *
 * Geometrie, en pixels du referentiel 1920 x 1080 (maquette 01 et prototype valides) :
 *   - image du hero : toute la largeur, de y = 0 a y = 660, SOUS la barre de navigation ;
 *   - texte du hero : x = 112, y = 118 ; logo 540 x 140 ; boutons a y = 484 ;
 *   - points : a droite (marge 68), y = 560 ;
 *   - rangees : a partir de y = 610, de x = 68 a x = 1476 (colonne principale 1408) ;
 *   - « Ton espace » : x = 1512, y = 610, largeur 372.
 *
 * FOCUS. Tout est explicite, rien n'est laisse a la recherche spatiale la ou elle pourrait
 * hesiter : gauche/droite parcourent la rangee carte par carte et la carte en focus se cale
 * a gauche ; haut/bas changent de rangee en revenant sur la derniere carte visitee ; la
 * rangee en focus se cale sous le hero. Le hero suit la carte en focus apres 400 ms.
 *
 * LES ACTIONS DU HERO (revu le 14/12 apres essai sur la television). Avant, on ne les
 * atteignait que par Haut depuis la PREMIERE rangee : sur toutes les autres, Haut changeait
 * de rangee, donc de titre, et les boutons du film qu'on regardait restaient hors de portee.
 * Desormais :
 *   - OK sur un film ou une serie MONTE aux boutons du hero, sur « Voir le film ». Le hero
 *     est fige sur ce titre. OK une seconde fois lance ; Droite donne « Choisir ma version »
 *     puis « Details ». C'est le geste « je choisis ce titre, que puis-je en faire ».
 *   - Bas ou Retour depuis les boutons REVIENT sur la carte qu'on avait quittee.
 *   - Haut depuis la premiere rangee monte aussi aux boutons (ils sont juste au-dessus) ;
 *     Haut depuis les boutons monte a la barre.
 *   - Une seance en cours, un dossier, une chaine : OK garde son action directe (reprendre,
 *     ouvrir). L'appui long garde le menu d'Arc.
 */

private const val HERO_SETTLE_MS = 400L

/**
 * FLUIDITE (17/12). Le zoom lent du hero dure 18 s et repartait a chaque changement de titre :
 * pendant la navigation il tournait donc sans arret, et l'ecran entier se redessinait a chaque
 * image, meme telecommande posee (banc « Cadence » : 120 images en 20 s au repos). Arc n'a pas
 * de zoom et ne redessine rien au repos -- d'ou l'ecart ressenti sur une box TV, a profil
 * identique. Le zoom n'attend plus que le titre reste a l'ecran : il ne part qu'apres ce delai.
 */
private const val HERO_ZOOM_IDLE_MS = 4_000L

/**
 * Le texte du hero est ANCRE EN BAS, juste au-dessus des boutons : logo, ligne d'infos,
 * pastilles, synopsis s'empilent vers le haut a partir de la. Avant, le bloc partait du haut
 * avec une hauteur fixe : sans pastilles (le cas courant), il laissait 90 px de vide entre le
 * synopsis et les boutons, contre 30 sur la maquette. Les boutons, eux, ne bougent jamais.
 */
private const val HERO_BUTTONS_TOP = 484
private const val HERO_TEXT_GAP = 30
private const val HERO_TEXT_TOP = 104
private const val HERO_TEXT_HEIGHT = HERO_BUTTONS_TOP - HERO_TEXT_GAP - HERO_TEXT_TOP
private val horloge: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** La ligne annee / genres / duree : un gris clair, mesure sur la maquette. */
private val HeroMetaColor = Color(0xFFD6D6D6)

/**
 * AUCUN DEFILEMENT AUTOMATIQUE AU FOCUS. Sur Android TV, une liste recentre d'elle-meme
 * l'element qui prend le focus (pivot a 30 % de la liste, ou le defilement doux d'Arc). Iris
 * cale deja lui-meme la rangee sous le hero et la carte a gauche : les deux mecanismes se
 * battaient. Vu sur l'emulateur le 14/12 : au retour des boutons du hero vers une carte, la
 * liste glissait de 90 px et laissait depasser la rangee precedente sous le hero. Ici, seul
 * le calage d'Iris fait defiler.
 */
private val IrisNoAutoScroll = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}

/** Les rangees composees s'inscrivent ici, pour qu'on puisse leur rendre le focus. */
private class RowRegistry {
    val focus = HashMap<String, () -> Unit>()
}

@Composable
fun IrisHomeContent(
    model: IrisHomeModel,
    actions: IrisHomeActions,
    modifier: Modifier = Modifier,
    /** Le hero d'une carte, tel qu'il doit s'afficher maintenant (enrichissement, pastilles). */
    heroFor: (IrisCardModel) -> IrisHeroModel = { it.hero }
) {
    IrisText {
    CompositionLocalProvider(LocalBringIntoViewSpec provides IrisNoAutoScroll) {
    BoxWithConstraints(modifier.fillMaxSize().background(IrisColors.bg)) {
        val sc = com.nuvio.tv.ui.iris.rememberIrisScale(maxWidth.value, maxHeight.value)
        val rows = model.rows
        val latestRows by rememberUpdatedState(rows)
        val latestActions by rememberUpdatedState(actions)
        val scope = rememberCoroutineScope()
        val columnState = rememberLazyListState(cacheWindow = IRIS_ROWS_CACHE_WINDOW)
        val registry = remember { RowRegistry() }
        val heroFocus = remember { FocusRequester() }

        // Ou est le focus, et quel titre le hero montre. Gardes a travers un aller-retour
        // vers une fiche : au retour on retrouve la meme rangee, la meme carte, le meme hero.
        var focusedRowKey by rememberSaveable { mutableStateOf<String?>(null) }
        var focusedCardKey by rememberSaveable { mutableStateOf<String?>(null) }
        var settledRowKey by rememberSaveable { mutableStateOf<String?>(null) }
        var settledCardKey by rememberSaveable { mutableStateOf<String?>(null) }

        val settledRow = remember(rows, settledRowKey) {
            rows.firstOrNull { it.key == settledRowKey } ?: rows.firstOrNull { r -> r.cards.any { !it.loading } }
        }
        val settledCard = remember(settledRow, settledCardKey) {
            settledRow?.cards?.firstOrNull { it.key == settledCardKey && !it.loading }
                ?: settledRow?.cards?.firstOrNull { !it.loading }
        }

        // Le hero attend que le focus se pose : pendant un defilement, il ne bouge pas.
        LaunchedEffect(focusedRowKey, focusedCardKey) {
            val rk = focusedRowKey ?: return@LaunchedEffect
            val ck = focusedCardKey ?: return@LaunchedEffect
            if (rk == settledRowKey && ck == settledCardKey) return@LaunchedEffect
            delay(HERO_SETTLE_MS)
            val row = latestRows.firstOrNull { it.key == rk } ?: return@LaunchedEffect
            val card = row.cards.firstOrNull { it.key == ck } ?: return@LaunchedEffect
            if (card.loading) return@LaunchedEffect
            settledRowKey = rk
            settledCardKey = ck
        }
        // La source apprend quel titre le hero montre (enrichissement, pastilles).
        LaunchedEffect(settledRow?.key, settledCard?.key) {
            val row = settledRow ?: return@LaunchedEffect
            val card = settledCard ?: return@LaunchedEffect
            latestActions.onHeroSettled(row, card)
        }

        val focusRow: (Int) -> Unit = { index ->
            scope.launch {
                val list = latestRows
                val row = list.getOrNull(index) ?: return@launch
                // Une rangee preparee d'avance existe deja sans etre a l'ecran : on la fait
                // venir d'abord, comme une rangee pas encore construite.
                val onScreen = columnState.layoutInfo.visibleItemsInfo.any { it.index == index }
                if (registry.focus[row.key] == null || !onScreen) {
                    columnState.scrollToItem(index)
                    repeat(2) { withFrameNanos { } }
                }
                registry.focus[row.key]?.invoke()
            }
        }

        // Premier focus, et retour d'une fiche : sur la rangee qu'on avait quittee.
        val hasRows = rows.isNotEmpty()
        LaunchedEffect(hasRows) {
            if (!hasRows) return@LaunchedEffect
            repeat(2) { withFrameNanos { } }
            val index = latestRows.indexOfFirst { it.key == focusedRowKey }.takeIf { it >= 0 } ?: 0
            focusRow(index)
        }

        val hero = settledCard?.let(heroFor)
        val heroHasButtons by rememberUpdatedState(hero != null && hero.kind != IrisHeroKind.NONE)

        // OK sur un film ou une serie : le hero se fige sur ce titre et le focus monte a ses
        // boutons. Si, pour une raison quelconque, les boutons ne prennent pas le focus,
        // on retombe sur l'action d'origine (ouvrir la fiche) : OK ne reste jamais sans effet.
        val selectCard: (IrisRowModel, IrisCardModel) -> Unit = { row, card ->
            val kind = card.hero.kind
            if (kind != IrisHeroKind.MOVIE && kind != IrisHeroKind.SERIES) {
                latestActions.onCardClick(row, card)
            } else {
                focusedRowKey = row.key
                focusedCardKey = card.key
                settledRowKey = row.key
                settledCardKey = card.key
                scope.launch {
                    repeat(2) { withFrameNanos { } }
                    val r: Any? = runCatching { heroFocus.requestFocus() }.getOrNull()
                    if (r == null || r == false) latestActions.onCardClick(row, card)
                }
            }
        }

        HeroBackdrop(sc, hero?.backdrop)

        if (hero != null && settledRow != null && settledCard != null) {
            HeroInfo(sc, hero, Modifier.offset(x = sc.d(112), y = sc.d(HERO_TEXT_TOP)))
            HeroButtons(
                sc = sc,
                hero = hero,
                primaryFocus = heroFocus,
                onAction = { action -> latestActions.onHeroAction(settledRow, settledCard, action) },
                onDown = {
                    val index = latestRows.indexOfFirst { it.key == focusedRowKey }.takeIf { it >= 0 } ?: 0
                    focusRow(index)
                },
                modifier = Modifier.offset(x = sc.d(112), y = sc.d(HERO_BUTTONS_TOP))
            )
            val position = settledRow.cards.indexOfFirst { it.key == settledCard.key }
            HeroDots(sc, settledRow.cards.size, position)
        }

        if (rows.isEmpty()) {
            EmptyHome(sc, model.loading, actions.onOpenAddons)
        } else {
            // Les rangees. Le conteneur commence a y = 610 : au-dessus, c'est le hero.
            LazyColumn(
                state = columnState,
                modifier = Modifier.padding(top = sc.d(610)).fillMaxSize(),
                contentPadding = PaddingValues(bottom = sc.d(360)),
                verticalArrangement = Arrangement.spacedBy(sc.d(28))
            ) {
                itemsIndexed(rows, key = { _, row -> row.key }) { rowIndex, row ->
                    IrisHomeRow(
                        sc = sc,
                        row = row,
                        // Sans « Ton espace », la rangee prend toute la largeur.
                        rightMargin = if (model.space.isNotEmpty()) 444 else 0,
                        registry = registry,
                        onCardFocused = { index, card ->
                            focusedRowKey = row.key
                            focusedCardKey = card.key
                            // Gauche / droite dans une rangee deja calee : rien a faire defiler.
                            // Avant, chaque carte relancait aussi ce defilement vertical, en plus
                            // de celui de sa rangee : deux animations par appui au lieu d'une.
                            val inPlace = columnState.firstVisibleItemIndex == rowIndex &&
                                columnState.firstVisibleItemScrollOffset == 0
                            if (!inPlace) scope.launch { columnState.animateScrollToItem(rowIndex) }
                            latestActions.onCardFocused(row, index, card)
                            if (row.hasMore && index >= row.cards.size - 4) latestActions.onRowNearEnd(row)
                        },
                        onVertical = { delta ->
                            val target = rowIndex + delta
                            when {
                                // Pas de boutons : on laisse la touche monter a la barre du haut.
                                target < 0 -> heroHasButtons && run {
                                    val r: Any? = runCatching { heroFocus.requestFocus() }.getOrNull()
                                    r != null && r != false
                                }
                                target >= latestRows.size -> true
                                else -> { focusRow(target); true }
                            }
                        },
                        onCardClick = { card -> selectCard(row, card) },
                        actions = latestActions
                    )
                }
            }
        }

        if (model.space.isNotEmpty()) {
            SpaceColumn(
                sc = sc,
                title = model.spaceTitle,
                entries = model.space,
                onClick = { entry ->
                    val index = entry.rowKey?.let { key -> latestRows.indexOfFirst { it.key == key } } ?: -1
                    if (index >= 0) focusRow(index) else latestActions.onSpaceClick(entry)
                },
                // Cale sur le bord droit (1920 - 1512 = 408) : il y reste quand l'interface est reduite.
                modifier = Modifier.offset(x = sc.d(sc.w - 408), y = sc.d(610)).width(sc.d(372))
            )
        }
    }
    }
    }
}

/**
 * L'image du hero : fondu de 350 ms d'un titre a l'autre, et un zoom tres lent, une seule fois.
 *
 * FLUIDITE (16/12). C'etait un Crossfade : il fait varier la transparence des DEUX images, et une
 * couche transparente se dessine d'abord a part, dans une image 1920 x 660 de plus, avant d'etre
 * recopiee. Deux fois par image pendant 350 ms, a chaque changement de titre -- c'est-a-dire
 * pendant qu'on navigue. Ici, l'ancienne image reste opaque dessous et la nouvelle apparait
 * par-dessus, une fois chargee, avec une transparence appliquee directement au dessin
 * (ModulateAlpha) : plus aucune image intermediaire, meme rendu a l'ecran.
 */
@Composable
private fun HeroBackdrop(sc: IrisScale, url: String?) {
    Box(Modifier.fillMaxWidth().height(sc.d(660)).clipToBounds().background(IrisColors.bgSoft)) {
        val target = url?.takeIf { it.isNotBlank() }
        // `base` : l'image affichee en plein ; `incoming` : celle qui arrive par-dessus.
        var base by remember { mutableStateOf<String?>(null) }
        var incoming by remember { mutableStateOf<String?>(null) }
        val fade = remember { Animatable(0f) }
        val scope = rememberCoroutineScope()
        LaunchedEffect(target) {
            when {
                target == null -> { base = null; incoming = null }
                target == base -> incoming = null
                base == null -> { base = target; incoming = null }
                else -> { fade.snapTo(0f); incoming = target }
            }
        }
        for (layer in listOfNotNull(base, incoming).distinct()) {
            key(layer) {
                val zoom = remember { Animatable(1f) }
                LaunchedEffect(Unit) {
                    delay(HERO_ZOOM_IDLE_MS)
                    zoom.animateTo(1.04f, tween(18_000, easing = LinearEasing))
                }
                AsyncImage(
                    model = layer,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    // object-position: center 22 %
                    alignment = BiasAlignment(0f, -0.56f),
                    onSuccess = {
                        if (layer == incoming) scope.launch {
                            fade.animateTo(1f, tween(350))
                            if (incoming == layer) { base = layer; incoming = null }
                        }
                    },
                    onError = { if (layer == incoming) incoming = null },
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        scaleX = zoom.value
                        scaleY = zoom.value
                        alpha = if (layer == incoming) fade.value else 1f
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
                )
            }
        }
        IrisHeroScrims(sc, Modifier.fillMaxSize())
    }
}

/**
 * Le texte du hero. Boite de hauteur FIXE, contenu cale EN BAS : les boutons ne bougent jamais
 * d'un titre a l'autre, et le synopsis reste toujours a la meme distance d'eux.
 */
@Composable
private fun HeroInfo(sc: IrisScale, hero: IrisHeroModel, modifier: Modifier) {
    val theme = LocalIrisTheme.current
    Column(
        modifier.height(sc.d(HERO_TEXT_HEIGHT)).widthIn(max = sc.d(1000)),
        verticalArrangement = Arrangement.Bottom
    ) {
        if (!hero.kicker.isNullOrBlank()) {
            Text(
                text = hero.kicker.uppercase(),
                color = theme.accent,
                fontFamily = IrisFont,
                fontSize = sc.s(21),
                fontWeight = FontWeight.SemiBold,
                letterSpacing = sc.s(5),
                maxLines = 1,
                modifier = Modifier.padding(bottom = sc.d(18))
            )
        }
        // Le logo REMPLIT sa boite de 540 x 140, cale en bas a gauche. Avant, il sortait a sa
        // taille de fichier : celui de Dune faisait 416 px de large, contre 500 sur la maquette.
        Box(contentAlignment = Alignment.BottomStart) {
            val heroLogo = IrisLogoGuard.corrected(hero.logo)
            var logoFailed by remember(heroLogo) { mutableStateOf(false) }
            if (!heroLogo.isNullOrBlank() && !logoFailed) {
                AsyncImage(
                    model = heroLogo,
                    contentDescription = hero.title,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.BottomStart,
                    onError = { logoFailed = true },
                    modifier = Modifier.size(sc.d(540), sc.d(140))
                )
            } else {
                Text(
                    text = hero.title,
                    color = IrisColors.t1,
                    fontFamily = IrisFont,
                    fontSize = sc.s(64),
                    lineHeight = sc.s(72),
                    letterSpacing = sc.s(-1.5f),
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Annee, genres, duree -- puis l'heure de fin estimee, en accent : c'est une
        // estimation (horloge + duree), jamais annoncee quand la duree est inconnue.
        val fin = remember(hero.runtimeMinutes, hero.remainingMinutes, hero.title) {
            (hero.remainingMinutes ?: hero.runtimeMinutes)?.takeIf { it > 0 && hero.kind != IrisHeroKind.SERIES }?.let {
                runCatching { LocalTime.now().plusMinutes(it.toLong()).format(horloge) }.getOrNull()
            }
        }
        if (hero.meta.isNotEmpty() || fin != null) {
            Row(Modifier.padding(top = sc.d(24)), verticalAlignment = Alignment.CenterVertically) {
                if (hero.meta.isNotEmpty()) {
                    Text(
                        text = hero.meta.joinToString("  •  "),
                        color = HeroMetaColor,
                        fontFamily = IrisFont,
                        fontSize = sc.s(22),
                        lineHeight = sc.s(28),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false
                    )
                }
                if (fin != null && hero.reason == null) {
                    Text(
                        text = (if (hero.meta.isNotEmpty()) "  •  " else "") +
                            stringResource(R.string.iris_ends_at, fin),
                        color = theme.accent,
                        fontFamily = IrisFont,
                        fontSize = sc.s(22),
                        lineHeight = sc.s(28),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        if (hero.badges.isNotEmpty()) {
            IrisBadges(sc, hero.badges, Modifier.padding(top = sc.d(14)))
        }
        if (hero.reason != null) {
            IrisReasonLine(sc, hero.reason, fin, Modifier.padding(top = sc.d(16)))
        }

        val mention = hero.mention?.takeIf { it.isNotBlank() }
        if (mention != null) {
            Text(
                text = mention,
                color = theme.accent,
                fontFamily = IrisFont,
                fontSize = sc.s(20),
                lineHeight = sc.s(26),
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = sc.d(14))
            )
        }
        if (hero.synopsis.isNotBlank()) {
            // Le composant d'Arc : un synopsis trop long defile doucement au lieu d'etre coupe.
            AutoScrollingText(
                text = hero.synopsis,
                style = TextStyle(fontFamily = IrisFont, fontSize = sc.s(22), lineHeight = sc.s(28)),
                // Blanc, comme sur la maquette (mesure : #FFFFFF au coeur des lettres). Il etait
                // en gris secondaire : sur la tele, le synopsis paraissait eteint.
                color = IrisColors.t1,
                maxLines = if (mention != null) 2 else 3,
                autoScrollEnabled = true,
                modifier = Modifier.padding(top = sc.d(if (mention != null) 10 else 16)).widthIn(max = sc.d(600))
            )
        }
    }
}

@Composable
private fun HeroButtons(
    sc: IrisScale,
    hero: IrisHeroModel,
    primaryFocus: FocusRequester,
    onAction: (IrisHeroAction) -> Unit,
    onDown: () -> Unit,
    modifier: Modifier
) {
    if (hero.kind == IrisHeroKind.NONE) return
    // Retour depuis les boutons : on redescend sur la carte qu'on avait quittee. On passe par
    // BackHandler et non par la touche : selon la version d'Android, Retour n'arrive plus
    // comme une touche. Compose APRES celui de la barre du haut, celui-ci passe devant.
    var inside by remember { mutableStateOf(false) }
    BackHandler(enabled = inside) { onDown() }
    Row(
        modifier.onFocusChanged { inside = it.hasFocus }.onPreviewKeyEvent { e ->
            if (e.key == Key.DirectionDown) {
                if (e.type == KeyEventType.KeyDown) onDown()
                true
            } else false
        },
        horizontalArrangement = Arrangement.spacedBy(sc.d(20))
    ) {
        val primary = stringResource(
            when (hero.kind) {
                IrisHeroKind.MOVIE -> R.string.iris_hero_play_movie
                IrisHeroKind.SERIES -> R.string.iris_hero_play_series
                IrisHeroKind.RESUME -> R.string.iris_hero_resume
                else -> R.string.iris_hero_open
            }
        )
        val single = hero.kind == IrisHeroKind.FOLDER
        IrisButton(
            sc, primary, IrisIcons.Play, true,
            onClick = { onAction(IrisHeroAction.PLAY) },
            modifier = Modifier.focusRequester(primaryFocus)
                .focusProperties {
                    left = FocusRequester.Cancel
                    if (single) right = FocusRequester.Cancel
                }
        )
        if (!single) {
            IrisButton(
                sc, stringResource(R.string.iris_hero_sources), IrisIcons.Layers, false,
                onClick = { onAction(IrisHeroAction.SOURCES) }
            )
            IrisButton(
                sc, stringResource(R.string.iris_hero_details), IrisIcons.Info, false,
                onClick = { onAction(IrisHeroAction.DETAILS) },
                // Rien a droite sur cette ligne : sans ca, la recherche sauterait a « Ton espace ».
                modifier = Modifier.focusProperties { right = FocusRequester.Cancel }
            )
        }
    }
}

/** La position dans la rangee : six points au plus, celui du titre affiche en accent. */
@Composable
private fun HeroDots(sc: IrisScale, total: Int, position: Int) {
    if (total < 2 || position < 0) return
    val theme = LocalIrisTheme.current
    val count = total.coerceAtMost(6)
    // Au-dela de six titres, la fenetre glisse et le dernier point vaut « plus loin ».
    val active = if (total <= 6) position else position.coerceAtMost(5)
    Row(
        Modifier.fillMaxWidth().offset(y = sc.d(560)).padding(end = sc.d(68)),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(count) { index ->
            val on = index == active
            Box(Modifier.size(sc.d(if (on) 12 else 10)).clip(CircleShape)
                .background(if (on) theme.accent else Color(0xFF4A4A4A)))
            if (index < count - 1) Spacer(Modifier.width(sc.d(10)))
        }
    }
}

@Composable
private fun IrisHomeRow(
    sc: IrisScale,
    row: IrisRowModel,
    rightMargin: Int,
    registry: RowRegistry,
    onCardFocused: (Int, IrisCardModel) -> Unit,
    onVertical: (Int) -> Boolean,
    onCardClick: (IrisCardModel) -> Unit,
    actions: IrisHomeActions
) {
    // Les cartes visibles d'un coup, d'apres la largeur de la rangee et celle de ses cartes.
    val prefetchCards = irisVisibleCards(
        width = sc.w.toInt() - rightMargin - 68,
        card = row.cards.firstOrNull()?.cardWidth ?: IrisCardKind.LANDSCAPE.width,
        gap = 16
    )
    val prefetch = remember { IrisRowPrefetch(prefetchCards) }
    SideEffect { prefetch.cards = prefetchCards }
    val listState: LazyListState = rememberLazyListState(prefetchStrategy = prefetch)
    var last by rememberSaveable(row.key) { mutableIntStateOf(0) }
    val requesters = remember { HashMap<Int, FocusRequester>() }
    val scope = rememberCoroutineScope()
    val count by rememberUpdatedState(row.cards.size + if (row.seeAll) 1 else 0)
    val latestRow by rememberUpdatedState(row)

    val focusIndex: (Int) -> Unit = remember {
        { target: Int ->
            scope.launch {
                if (count <= 0) return@launch
                val t = target.coerceIn(0, count - 1)
                if (requesters[t] == null) {
                    listState.scrollToItem(t)
                    repeat(2) { withFrameNanos { } }
                }
                runCatching { (requesters[t] ?: requesters.values.firstOrNull())?.requestFocus() }
            }
            Unit
        }
    }
    DisposableEffect(row.key) {
        val entry: () -> Unit = { focusIndex(last) }
        registry.focus[row.key] = entry
        onDispose { if (registry.focus[row.key] === entry) registry.focus.remove(row.key) }
    }
    // Une rangee pas encore chargee demande ses titres des qu'elle entre a l'ecran.
    if (row.loading) LaunchedEffect(row.key) { actions.onRowVisible(latestRow) }

    val seeAllWidth = row.cards.firstOrNull()?.cardWidth ?: IrisCardKind.LANDSCAPE.width
    val seeAllHeight = row.cards.firstOrNull()?.cardHeight ?: IrisCardKind.LANDSCAPE.height
    Column {
        IrisSectionTitle(sc, row.title, Modifier.padding(start = sc.d(68)).widthIn(max = sc.d(sc.w - 580)))
        LazyRow(
            state = listState,
            // De x = 0 a x = 1476 : la rangee s'arrete avant « Ton espace » (x = 1512).
            modifier = Modifier.width(sc.d(sc.w - rightMargin)).onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionRight -> if (last < count - 1) { focusIndex(last + 1); true } else false
                    Key.DirectionLeft -> { if (last > 0) focusIndex(last - 1); true }
                    Key.DirectionUp -> onVertical(-1)
                    Key.DirectionDown -> onVertical(1)
                    else -> false
                }
            },
            contentPadding = PaddingValues(start = sc.d(68), end = sc.d(68)),
            horizontalArrangement = Arrangement.spacedBy(sc.d(16))
        ) {
            itemsIndexed(row.cards, key = { _, card -> card.key }) { index, card ->
                val requester = remember { FocusRequester() }
                DisposableEffect(index) {
                    requesters[index] = requester
                    onDispose { if (requesters[index] === requester) requesters.remove(index) }
                }
                if (card.kind == IrisCardKind.ENVIE) IrisEnvieTile(
                    sc = sc,
                    title = card.title,
                    subtitle = card.subtitle,
                    image = card.image,
                    icon = card.icon,
                    icons = card.icons,
                    modifier = Modifier.focusRequester(requester),
                    onFocused = {
                        last = index
                        scope.launch { listState.animateScrollToItem(index) }
                        onCardFocused(index, card)
                    },
                    onClick = { onCardClick(card) }
                ) else {
                // Iris : une image de La Regie au logo quebecois devient fond du film + bon logo.
                val regieItem = (card.ref as? com.nuvio.tv.ui.screens.home.ModernCarouselItem)
                    ?.takeIf { card.kind == IrisCardKind.LANDSCAPE }
                val regieFix = (regieItem?.payload as? com.nuvio.tv.ui.screens.home.ModernPayload.Catalog)
                    ?.let { IrisLogoGuard.titleFix(it.itemId, it.itemType) }
                val fixedImage = regieFix?.let {
                    regieItem?.metaPreview?.background?.takeIf { b -> b.isNotBlank() } ?: card.hero.backdrop
                }
                IrisCard(
                    sc = sc,
                    width = card.cardWidth,
                    height = card.cardHeight,
                    image = fixedImage ?: card.image,
                    title = card.title,
                    subtitle = card.subtitle,
                    titleLogo = if (fixedImage != null) regieFix else card.titleLogo,
                    progress = card.progress,
                    cornerLabel = card.cornerLabel,
                    caption = card.kind.caption || fixedImage != null,
                    loading = card.loading,
                    emoji = card.emoji,
                    imageBias = card.imageBias,
                    fit = card.fit,
                    imageExtras = if (fixedImage != null) emptyMap() else card.imageExtras,
                    captionOnFallback = card.kind == IrisCardKind.LANDSCAPE && fixedImage == null,
                    focusGif = card.focusGif,
                    modifier = Modifier.focusRequester(requester),
                    onFocused = {
                        last = index
                        scope.launch { listState.animateScrollToItem(index) }
                        onCardFocused(index, card)
                    },
                    onLongClick = { actions.onCardLongClick(latestRow, card) },
                    onClick = { if (!card.loading) onCardClick(card) }
                )
                }
            }
            if (row.seeAll) {
                item(key = "__iris_see_all__") {
                    val index = row.cards.size
                    val requester = remember { FocusRequester() }
                    DisposableEffect(index) {
                        requesters[index] = requester
                        onDispose { if (requesters[index] === requester) requesters.remove(index) }
                    }
                    IrisCard(
                        sc = sc,
                        width = seeAllWidth,
                        height = seeAllHeight,
                        image = null,
                        title = stringResource(R.string.iris_see_all),
                        modifier = Modifier.focusRequester(requester),
                        onFocused = {
                            last = index
                            scope.launch { listState.animateScrollToItem(index) }
                        },
                        onClick = { actions.onSeeAll(latestRow) }
                    )
                }
            }
        }
    }
}

/** « Ton espace » : la colonne de droite, separee des rangees par un filet. */
@Composable
private fun SpaceColumn(
    sc: IrisScale,
    title: String,
    entries: List<IrisSpaceEntry>,
    onClick: (IrisSpaceEntry) -> Unit,
    modifier: Modifier
) {
    Box(modifier) {
        // Le filet vertical de la maquette, a mi-chemin de l'ecart de 36 px.
        Box(Modifier.offset(x = sc.d(-18)).width(sc.d(1)).height(sc.d(440)).background(IrisColors.border))
        Column {
            IrisSectionTitle(sc, title)
            entries.forEach { entry ->
                IrisTile(
                    sc, entry.icon, entry.name, entry.detail,
                    onClick = { onClick(entry) },
                    modifier = Modifier.padding(bottom = sc.d(11)),
                    tint = entry.tint
                )
            }
        }
    }
}

@Composable
private fun EmptyHome(sc: IrisScale, loading: Boolean, onOpenAddons: () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(if (loading) R.string.iris_home_loading else R.string.iris_home_empty),
            color = if (loading) IrisColors.t3 else IrisColors.t1,
            fontFamily = IrisFont,
            fontSize = sc.s(if (loading) 22 else 28),
            fontWeight = FontWeight.Medium
        )
        if (!loading) {
            Spacer(Modifier.height(sc.d(28)))
            IrisButton(sc, stringResource(R.string.iris_home_open_addons), null, true, onClick = onOpenAddons)
        }
    }
}
