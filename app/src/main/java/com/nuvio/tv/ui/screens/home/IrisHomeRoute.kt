package com.nuvio.tv.ui.screens.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.tv.R
import com.nuvio.tv.core.iris.IrisHeroFacts
import com.nuvio.tv.core.poster.CustomPosterScreen
import com.nuvio.tv.core.poster.CustomPosterUrlResolver
import com.nuvio.tv.core.poster.patternForScreen
import com.nuvio.tv.core.util.parseRuntimeMinutes
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PosterShape
import com.nuvio.tv.domain.model.catalogRowLegacyKey
import com.nuvio.tv.domain.model.isPlaceholder
import com.nuvio.tv.ui.components.ContinueWatchingOptionsDialog
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.iris.LocalIrisHeroActions
import com.nuvio.tv.ui.iris.LocalIrisNavigate
import com.nuvio.tv.ui.iris.home.IrisCardKind
import com.nuvio.tv.ui.iris.home.IrisCardModel
import com.nuvio.tv.ui.iris.home.IrisHeroAction
import com.nuvio.tv.ui.iris.home.IrisHeroKind
import com.nuvio.tv.ui.iris.home.IrisHeroModel
import com.nuvio.tv.ui.iris.home.IrisHomeActions
import com.nuvio.tv.ui.iris.home.IrisHomeContent
import com.nuvio.tv.ui.iris.home.IrisHomeModel
import com.nuvio.tv.ui.iris.home.IrisRowModel
import com.nuvio.tv.ui.iris.home.IrisSpaceEntry
import com.nuvio.tv.ui.iris.tonight.IRIS_TONIGHT_COLLECTION
import com.nuvio.tv.ui.iris.tonight.IrisEnvie
import com.nuvio.tv.ui.iris.tonight.IrisTonightHomeViewModel
import com.nuvio.tv.ui.iris.tonight.irisTonightHero
import com.nuvio.tv.ui.navigation.Screen
import com.nuvio.tv.ui.util.localizedGenreLabel
import kotlinx.coroutines.delay

/**
 * L'ACCUEIL D'IRIS, AVEC LES VRAIES DONNEES.
 *
 * Ce fichier ne DESSINE rien. Il traduit ce que le moteur d'Arc sait deja -- la presentation
 * que HomeViewModel construit (rangees, cartes, images de La Régie, progression) -- vers le
 * modele d'Iris, et il branche les actions d'Iris sur les fonctions d'Arc (lecture, fiche,
 * dossier, chargement de la suite, appui long). Le moteur de lecture, les addons, la synchro,
 * les collections : rien de tout cela n'est touche.
 *
 * L'ecran, lui, est IrisHomeContent : exactement le meme que celui de la demonstration.
 */

private const val SPACE_UNIVERSES = "universes"
private const val SPACE_COMING_UP = "coming_up"
private val LIVE_TYPES = setOf("tv", "channel", "events")

