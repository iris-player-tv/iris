package com.nuvio.tv.ui.screens.detail

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.compose.asPainter
import coil3.imageLoader
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.nuvio.tv.R
import com.nuvio.tv.core.image.titleLogoCacheKey
import com.nuvio.tv.core.stream.SourcePrefetchPhase
import com.nuvio.tv.core.stream.SourcePrefetchSignal
import com.nuvio.tv.core.tracking.TrackingRatingState
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.MDBListRatings
import com.nuvio.tv.domain.model.Meta
import com.nuvio.tv.domain.model.NextToWatch
import com.nuvio.tv.domain.model.isSeriesWithWatchableEpisodes
import com.nuvio.tv.domain.model.isWatchedAsOneItem
import com.nuvio.tv.ui.components.MDBListRatingsRow
import com.nuvio.tv.ui.components.SourceBadgeRow
import com.nuvio.tv.ui.components.SynopsisDescription
import com.nuvio.tv.ui.iris.IrisBadges
import com.nuvio.tv.ui.iris.IrisButton
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.detail.IrisVersionTone
import com.nuvio.tv.ui.iris.detail.irisVersionStatus
import com.nuvio.tv.ui.iris.irisFocusProgress
import com.nuvio.tv.ui.iris.irisHalo
import com.nuvio.tv.ui.iris.irisPress
import com.nuvio.tv.ui.iris.rememberIrisScale
import com.nuvio.tv.ui.iris.s
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.theme.NuvioTheme

/** La fiche d'Iris remplace le bloc de titre d'Arc. A false, Arc reprend la main tel quel. */
internal const val IRIS_DETAIL_ENABLED = true

/**
 * LE HAUT DE LA FICHE D'IRIS (maquettes 02, 07, 08) -- film, serie, anime : le meme bloc.
 *
 * De haut en bas : le genre de titre, le logo, le synopsis, les notes et la ligne d'infos
 * d'Arc, puis « VERSION RECOMMANDEE » (ce qu'on va entendre d'abord, les pastilles du lien
 * retenu, et UNE ligne d'etat), enfin les actions.
 *
 * CE QUI VIENT D'ARC ET N'A PAS BOUGE : toutes les actions (bibliotheque et son appui long,
 * vu / non vu, note, bande-annonce, episode au hasard, Scout), la ligne de source et ses
 * reglages, le synopsis depliable, les notes MDBList, la mecanique de focus et de retour.
 * Les parametres sont ceux de HeroContentSection, qui delegue ici : aucune logique nouvelle,
 * seulement un autre dessin et un autre ordre.
 *
 * La hauteur reste celle d'Arc (540 dp, un ecran) : tout le defilement de la fiche en depend.
 */