@Composable
internal fun IrisHomeRoute(
    viewModel: HomeViewModel,
    uiState: HomeUiState,
    onNavigateToDetail: (String, String, String) -> Unit,
    onContinueWatchingClick: (ContinueWatchingItem) -> Unit,
    onContinueWatchingStartFromBeginning: (ContinueWatchingItem) -> Unit,
    onContinueWatchingPlayManually: (ContinueWatchingItem) -> Unit,
    showContinueWatchingManualPlayOption: Boolean,
    onNavigateToFolderDetail: (String, String) -> Unit,
    onNavigateToCatalogSeeAll: (String, String, String) -> Unit,
    onCatalogItemLongPress: (MetaPreview, String) -> Unit,
    onFolderLongPress: (String, String) -> Unit
) {
    val context = LocalContext.current
    val presentation by viewModel.modernHomePresentation.collectAsStateWithLifecycle()
    val enrichedPreviews = viewModel.enrichedPreviews.collectAsStateWithLifecycle()
    val open = LocalIrisHeroActions.current
    val navigate = LocalIrisNavigate.current
    // « Ce soir » : la 1re proposition d'une envie, demandee quand sa tuile a le focus.
    val tonightVm: IrisTonightHomeViewModel = hiltViewModel()
    val tonightPreviews = tonightVm.previews.collectAsStateWithLifecycle()
    val tonightCovers by tonightVm.covers.collectAsStateWithLifecycle()

    // Les vignettes de La Régie portent deja leur titre et leurs mentions, dessines dans
    // l'image. Sans elle, une vignette paysage est un simple fond : on y incruste le titre.
    // Meme regle qu'Arc : le lien doit etre actif pour l'accueil ET savoir servir du paysage.
    val regie = remember(uiState.customPosterUrlPattern, uiState.customPosterEnabledScreens) {
        val pattern = patternForScreen(
            uiState.customPosterUrlPattern, CustomPosterScreen.HOME, uiState.customPosterEnabledScreens
        )
        pattern.isNotBlank() && CustomPosterUrlResolver.supportsShape(pattern)
    }
    val landscape = uiState.modernLandscapePostersEnabled

    // La taille des vignettes de La Régie suit le reglage Largeur d'Arc (Disposition -> Carte
    // d'affiche) : 126, le cran « Equilibre », donne la taille du dessin.
    val regieScale = uiState.posterCardWidthDp / 126f

    val rows = remember(presentation.rows, regie, landscape, regieScale, context, tonightCovers) {
        val seenRows = HashSet<String>()
        presentation.rows.withTonightAfterResume().mapNotNull { row ->
            if (row.items.isEmpty()) return@mapNotNull null
            val rowKey = unique(row.key, seenRows)
            val comingUp = row.key == MODERN_COMING_UP_ROW_KEY
            val seen = HashSet<String>()
            IrisRowModel(
                key = rowKey,
                title = row.title,
                cards = row.items.map { item ->
                    val card = item.toIrisCard(unique(item.key, seen), comingUp, regie, landscape, regieScale, context)
                    item.tonightEnvie()?.let { card.asEnvie(it, context, tonightCovers[it]) } ?: card
                },
                hasMore = row.hasMore,
                seeAll = row.seeAll,
                loading = row.isLoading && row.items.firstOrNull()?.imageUrl.isPlaceholder(),
                ref = row
            )
        }
    }
    val latestRows by rememberUpdatedState(presentation.rows)

    // « Ton espace » : uniquement ce qui existe. Une tuile dont la donnee vaut zero ne
    // s'affiche pas, plutot que d'annoncer « 0 ».
    val resuming = uiState.continueWatchingItems.size
    val universes = remember(uiState.homeRows) {
        uiState.homeRows.sumOf { (it as? HomeRow.CollectionRow)?.collection?.folders?.size ?: 0 }
    }
    val upcoming = uiState.comingUpItems.size
    val resumeRowPresent = rows.any { it.key == MODERN_CONTINUE_WATCHING_ROW_KEY }
    // Masquee pour l'instant (15/12) : au bout de la rangee a droite, longue a atteindre a la
    // telecommande, et elle ne disait rien de plus que l'accueil. A rendre utile avant de la remettre.
    val space = if (!IRIS_SPACE_ENABLED) emptyList() else buildList {
        if (resuming > 0 && resumeRowPresent) add(
            IrisSpaceEntry(
                MODERN_CONTINUE_WATCHING_ROW_KEY, IrisIcons.Resume,
                stringResource(R.string.iris_space_resume),
                pluralStringResource(R.plurals.iris_space_resume_sub, resuming, resuming),
                rowKey = MODERN_CONTINUE_WATCHING_ROW_KEY,
                tint = IrisColors.spaceOrange
            )
        )
        if (universes > 0) add(
            IrisSpaceEntry(
                SPACE_UNIVERSES, IrisIcons.Layers,
                stringResource(R.string.iris_space_universes),
                pluralStringResource(R.plurals.iris_space_universes_sub, universes, universes),
                tint = IrisColors.spaceViolet
            )
        )
        if (upcoming > 0) add(
            IrisSpaceEntry(
                SPACE_COMING_UP, IrisIcons.Calendar,
                stringResource(R.string.iris_space_coming_up),
                pluralStringResource(R.plurals.iris_space_coming_up_sub, upcoming, upcoming),
                tint = IrisColors.spaceCyan
            )
        )
    }
    val model = IrisHomeModel(
        rows = rows,
        spaceTitle = stringResource(R.string.iris_space_title),
        space = space,
        loading = uiState.isLoading
    )

    // Les pastilles du hero (4K, Dolby Vision, Atmos, VFF). Elles ne bloquent rien : le hero
    // s'affiche tout de suite, elles arrivent apres ou pas du tout. Un appel par titre, une
    // fois le focus pose, garde un jour sur le disque ; changer de titre annule la demande.
    val factsVm: IrisHeroFactsViewModel = hiltViewModel()
    var factsTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var facts by remember { mutableStateOf<Pair<String, IrisHeroFacts>?>(null) }
    // Les deux titres a droite du hero : prepares en silence, pour qu'ils s'affichent avec
    // leurs pastilles quand on y arrive.
    var factsAhead by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    LaunchedEffect(factsTarget) {
        val (id, type) = factsTarget ?: return@LaunchedEffect
        // Le hero a deja attendu que le focus se pose avant d'appeler ici : pas de second delai.
        if (facts?.first != id) {
            (factsVm.cached(id, type) ?: runCatching { factsVm.facts(id, type) }.getOrNull())
                ?.let { facts = id to it }
        }
        // Un a la fois, et tout s'arrete si le focus repart (l'effet est relance).
        factsAhead.forEach { (nextId, nextType) ->
            if (factsVm.cached(nextId, nextType) == null) {
                delay(250)
                runCatching { factsVm.facts(nextId, nextType) }
            }
        }
    }

    var options by remember { mutableStateOf<Pair<String, ContinueWatchingItem>?>(null) }

    val actions = remember(
        viewModel, open, navigate, onNavigateToDetail, onContinueWatchingClick,
        onContinueWatchingPlayManually, onNavigateToFolderDetail, onNavigateToCatalogSeeAll,
        onCatalogItemLongPress, onFolderLongPress
    ) {
        fun openCard(row: IrisRowModel, card: IrisCardModel) {
            val item = card.ref as? ModernCarouselItem ?: return
            when (val payload = item.payload) {
                is ModernPayload.ContinueWatching -> {
                    val cw = payload.item
                    if (row.key == MODERN_COMING_UP_ROW_KEY) {
                        onNavigateToDetail(cw.contentId(), cw.contentType(), "")
                    } else onContinueWatchingClick(cw)
                }
                is ModernPayload.Catalog -> {
                    if (payload.itemId.startsWith("__placeholder_")) return
                    HeroBackdropState.updateForTitle(
                        payload.itemId, payload.itemType,
                        item.metaPreview?.backdropUrl, item.metaPreview?.logo
                    )
                    onNavigateToDetail(payload.itemId, payload.itemType, payload.addonBaseUrl)
                }
                is ModernPayload.CollectionFolder ->
                    if (payload.collectionId == IRIS_TONIGHT_COLLECTION) navigate(Screen.IrisTonight.createRoute(payload.folderId))
                    else onNavigateToFolderDetail(payload.collectionId, payload.folderId)
            }
        }
        IrisHomeActions(
            onCardClick = ::openCard,
            onCardLongClick = { row, card ->
                val item = card.ref as? ModernCarouselItem
                when (val payload = item?.payload) {
                    is ModernPayload.ContinueWatching -> { options = row.key to payload.item }
                    is ModernPayload.Catalog ->
                        item?.metaPreview?.let { onCatalogItemLongPress(it, payload.addonBaseUrl) }
                    is ModernPayload.CollectionFolder ->
                        if (payload.collectionId != IRIS_TONIGHT_COLLECTION) onFolderLongPress(payload.collectionId, payload.folderId)
                    null -> Unit
                }
            },
            onCardFocused = { row, index, _ ->
                viewModel.setLiveFocusedRowKey(row.key)
                if (row.key == MODERN_CONTINUE_WATCHING_ROW_KEY) viewModel.onContinueWatchingItemFocused(index)
            },
            onHeroSettled = { row, card ->
                val item = card.ref as? ModernCarouselItem
                item?.tonightEnvie()?.let(IrisEnvie::of)?.let(tonightVm::load)
                // Meme demande d'enrichissement que celle d'Arc : logo, synopsis, genres.
                item?.metaPreview?.let { viewModel.onItemFocus(it) }
                val at = row.cards.indexOfFirst { it.key == card.key }
                factsAhead = if (at < 0) emptyList() else row.cards.drop(at + 1).take(2)
                    .mapNotNull { (it.ref as? ModernCarouselItem)?.factsRef() }
                factsTarget = item?.factsRef()
            },
            onHeroAction = { row, card, action ->
                val item = card.ref as? ModernCarouselItem
                when (val payload = item?.payload) {
                    is ModernPayload.ContinueWatching -> {
                        val cw = payload.item
                        when {
                            row.key == MODERN_COMING_UP_ROW_KEY || action == IrisHeroAction.DETAILS ->
                                onNavigateToDetail(cw.contentId(), cw.contentType(), "")
                            action == IrisHeroAction.SOURCES -> onContinueWatchingPlayManually(cw)
                            else -> onContinueWatchingClick(cw)
                        }
                    }
                    is ModernPayload.Catalog -> {
                        if (open == null || card.hero.kind == IrisHeroKind.FOLDER) openCard(row, card)
                        else when (action) {
                            IrisHeroAction.PLAY -> open(payload.itemId, payload.itemType, true, false)
                            IrisHeroAction.SOURCES -> open(payload.itemId, payload.itemType, true, true)
                            IrisHeroAction.DETAILS -> open(payload.itemId, payload.itemType, false, false)
                        }
                    }
                    is ModernPayload.CollectionFolder -> openCard(row, card)
                    null -> Unit
                }
            },
            onRowNearEnd = { row ->
                (row.ref as? HeroCarouselRow)?.let { source ->
                    val catalogId = source.catalogId
                    val addonId = source.addonId
                    val type = source.apiType
                    if (catalogId != null && addonId != null && type != null) {
                        viewModel.onEvent(HomeEvent.OnLoadMoreCatalog(catalogId, addonId, type))
                    }
                }
            },
            onRowVisible = { row ->
                // La rangee visible, et les deux suivantes : c'est l'avance que prend Arc.
                val all = latestRows
                val start = all.indexOfFirst { it === row.ref }.coerceAtLeast(0)
                for (i in start..(start + 2)) {
                    val source = all.getOrNull(i) ?: break
                    if (!source.isLoading) continue
                    val addonId = source.addonId ?: continue
                    val type = source.apiType ?: continue
                    val catalogId = source.catalogId ?: continue
                    viewModel.requestLazyCatalogLoad(catalogRowLegacyKey(addonId, type, catalogId))
                }
            },
            onSeeAll = { row ->
                (row.ref as? HeroCarouselRow)?.let { source ->
                    val catalogId = source.catalogId
                    val addonId = source.addonId
                    val type = source.apiType
                    if (catalogId != null && addonId != null && type != null) {
                        onNavigateToCatalogSeeAll(catalogId, addonId, type)
                    }
                }
            },
            onSpaceClick = { entry ->
                when (entry.key) {
                    SPACE_UNIVERSES -> navigate(Screen.IrisUniverses.route)
                    SPACE_COMING_UP -> navigate(Screen.Calendar.route)
                    else -> Unit
                }
            },
            onOpenAddons = { navigate(Screen.AddonManager.route) }
        )
    }

    // « Me prevenir quand disponible » : les titres guettes sont verifies une fois par lancement.
    com.nuvio.tv.ui.iris.home.IrisSourceWatchNotice()

    IrisHomeContent(
        model = model,
        actions = actions,
        heroFor = { card ->
            val item = card.ref as? ModernCarouselItem
            val envieCode = item?.tonightEnvie()
            if (envieCode != null) {
                val envie = IrisEnvie.of(envieCode)
                return@IrisHomeContent irisTonightHero(context, envie, envie?.let { tonightPreviews.value[it.code] })
            }
            val id = (item?.payload as? ModernPayload.Catalog)?.itemId
            val enriched = id?.let { enrichedPreviews.value[it] }
            val base = if (enriched != null) card.hero.enrichedWith(enriched, context) else card.hero
            val factsKey = item?.factsRef()
            // D'abord ce qui vient d'arriver, sinon ce qu'on savait deja : un titre deja vu, ou
            // prepare en avance, porte ses pastilles des que le hero s'affiche.
            val known = facts?.takeIf { it.first == factsKey?.first }?.second
                ?: factsKey?.let { factsVm.known(it.first, it.second) }
            if (known == null) base else base.copy(badges = known.toBadges() + base.badges)
        }
    )

    val selected = options
    if (selected != null) {
        val (rowKey, item) = selected
        val comingUp = rowKey == MODERN_COMING_UP_ROW_KEY
        ContinueWatchingOptionsDialog(
            item = item,
            onDismiss = { options = null },
            onRemove = {
                viewModel.onEvent(
                    HomeEvent.OnRemoveContinueWatching(
                        item.contentId(), item.season(), item.episode(), item is ContinueWatchingItem.NextUp
                    )
                )
                options = null
            },
            onDetails = {
                onNavigateToDetail(item.contentId(), item.contentType(), "")
                options = null
            },
            onStartFromBeginning = {
                onContinueWatchingStartFromBeginning(item)
                options = null
            },
            showPlayManually = showContinueWatchingManualPlayOption && !comingUp,
            onPlayManually = {
                onContinueWatchingPlayManually(item)
                options = null
            },
            showRemove = !comingUp,
            onHideFromComingUp = if (comingUp) {
                {
                    viewModel.hideFromComingUp(item)
                    options = null
                }
            } else null,
            onMarkWatched = if (!comingUp) {
                {
                    viewModel.onEvent(HomeEvent.OnMarkContinueWatchingWatched(item))
                    options = null
                }
            } else null
        )
    }
}

private const val IRIS_SPACE_ENABLED = false

/**
 * « Ce soir » juste sous « Reprendre la lecture », en tete sinon. Arc place d'abord les
 * collections epinglees du compte (Plateformes, Studios), puis les collections integrees :
 * sans ca, la rangee arrivait apres elles. La masquer dans « Réorganiser l'accueil » marche
 * toujours (elle n'est alors pas dans la liste).
 */
private fun List<HeroCarouselRow>.withTonightAfterResume(): List<HeroCarouselRow> {
    val tonight = indexOfFirst { row -> row.items.any { it.tonightEnvie() != null } }
    if (tonight < 0) return this
    val moved = toMutableList()
    val row = moved.removeAt(tonight)
    val resume = moved.indexOfFirst { it.key == MODERN_CONTINUE_WATCHING_ROW_KEY }
    moved.add(resume + 1, row)
    return moved
}

/** L'envie d'une tuile de la rangee « Ce soir », ou null pour toute autre carte. */
private fun ModernCarouselItem.tonightEnvie(): String? =
    (payload as? ModernPayload.CollectionFolder)?.takeIf { it.collectionId == IRIS_TONIGHT_COLLECTION }?.folderId

/** Une tuile d'envie : son icone, son nom, sa ligne (maquette 15). */
private fun IrisCardModel.asEnvie(code: String, context: android.content.Context, cover: String?): IrisCardModel {
    val envie = IrisEnvie.of(code)
    val total = IrisEnvie.entries.size
    return copy(
        kind = IrisCardKind.ENVIE,
        title = envie?.let { context.getString(it.label) } ?: context.getString(R.string.iris_envie_all),
        subtitle = envie?.let { context.getString(it.hint) }
            ?: context.resources.getQuantityString(R.plurals.iris_envie_all_count, total, total),
        // Un film de l'envie (maquette 15), jamais les illustrations de Scout ; sinon une tuile sombre.
        image = cover.takeIf { envie != null },
        imageExtras = emptyMap(),
        icon = envie?.icon,
        icons = if (envie == null) IrisEnvie.home.map { it.icon } else emptyList(),
        progress = null,
        cornerLabel = null,
        emoji = null,
        widthOverride = null,
        heightOverride = null,
        hero = irisTonightHero(context, envie, null)
    )
}