@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
internal fun IrisDetailHero(
    meta: Meta,
    nextToWatch: NextToWatch?,
    onPlayClick: () -> Unit,
    isPlayEnabled: Boolean,
    onPlayLongPress: (() -> Unit)?,
    onChooseVersion: (() -> Unit)?,
    isInLibrary: Boolean,
    isLibraryPending: Boolean,
    onToggleLibrary: () -> Unit,
    onLibraryLongPress: () -> Unit,
    isMovieWatched: Boolean,
    isMovieWatchedPending: Boolean,
    onToggleMovieWatched: () -> Unit,
    ratingState: TrackingRatingState,
    onRateClick: () -> Unit,
    trailerAvailable: Boolean,
    onTrailerClick: () -> Unit,
    showRandomEpisodeButton: Boolean,
    episodeShuffle: com.nuvio.tv.domain.model.EpisodeShuffleSettings,
    shuffleActionPending: Boolean,
    onRandomEpisodeClick: () -> Unit,
    randomEpisodeFocusRequester: FocusRequester?,
    scoutTitle: com.nuvio.tv.domain.model.ScoutTitle?,
    scoutAliasId: String?,
    mdbListRatings: MDBListRatings?,
    mdbListRatingOrder: List<String>,
    hideMetaInfoImdb: Boolean,
    tmdbRating: Float?,
    showFullReleaseDate: Boolean,
    playButtonFocusRequester: FocusRequester?,
    restorePlayFocusToken: Int,
    onHeroActionFocused: () -> Unit,
    onMoveDownFromActions: (() -> Unit)?,
    onPlayFocusRestored: () -> Unit,
    onShowFullDescription: () -> Unit,
    onTruncationChanged: (Boolean) -> Unit,
    onActionsFocusChanged: (Boolean) -> Unit,
    sourceSignal: SourcePrefetchSignal?,
    sourceLineEnabled: Boolean,
    heroLogoUrl: String?,
    irisLeadNames: List<String> = emptyList(),
    irisCastNames: List<String> = emptyList(),
    fullScreen: Boolean = false,
    firstRowTitle: String? = null,
    firstRowFocus: FocusRequester? = null,
    firstRow: (@Composable () -> Unit)? = null,
    fullScreenModifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val theme = LocalIrisTheme.current
    val sc = rememberIrisScale()
    val isSeries = meta.type == ContentType.SERIES || meta.type == ContentType.TV
    val isAnime = remember(meta.id, meta.genres) {
        meta.id.startsWith("kitsu:") || meta.id.startsWith("mal:") || meta.id.startsWith("anidb:") ||
            meta.id.startsWith("anilist:") || meta.genres.any { it.equals("anime", ignoreCase = true) }
    }
    val canToggleWatched = remember(meta.apiType, meta.videos) {
        meta.isWatchedAsOneItem() || meta.isSeriesWithWatchableEpisodes()
    }
    var synopsisTruncated by remember(meta.id, meta.description) { mutableStateOf(false) }

    // Le logo : la meme prudence qu'Arc. L'image deja decodee par l'accueil s'affiche a la
    // premiere image, et un logo qui ne charge pas laisse la place au titre en texte.
    var failedLogoUrls by remember(meta.id, meta.apiType) { mutableStateOf(emptySet<String>()) }
    // Iris : un logo quebecois marque « France » est remplace (IrisLogoGuard).
    val rawLogoUrl = sequenceOf(heroLogoUrl, meta.logo)
        .firstOrNull { !it.isNullOrBlank() && it !in failedLogoUrls }
        ?.takeIf { !com.nuvio.tv.ui.components.titlesAsText() }
    androidx.compose.runtime.LaunchedEffect(meta.id, rawLogoUrl) {
        com.nuvio.tv.ui.iris.IrisLogoGuard.check(context, meta.id, meta.apiType, rawLogoUrl)
    }
    val logoUrl = com.nuvio.tv.ui.iris.IrisLogoGuard.corrected(rawLogoUrl)
    val cachedLogo = remember(context, logoUrl) {
        logoUrl?.let { context.imageLoader.memoryCache?.get(MemoryCache.Key(titleLogoCacheKey(it))) }
            ?.image?.asPainter(context)
    }
    val logoModel = remember(context, logoUrl, cachedLogo) {
        logoUrl?.let { logo ->
            ImageRequest.Builder(context)
                .data(logo)
                .memoryCacheKey(titleLogoCacheKey(logo))
                .crossfade(cachedLogo == null)
                .build()
        }
    }
    var logoLoaded by remember(logoUrl) { mutableStateOf(false) }

    // LA FICHE FILM EST NOTRE PAGE (maquette 02), pas le hero d'Arc suivi de ses rangees : le
    // premier ecran entier est dessine ici, aux positions de la maquette, et les blocs d'Arc
    // (distribution, bandes-annonces, saga, commentaires) commencent SOUS l'ecran.
    // Tout est ancre en bas : la rangee finit a 24 px du bord, son titre est a y = 815, les
    // boutons finissent a y = 761. `below` = la hauteur de cette zone du bas (1080 - 810).
    // Hors film (serie, anime) et quand il n'y a aucune suggestion : la hauteur d'Arc, 540 dp.
    val below = if (fullScreen) 270 else 0
    val rowAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (fullScreen && firstRow != null) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(250),
        label = "irisFirstRow"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            // La hauteur vient de la liste elle-meme. Les metriques de l'ecran ne conviennent
            // pas : dans l'emulateur elles retirent 96 px, et la page sortait trop courte.
            .then(if (fullScreen) fullScreenModifier else Modifier.height(540.dp))
            .drawWithContent {
                drawContent()
                com.nuvio.tv.core.performance.DetailEntryTrace.mark("hero_draw", once = true)
            }
    ) {
        // Realisation et distribution, a droite, comme sur la maquette : du texte, rien a focaliser.
        IrisDetailCredits(
            sc = sc,
            meta = meta,
            isSeries = isSeries,
            leadNames = irisLeadNames,
            castNames = irisCastNames,
            // Maquette 02 : le filet est a x = 1627, le bloc finit a y = 735 (le hero a 810).
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = sc.d(40), bottom = sc.d(75 + below))
        )

        if (fullScreen && firstRow != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = rowAlpha }
            ) {
                if (!firstRowTitle.isNullOrBlank()) {
                    Text(
                        text = firstRowTitle,
                        color = IrisColors.t1,
                        fontFamily = IrisFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = sc.s(28),
                        lineHeight = sc.s(36),
                        maxLines = 1,
                        modifier = Modifier.padding(start = sc.d(84))
                    )
                }
                Box(
                    modifier = Modifier
                        // Une carte en focus = le premier ecran : la page revient en haut.
                        .onFocusChanged { if (it.hasFocus) onHeroActionFocused() }
                        // Bas : la suite de la fiche, par la mecanique d'Arc (elle prepare les
                        // rangees du dessous avant d'y poser le focus).
                        .onPreviewKeyEvent { event ->
                            if (event.key == Key.DirectionDown && onMoveDownFromActions != null) {
                                if (event.type == KeyEventType.KeyDown) onMoveDownFromActions()
                                true
                            } else false
                        }
                ) { firstRow() }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                // Maquette 02 : tout part de x = 84, et les boutons finissent a y = 761
                // (49 px au-dessus du bas du hero, dont 10 de marge de la rangee).
                .padding(start = sc.d(84), bottom = sc.d(39 + below))
        ) {
            // Maquette 02 : « POLICIER  ·  2001  ·  2 H 02 », en accent. Les informations
            // secondaires d'Arc (date complete, pays, langue, classification) quittent le haut.
            val kindLabel = stringResource(
                when {
                    isAnime -> R.string.iris_detail_kind_anime
                    isSeries -> R.string.iris_detail_kind_series
                    else -> R.string.iris_detail_kind_movie
                }
            )
            val headline = remember(meta.id, meta.genres, meta.releaseInfo, meta.runtime, kindLabel, isSeries) {
                irisDetailHeadline(context, meta, kindLabel, isSeries)
            }
            // Fin estimee (films) : si on lance maintenant, ou ce qui reste en reprise. A la minute.
            val remaining = remember(meta.runtime, nextToWatch, isSeries) { irisRemainingMinutes(meta, nextToWatch, isSeries) }
            var minuteTick by remember { mutableStateOf(0) }
            LaunchedEffect(remaining) {
                while (remaining != null) {
                    kotlinx.coroutines.delay(60_000L - System.currentTimeMillis() % 60_000L)
                    minuteTick++
                }
            }
            val endsAt = remember(remaining, minuteTick) { com.nuvio.tv.ui.iris.tonight.irisEndsAt(remaining) }
            val endsText = endsAt?.let { stringResource(R.string.iris_ends_at, it) }
            Text(
                text = headline.uppercase(),
                color = theme.accent,
                fontFamily = IrisFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = sc.s(22),
                letterSpacing = sc.s(3.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = sc.d(1000))
            )
            Spacer(Modifier.height(sc.d(20)))

            if (logoUrl != null) {
                Box(
                    modifier = Modifier.height(sc.d(176)).width(sc.d(620)),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (!logoLoaded && cachedLogo == null) {
                        IrisDetailTitle(sc, meta.name)
                    }
                    if (!logoLoaded && cachedLogo != null) {
                        Image(
                            painter = cachedLogo, contentDescription = null,
                            modifier = Modifier.matchParentSize(),
                            contentScale = ContentScale.Fit, alignment = Alignment.CenterStart
                        )
                    }
                    AsyncImage(
                        model = logoModel,
                        contentDescription = meta.name,
                        onSuccess = { logoLoaded = true },
                        onError = {
                            if (cachedLogo == null) failedLogoUrls = failedLogoUrls + logoUrl
                        },
                        modifier = Modifier.matchParentSize(),
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.CenterStart
                    )
                }
            } else {
                Box(Modifier.width(sc.d(1000))) { IrisDetailTitle(sc, meta.name) }
            }
            Spacer(Modifier.height(sc.d(22)))

            meta.description?.let { description ->
                SynopsisDescription(
                    description = description,
                    onShowFullDescription = onShowFullDescription,
                    downFocusRequester = playButtonFocusRequester,
                    onFocused = onHeroActionFocused,
                    onTruncationChanged = {
                        synopsisTruncated = it
                        onTruncationChanged(it)
                    },
                    // Maquette 02 : 4 lignes sur 620. Retour du proprietaire sur la tele (19/12) : le haut
                    // gauche restait vide et le resume coupe trop tot. 6 lignes sur 740 : le bloc, ancre
                    // en bas, remonte d'autant, sans toucher aux boutons.
                    maxLines = 6,
                    // Maquette 02 : 23 px sur 31 d'interligne, blanc casse.
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = IrisFont, fontSize = sc.s(23), lineHeight = sc.s(31),
                        fontWeight = FontWeight.Normal, letterSpacing = sc.s(0)
                    ),
                    textColor = IrisColors.t1.copy(alpha = .9f),
                    readMoreStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = IrisFont, fontSize = sc.s(18), fontWeight = FontWeight.Medium
                    ),
                    modifier = Modifier.width(sc.d(740)).padding(bottom = sc.d(20))
                )
            }

            // Les notes, comme sur la maquette (etoile, IMDb). Celles de MDBList quand elles
            // sont branchees : c'est la meme rangee qu'Arc.
            if (mdbListRatings?.isEmpty() == false) {
                MDBListRatingsRow(ratings = mdbListRatings, order = mdbListRatingOrder)
            } else {
                IrisDetailRatings(sc, tmdbRating, meta.imdbRating.takeIf { !hideMetaInfoImdb })
            }

            // « Version recommandee » : mise de cote (decision du 14/12). Le code reste, coupe.
            if (IRIS_DETAIL_VERSION_BLOCK && sourceLineEnabled && sourceSignal != null) {
                Spacer(Modifier.height(sc.d(20)))
                IrisRecommendedVersion(sc, sourceSignal)
            }
            // Maquette 03, « Aucune source disponible » : on le dit, et on propose d'etre prevenu.
            val noSources = sourceSignal?.phase == SourcePrefetchPhase.EMPTY && sourceSignal?.noSources == true
            if (noSources) {
                Spacer(Modifier.height(sc.d(20)))
                Text(
                    stringResource(R.string.iris_version_no_source), color = com.nuvio.tv.ui.iris.IrisColors.t2,
                    fontFamily = com.nuvio.tv.ui.iris.IrisFont, fontSize = sc.s(22), maxLines = 1
                )
            }
            Spacer(Modifier.height(sc.d(30)))

            var rateOpen by remember { mutableStateOf(false) }
            val latestActionsFocusChanged by rememberUpdatedState(onActionsFocusChanged)
            DisposableEffect(Unit) { onDispose { latestActionsFocusChanged(false) } }
            val focusRoom = sc.d(26)
            Row(
                modifier = Modifier
                    // La rangee peut depasser l'ecran (Scout, episode au hasard...) : elle defile,
                    // et garde de la place pour le halo du premier bouton.
                    .offset(x = -focusRoom)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = focusRoom, vertical = sc.d(10))
                    .onFocusChanged { onActionsFocusChanged(it.hasFocus) }
                    .onPreviewKeyEvent { event ->
                        if (event.key == Key.DirectionDown && onMoveDownFromActions != null && !rateOpen) {
                            if (event.type == KeyEventType.KeyDown) {
                                // Notre rangee est juste en dessous : on y va directement.
                                val row = firstRowFocus.takeIf { fullScreen && firstRow != null }
                                if (row == null || !runCatching { row.requestFocus() }.getOrDefault(false)) {
                                    onMoveDownFromActions()
                                }
                            }
                            true
                        } else false
                    },
                horizontalArrangement = Arrangement.spacedBy(sc.d(18)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IrisPlayButton(
                    endsAt = endsText,
                    sc = sc,
                    text = if (isPlayEnabled) {
                        nextToWatch?.displayText ?: stringResource(R.string.hero_play)
                    } else {
                        stringResource(R.string.playback_unavailable)
                    },
                    enabled = isPlayEnabled,
                    onClick = onPlayClick,
                    onLongPress = onPlayLongPress,
                    focusRequester = playButtonFocusRequester,
                    restoreFocusToken = restorePlayFocusToken,
                    upToSynopsis = synopsisTruncated,
                    onFocusRestored = {
                        onHeroActionFocused()
                        onPlayFocusRestored()
                    }
                )

                if (onChooseVersion != null) {
                    IrisButton(
                        sc = sc,
                        label = stringResource(R.string.iris_detail_choose_version),
                        icon = Icons.Default.Layers,
                        primary = false,
                        onClick = onChooseVersion,
                        height = 72,
                        fontSize = 24,
                        onFocused = onHeroActionFocused
                    )
                }

                if (noSources) {
                    // Le titre guette : celui que la fiche cherchait (le film, ou l'episode a suivre).
                    val watchedIds by remember { com.nuvio.tv.core.iris.IrisSourceWatch.watched(context) }
                        .collectAsStateWithLifecycle()
                    val episodeTarget = nextToWatch?.nextVideoId?.takeIf { meta.videos.any { v -> v.season != null } }
                    val watchId = episodeTarget ?: meta.id
                    val watching = watchedIds?.contains(watchId) == true
                    IrisButton(
                        sc = sc,
                        label = stringResource(if (watching) R.string.iris_detail_notify_on else R.string.iris_detail_notify),
                        icon = if (watching) IrisIcons.BellRing else IrisIcons.Bell,
                        primary = false,
                        onClick = {
                            com.nuvio.tv.core.iris.IrisSourceWatch.toggle(
                                context,
                                com.nuvio.tv.core.iris.IrisWatchedTitle(
                                    videoId = watchId,
                                    type = meta.apiType,
                                    season = if (episodeTarget != null) nextToWatch?.nextSeason else null,
                                    episode = if (episodeTarget != null) nextToWatch?.nextEpisode else null,
                                    name = meta.name,
                                    addedAt = System.currentTimeMillis()
                                )
                            )
                        },
                        height = 72,
                        fontSize = 24,
                        onFocused = onHeroActionFocused
                    )
                }

                // Les actions secondaires (maquette « fiche film » du 15/12) : icone + libelle, au
                // dessin d'Iris. Memes actions qu'Arc, memes appuis (l'appui long du favori ouvre
                // toujours ses listes).
                IrisIconAction(
                    sc = sc,
                    icon = if (isInLibrary) IrisIcons.HeartFilled else IrisIcons.Heart,
                    description = if (isInLibrary) stringResource(R.string.hero_remove_from_library) else stringResource(R.string.hero_add_to_library),
                    selected = isInLibrary,
                    enabled = !isLibraryPending,
                    onClick = onToggleLibrary,
                    onLongClick = onLibraryLongPress,
                    onFocused = onHeroActionFocused,
                    label = stringResource(R.string.iris_detail_favorite)
                )

                if (canToggleWatched) {
                    IrisIconAction(
                        sc = sc,
                        icon = IrisIcons.CircleCheck,
                        description = if (isMovieWatched) {
                            stringResource(R.string.hero_mark_unwatched)
                        } else {
                            stringResource(R.string.hero_mark_watched)
                        },
                        selected = isMovieWatched,
                        enabled = !isMovieWatchedPending,
                        onClick = onToggleMovieWatched,
                        onFocused = onHeroActionFocused,
                        label = stringResource(R.string.iris_detail_watched)
                    )
                }

                if (ratingState.isAvailable) {
                    val rating = ratingState.rating
                    IrisIconAction(
                        sc = sc,
                        icon = null,
                        description = stringResource(R.string.rating_your_rating) + ", " + (
                            rating?.let { stringResource(R.string.rating_value, formatRating(it)) }
                                ?: stringResource(R.string.rating_rate)
                            ),
                        selected = rating != null,
                        enabled = true,
                        onClick = onRateClick,
                        onFocused = onHeroActionFocused,
                        label = stringResource(R.string.iris_detail_my_rating),
                        trailingIcon = if (rating != null) IrisIcons.Star else IrisIcons.StarOutline,
                        value = rating?.let { formatRating(it) }
                    )
                }

                if (trailerAvailable) {
                    IrisIconAction(
                        sc = sc,
                        icon = IrisIcons.SquarePlay,
                        description = stringResource(R.string.hero_play_trailer),
                        selected = false,
                        enabled = true,
                        onClick = onTrailerClick,
                        onFocused = onHeroActionFocused,
                        label = stringResource(R.string.iris_detail_trailer)
                    )
                }

                if (showRandomEpisodeButton) {
                    IrisIconAction(
                        sc = sc,
                        icon = if (episodeShuffle.enabled) IrisIcons.Close else IrisIcons.Shuffle,
                        description = stringResource(
                            if (episodeShuffle.enabled) R.string.shuffle_stop else R.string.random_episode_title
                        ),
                        selected = episodeShuffle.enabled,
                        enabled = !shuffleActionPending,
                        onClick = onRandomEpisodeClick,
                        onFocused = onHeroActionFocused,
                        focusRequester = randomEpisodeFocusRequester,
                        label = stringResource(
                            if (episodeShuffle.enabled) R.string.iris_detail_stop_shuffle else R.string.iris_detail_random_episode
                        )
                    )
                }

                if (scoutTitle != null) {
                    val scoutRatings: com.nuvio.tv.ui.scout.ScoutRatingViewModel = androidx.hilt.navigation.compose.hiltViewModel()
                    val scoutProfile = scoutRatings.profile.collectAsStateWithLifecycle().value
                    if (scoutProfile.settings.ratingsEnabled) {
                        val scoutAliases = setOfNotNull(scoutAliasId?.takeIf(String::isNotBlank)) - scoutTitle.id
                        IrisScoutRate(
                            sc = sc,
                            rating = scoutProfile.rating(scoutTitle.id)
                                ?: scoutAliases.firstNotNullOfOrNull(scoutProfile::rating),
                            onRate = { scoutRatings.setRatingMerging(scoutTitle, scoutAliases, it) },
                            onFocused = onHeroActionFocused,
                            onOpenChanged = { rateOpen = it }
                        )
                    }
                }
            }
        }
    }
}