/** Deux cartes ne peuvent pas partager une cle : une liste paresseuse planterait. */
private fun unique(key: String, seen: MutableSet<String>): String {
    if (seen.add(key)) return key
    var n = 2
    while (!seen.add("$key#$n")) n++
    return "$key#$n"
}

private fun ModernCarouselItem.toIrisCard(
    key: String,
    comingUp: Boolean,
    regie: Boolean,
    landscape: Boolean,
    regieScale: Float,
    context: android.content.Context
): IrisCardModel {
    val placeholder = imageUrl.isPlaceholder() ||
        (payload as? ModernPayload.Catalog)?.itemId?.startsWith("__placeholder_") == true
    // Iris : les logos de l'accueil passent par le controle des logos quebecois (IrisLogoGuard).
    (payload as? ModernPayload.Catalog)?.takeIf { !placeholder }?.let {
        com.nuvio.tv.ui.iris.IrisLogoGuard.check(context, it.itemId, it.itemType, heroPreview.logo)
        if (regie && landscape) com.nuvio.tv.ui.iris.IrisLogoGuard.checkTitle(context, it.itemId, it.itemType)
    }
    val kind = when (val p = payload) {
        is ModernPayload.ContinueWatching -> IrisCardKind.RESUME
        is ModernPayload.CollectionFolder -> when (p.posterShape) {
            PosterShape.LANDSCAPE -> IrisCardKind.UNIVERSE
            PosterShape.SQUARE -> IrisCardKind.SQUARE
            PosterShape.POSTER -> IrisCardKind.POSTER
        }
        is ModernPayload.Catalog -> when {
            landscape || metaPreview?.posterShape == PosterShape.LANDSCAPE -> when {
                !(regie && landscape) -> IrisCardKind.LANDSCAPE_TITLED
                // L'image porte le titre seulement si c'est bien l'affiche paysage de La Régie
                // qui est a l'ecran (Arc : showsLandscapePoster). Sinon le titre revient.
                !metaPreview?.landscapePoster.isNullOrBlank() && imageUrl == metaPreview?.landscapePoster ->
                    IrisCardKind.LANDSCAPE
                else -> IrisCardKind.LANDSCAPE_WIDE_TITLED
            }
            metaPreview?.posterShape == PosterShape.SQUARE -> IrisCardKind.SQUARE
            else -> IrisCardKind.POSTER
        }
    }
    val heroKind = when (val p = payload) {
        is ModernPayload.ContinueWatching -> if (comingUp) IrisHeroKind.FOLDER else IrisHeroKind.RESUME
        is ModernPayload.CollectionFolder -> IrisHeroKind.FOLDER
        is ModernPayload.Catalog -> when {
            placeholder -> IrisHeroKind.NONE
            p.itemType in LIVE_TYPES -> IrisHeroKind.FOLDER
            heroPreview.isSeries -> IrisHeroKind.SERIES
            else -> IrisHeroKind.MOVIE
        }
    }
    val (mention, synopsis) = splitMention(heroPreview.description)
    // Une seance en cours ne porte pas de fiche (donc pas de duree) : on la lit dans la
    // progression elle-meme. Seulement pour un film -- la duree d'un episode n'est pas
    // celle de la serie.
    val watch = ((payload as? ModernPayload.ContinueWatching)?.item as? ContinueWatchingItem.InProgress)
        ?.progress?.takeIf { it.duration > 0 && it.season == null }
    val watchTotal = watch?.let { (it.duration / 60_000L).toInt() }?.takeIf { it > 0 }
    val watchLeft = watch?.let { ((it.duration - it.position).coerceAtLeast(0L) / 60_000L).toInt() }?.takeIf { it > 0 }
    val runtimeLabel = heroPreview.runtimeText?.takeIf { it.isNotBlank() }
        ?: watchTotal?.let { if (it >= 60) "${it / 60} h ${"%02d".format(it % 60)}" else "$it min" }
    val wide = kind == IrisCardKind.LANDSCAPE || kind == IrisCardKind.LANDSCAPE_TITLED ||
        kind == IrisCardKind.LANDSCAPE_WIDE_TITLED || kind == IrisCardKind.RESUME
    val regieWidth = (kind.width * regieScale).toInt()
        .takeIf { (kind == IrisCardKind.LANDSCAPE || kind == IrisCardKind.LANDSCAPE_WIDE_TITLED) && it != kind.width }
    // Une reprise porte sa propre legende (logo du titre, temps restant, progression). L'image
    // de La Régie a deja le titre dessine en bas a gauche, au meme endroit : les deux se
    // marchaient dessus. La carte prend donc l'image nue, comme sur la maquette, et le logo
    // du film remplace le titre en texte -- ce qu'Arc ne faisait pas sur cette rangee.
    val resume = (payload as? ModernPayload.ContinueWatching)?.item
    val cardImage = (resume?.cleanLandscape() ?: imageUrl)?.takeIf { !placeholder }
    return IrisCardModel(
        key = key,
        title = title,
        kind = kind,
        hero = IrisHeroModel(
            title = heroPreview.title.ifBlank { title },
            logo = heroPreview.logo,
            backdrop = heroPreview.backdrop ?: heroPreview.imageUrl?.takeIf { !it.isPlaceholder() } ?: heroPreview.poster,
            meta = listOfNotNull(
                heroPreview.yearText,
                heroPreview.genres.take(2).joinToString(" / ") { localizedGenreLabel(context, it) },
                runtimeLabel
            ).filter { it.isNotBlank() },
            badges = listOfNotNull(heroPreview.ageRatingText?.takeIf { it.isNotBlank() }?.let { it to false }),
            mention = mention,
            synopsis = synopsis,
            kind = heroKind,
            runtimeMinutes = parseRuntimeMinutes(metaPreview?.runtime ?: heroPreview.runtimeText) ?: watchTotal,
            remainingMinutes = watchLeft
        ),
        image = cardImage,
        imageExtras = cardImage?.let { customPosterCacheExtras(it, wide) } ?: emptyMap(),
        titleLogo = heroPreview.logo?.takeIf { resume != null && it.isNotBlank() },
        // Une seance en cours : ce qu'il reste a voir s'ecrit SOUS le titre, comme sur la
        // maquette (« 1 h 12 sur 2 h 46 »), et non dans une etiquette en capitales posee sur
        // l'image. Les autres cartes gardent leur etiquette de coin.
        subtitle = if (kind == IrisCardKind.RESUME) {
            listOfNotNull(subtitle?.takeIf { it.isNotBlank() }, cornerLabel?.takeIf { it.isNotBlank() }?.sentenceCase())
                .joinToString("  ·  ").ifBlank { null }
        } else subtitle,
        progress = progressFraction,
        cornerLabel = cornerLabel.takeIf { kind != IrisCardKind.RESUME },
        emoji = (payload as? ModernPayload.CollectionFolder)?.coverEmoji,
        focusGif = (payload as? ModernPayload.CollectionFolder)?.takeIf { it.focusGifEnabled }
            ?.focusGifUrl?.takeIf { it.isNotBlank() },
        loading = placeholder,
        ref = this,
        widthOverride = regieWidth,
        heightOverride = regieWidth?.let { it * 9 / 16 }
    )
}

/** « IL RESTE 1 H 30 MIN » -> « Il reste 1 h 30 min ». Un libelle deja en minuscules ne bouge pas. */
private fun String.sentenceCase(): String =
    if (none { it.isLowerCase() }) lowercase().replaceFirstChar { it.titlecase() } else this

/**
 * Catalogue FR prefixe la description d'une ligne enrichie : « 📅 Dispo depuis le 17 nov. »,
 * « 🏁 Pas de suite annoncée », et surtout les mentions VFF / VFQ. On ne promeut que ce que
 * l'addon a vraiment envoye : une premiere ligne courte, suivie d'un retour a la ligne.
 */
private fun splitMention(description: String?): Pair<String?, String> {
    val text = description.orEmpty().trim()
    val cut = text.indexOf('\n')
    return if (cut in 1..120) text.substring(0, cut).trim() to text.substring(cut + 1).trim()
    else null to text
}

private fun IrisHeroModel.enrichedWith(meta: MetaPreview, context: android.content.Context): IrisHeroModel {
    val (mention, synopsis) = splitMention(meta.description)
    val year = meta.releaseInfo?.let { Regex("\\d{4}").find(it)?.value }
    val runtime = parseRuntimeMinutes(meta.runtime)
    return copy(
        title = meta.name.ifBlank { title },
        logo = meta.logo?.takeIf { it.isNotBlank() } ?: logo,
        backdrop = meta.backdropUrl?.takeIf { it.isNotBlank() } ?: backdrop,
        meta = listOfNotNull(
            year ?: this.meta.firstOrNull { it.length == 4 && it.all(Char::isDigit) },
            meta.genres.take(2).joinToString(" / ") { localizedGenreLabel(context, it) },
            runtime?.let { if (it >= 60) "${it / 60} h ${"%02d".format(it % 60)}" else "$it min" }
        ).filter { it.isNotBlank() }.ifEmpty { this.meta },
        badges = listOfNotNull(meta.ageRating?.takeIf { it.isNotBlank() }?.let { it to false }).ifEmpty { badges },
        mention = mention ?: this.mention,
        synopsis = synopsis.ifBlank { this.synopsis },
        runtimeMinutes = runtime ?: runtimeMinutes
    )
}