/** Le titre en texte, quand il n'y a pas de logo : 64/700, deux lignes au plus. */
@Composable
private fun IrisDetailTitle(sc: IrisScale, name: String) {
    Text(
        text = name,
        color = IrisColors.t1,
        fontFamily = IrisFont,
        fontWeight = FontWeight.Bold,
        fontSize = sc.s(64),
        lineHeight = sc.s(70),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

/**
 * « VERSION RECOMMANDEE » : le lien que la lecture automatique a retenu -- celui que le bouton
 * principal lancera. La langue d'abord (VFF avant 4K, decision de conception), puis les
 * pastilles d'Arc telles quelles (elles suivent ses reglages : badges fusion, taille, groupe),
 * puis UNE ligne d'etat.
 */
@Composable
private fun IrisRecommendedVersion(sc: IrisScale, signal: SourcePrefetchSignal) {
    val status = irisVersionStatus(signal)
    Column(verticalArrangement = Arrangement.spacedBy(sc.d(10))) {
        Text(
            text = stringResource(R.string.iris_detail_recommended).uppercase(),
            color = IrisColors.t2,
            fontFamily = IrisFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = sc.s(18),
            letterSpacing = sc.s(1.5f),
            maxLines = 1
        )
        Row(
            modifier = Modifier.width(sc.d(1100)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(sc.d(10))
        ) {
            val version = signal.version
            if (version != null && signal.phase != SourcePrefetchPhase.SEARCHING && signal.phase != SourcePrefetchPhase.EMPTY) {
                IrisBadges(sc, listOf((if (signal.versionVerified) version.label + " \u2713" else version.label) to true))
            }
            SourceBadgeRow(signal = signal, badgeHeight = sc.d(30))
        }
        if (status != null) {
            val color = when (status.tone) {
                IrisVersionTone.OK -> IrisColors.success
                IrisVersionTone.INFO -> IrisColors.t2
                IrisVersionTone.WARN -> IrisColors.warning
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(sc.d(10))
            ) {
                Icon(
                    imageVector = when (status.tone) {
                        IrisVersionTone.OK -> Icons.Default.CheckCircle
                        IrisVersionTone.INFO -> Icons.Default.Info
                        IrisVersionTone.WARN -> Icons.Default.Warning
                    },
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(sc.d(24))
                )
                Text(
                    text = stringResource(status.text),
                    color = color,
                    fontFamily = IrisFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = sc.s(20),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Colonne de droite : realisation (ou creation) et les trois premiers noms de la distribution. */
@Composable
private fun IrisDetailCredits(
    sc: IrisScale,
    meta: Meta,
    isSeries: Boolean,
    leadNames: List<String>,
    castNames: List<String>,
    modifier: Modifier = Modifier
) {
    // La fiche charge la distribution apres le titre : tant qu'elle n'est pas la, on prend ce
    // que le titre porte deja. Les roles de realisation ne redescendent pas dans « Avec ».
    val lead = remember(leadNames, meta.director, meta.writer) {
        leadNames.takeIf { it.isNotEmpty() }
            ?: (meta.director.takeIf { it.isNotEmpty() } ?: meta.writer).filter { it.isNotBlank() }.distinct().take(2)
    }
    val cast = remember(castNames, lead, meta.cast, meta.castMembers) {
        castNames.takeIf { it.isNotEmpty() }
            ?: (meta.castMembers.map { it.name }.takeIf { it.isNotEmpty() } ?: meta.cast)
                .filter { it.isNotBlank() && it !in lead }.distinct().take(3)
    }
    if (lead.isEmpty() && cast.isEmpty()) return
    Row(modifier.width(sc.d(254)).height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
        Box(Modifier.width(sc.d(2)).fillMaxHeight().background(androidx.compose.ui.graphics.Color.White.copy(alpha = .16f)))
        Column(Modifier.padding(start = sc.d(24)), verticalArrangement = Arrangement.spacedBy(sc.d(3))) {
            if (lead.isNotEmpty()) {
                IrisCreditLabel(sc, stringResource(if (isSeries) R.string.iris_detail_creation else R.string.iris_detail_direction))
                lead.forEach { IrisCreditName(sc, it) }
            }
            if (lead.isNotEmpty() && cast.isNotEmpty()) Spacer(Modifier.height(sc.d(16)))
            if (cast.isNotEmpty()) {
                IrisCreditLabel(sc, stringResource(R.string.iris_detail_cast))
                cast.forEach { IrisCreditName(sc, it) }
            }
        }
    }
}

@Composable
private fun IrisCreditLabel(sc: IrisScale, text: String) {
    Text(
        text = text.uppercase(),
        color = LocalIrisTheme.current.accent.copy(alpha = .85f),
        fontFamily = IrisFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = sc.s(16),
        letterSpacing = sc.s(1.5f),
        maxLines = 1
    )
}

@Composable
private fun IrisCreditName(sc: IrisScale, text: String) {
    Text(
        text = text,
        color = IrisColors.t1,
        fontFamily = IrisFont,
        fontSize = sc.s(22),
        lineHeight = sc.s(28),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/**
 * Le bouton principal : le dessin d'IrisButton, le comportement du PlayButton d'Arc.
 * OK court = lire ; OK long ou touche Menu = les options de lecture ; il reprend le focus
 * quand la fiche revient au premier plan (restoreFocusToken).
 */
@Composable
private fun IrisPlayButton(
    /** « Fin vers 22:49 », dans le bouton apres un filet (maquette du 15/12). */
    endsAt: String?,
    sc: IrisScale,
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)?,
    focusRequester: FocusRequester?,
    restoreFocusToken: Int,
    upToSynopsis: Boolean,
    onFocusRestored: () -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(18))

    LaunchedEffect(restoreFocusToken) {
        if (restoreFocusToken > 0 && focusRequester != null) {
            focusRequester.requestFocusAfterFrames()
        }
    }

    Row(
        modifier = Modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged {
                if (it.hasFocus) com.nuvio.tv.core.performance.DetailEntryTrace.mark("controls_focus", once = true)
                focused = it.isFocused
                if (it.isFocused) onFocusRestored()
            }
            .onPreviewKeyEvent { event ->
                val native = event.nativeKeyEvent
                if (enabled && onLongPress != null && native.keyCode == AndroidKeyEvent.KEYCODE_MENU) {
                    if (native.action == AndroidKeyEvent.ACTION_DOWN && native.repeatCount == 0) onLongPress()
                    true
                } else false
            }
            // Au-dessus : le synopsis quand il est depliable, sinon la barre du haut -- quand
            // la fiche la montre. Sans barre, Haut ne mene nulle part, comme dans Arc.
            .focusProperties {
                if (!upToSynopsis && !com.nuvio.tv.ui.iris.IrisDetailChrome.navAllowed) up = FocusRequester.Cancel
            }
            .irisPress(
                onClick = { if (enabled) onClick() },
                onLongClick = if (enabled) onLongPress else null
            )
            .focusable()
            .graphicsLayer { val s = 1f + 0.02f * p; scaleX = s; scaleY = s }
            .height(sc.d(72)).widthIn(min = sc.d(300))
            .irisHalo(theme.accent, { theme.halo * (if (enabled) 0.45f + 0.55f * p else p) }, sc.d(18), sc.d(24))
            .clip(shape)
            .then(
                if (enabled) Modifier.background(
                    Brush.verticalGradient(0f to theme.accentLight, .48f to theme.accent, 1f to theme.accentDark)
                ) else Modifier.background(IrisColors.card)
            )
            .border(sc.d(if (focused) 3 else 2) * theme.border, if (focused) theme.focusBorder else theme.accentLight.copy(alpha = if (enabled) 1f else .3f), shape)
            .padding(horizontal = sc.d(40)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(sc.d(14), Alignment.CenterHorizontally)
    ) {
        val content = if (enabled) IrisColors.onAccent else IrisColors.t3
        if (enabled) Icon(Icons.Default.PlayArrow, null, Modifier.size(sc.d(40)), tint = content)
        Text(
            text = text,
            color = content,
            fontFamily = IrisFont,
            fontSize = sc.s(27),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
        if (enabled && endsAt != null) {
            Box(Modifier.padding(horizontal = sc.d(6)).width(sc.d(1.5f)).height(sc.d(34)).background(content.copy(alpha = .35f)))
            Text(
                text = endsAt,
                color = content.copy(alpha = .85f),
                fontFamily = IrisFont,
                fontSize = sc.s(20),
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}


/** Le bloc « Version recommandee » de la premiere version d'Iris. Coupe le 14/12 : mis de cote. */
internal const val IRIS_DETAIL_VERSION_BLOCK = false

/**
 * La ligne du haut de la maquette : genre, annee, duree. Une serie ou un anime commence par son
 * type (« SERIE · DRAME · 2022- ») : sa duree serait celle d'un episode, on ne l'affiche pas.
 */
private fun irisDetailHeadline(
    context: android.content.Context,
    meta: Meta,
    kindLabel: String,
    isSeries: Boolean
): String {
    val genre = meta.genres.firstOrNull { it.isNotBlank() }
        ?.let { com.nuvio.tv.ui.util.localizedGenreLabel(context, it) }
    val year = meta.releaseInfo?.trim()?.takeIf { it.isNotBlank() }
    val runtime = if (isSeries) null else com.nuvio.tv.core.util.parseRuntimeMinutes(meta.runtime)
        ?.takeIf { it > 0 }
        ?.let { if (it >= 60) "${it / 60} h ${"%02d".format(it % 60)}" else "$it min" }
    val parts = buildList {
        if (isSeries || genre == null) add(kindLabel)
        if (genre != null) add(genre)
        if (year != null) add(year)
        if (runtime != null) add(runtime)
    }
    return parts.joinToString("  \u00B7  ")
}

/** Les minutes a regarder : la duree du film, ou ce qui reste quand on le reprend. Series : rien. */
private fun irisRemainingMinutes(meta: Meta, next: NextToWatch?, isSeries: Boolean): Int? {
    if (isSeries) return null
    val runtime = com.nuvio.tv.core.util.parseRuntimeMinutes(meta.runtime)?.takeIf { it > 0 }
    val progress = next?.watchProgress?.takeIf { next.isResume && it.isInProgress() }
    if (progress != null && progress.duration > 0L && progress.position in 1 until progress.duration) {
        return ((progress.duration - progress.position) / 60_000L).toInt().coerceAtLeast(1)
    }
    if (progress != null && runtime != null && progress.progressPercentage in 0.5f..99f) {
        return (runtime * (100f - progress.progressPercentage) / 100f).toInt().coerceAtLeast(1)
    }
    return runtime
}

/** Les notes de la maquette : une etoile pour TMDB, le logo IMDb, separes d'un filet. */
@Composable
private fun IrisDetailRatings(sc: IrisScale, tmdb: Float?, imdb: Float?) {
    val tmdbText = tmdb?.takeIf { it > 0f }?.let { "%.1f".format(it) }
    val imdbText = imdb?.takeIf { it > 0f }?.let { "%.1f".format(it) }
    if (tmdbText == null && imdbText == null) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (tmdbText != null) {
            Icon(IrisIcons.Star, null, Modifier.size(sc.d(26)), tint = IrisColors.spaceYellow)
            Spacer(Modifier.width(sc.d(8)))
            IrisRatingValue(sc, tmdbText)
        }
        if (tmdbText != null && imdbText != null) {
            Box(Modifier.padding(horizontal = sc.d(18)).width(sc.d(1)).height(sc.d(26)).background(IrisColors.border))
        }
        if (imdbText != null) {
            com.nuvio.tv.ui.components.ImdbRatingSourceLabel(
                logoModifier = Modifier.height(sc.d(24)).width(sc.d(48)),
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontFamily = IrisFont, fontSize = sc.s(20), fontWeight = FontWeight.SemiBold
                ),
                textColor = IrisColors.t1
            )
            Spacer(Modifier.width(sc.d(10)))
            IrisRatingValue(sc, imdbText)
        }
    }
}

@Composable
private fun IrisRatingValue(sc: IrisScale, text: String) {
    Text(
        text = text,
        color = IrisColors.t1,
        fontFamily = IrisFont,
        fontWeight = FontWeight.Medium,
        fontSize = sc.s(23),
        maxLines = 1
    )
}

/**
 * Bouton secondaire de la fiche (maquette « fiche film » du 15/12) : le dessin d'IrisButton
 * secondaire -- fond sombre, filet d'accent, halo et bordure d'Iris au focus -- avec une icone,
 * un libelle et, pour la note, une etoile et sa valeur. Actif, l'icone passe en accent.
 * Sans libelle, c'est un carre 84 x 72.
 */
@Composable
private fun IrisIconAction(
    sc: IrisScale,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    description: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onFocused: () -> Unit,
    focusRequester: FocusRequester? = null,
    label: String? = null,
    /** Libelle sur deux lignes (« Noter pour les recommandations »). */
    twoLines: Boolean = false,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    value: String? = null
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(18))
    val wide = label != null || value != null
    Row(
        modifier = Modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .semantics { contentDescription = description }
            .irisPress(onClick = { if (enabled) onClick() }, onLongClick = onLongClick)
            .focusable()
            .graphicsLayer { val s = 1f + 0.02f * p; scaleX = s; scaleY = s; alpha = if (enabled) 1f else .55f }
            .then(if (!wide) Modifier.size(sc.d(84), sc.d(72)) else Modifier.height(sc.d(72)).widthIn(min = sc.d(84)))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(18), sc.d(24))
            .clip(shape)
            .background(androidx.compose.ui.graphics.Color(0xFF0C0A08).copy(alpha = .82f))
            .border(
                sc.d(if (focused) 3f else 1.5f) * theme.border,
                if (focused) theme.focusBorder else theme.accent.copy(alpha = .28f),
                shape
            )
            .padding(horizontal = sc.d(if (wide) 24 else 0)),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(sc.d(if (wide) 30 else 34)),
                tint = if (selected) theme.accent else IrisColors.t1
            )
        }
        if (label != null) {
            if (icon != null) Spacer(Modifier.width(sc.d(14)))
            Text(
                text = label, color = IrisColors.t1, fontFamily = IrisFont, fontWeight = FontWeight.Medium,
                fontSize = sc.s(if (twoLines) 20 else 22), lineHeight = sc.s(24),
                maxLines = if (twoLines) 2 else 1, softWrap = twoLines, letterSpacing = sc.s(0),
                modifier = if (twoLines) Modifier.widthIn(max = sc.d(200)) else Modifier
            )
        }
        if (trailingIcon != null) {
            Spacer(Modifier.width(sc.d(10)))
            Icon(trailingIcon, null, Modifier.size(sc.d(24)), tint = if (selected) theme.accent else IrisColors.t2)
        }
        if (value != null) {
            Spacer(Modifier.width(sc.d(6)))
            Text(
                text = value, color = theme.accent, fontFamily = IrisFont,
                fontWeight = FontWeight.SemiBold, fontSize = sc.s(24), maxLines = 1
            )
        }
    }
}

/** Les trois avis Scout, dans l'ordre de la maquette. */
private val IRIS_SCOUT_CHOICES = listOf(
    com.nuvio.tv.domain.model.ScoutRating.LOVE,
    com.nuvio.tv.domain.model.ScoutRating.LIKE,
    com.nuvio.tv.domain.model.ScoutRating.NOT_FOR_ME
)

private fun scoutIcon(rating: com.nuvio.tv.domain.model.ScoutRating) = when (rating) {
    com.nuvio.tv.domain.model.ScoutRating.LOVE -> IrisIcons.Heart
    com.nuvio.tv.domain.model.ScoutRating.LIKE -> IrisIcons.ThumbsUp
    com.nuvio.tv.domain.model.ScoutRating.NOT_FOR_ME -> IrisIcons.ThumbsDown
}

@Composable
private fun scoutLabel(rating: com.nuvio.tv.domain.model.ScoutRating) = stringResource(
    when (rating) {
        com.nuvio.tv.domain.model.ScoutRating.LOVE -> R.string.iris_rate_love
        com.nuvio.tv.domain.model.ScoutRating.LIKE -> R.string.iris_rate_like
        com.nuvio.tv.domain.model.ScoutRating.NOT_FOR_ME -> R.string.iris_rate_not_for_me
    }
)

/**
 * « Noter pour les recommandations » (maquette du 15/12, etat ouvert) : OK ouvre une bulle
 * au-dessus du bouton avec J'adore / J'aime / Pas pour moi. Choisir l'avis deja donne le
 * retire. Retour ferme la bulle et rend le focus au bouton. Meme donnee que le bouton Scout
 * d'Arc (setRatingMerging), autre dessin.
 */
@Composable
private fun IrisScoutRate(
    sc: IrisScale,
    rating: com.nuvio.tv.domain.model.ScoutRating?,
    onRate: (com.nuvio.tv.domain.model.ScoutRating?) -> Unit,
    onFocused: () -> Unit,
    onOpenChanged: (Boolean) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    var wasOpen by remember { mutableStateOf(false) }
    val buttonFocus = remember { FocusRequester() }
    DisposableEffect(Unit) { onDispose { onOpenChanged(false) } }
    LaunchedEffect(open) {
        onOpenChanged(open)
        if (open) wasOpen = true
        else if (wasOpen) {
            wasOpen = false
            repeat(10) {
                androidx.compose.runtime.withFrameNanos { }
                if (runCatching { buttonFocus.requestFocus() }.getOrDefault(false)) return@LaunchedEffect
            }
        }
    }
    Box {
        IrisIconAction(
            sc = sc,
            icon = rating?.let(::scoutIcon) ?: IrisIcons.StarOutline,
            description = stringResource(R.string.iris_detail_rate_scout),
            selected = rating != null,
            enabled = true,
            onClick = { open = true },
            onFocused = onFocused,
            focusRequester = buttonFocus,
            label = rating?.let { scoutLabel(it) } ?: stringResource(R.string.iris_detail_rate_scout),
            twoLines = rating == null
        )
        if (open) {
            val gap = with(androidx.compose.ui.platform.LocalDensity.current) { sc.d(14).roundToPx() }
            androidx.compose.ui.window.Popup(
                popupPositionProvider = IrisAboveCenter(gap),
                onDismissRequest = { open = false },
                properties = androidx.compose.ui.window.PopupProperties(focusable = true)
            ) {
                IrisRateBubble(sc, rating) { choice ->
                    onRate(if (choice == rating) null else choice)
                    open = false
                }
            }
        }
    }
}

/** La bulle se pose au-dessus du bouton, centree sur lui, sans sortir de l'ecran. */
private class IrisAboveCenter(private val gap: Int) : androidx.compose.ui.window.PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: androidx.compose.ui.unit.IntRect,
        windowSize: androidx.compose.ui.unit.IntSize,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        popupContentSize: androidx.compose.ui.unit.IntSize
    ): androidx.compose.ui.unit.IntOffset {
        val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
        val x = (anchorBounds.center.x - popupContentSize.width / 2).coerceIn(0, maxX)
        val y = (anchorBounds.top - popupContentSize.height - gap).coerceAtLeast(0)
        return androidx.compose.ui.unit.IntOffset(x, y)
    }
}

@Composable
private fun IrisRateBubble(
    sc: IrisScale,
    current: com.nuvio.tv.domain.model.ScoutRating?,
    onPick: (com.nuvio.tv.domain.model.ScoutRating) -> Unit
) {
    val theme = LocalIrisTheme.current
    val start = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        repeat(10) {
            androidx.compose.runtime.withFrameNanos { }
            if (runCatching { start.requestFocus() }.getOrDefault(false)) return@LaunchedEffect
        }
    }
    val shape = RoundedCornerShape(sc.d(22))
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier
                .width(sc.d(330))
                .clip(shape)
                .background(androidx.compose.ui.graphics.Color(0xFF0C0A08).copy(alpha = .94f))
                .border(sc.d(1.5f), IrisColors.t1.copy(alpha = .18f), shape)
                .padding(sc.d(16)),
            verticalArrangement = Arrangement.spacedBy(sc.d(10))
        ) {
            IRIS_SCOUT_CHOICES.forEach { choice ->
                var focused by remember { mutableStateOf(false) }
                val p by irisFocusProgress(focused)
                val row = RoundedCornerShape(sc.d(16))
                val wanted = current ?: com.nuvio.tv.domain.model.ScoutRating.LIKE
                Row(
                    Modifier
                        .then(if (choice == wanted) Modifier.focusRequester(start) else Modifier)
                        .onFocusChanged { focused = it.isFocused }
                        .irisPress(onClick = { onPick(choice) })
                        .focusable()
                        .fillMaxWidth().height(sc.d(66))
                        .irisHalo(theme.accent, { theme.halo * p }, sc.d(16), sc.d(20))
                        .clip(row)
                        .background(IrisColors.t1.copy(alpha = if (focused) .08f else .03f))
                        .border(
                            sc.d(if (focused) 3f else 1.5f) * theme.border,
                            if (focused) theme.focusBorder else IrisColors.t1.copy(alpha = .10f),
                            row
                        )
                        .padding(horizontal = sc.d(22)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(scoutIcon(choice), null, Modifier.size(sc.d(30)), tint = if (choice == current) theme.accent else IrisColors.t1)
                    Spacer(Modifier.width(sc.d(22)))
                    Text(
                        text = scoutLabel(choice), color = if (choice == current) theme.accent else IrisColors.t1,
                        fontFamily = IrisFont, fontWeight = FontWeight.Medium, fontSize = sc.s(25), maxLines = 1
                    )
                }
            }
        }
        // La pointe qui designe le bouton.
        Box(
            Modifier
                .zIndex(-1f)
                .offset(y = -sc.d(11))
                .size(sc.d(22))
                .graphicsLayer { rotationZ = 45f }
                .background(androidx.compose.ui.graphics.Color(0xFF0C0A08))
                .border(sc.d(1.5f), IrisColors.t1.copy(alpha = .18f))
        )
    }
}