/**
 * 4K, DV, HDR10+ et Atmos decrivent UNE SEULE release, choisie dans IrisHeroQuality : les
 * prendre dans des fichiers differents afficherait une combinaison qui n'existe pas.
 */
/**
 * L'image d'une reprise SANS texte dessine dedans : la vignette de l'episode pour une serie,
 * le fond du film sinon -- le meme ordre qu'Arc quand La Régie ne fournit rien. Null quand il
 * n'y en a pas : la carte garde alors l'image qu'elle avait.
 */
private fun ContinueWatchingItem.cleanLandscape(): String? = when (this) {
    is ContinueWatchingItem.InProgress ->
        if (progress.season != null) listOf(episodeThumbnail, progress.backdrop) else listOf(progress.backdrop)
    is ContinueWatchingItem.NextUp ->
        if (info.hasAired) listOf(info.thumbnail, info.backdrop) else listOf(info.backdrop, info.thumbnail)
}.firstOrNull { !it.isNullOrBlank() }

/**
 * Le titre dont le hero demande les pastilles : une carte de catalogue, ou une reprise.
 * Sans les reprises, le hero restait muet sur « Continuer a regarder », la premiere rangee.
 */
private fun ModernCarouselItem.factsRef(): Pair<String, String>? = when (val p = payload) {
    is ModernPayload.Catalog -> p.itemId.takeIf { !it.startsWith("__placeholder_") }?.let { it to p.itemType }
    is ModernPayload.ContinueWatching -> p.item.contentId() to p.item.contentType()
    else -> null
}?.takeIf { it.first.isNotBlank() && it.second !in LIVE_TYPES }

private fun IrisHeroFacts.toBadges(): List<Pair<String, Boolean>> = buildList {
    // La langue d'abord : c'est elle qui decide si on lance. Puis l'image, puis le son.
    if (vff) add("VFF" to false)
    if (uhd) add("4K" to true)
    if (dolbyVision) add("Dolby Vision" to false)
    else if (hdr10Plus) add("HDR10+" to false)
    else if (hdr) add("HDR" to false)
    if (atmos) add("Atmos" to false)
}
