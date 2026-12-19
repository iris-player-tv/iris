package com.nuvio.tv.ui.screens.detail

import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.State
import com.nuvio.tv.ui.v2.components.SurfaceKind
import com.nuvio.tv.ui.v2.components.arcSurface
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.nuvio.tv.ui.v2.components.LocalGlassVideoSmoke
import com.nuvio.tv.ui.v2.components.v2GlassSource
import com.nuvio.tv.ui.util.isRtlLayout
import com.nuvio.tv.ui.components.LocalPlaybackAvailability
import com.nuvio.tv.ui.navigation.LocalDetailChildClosedEpoch
import com.nuvio.tv.ui.navigation.LocalDetailChildOverlayVisible
import android.widget.Toast

import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.theme.NuvioMotion

import android.view.KeyEvent
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.Stable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.text.font.FontWeight
import com.nuvio.tv.ui.iris.s as irisSp
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.nuvio.tv.R
import com.nuvio.tv.ui.components.posteroptions.PosterListPickerDialog
import com.nuvio.tv.ui.util.dpadVerticalFastScroll
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.navigation.compose.hiltViewModel
import com.nuvio.tv.ui.util.localizedGenreLabel
import com.nuvio.tv.ui.util.recompositionHighlighter
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListPrefetchStrategy
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.draw.clip
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.crossfade
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.isFlaggedUnavailable
import com.nuvio.tv.domain.model.isSeriesLikeType
import com.nuvio.tv.domain.model.DetailImdbRatingsVisibility
import com.nuvio.tv.data.local.DetailButtonLabels
import com.nuvio.tv.domain.model.EpisodeOptionsOverlayStyle
import com.nuvio.tv.domain.model.HomeImdbRatingsVisibility
import com.nuvio.tv.domain.model.LibraryListTab
import com.nuvio.tv.domain.model.LibrarySourceMode
import com.nuvio.tv.domain.model.Meta
import com.nuvio.tv.domain.model.MetaCastMember
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.MetaTrailer
import com.nuvio.tv.domain.model.resolveContentLanguage
import com.nuvio.tv.domain.model.MDBListRatings
import com.nuvio.tv.domain.model.NextToWatch
import com.nuvio.tv.domain.model.TraktCommentReview
import com.nuvio.tv.domain.model.Video
import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.ui.components.ErrorState
import com.nuvio.tv.ui.components.LoadingIndicator
import com.nuvio.tv.ui.components.MetaDetailsSkeleton
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.components.PanelActionRow
import com.nuvio.tv.ui.components.PanelEyebrow
import com.nuvio.tv.ui.components.SynopsisOverlay
import com.nuvio.tv.ui.components.TrailerPlayer
import com.nuvio.tv.ui.components.posteroptions.TrackingRemovalConfirmationDialog
import com.nuvio.tv.core.tracking.LOCAL_LIBRARY_LIST_KEY
import com.nuvio.tv.core.tracking.supportsMembershipFor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.rememberCoroutineScope

private enum class RestoreTarget {
    HERO,
    EPISODE,
    CAST_MEMBER,
    MORE_LIKE_THIS,
    TRAILER,
    COLLECTION,
    COMPANY_OR_NETWORK
}

private class DetailTapScroll {
    var rapidDown: Boolean = false
    var lastKey: Int = 0
    var lastDownAt: Long = 0L
    var heroDownMoving: Boolean = false
    var heroDownPressAt: Long = -1L
}

private const val RAPID_DOWN_TAP_MS = 280L
internal const val HERO_DOWN_DESTINATION_WAIT_MS = 1_500L
private const val LEFT_GRADIENT_FADE_FRACTION = 0.78f

private enum class PeopleSectionTab {
    CAST,
    RATINGS,
    MORE_LIKE_THIS,
    TRAILER,
    COLLECTION
}

private data class PeopleTabItem(
    val tab: PeopleSectionTab,
    val label: String,
    val focusRequester: FocusRequester
)

private data class DetailReturnEpisodeFocusRequest(
    val season: Int?,
    val episode: Int?,
    val allowSeasonAdvance: Boolean = true
)

private fun resolveDetailReturnEpisodeFocusTarget(
    meta: Meta,
    request: DetailReturnEpisodeFocusRequest?
): Video? {
    val requestedSeason = request?.season ?: return null
    val requestedEpisode = request.episode ?: return null

    val orderedEpisodes = meta.videos
        .filter { it.season != null && it.episode != null }
        .sortedWith(compareBy({ it.season }, { it.episode }))
    if (orderedEpisodes.isEmpty()) return null

    val matchedIndex = orderedEpisodes.indexOfFirst {
        it.season == requestedSeason && it.episode == requestedEpisode
    }
    if (matchedIndex < 0) return null

    return orderedEpisodes[matchedIndex]
}

/**
 * A Details page opened by Back from the player shows its episode row before the hero has presented. Once shown it
 * stays: dropping it when the return request is consumed removes the focused episode card and leaves nothing focused.
 */
internal fun detailSecondaryContentShown(
    secondaryContentReady: Boolean,
    returnEpisodeFocusPending: Boolean,
    shownForReturn: Boolean
): Boolean = secondaryContentReady || returnEpisodeFocusPending || shownForReturn

internal fun resolveVisibleEpisodeRestoreId(
    requestedId: String?,
    episodesForSeason: List<Video>,
    nextVideoId: String?
): String? {
    requestedId?.let { id ->
        if (episodesForSeason.any { it.id == id }) return id
    }
    nextVideoId?.let { id ->
        if (episodesForSeason.any { it.id == id }) return id
    }
    return episodesForSeason.firstOrNull()?.id
}

internal fun resolveReturnFocusSeason(
    playedSeason: Int?,
    selectedSeason: Int,
    nextSeason: Int?,
    availableSeasons: Collection<Int>,
    hasWaitedForSeasonAdvance: Boolean = false
): Int? {
    val next = nextSeason?.takeIf { it in availableSeasons }
    val played = playedSeason?.takeIf { it in availableSeasons }
    val selected = selectedSeason.takeIf { it in availableSeasons }
    return when {
        next != null && played != null && next > played -> next
        hasWaitedForSeasonAdvance &&
            selected != null &&
            played != null &&
            selected > played -> selected
        played != null -> played
        next != null -> next
        else -> selected
    }
}

internal fun isLastEpisodeOfSeason(
    allVideos: List<Video>,
    season: Int?,
    episode: Int?
): Boolean {
    if (season == null || episode == null) return false
    val lastEpisode = allVideos
        .filter { it.season == season }
        .mapNotNull { it.episode }
        .maxOrNull() ?: return false
    return episode >= lastEpisode
}

internal fun isSeasonEdgeSwitchStale(
    targetSeason: Int,
    fromSeason: Int?,
    selectedSeason: Int,
    episodesForSeason: List<Video>
): Boolean = when {
    selectedSeason == targetSeason -> episodesForSeason.none { it.season == targetSeason }
    selectedSeason == fromSeason -> false
    else -> true
}

internal const val SEASON_EDGE_KEY_LOCK_MAX_MS = 1500L

internal fun shouldSwallowKeyDuringSeasonEdgeSwitch(
    keyCode: Int,
    action: Int,
    lockStartedAtMs: Long?,
    nowMs: Long,
    holderFocused: Boolean = false
): Boolean {
    if (lockStartedAtMs == null) return false
    if (nowMs - lockStartedAtMs !in 0 until SEASON_EDGE_KEY_LOCK_MAX_MS) return false
    if (action != KeyEvent.ACTION_DOWN && action != KeyEvent.ACTION_UP) return false
    return when (keyCode) {
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> true
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> holderFocused
        else -> false
    }
}

internal fun hasLaterAvailableSeason(
    playedSeason: Int?,
    availableSeasons: Collection<Int>
): Boolean = playedSeason != null && availableSeasons.any { it > playedSeason }

internal fun shouldWaitForReturnFocusSeasonAdvance(
    playedSeason: Int?,
    playedEpisode: Int?,
    nextSeason: Int?,
    allVideos: List<Video>,
    availableSeasons: Collection<Int>
): Boolean {
    if (!isLastEpisodeOfSeason(allVideos, playedSeason, playedEpisode)) return false
    if (!hasLaterAvailableSeason(playedSeason, availableSeasons)) return false
    return nextSeason == null || (playedSeason != null && nextSeason <= playedSeason)
}

internal sealed class ReturnFocusStep {
    data object WaitForSeasonAdvance : ReturnFocusStep()
    data class SelectSeason(val season: Int) : ReturnFocusStep()
    data class RestoreEpisode(val episodeId: String, val consumeRequest: Boolean) : ReturnFocusStep()
    data object Idle : ReturnFocusStep()
}

internal fun resolveImmediateNextEpisodeId(
    allVideos: List<Video>,
    fromEpisodeId: String?,
    nextVideoId: String?
): String? {
    if (fromEpisodeId == null || nextVideoId == null || fromEpisodeId == nextVideoId) return null
    val ordered = allVideos
        .filter { it.season != null && it.episode != null }
        .sortedWith(compareBy({ it.season }, { it.episode }))
    val index = ordered.indexOfFirst { it.id == fromEpisodeId }
    if (index < 0 || index + 1 >= ordered.size) return null
    return ordered[index + 1].id.takeIf { it == nextVideoId }
}

internal fun resolveReturnFocusStep(
    playedSeason: Int?,
    playedEpisode: Int?,
    selectedSeason: Int,
    nextSeason: Int?,
    availableSeasons: Collection<Int>,
    allVideos: List<Video>,
    requestedEpisodeId: String?,
    episodesForSeason: List<Video>,
    nextVideoId: String?,
    alreadyRestoredId: String?,
    hasWaitedForSeasonAdvance: Boolean,
    allowWaitForSeasonAdvance: Boolean = true
): ReturnFocusStep {
    val advancedNextId = resolveImmediateNextEpisodeId(
        allVideos = allVideos,
        fromEpisodeId = requestedEpisodeId,
        nextVideoId = nextVideoId
    )
    val focusEpisodeId = advancedNextId ?: requestedEpisodeId
    val focusVideo = focusEpisodeId?.let { id -> allVideos.firstOrNull { it.id == id } }
    val focusSeason = focusVideo?.season ?: playedSeason
    val focusEpisode = focusVideo?.episode ?: playedEpisode

    val waitingForAdvance = allowWaitForSeasonAdvance &&
        advancedNextId == null &&
        shouldWaitForReturnFocusSeasonAdvance(
            playedSeason = playedSeason,
            playedEpisode = playedEpisode,
            nextSeason = nextSeason,
            allVideos = allVideos,
            availableSeasons = availableSeasons
        )
    val bingeAheadOfProgress = nextSeason != null &&
        playedSeason != null &&
        nextSeason < playedSeason
    if (waitingForAdvance && !hasWaitedForSeasonAdvance && !bingeAheadOfProgress) {
        return ReturnFocusStep.WaitForSeasonAdvance
    }

    val exitIsFinale = isLastEpisodeOfSeason(allVideos, focusSeason, focusEpisode)
    val seasonToShow = when {
        advancedNextId != null ->
            focusSeason?.takeIf { it in availableSeasons }
        requestedEpisodeId != null && !exitIsFinale ->
            playedSeason?.takeIf { it in availableSeasons }
                ?: resolveReturnFocusSeason(
                    playedSeason = playedSeason,
                    selectedSeason = selectedSeason,
                    nextSeason = nextSeason,
                    availableSeasons = availableSeasons,
                    hasWaitedForSeasonAdvance = hasWaitedForSeasonAdvance
                )
        else -> resolveReturnFocusSeason(
            playedSeason = playedSeason,
            selectedSeason = selectedSeason,
            nextSeason = nextSeason,
            availableSeasons = availableSeasons,
            hasWaitedForSeasonAdvance = hasWaitedForSeasonAdvance
        )
    }
    if (seasonToShow != null && seasonToShow != selectedSeason) {
        return ReturnFocusStep.SelectSeason(seasonToShow)
    }

    val restoreEpisodeId = resolveVisibleEpisodeRestoreId(
        requestedId = focusEpisodeId,
        episodesForSeason = episodesForSeason,
        nextVideoId = nextVideoId
    ) ?: return ReturnFocusStep.Idle

    if (restoreEpisodeId == alreadyRestoredId) {
        return ReturnFocusStep.Idle
    }

    return ReturnFocusStep.RestoreEpisode(
        episodeId = restoreEpisodeId,
        consumeRequest = !waitingForAdvance || bingeAheadOfProgress
    )
}

private const val RETURN_FOCUS_SEASON_ADVANCE_WAIT_MS = 400L

private const val USER_INTERACTION_DISPATCH_DEBOUNCE_MS = 120L
internal const val HIDDEN_TRAILER_GIVE_UP_MS = 8_000L
internal const val QUEUED_PLAY_GIVE_UP_MS = 15_000L

internal enum class QueuedPlayStep { PLAY, WAIT, GIVE_UP }

internal fun queuedPlayStep(
    isSeries: Boolean,
    hasNextToWatch: Boolean,
    availabilityLoaded: Boolean,
    waitedMs: Long
): QueuedPlayStep = when {
    availabilityLoaded && (!isSeries || hasNextToWatch) -> QueuedPlayStep.PLAY
    waitedMs >= QUEUED_PLAY_GIVE_UP_MS -> QueuedPlayStep.GIVE_UP
    else -> QueuedPlayStep.WAIT
}

internal fun trailerPreviewOwnsKeys(
    isTrailerPlaying: Boolean,
    showTrailerControls: Boolean,
    isTrailerRendered: Boolean
): Boolean = isTrailerPlaying && (showTrailerControls || isTrailerRendered)

// The hero's buttons leave the page while a full-screen trailer plays, so a holder keeps focus and
// with it the remote's keys, for an auto preview as well as a trailer opened with its button.
internal fun trailerKeyHolderShown(isTrailerPlaying: Boolean, isLoading: Boolean = false): Boolean =
    isTrailerPlaying && !isLoading

internal fun playFocusReturnsAfterTrailer(isTrailerPlaying: Boolean, holderHadFocus: Boolean): Boolean =
    !isTrailerPlaying && holderHadFocus

internal enum class AutoPreviewPlayKey { NONE, CONSUME, PLAY }

internal fun autoPreviewPlayKeyAction(isAutoPreview: Boolean, keyCode: Int, action: Int): AutoPreviewPlayKey = when {
    !isAutoPreview || !isPlayKey(keyCode) -> AutoPreviewPlayKey.NONE
    action == KeyEvent.ACTION_UP -> AutoPreviewPlayKey.PLAY
    else -> AutoPreviewPlayKey.CONSUME
}

internal fun autoPreviewDirectionWakesPage(isAutoPreview: Boolean, keyCode: Int, action: Int): Boolean =
    isAutoPreview && action == KeyEvent.ACTION_DOWN && when (keyCode) {
        KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT -> true
        else -> false
    }

internal enum class PreviewWakeKeyStep { PASS, SWALLOW, RELEASE, CLEAR }

// The rest of the press that woke the page is swallowed, so a held arrow does not go on to move focus.
// A fresh press of that key means its release was missed, so it clears the swallow and goes to the page.
internal fun previewWakeKeyStep(wakeKeyCode: Int, keyCode: Int, action: Int, repeatCount: Int): PreviewWakeKeyStep = when {
    wakeKeyCode == KeyEvent.KEYCODE_UNKNOWN || keyCode != wakeKeyCode -> PreviewWakeKeyStep.PASS
    action == KeyEvent.ACTION_UP -> PreviewWakeKeyStep.RELEASE
    action == KeyEvent.ACTION_DOWN && repeatCount == 0 -> PreviewWakeKeyStep.CLEAR
    else -> PreviewWakeKeyStep.SWALLOW
}

internal fun isPlayKey(keyCode: Int): Boolean = keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
    keyCode == KeyEvent.KEYCODE_ENTER ||
    keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER ||
    keyCode == KeyEvent.KEYCODE_MEDIA_PLAY ||
    keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE


private fun formatDetailYearRange(releaseInfo: String?): String? {
    if (releaseInfo.isNullOrBlank()) return null
    return releaseInfo.trim()
}

private fun applyDither(bmp: android.graphics.Bitmap) {
    val pixels = IntArray(bmp.width * bmp.height)
    bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
    val rng = java.util.Random(0)
    for (i in pixels.indices) {
        val p = pixels[i]
        val a = (p ushr 24) and 0xFF
        val r = (p ushr 16) and 0xFF
        val g = (p ushr 8) and 0xFF
        val b = p and 0xFF
        val noise = rng.nextInt(3) - 1
        pixels[i] = ((a shl 24) or
            ((r + noise).coerceIn(0, 255) shl 16) or
            ((g + noise).coerceIn(0, 255) shl 8) or
            (b + noise).coerceIn(0, 255))
    }
    bmp.setPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun MetaDetailsScreen(
    viewModel: MetaDetailsViewModel = hiltViewModel(),
    returnFocusSeason: Int? = null,
    returnFocusEpisode: Int? = null,
    returnFocusAllowSeasonAdvance: Boolean = true,
    heroRestoreToken: Int = 0,
    heroBackdropUrl: String? = null,
    heroLogoUrl: String? = null,
    playOnLoad: Boolean = false,
    playOnLoadManually: Boolean = false,
    onBackPress: () -> Unit,
    onReturnFocusConsumed: () -> Unit = {},
    onNavigateToCastDetail: (personId: Int, personName: String, preferCrew: Boolean) -> Unit = { _, _, _ -> },
    onNavigateToTmdbEntityBrowse: (entityKind: String, entityId: Int, entityName: String, sourceType: String) -> Unit = { _, _, _, _ -> },
    onNavigateToDetail: (itemId: String, itemType: String, addonBaseUrl: String?) -> Unit = { _, _, _ -> },
    onPlayClick: (
        videoId: String,
        contentType: String,
        contentId: String,
        title: String,
        poster: String?,
        backdrop: String?,
        logo: String?,
        season: Int?,
        episode: Int?,
        episodeName: String?,
        genres: String?,
        year: String?,
        runtime: Int?,
        contentLanguage: String?
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onPlayManuallyClick: (
        videoId: String,
        contentType: String,
        contentId: String,
        title: String,
        poster: String?,
        backdrop: String?,
        logo: String?,
        season: Int?,
        episode: Int?,
        episodeName: String?,
        genres: String?,
        year: String?,
        runtime: Int?,
        contentLanguage: String?
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onPlayStartFromBeginningClick: (
        videoId: String,
        contentType: String,
        contentId: String,
        title: String,
        poster: String?,
        backdrop: String?,
        logo: String?,
        season: Int?,
        episode: Int?,
        episodeName: String?,
        genres: String?,
        year: String?,
        runtime: Int?,
        contentLanguage: String?
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
) {
    com.nuvio.tv.core.performance.DetailEntryTrace.mark("screen_composition", once = true)
    val playbackAvailability = LocalPlaybackAvailability.current
    val uiState by remember(viewModel) { viewModel.uiState.map { it.entryState() }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = viewModel.uiState.value.entryState())
    val commentState = remember(viewModel) { viewModel.uiState.map { it.commentState() }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = viewModel.uiState.value.commentState())
    val ratingState = remember(viewModel) { viewModel.uiState.map { it.ratingState() }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = viewModel.uiState.value.ratingState())
    val peopleState = remember(viewModel) { viewModel.uiState.map { it.peopleState() }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = viewModel.uiState.value.peopleState())
    val parentalGuideState = remember(viewModel) { viewModel.uiState.map { it.parentalGuide }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = viewModel.uiState.value.parentalGuide)
    val parentalGuidePendingState = remember(viewModel) { viewModel.uiState.map { it.parentalGuidePending }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(initialValue = viewModel.uiState.value.parentalGuidePending)
    val secondaryReady by viewModel.secondaryReady.collectAsStateWithLifecycle()
    var scrolledPastHero by remember(viewModel) { mutableStateOf(false) }
    var isBackgroundTrailerRendered by remember(
        viewModel, uiState.isTrailerPlaying || uiState.isBackgroundTrailerPlaying, uiState.trailerUrl
    ) { mutableStateOf(false) }
    val trailerOwnsKeys = trailerPreviewOwnsKeys(
        isTrailerPlaying = uiState.isTrailerPlaying,
        showTrailerControls = uiState.showTrailerControls,
        isTrailerRendered = isBackgroundTrailerRendered
    )
    var queuedPlayPress by remember(viewModel) { mutableStateOf(false) }
    var queuedPlayAtMs by remember(viewModel) { mutableLongStateOf(0L) }
    val queuePlayPress = {
        queuedPlayAtMs = android.os.SystemClock.elapsedRealtime()
        queuedPlayPress = true
    }
    var drawnHeroToken by remember(viewModel) { mutableIntStateOf(0) }
    var settledBackdropUrl by remember(viewModel) { mutableStateOf<String?>(null) }
    // The ViewModel identifies this navigation entry even if an alias ID is
    // canonicalized during enrichment. Never borrow another title's backdrop.
    var detailBackdrop by remember(viewModel) { mutableStateOf(DetailBackdropSelection()) }
    val selectedBackdrop = detailBackdrop.select(heroBackdropUrl, uiState.meta?.backdropUrl, uiState.meta?.poster)
    if (selectedBackdrop != detailBackdrop) detailBackdrop = selectedBackdrop
    val onBackdropFailed: (String?) -> Unit = { url -> detailBackdrop = detailBackdrop.failed(url) }
    val heroSourceSignal = viewModel.heroSourceSignal.collectAsStateWithLifecycle()
    val heroSourceLineEnabled by viewModel.heroSourceLineEnabled.collectAsStateWithLifecycle()
    val posterCardCornerRadiusDp by viewModel.posterCardCornerRadiusDp.collectAsStateWithLifecycle()
    val effectiveAutoplayEnabled by viewModel.effectiveAutoplayEnabled.collectAsStateWithLifecycle(
        initialValue = false
    )
    LaunchedEffect(viewModel, uiState.heroPresentationToken, drawnHeroToken, settledBackdropUrl, detailBackdrop.url) {
        if (uiState.heroPresentationToken > 0 && drawnHeroToken == uiState.heroPresentationToken &&
            (detailBackdrop.url == null || settledBackdropUrl == detailBackdrop.url)) {
            // A hero draw and artwork completion, followed by a frame boundary. This is
            // stronger than two clocks alone, but does not claim compositor presentation.
            androidx.compose.runtime.withFrameNanos { }
            viewModel.onHeroPresented(uiState.heroPresentationToken)
        }
    }
    val selectedComment = uiState.selectedComment
    var commentOverlayDirection by remember { mutableIntStateOf(0) }
    var restorePlayFocusAfterTrailerBackToken by rememberSaveable { mutableIntStateOf(0) }
    var restoreSharedTrailerFocusToken by rememberSaveable { mutableIntStateOf(0) }
    var isTrailerPaused by remember { mutableStateOf(false) }
    val playOnLoadConsumed = rememberSaveable { mutableStateOf(false) }
    val playOnLoadHandoffDispatched = rememberSaveable { mutableStateOf(false) }
    val playOnLoadReturnObserved = rememberSaveable { mutableStateOf(false) }
    val suppressInitialPlayOnLoadContent = playOnLoad && !playOnLoadReturnObserved.value
    val playOnLoadReturnContentReady = !uiState.isLoading && uiState.meta != null
    var playOnLoadReturnRevealRequested by remember(playOnLoad) { mutableStateOf(!playOnLoad) }
    var playOnLoadReturnContentRevealed by remember(playOnLoad) { mutableStateOf(!playOnLoad) }

    LaunchedEffect(playOnLoad, playOnLoadReturnObserved.value, playOnLoadReturnContentReady) {
        if (!playOnLoad || (playOnLoadReturnObserved.value && playOnLoadReturnContentReady)) {
            playOnLoadReturnRevealRequested = true
        }
    }
    val playOnLoadReturnContentAlpha by animateFloatAsState(
        targetValue = if (playOnLoadReturnRevealRequested) 1f else 0f,
        animationSpec = NuvioMotion.mediumTween(),
        label = "playOnLoadReturnContentAlpha",
        finishedListener = { playOnLoadReturnContentRevealed = it == 1f }
    )

    val onPlaybackRequested = {
        queuedPlayPress = false
        viewModel.onEvent(MetaDetailsEvent.OnPlayClick)
    }
    val childOverlayVisible = LocalDetailChildOverlayVisible.current
    val focusManager = LocalFocusManager.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var heroActionsFocused by remember { mutableStateOf(false) }
    BackHandler(enabled = !childOverlayVisible) {
        if (selectedComment != null) {
            commentOverlayDirection = 0
            viewModel.onEvent(MetaDetailsEvent.OnDismissCommentOverlay)
        } else if (uiState.isSharedTrailerOverlayVisible) {
            restoreSharedTrailerFocusToken += 1
            viewModel.onEvent(MetaDetailsEvent.OnDismissSharedTrailer)
        } else if (trailerOwnsKeys) {
            restorePlayFocusAfterTrailerBackToken += 1
            isTrailerPaused = false
            viewModel.onEvent(MetaDetailsEvent.OnTrailerBackPress)
        } else {
            onBackPress()
        }
    }

    val currentIsTrailerPlaying by rememberUpdatedState(trailerOwnsKeys)
    val currentIsAutoPreview by rememberUpdatedState(uiState.isTrailerPlaying && !uiState.showTrailerControls)
    var previewWakeKeyCode by remember { mutableIntStateOf(KeyEvent.KEYCODE_UNKNOWN) }
    LaunchedEffect(uiState.error) {
        if (uiState.error != null) queuedPlayPress = false
    }
    val backgroundTrailerHeldByScroll = uiState.isBackgroundTrailerPlaying &&
        uiState.pauseBackgroundTrailerOnScroll && scrolledPastHero
    LaunchedEffect(
        viewModel,
        uiState.isTrailerPlaying || uiState.isBackgroundTrailerPlaying,
        uiState.showTrailerControls,
        isBackgroundTrailerRendered,
        backgroundTrailerHeldByScroll
    ) {
        if ((uiState.isTrailerPlaying || uiState.isBackgroundTrailerPlaying) &&
            !uiState.showTrailerControls && !isBackgroundTrailerRendered && !backgroundTrailerHeldByScroll
        ) {
            delay(HIDDEN_TRAILER_GIVE_UP_MS)
            android.util.Log.w("MetaDetailsScreen", "TRAILER_GIVE_UP no first frame after ${HIDDEN_TRAILER_GIVE_UP_MS}ms")
            isTrailerPaused = false
            restorePlayFocusAfterTrailerBackToken += 1
            viewModel.onEvent(MetaDetailsEvent.OnTrailerEnded)
        }
    }
    val currentShowTrailerControls by rememberUpdatedState(uiState.showTrailerControls)
    val trailerControllerFocusRequester = remember { FocusRequester() }
    var trailerSeekOverlayVisible by remember { mutableStateOf(false) }
    val trailerSeekOverlayState = remember { TrailerSeekOverlayState() }
    var trailerSeekToken by remember { mutableIntStateOf(0) }
    var trailerSeekDeltaMs by remember { mutableLongStateOf(0L) }
    var lastUserInteractionDispatchMs by remember { mutableLongStateOf(0L) }
    val onTrailerProgressChanged = remember(trailerSeekOverlayState) {
        { position: Long, duration: Long ->
            trailerSeekOverlayState.positionMs = position
            trailerSeekOverlayState.durationMs = duration
        }
    }

    var trailerHolderHadFocus by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.isTrailerPlaying, uiState.showTrailerControls, uiState.isLoading) {
        if (trailerKeyHolderShown(uiState.isTrailerPlaying, uiState.isLoading)) {
            trailerControllerFocusRequester.requestFocusAfterFrames()
        } else if (playFocusReturnsAfterTrailer(uiState.isTrailerPlaying, trailerHolderHadFocus)) {
            trailerHolderHadFocus = false
            restorePlayFocusAfterTrailerBackToken += 1
        }
    }

    val ratingViewModel: RatingViewModel = hiltViewModel()
    val ratingContext = LocalContext.current
    LaunchedEffect(ratingViewModel) {
        ratingViewModel.results.collect { result ->
            val message = when {
                !result.saved -> ratingContext.getString(
                    R.string.rating_failed,
                    result.provider?.let { ratingContext.getString(trackingProviderNameRes(it)) }.orEmpty()
                )
                result.removed -> ratingContext.getString(R.string.rating_removed)
                else -> ratingContext.getString(R.string.rating_saved)
            }
            viewModel.onEvent(MetaDetailsEvent.OnShowMessage(message, isError = !result.saved))
        }
    }

    LaunchedEffect(uiState.userMessage) {
        if (uiState.userMessage != null) {
            delay(2500)
            viewModel.onEvent(MetaDetailsEvent.OnClearMessage)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        if (
            playOnLoad &&
            playOnLoadHandoffDispatched.value &&
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            playOnLoadReturnObserved.value = true
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE ->
                    viewModel.onEvent(MetaDetailsEvent.OnLifecyclePause)
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.onEvent(MetaDetailsEvent.OnLifecycleResume)
                    if (playOnLoad && playOnLoadHandoffDispatched.value) {
                        playOnLoadReturnObserved.value = true
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NuvioTheme.colors.Background)
            .onPreviewKeyEvent { keyEvent ->
                when (
                    previewWakeKeyStep(
                        previewWakeKeyCode,
                        keyEvent.nativeKeyEvent.keyCode,
                        keyEvent.nativeKeyEvent.action,
                        keyEvent.nativeKeyEvent.repeatCount
                    )
                ) {
                    PreviewWakeKeyStep.SWALLOW -> return@onPreviewKeyEvent true
                    PreviewWakeKeyStep.RELEASE -> {
                        previewWakeKeyCode = KeyEvent.KEYCODE_UNKNOWN
                        return@onPreviewKeyEvent true
                    }
                    PreviewWakeKeyStep.CLEAR -> previewWakeKeyCode = KeyEvent.KEYCODE_UNKNOWN
                    PreviewWakeKeyStep.PASS -> Unit
                }
                when (autoPreviewPlayKeyAction(currentIsAutoPreview, keyEvent.nativeKeyEvent.keyCode, keyEvent.nativeKeyEvent.action)) {
                    AutoPreviewPlayKey.PLAY -> {
                        viewModel.onEvent(MetaDetailsEvent.OnPlayClick)
                        isTrailerPaused = false
                        restorePlayFocusAfterTrailerBackToken += 1
                        queuePlayPress()
                        return@onPreviewKeyEvent true
                    }
                    AutoPreviewPlayKey.CONSUME -> return@onPreviewKeyEvent true
                    AutoPreviewPlayKey.NONE -> Unit
                }
                if (currentIsTrailerPlaying) {
                    if (currentShowTrailerControls) {
                        if (keyEvent.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) {
                            return@onPreviewKeyEvent false
                        }
                        when (keyEvent.nativeKeyEvent.keyCode) {
                            KeyEvent.KEYCODE_DPAD_CENTER,
                            KeyEvent.KEYCODE_ENTER,
                            KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                                isTrailerPaused = !isTrailerPaused
                                trailerSeekOverlayVisible = true
                                true
                            }
                            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                                isTrailerPaused = !isTrailerPaused
                                true
                            }
                            KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                                isTrailerPaused = true
                                true
                            }
                            KeyEvent.KEYCODE_MEDIA_PLAY -> {
                                isTrailerPaused = false
                                true
                            }
                            KeyEvent.KEYCODE_DPAD_UP -> {
                                trailerSeekOverlayVisible = true
                                true
                            }
                            KeyEvent.KEYCODE_DPAD_DOWN -> {
                                trailerSeekOverlayVisible = false
                                true
                            }
                            KeyEvent.KEYCODE_DPAD_LEFT -> {
                                val repeatCount = keyEvent.nativeKeyEvent.repeatCount
                                val delta = when {
                                    repeatCount >= 12 -> -12_000L
                                    repeatCount >= 6 -> -8_000L
                                    repeatCount >= 2 -> -5_000L
                                    else -> -3_000L
                                }
                                trailerSeekDeltaMs = delta
                                trailerSeekToken += 1
                                trailerSeekOverlayVisible = true
                                true
                            }
                            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                val repeatCount = keyEvent.nativeKeyEvent.repeatCount
                                val delta = when {
                                    repeatCount >= 12 -> 12_000L
                                    repeatCount >= 6 -> 8_000L
                                    repeatCount >= 2 -> 5_000L
                                    else -> 3_000L
                                }
                                trailerSeekDeltaMs = delta
                                trailerSeekToken += 1
                                trailerSeekOverlayVisible = true
                                true
                            }
                            else -> false
                        }
                    }
                    val keyCode = keyEvent.nativeKeyEvent.keyCode
                    if (autoPreviewDirectionWakesPage(currentIsAutoPreview, keyCode, keyEvent.nativeKeyEvent.action)) {
                        isTrailerPaused = false
                        previewWakeKeyCode = keyCode
                        restorePlayFocusAfterTrailerBackToken += 1
                        viewModel.onEvent(MetaDetailsEvent.OnUserInteraction)
                        return@onPreviewKeyEvent true
                    }
                    // During auto trailer preview, consume all keys except back/ESC so content doesn't scroll.
                    return@onPreviewKeyEvent keyCode != KeyEvent.KEYCODE_BACK &&
                            keyCode != KeyEvent.KEYCODE_ESCAPE
                }
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    val nativeEvent = keyEvent.nativeKeyEvent
                    val shouldDispatch =
                        nativeEvent.repeatCount == 0 &&
                            (nativeEvent.eventTime - lastUserInteractionDispatchMs) >=
                            USER_INTERACTION_DISPATCH_DEBOUNCE_MS
                    if (nativeEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                        viewModel.onSecondaryContentRequested()
                    }
                    if (shouldDispatch) {
                        lastUserInteractionDispatchMs = nativeEvent.eventTime
                        viewModel.onEvent(MetaDetailsEvent.OnUserInteraction)
                    }
                }
                false
            }
            .onKeyEvent { keyEvent ->
                val native = keyEvent.nativeKeyEvent
                val overlayOpen = childOverlayVisible || selectedComment != null ||
                    uiState.isSharedTrailerOverlayVisible || trailerOwnsKeys
                if (!isDetailEdgeBackPress(native.action, native.keyCode, native.repeatCount, isRtl, overlayOpen)) {
                    return@onKeyEvent false
                }
                val moved = focusManager.moveFocus(if (isRtl) FocusDirection.Right else FocusDirection.Left)
                if (detailEdgePressGoesBack(moved, heroActionsFocused)) onBackPress()
                true
            }
    ) {
        PersistentDetailBackdrop(
            url = detailBackdrop.url,
            owner = uiState.meta?.let { "${it.apiType}:${it.id}" },
            hidden = (uiState.isTrailerPlaying && isBackgroundTrailerRendered) || isBackgroundTrailerShowing(
                uiState.isBackgroundTrailerPlaying,
                isBackgroundTrailerRendered,
                uiState.pauseBackgroundTrailerOnScroll,
                scrolledPastHero
            ),
            contentAlpha = { if (suppressInitialPlayOnLoadContent) 0f else playOnLoadReturnContentAlpha },
            scrolledPastHero = scrolledPastHero,
            onLoaded = { settledBackdropUrl = it },
            onFailed = onBackdropFailed
        )
        when {
            uiState.isLoading -> {
                if (playOnLoad && !playOnLoadReturnContentRevealed) {
                    PlaybackHandoffBackdrop(backdropUrl = heroBackdropUrl)
                } else if (queuedPlayPress) {
                    PlaybackHandoffBackdrop(backdropUrl = detailBackdrop.url ?: heroBackdropUrl)
                    LoadingIndicator(modifier = Modifier.fillMaxSize())
                } else {
                    MetaDetailsSkeleton(backdropAware = detailBackdrop.url != null)
                }
                if (!playOnLoad) {
                    LoadingPlayKeyCatcher(onPlay = queuePlayPress)
                }
            }
            uiState.error != null -> {
                ErrorState(
                    message = uiState.error ?: stringResource(R.string.error_generic),
                    onRetry = { viewModel.onEvent(MetaDetailsEvent.OnRetry) }
                )
            }
            uiState.meta != null -> {
                val meta = uiState.meta!!
                val context = LocalContext.current
                val genresString = remember(meta.genres) {
                    meta.genres.takeIf { it.isNotEmpty() }
                        ?.joinToString(" • ") { localizedGenreLabel(context, it) }
                }
                val yearString = remember(meta.releaseInfo) {
                    formatDetailYearRange(meta.releaseInfo)
                }
                val playEpisode: (Video) -> Unit = playEpisode@{ video ->
                    if (!playbackAvailability.canStream(meta.apiType, video.id, meta.id, video)) {
                        com.nuvio.tv.ui.components.ArcNotice.makeText(context, R.string.playback_unavailable_message, Toast.LENGTH_SHORT).show()
                        return@playEpisode
                    }
                    onPlaybackRequested()
                    onPlayClick(
                        video.id,
                        meta.apiType,
                        meta.id,
                        meta.name,
                        video.thumbnail ?: meta.poster,
                        meta.backdropUrl,
                        meta.logo,
                        video.season,
                        video.episode,
                        video.title,
                        null,
                        null,
                        video.runtime,
                        meta.resolveContentLanguage()
                    )
                }
                val playEpisodeManually: (Video) -> Unit = playEpisodeManually@{ video ->
                    if (!playbackAvailability.canStream(meta.apiType, video.id, meta.id, video)) {
                        com.nuvio.tv.ui.components.ArcNotice.makeText(context, R.string.playback_unavailable_message, Toast.LENGTH_SHORT).show()
                        return@playEpisodeManually
                    }
                    onPlaybackRequested()
                    onPlayManuallyClick(
                        video.id,
                        meta.apiType,
                        meta.id,
                        meta.name,
                        video.thumbnail ?: meta.poster,
                        meta.backdropUrl,
                        meta.logo,
                        video.season,
                        video.episode,
                        video.title,
                        null,
                        null,
                        video.runtime,
                        meta.resolveContentLanguage()
                    )
                }
                val playTitle: (String) -> Unit = playTitle@{ videoId ->
                    if (!playbackAvailability.canStream(meta.apiType, videoId, meta.id)) {
                        com.nuvio.tv.ui.components.ArcNotice.makeText(context, R.string.playback_unavailable_message, Toast.LENGTH_SHORT).show()
                        return@playTitle
                    }
                    onPlaybackRequested()
                    onPlayClick(
                        videoId,
                        meta.apiType,
                        meta.id,
                        meta.name,
                        meta.poster,
                        meta.backdropUrl,
                        meta.logo,
                        null,
                        null,
                        null,
                        genresString,
                        yearString,
                        null,
                        meta.resolveContentLanguage()
                    )
                }
                val playTitleManually: (String) -> Unit = playTitleManually@{ videoId ->
                    if (!playbackAvailability.canStream(meta.apiType, videoId, meta.id)) {
                        com.nuvio.tv.ui.components.ArcNotice.makeText(context, R.string.playback_unavailable_message, Toast.LENGTH_SHORT).show()
                        return@playTitleManually
                    }
                    onPlaybackRequested()
                    onPlayManuallyClick(
                        videoId,
                        meta.apiType,
                        meta.id,
                        meta.name,
                        meta.poster,
                        meta.backdropUrl,
                        meta.logo,
                        null,
                        null,
                        null,
                        genresString,
                        yearString,
                        null,
                        meta.resolveContentLanguage()
                    )
                }
                val isSeries = remember(meta.type, meta.videos) {
                    meta.type == ContentType.SERIES || meta.videos.isNotEmpty()
                }
                val playOnLoadVideo = remember(meta, uiState.nextToWatch, uiState.episodesForSeason) {
                    resolveHeroPlaybackVideo(
                        meta = meta,
                        nextToWatch = uiState.nextToWatch,
                        episodesForSeason = uiState.episodesForSeason
                    )
                }

                LaunchedEffect(
                    playOnLoad,
                    playOnLoadManually,
                    playOnLoadConsumed.value,
                    isSeries,
                    uiState.nextToWatch,
                    playOnLoadVideo?.id,
                    playbackAvailability
                ) {
                    if (!playOnLoad || playOnLoadConsumed.value || (isSeries && uiState.nextToWatch == null)) {
                        return@LaunchedEffect
                    }
                    if (!playbackAvailability.isLoaded) return@LaunchedEffect
                    playOnLoadConsumed.value = true
                    if (uiState.shufflePoolEmpty) {
                        playOnLoadReturnObserved.value = true
                        return@LaunchedEffect
                    }
                    if (!playbackAvailability.canStream(meta.apiType, playOnLoadVideo?.id ?: meta.id, meta.id, playOnLoadVideo)) {
                        playOnLoadReturnObserved.value = true
                        com.nuvio.tv.ui.components.ArcNotice.makeText(context, R.string.playback_unavailable_message, Toast.LENGTH_SHORT).show()
                        return@LaunchedEffect
                    }
                    playOnLoadHandoffDispatched.value = true
                    if (playOnLoadVideo != null) {
                        if (playOnLoadManually) {
                            playEpisodeManually(playOnLoadVideo)
                        } else {
                            playEpisode(playOnLoadVideo)
                        }
                    } else if (playOnLoadManually) {
                        playTitleManually(meta.id)
                    } else {
                        playTitle(meta.id)
                    }
                }

                LaunchedEffect(queuedPlayPress, isSeries, uiState.nextToWatch, playOnLoadVideo?.id, playbackAvailability) {
                    if (!queuedPlayPress) return@LaunchedEffect
                    val waitedMs = android.os.SystemClock.elapsedRealtime() - queuedPlayAtMs
                    val step = queuedPlayStep(
                        isSeries = isSeries,
                        hasNextToWatch = uiState.nextToWatch != null,
                        availabilityLoaded = playbackAvailability.isLoaded,
                        waitedMs = waitedMs
                    )
                    if (step != QueuedPlayStep.PLAY) {
                        if (step == QueuedPlayStep.WAIT) delay(QUEUED_PLAY_GIVE_UP_MS - waitedMs)
                        queuedPlayPress = false
                        restorePlayFocusAfterTrailerBackToken += 1
                        return@LaunchedEffect
                    }
                    queuedPlayPress = false
                    if (uiState.shufflePoolEmpty) return@LaunchedEffect
                    if (playOnLoadVideo != null) playEpisode(playOnLoadVideo) else playTitle(meta.id)
                }

                if (suppressInitialPlayOnLoadContent) {
                    PlaybackHandoffBackdrop(backdropUrl = heroBackdropUrl ?: meta.backdropUrl)
                    return@Box
                }
                if (playOnLoad && !playOnLoadReturnContentRevealed) {
                    PlaybackHandoffBackdrop(backdropUrl = heroBackdropUrl ?: meta.backdropUrl)
                }
                MetaDetailsContent(
                    modifier = Modifier.graphicsLayer {
                        alpha = playOnLoadReturnContentAlpha
                    },
                    onScrollPastHero = { scrolledPastHero = it },
                    onHeroDrawn = { drawnHeroToken = uiState.heroPresentationToken },
                    onHeroActionsFocusChanged = { heroActionsFocused = it },
                    secondaryContentReady = secondaryReady,
                    onSecondaryContentRequested = viewModel::onSecondaryContentRequested,
                    commentState = commentState,
                    ratingState = ratingState,
                    peopleState = peopleState,
                    parentalGuideState = parentalGuideState,
                    parentalGuidePendingState = parentalGuidePendingState,
                    meta = meta,
                    openedWithId = viewModel.navigationItemId,
                    heroLogoUrl = heroLogoUrl,
                    detailReturnEpisodeFocusRequest = DetailReturnEpisodeFocusRequest(
                        season = returnFocusSeason,
                        episode = returnFocusEpisode,
                        allowSeasonAdvance = returnFocusAllowSeasonAdvance
                    ),
                    onDetailReturnEpisodeFocusConsumed = onReturnFocusConsumed,
                    lastFocusedEpisodeIdBySeason = viewModel.lastFocusedEpisodeIdBySeason,
                    onEpisodeFocusedForPrefetch = viewModel::onEpisodeFocusedForPrefetch,
                    heroRestoreToken = heroRestoreToken,
                    seasons = uiState.seasons,
                    selectedSeason = uiState.selectedSeason,
                    episodesForSeason = uiState.episodesForSeason,
                    isInLibrary = uiState.isInLibrary,
                    isLibraryPending = uiState.defaultLibraryTogglePending,
                    librarySourceMode = uiState.librarySourceMode,
                    nextToWatch = uiState.nextToWatch,
                    episodeProgressMap = uiState.episodeProgressMap,
                    watchedEpisodes = uiState.watchedEpisodes,
                    rewatchEpisodes = uiState.rewatchEpisodes,
                    episodeWatchedPendingKeys = uiState.episodeWatchedPendingKeys,
                    blurUnwatchedEpisodes = uiState.blurUnwatchedEpisodes,
                    seasonPostersEnabled = uiState.seasonPostersEnabled,
                    randomEpisodeEnabled = uiState.randomEpisodeEnabled,
                    episodeShuffle = uiState.episodeShuffle,
                    shufflePoolEmpty = uiState.shufflePoolEmpty,
                    onEpisodeShuffleChange = viewModel::setEpisodeShuffle,
                    episodeOptionsOverlayStyle = uiState.episodeOptionsOverlayStyle,
                    episodeSynopsisUnderRow = uiState.episodeSynopsisUnderRow,
                    detailButtonLabels = uiState.detailButtonLabels,
                    showFullReleaseDate = uiState.showFullReleaseDate,
                    overallRatingsVisibility = uiState.overallRatingsVisibility,
                    detailImdbRatingsVisibility = uiState.detailImdbRatingsVisibility,
                    isMovieWatched = uiState.isMovieWatched,
                    isMovieWatchedPending = uiState.isMovieWatchedPending,
                    moreLikeThis = uiState.moreLikeThis,
                    moreLikeThisSource = uiState.moreLikeThisSource,
                    moreLikeThisResolved = uiState.moreLikeThisResolved,
                    posterCardCornerRadiusDp = posterCardCornerRadiusDp,
                    collection = uiState.collection,
                    collectionName = uiState.collectionName,
                    relatedWatchedStatus = uiState.relatedWatchedStatus,
                    episodeImdbRatings = uiState.episodeImdbRatings,
                    isEpisodeRatingsLoading = uiState.isEpisodeRatingsLoading,
                    episodeRatingsError = uiState.episodeRatingsError,
                    heroSourceSignal = heroSourceSignal,
                    heroSourceLineEnabled = heroSourceLineEnabled,
                    mdbListRatingOrder = uiState.mdbListRatingOrder,
                    shouldShowCommentsSection = uiState.shouldShowCommentsSection,
                    commentsMode = uiState.commentsMode,
                    commentsEpisodeTarget = uiState.commentsEpisodeTarget,
                    selectedComment = uiState.selectedComment,
                    onSeasonSelected = { viewModel.onEvent(MetaDetailsEvent.OnSeasonSelected(it)) },
                    onEpisodeClick = playEpisode,
                    onEpisodeManualPlayClick = playEpisodeManually,
                    onPlayClick = playTitle,
                    onPlayManuallyClick = playTitleManually,
                    onEpisodeStartFromBeginningClick = onEpisodeStartFromBeginningClick@{ video ->
                        if (!playbackAvailability.canStream(meta.apiType, video.id, meta.id, video)) {
                            com.nuvio.tv.ui.components.ArcNotice.makeText(context, R.string.playback_unavailable_message, Toast.LENGTH_SHORT).show()
                            return@onEpisodeStartFromBeginningClick
                        }
                        onPlaybackRequested()
                        onPlayStartFromBeginningClick(
                            video.id,
                            meta.apiType,
                            meta.id,
                            meta.name,
                            video.thumbnail ?: meta.poster,
                            meta.backdropUrl,
                            meta.logo,
                            video.season,
                            video.episode,
                            video.title,
                            null,
                            null,
                            video.runtime,
                            meta.resolveContentLanguage()
                        )
                    },
                    onPlayStartFromBeginningClick = onPlayStartFromBeginningClick@{ videoId ->
                        if (!playbackAvailability.canStream(meta.apiType, videoId, meta.id)) {
                            com.nuvio.tv.ui.components.ArcNotice.makeText(context, R.string.playback_unavailable_message, Toast.LENGTH_SHORT).show()
                            return@onPlayStartFromBeginningClick
                        }
                        onPlaybackRequested()
                        onPlayStartFromBeginningClick(
                            videoId,
                            meta.apiType,
                            meta.id,
                            meta.name,
                            meta.poster,
                            meta.backdropUrl,
                            meta.logo,
                            null,
                            null,
                            null,
                            genresString,
                            yearString,
                            null,
                            meta.resolveContentLanguage()
                        )
                    },
                    showManualPlayOption = effectiveAutoplayEnabled,
                    onPlayButtonFocused = { viewModel.onEvent(MetaDetailsEvent.OnPlayButtonFocused) },
                    onToggleLibrary = { viewModel.onEvent(MetaDetailsEvent.OnToggleLibrary) },
                    onLibraryLongPress = { viewModel.onEvent(MetaDetailsEvent.OnLibraryLongPress) },
                    onToggleMovieWatched = { viewModel.onEvent(MetaDetailsEvent.OnToggleMovieWatched) },
                    onToggleEpisodeWatched = { video ->
                        viewModel.onEvent(MetaDetailsEvent.OnToggleEpisodeWatched(video))
                    },
                    onMarkEpisodeRewatched = { video ->
                        viewModel.onEvent(MetaDetailsEvent.OnMarkEpisodeRewatched(video))
                    },
                    onUnmarkEpisodeRewatched = { video ->
                        viewModel.onEvent(MetaDetailsEvent.OnUnmarkEpisodeRewatched(video))
                    },
                    onMarkSeasonWatched = { season ->
                        viewModel.onEvent(MetaDetailsEvent.OnMarkSeasonWatched(season))
                    },
                    onMarkSeasonUnwatched = { season ->
                        viewModel.onEvent(MetaDetailsEvent.OnMarkSeasonUnwatched(season))
                    },
                    onMarkPreviousEpisodesWatched = { video ->
                        viewModel.onEvent(MetaDetailsEvent.OnMarkPreviousEpisodesWatched(video))
                    },
                    onMarkPreviousSeasonsWatched = { season ->
                        viewModel.onEvent(MetaDetailsEvent.OnMarkPreviousSeasonsWatched(season))
                    },
                    isSeasonFullyWatched = { season ->
                        viewModel.isSeasonFullyWatched(season)
                    },
                    trailerUrl = uiState.trailerUrl,
                    trailerAudioUrl = uiState.trailerAudioUrl,
                    isTrailerPlaying = uiState.isTrailerPlaying,
                    isBackgroundTrailerPlaying = uiState.isBackgroundTrailerPlaying,
                    pauseBackgroundTrailerOnScroll = uiState.pauseBackgroundTrailerOnScroll,
                    isBackgroundTrailerRendered = isBackgroundTrailerRendered,
                    onBackgroundTrailerRendered = { isBackgroundTrailerRendered = true },
                    isTrailerPaused = isTrailerPaused,
                    showTrailerControls = uiState.showTrailerControls,
                    hideLogoDuringTrailer = uiState.hideLogoDuringTrailer,
                    trailerButtonEnabled = uiState.trailerButtonEnabled,
                    isSharedTrailerOverlayVisible = uiState.isSharedTrailerOverlayVisible,
                    isSharedTrailerLoading = uiState.isSharedTrailerLoading,
                    sharedTrailerUrl = uiState.sharedTrailerUrl,
                    sharedTrailerAudioUrl = uiState.sharedTrailerAudioUrl,
                    sharedTrailerErrorMessage = uiState.sharedTrailerErrorMessage,
                    selectedSharedTrailer = uiState.selectedSharedTrailer,
                    trailerSeekToken = trailerSeekToken,
                    trailerSeekDeltaMs = trailerSeekDeltaMs,
                    onTrailerControlKey = { keyCode, action, repeatCount ->
                        if (!uiState.showTrailerControls || !uiState.isTrailerPlaying) {
                            false
                        } else if (action != KeyEvent.ACTION_DOWN) {
                            false
                        } else {
                            val seekStepMs = when {
                                repeatCount >= 12 -> 12_000L
                                repeatCount >= 6 -> 8_000L
                                repeatCount >= 2 -> 5_000L
                                else -> 3_000L
                            }
                            when (keyCode) {
                                KeyEvent.KEYCODE_DPAD_CENTER,
                                KeyEvent.KEYCODE_ENTER,
                                KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                                    isTrailerPaused = !isTrailerPaused
                                    trailerSeekOverlayVisible = true
                                    true
                                }
                                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                                    isTrailerPaused = !isTrailerPaused
                                    true
                                }
                                KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                                    isTrailerPaused = true
                                    true
                                }
                                KeyEvent.KEYCODE_MEDIA_PLAY -> {
                                    isTrailerPaused = false
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_UP -> {
                                    trailerSeekOverlayVisible = true
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_DOWN -> {
                                    trailerSeekOverlayVisible = false
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_LEFT -> {
                                    trailerSeekDeltaMs = -seekStepMs
                                    trailerSeekToken += 1
                                    trailerSeekOverlayVisible = true
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                    trailerSeekDeltaMs = seekStepMs
                                    trailerSeekToken += 1
                                    trailerSeekOverlayVisible = true
                                    true
                                }
                                else -> false
                            }
                        }
                    },
                    onTrailerProgressChanged = onTrailerProgressChanged,
                    onTrailerEnded = {
                        restorePlayFocusAfterTrailerBackToken += 1
                        isTrailerPaused = false
                        viewModel.onEvent(MetaDetailsEvent.OnTrailerEnded)
                    },
                    onTrailerButtonClick = { viewModel.onEvent(MetaDetailsEvent.OnTrailerButtonClick) },
                    onSharedTrailerSelected = { viewModel.onEvent(MetaDetailsEvent.OnSharedTrailerSelected(it)) },
                    onDismissSharedTrailer = { viewModel.onEvent(MetaDetailsEvent.OnDismissSharedTrailer) },
                    onRetrySharedTrailer = { viewModel.onEvent(MetaDetailsEvent.OnRetrySharedTrailer) },
                    onRetryComments = { viewModel.onEvent(MetaDetailsEvent.OnRetryComments) },
                    onLoadMoreComments = { viewModel.onEvent(MetaDetailsEvent.OnLoadMoreComments) },
                    onCommentsModeSelected = { viewModel.onEvent(MetaDetailsEvent.OnCommentsModeSelected(it)) },
                    onCommentsEpisodeSelected = { viewModel.onEvent(MetaDetailsEvent.OnCommentsEpisodeSelected(it)) },
                    onCommentClick = {
                        commentOverlayDirection = 0
                        viewModel.onEvent(MetaDetailsEvent.OnCommentSelected(it))
                    },
                    onShowPreviousComment = {
                        commentOverlayDirection = -1
                        viewModel.onEvent(MetaDetailsEvent.OnAdvanceCommentOverlay(direction = -1))
                    },
                    onShowNextComment = {
                        commentOverlayDirection = 1
                        viewModel.onEvent(MetaDetailsEvent.OnAdvanceCommentOverlay(direction = 1))
                    },
                    onDismissCommentOverlay = {
                        commentOverlayDirection = 0
                        viewModel.onEvent(MetaDetailsEvent.OnDismissCommentOverlay)
                    },
                    commentOverlayDirection = commentOverlayDirection,
                    restorePlayFocusAfterTrailerBackToken = restorePlayFocusAfterTrailerBackToken,
                    restoreSharedTrailerFocusToken = restoreSharedTrailerFocusToken,
                    onSharedTrailerFocusRestored = { restoreSharedTrailerFocusToken = 0 },
                    onNavigateToCastDetail = onNavigateToCastDetail,
                    onNavigateToTmdbEntityBrowse = onNavigateToTmdbEntityBrowse,
                    onNavigateToDetail = onNavigateToDetail,
                    onPosterLongPress = { item -> viewModel.posterOptions.show(item, null) }
                )
                if (queuedPlayPress) {
                    PlaybackHandoffBackdrop(backdropUrl = detailBackdrop.url ?: meta.backdropUrl)
                    LoadingIndicator(modifier = Modifier.fillMaxSize())
                }
            }
        }

        if (uiState.showListPicker) {
            val nuvioListTab = LibraryListTab(
                key = LOCAL_LIBRARY_LIST_KEY,
                title = stringResource(R.string.trakt_library_source_nuvio),
                type = LibraryListTab.Type.WATCHLIST
            )
            val contentType = uiState.meta?.apiType?.lowercase().orEmpty()
            val providerTabs = uiState.libraryListTabs.filter { tab ->
                tab.supportsMembershipFor(contentType)
            }
            val combinedTabs = listOf(nuvioListTab) + providerTabs
            PosterListPickerDialog(
                title = uiState.meta?.name ?: stringResource(R.string.detail_lists_fallback),
                tabs = combinedTabs,
                membership = uiState.pickerMembership,
                isPending = uiState.pickerPending,
                error = uiState.pickerError,
                onToggle = { key ->
                    viewModel.onEvent(MetaDetailsEvent.OnPickerMembershipToggled(key))
                },
                onSave = { viewModel.onEvent(MetaDetailsEvent.OnPickerSave) },
                onDismiss = { viewModel.onEvent(MetaDetailsEvent.OnPickerDismiss) }
            )
        }

        if (uiState.removalConfirmations.isNotEmpty()) {
            TrackingRemovalConfirmationDialog(
                itemTitle = uiState.meta?.name.orEmpty(),
                confirmations = uiState.removalConfirmations,
                isPending = uiState.pickerPending || uiState.defaultLibraryTogglePending,
                onConfirm = { viewModel.onEvent(MetaDetailsEvent.OnRemovalConfirmed) },
                onDismiss = { viewModel.onEvent(MetaDetailsEvent.OnRemovalCancelled) }
            )
        }

        val message = uiState.userMessage
        if (!message.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = NuvioTheme.spacing.xl)
                    .then(
                        if (uiState.userMessageIsError) {
                            Modifier.background(NuvioTheme.colors.Error.copy(alpha = 0.36f).compositeOver(NuvioTheme.colors.Background), RoundedCornerShape(10.dp))
                        } else {
                            Modifier.arcSurface(SurfaceKind.PLAIN, RoundedCornerShape(10.dp), NuvioTheme.colors.BackgroundElevated)
                        }
                    )
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = NuvioTheme.colors.TextPrimary
                )
            }
        }

        if (trailerKeyHolderShown(uiState.isTrailerPlaying, uiState.isLoading)) {
            // This surface exists only to capture remote keys (back/play/pause/seek) while the
            // trailer is playing, so it has no visible label of its own to announce.
            val trailerControlsDescription = stringResource(R.string.cd_trailer_controls)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(trailerControllerFocusRequester)
                    .onFocusChanged { if (it.isFocused) trailerHolderHadFocus = true }
                    .focusable()
                    .semantics { contentDescription = trailerControlsDescription }
            )
        }

        TrailerSeekOverlayHost(
            visible = uiState.isTrailerPlaying && uiState.showTrailerControls && trailerSeekOverlayVisible,
            overlayState = trailerSeekOverlayState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    LaunchedEffect(trailerSeekOverlayVisible, uiState.isTrailerPlaying, uiState.showTrailerControls, trailerSeekToken) {
        if (trailerSeekOverlayVisible && uiState.isTrailerPlaying && uiState.showTrailerControls) {
            delay(3000)
            trailerSeekOverlayVisible = false
        }
    }

    LaunchedEffect(uiState.isTrailerPlaying, uiState.showTrailerControls) {
        if (!uiState.isTrailerPlaying || !uiState.showTrailerControls) {
            trailerSeekOverlayVisible = false
        }
    }

    val posterOptionsState by viewModel.posterOptions.state.collectAsStateWithLifecycle()
    com.nuvio.tv.ui.components.posteroptions.PosterOptionsHost(
        state = posterOptionsState,
        controller = viewModel.posterOptions,
        onNavigateToDetail = { id, type, addonBaseUrl ->
            onNavigateToDetail(id, type, addonBaseUrl.takeIf { it.isNotBlank() })
        }
    )
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
private fun MetaDetailsContent(
    modifier: Modifier = Modifier,
    onScrollPastHero: (Boolean) -> Unit,
    onHeroDrawn: () -> Unit,
    onHeroActionsFocusChanged: (Boolean) -> Unit,
    secondaryContentReady: Boolean,
    onSecondaryContentRequested: () -> Unit,
    commentState: State<DetailCommentState>,
    ratingState: State<DetailRatingState>,
    peopleState: State<DetailPeopleState>,
    parentalGuideState: State<List<com.nuvio.tv.data.repository.ParentalGuideEntry>>,
    parentalGuidePendingState: State<Boolean>,
    meta: Meta,
    openedWithId: String? = null,
    heroLogoUrl: String? = null,
    detailReturnEpisodeFocusRequest: DetailReturnEpisodeFocusRequest? = null,
    onDetailReturnEpisodeFocusConsumed: () -> Unit,
    lastFocusedEpisodeIdBySeason: MutableMap<Int, String>,
    onEpisodeFocusedForPrefetch: (Video) -> Unit = {},
    heroRestoreToken: Int = 0,
    seasons: List<Int>,
    selectedSeason: Int,
    episodesForSeason: List<Video>,
    isInLibrary: Boolean,
    isLibraryPending: Boolean = false,
    librarySourceMode: LibrarySourceMode,
    nextToWatch: NextToWatch?,
    episodeProgressMap: Map<Pair<Int, Int>, WatchProgress>,
    watchedEpisodes: Set<Pair<Int, Int>>,
    rewatchEpisodes: Set<Pair<Int, Int>> = emptySet(),
    episodeWatchedPendingKeys: Set<String>,
    blurUnwatchedEpisodes: Boolean,
    seasonPostersEnabled: Boolean,
    randomEpisodeEnabled: Boolean,
    episodeShuffle: com.nuvio.tv.domain.model.EpisodeShuffleSettings,
    shufflePoolEmpty: Boolean,
    onEpisodeShuffleChange: suspend (com.nuvio.tv.domain.model.EpisodeShuffleSettings) -> Boolean,
    episodeOptionsOverlayStyle: EpisodeOptionsOverlayStyle,
    episodeSynopsisUnderRow: Boolean,
    detailButtonLabels: DetailButtonLabels,
    showFullReleaseDate: Boolean,
    overallRatingsVisibility: HomeImdbRatingsVisibility,
    detailImdbRatingsVisibility: DetailImdbRatingsVisibility,
    isMovieWatched: Boolean,
    isMovieWatchedPending: Boolean,
    moreLikeThis: List<MetaPreview>,
    moreLikeThisSource: MoreLikeThisSource?,
    moreLikeThisResolved: Boolean = false,
    posterCardCornerRadiusDp: Int = 12,
    collection: List<MetaPreview>,
    collectionName: String?,
    relatedWatchedStatus: Map<String, Boolean> = emptyMap(),
    episodeImdbRatings: Map<Pair<Int, Int>, Double>,
    isEpisodeRatingsLoading: Boolean,
    episodeRatingsError: String?,
    heroSourceSignal: State<com.nuvio.tv.core.stream.SourcePrefetchSignal?>,
    heroSourceLineEnabled: Boolean = false,
    mdbListRatingOrder: List<String> = com.nuvio.tv.domain.model.MDBListSettings.DEFAULT_RATING_ORDER,
    shouldShowCommentsSection: Boolean,
    commentsMode: CommentsMode,
    commentsEpisodeTarget: Video?,
    selectedComment: TraktCommentReview?,
    onSeasonSelected: (Int) -> Unit,
    onEpisodeClick: (Video) -> Unit,
    onEpisodeManualPlayClick: (Video) -> Unit,
    onEpisodeStartFromBeginningClick: (Video) -> Unit = {},
    onPlayClick: (String) -> Unit,
    onPlayManuallyClick: (String) -> Unit,
    onPlayStartFromBeginningClick: (String) -> Unit = {},
    showManualPlayOption: Boolean,
    onPlayButtonFocused: () -> Unit,
    onToggleLibrary: () -> Unit,
    onLibraryLongPress: () -> Unit,
    onToggleMovieWatched: () -> Unit,
    onToggleEpisodeWatched: (Video) -> Unit,
    onMarkEpisodeRewatched: (Video) -> Unit = {},
    onUnmarkEpisodeRewatched: (Video) -> Unit = {},
    onMarkSeasonWatched: (Int) -> Unit,
    onMarkSeasonUnwatched: (Int) -> Unit,
    onMarkPreviousEpisodesWatched: (Video) -> Unit,
    onMarkPreviousSeasonsWatched: (Int) -> Unit,
    isSeasonFullyWatched: (Int) -> Boolean,
    trailerUrl: String?,
    trailerAudioUrl: String?,
    isTrailerPlaying: Boolean,
    isBackgroundTrailerPlaying: Boolean,
    pauseBackgroundTrailerOnScroll: Boolean,
    isBackgroundTrailerRendered: Boolean,
    onBackgroundTrailerRendered: () -> Unit,
    isTrailerPaused: Boolean = false,
    showTrailerControls: Boolean,
    hideLogoDuringTrailer: Boolean,
    trailerButtonEnabled: Boolean,
    isSharedTrailerOverlayVisible: Boolean,
    isSharedTrailerLoading: Boolean,
    sharedTrailerUrl: String?,
    sharedTrailerAudioUrl: String?,
    sharedTrailerErrorMessage: String?,
    selectedSharedTrailer: MetaTrailer?,
    trailerSeekToken: Int,
    trailerSeekDeltaMs: Long,
    onTrailerControlKey: (keyCode: Int, action: Int, repeatCount: Int) -> Boolean,
    onTrailerProgressChanged: (Long, Long) -> Unit,
    onTrailerEnded: () -> Unit,
    onTrailerButtonClick: () -> Unit,
    onSharedTrailerSelected: (MetaTrailer) -> Unit,
    onDismissSharedTrailer: () -> Unit,
    onRetrySharedTrailer: () -> Unit,
    onRetryComments: () -> Unit,
    onLoadMoreComments: () -> Unit,
    onCommentsModeSelected: (CommentsMode) -> Unit,
    onCommentsEpisodeSelected: (Video) -> Unit,
    onCommentClick: (TraktCommentReview) -> Unit,
    onShowPreviousComment: () -> Unit,
    onShowNextComment: () -> Unit,
    onDismissCommentOverlay: () -> Unit,
    commentOverlayDirection: Int,
    restorePlayFocusAfterTrailerBackToken: Int,
    restoreSharedTrailerFocusToken: Int,
    onSharedTrailerFocusRestored: () -> Unit,
    onNavigateToCastDetail: (personId: Int, personName: String, preferCrew: Boolean) -> Unit = { _, _, _ -> },
    onNavigateToTmdbEntityBrowse: (entityKind: String, entityId: Int, entityName: String, sourceType: String) -> Unit = { _, _, _, _ -> },
    onNavigateToDetail: (itemId: String, itemType: String, addonBaseUrl: String?) -> Unit = { _, _, _ -> },
    onPosterLongPress: (MetaPreview) -> Unit = {}
) {
    val playbackAvailability = LocalPlaybackAvailability.current
    // Restored secondary focus must remain immediately reachable, also after the request is consumed.
    val returnEpisodeFocusPending = detailReturnEpisodeFocusRequest?.season != null && detailReturnEpisodeFocusRequest.episode != null
    var secondaryShownForReturn by remember(meta.id) { mutableStateOf(false) }
    SideEffect { if (returnEpisodeFocusPending) secondaryShownForReturn = true }
    val secondaryReady = detailSecondaryContentShown(secondaryContentReady, returnEpisodeFocusPending, secondaryShownForReturn)
    var pendingDown by remember { mutableStateOf(false) }
    var secondaryDemanded by rememberSaveable(meta.id) { mutableStateOf(false) }
    val detailFocusManager = LocalFocusManager.current
    val isSeries = remember(meta.type, meta.videos) {
        meta.type == ContentType.SERIES || meta.videos.isNotEmpty()
    }
    val defaultSeriesVideo = remember(meta.behaviorHints?.defaultVideoId, meta.videos) {
        val defaultVideoId = meta.behaviorHints?.defaultVideoId
        meta.videos.firstOrNull { it.id == defaultVideoId && !it.isFlaggedUnavailable() }
    }
    val nextEpisode = remember(episodesForSeason) { episodesForSeason.firstOrNull() }
    val heroVideo = remember(meta, nextToWatch, episodesForSeason) {
        resolveHeroPlaybackVideo(
            meta = meta,
            nextToWatch = nextToWatch,
            episodesForSeason = episodesForSeason
        )
    }
    val isPlayEnabled = playbackAvailability.canStream(meta.apiType, heroVideo?.id ?: meta.id, meta.id, heroVideo)
    val canPlayEpisode = remember(playbackAvailability, meta.apiType, meta.id) {
        { video: Video -> playbackAvailability.canStream(meta.apiType, video.id, meta.id, video) }
    }
    val nestedPrefetchStrategy = remember { LazyListPrefetchStrategy(nestedPrefetchItemCount = 2) }
    val detailCacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 1f, behindFraction = 1f) }
    val listState = rememberLazyListState(cacheWindow = detailCacheWindow)
    val castRowListState = rememberLazyListState(prefetchStrategy = nestedPrefetchStrategy)
    val moreLikeThisListState = rememberLazyListState(prefetchStrategy = nestedPrefetchStrategy)
    val trailerListState = rememberLazyListState(prefetchStrategy = nestedPrefetchStrategy)
    val collectionListState = rememberLazyListState(prefetchStrategy = nestedPrefetchStrategy)
    val commentsListState = rememberLazyListState(prefetchStrategy = nestedPrefetchStrategy)
    val networkLogosListState = rememberLazyListState(prefetchStrategy = nestedPrefetchStrategy)
    val productionLogosListState = rememberLazyListState(prefetchStrategy = nestedPrefetchStrategy)
    var lastFocusedCastKey by rememberSaveable(meta.id) { mutableStateOf<String?>(null) }
    var lastFocusedMoreLikeItemId by rememberSaveable(meta.id) { mutableStateOf<String?>(null) }
    var lastFocusedTrailerId by rememberSaveable(meta.id) { mutableStateOf<String?>(null) }
    var lastFocusedCollectionItemId by rememberSaveable(meta.id) { mutableStateOf<String?>(null) }
    var lastFocusedNetworkCompanyId by rememberSaveable(meta.id) { mutableStateOf<Int?>(null) }
    var lastFocusedProductionCompanyId by rememberSaveable(meta.id) { mutableStateOf<Int?>(null) }
    var savedRestoreScrollIndex by rememberSaveable(meta.id) { mutableIntStateOf(-1) }
    var savedRestoreScrollOffset by rememberSaveable(meta.id) { mutableIntStateOf(0) }
    var pinnedPageIndex by remember { mutableIntStateOf(-1) }
    var pinnedPageOffset by remember { mutableIntStateOf(0) }
    var detailFastScrolling by remember { mutableStateOf(false) }
    var detailFastScrollToken by remember { mutableIntStateOf(0) }
    val detailFastScrollingState = rememberUpdatedState(detailFastScrolling)
    // Suppress auto-scroll when hero buttons get focus
    val heroNoScrollResponder = remember {
        object : BringIntoViewResponder {
            override fun calculateRectForParent(localRect: Rect): Rect = Rect.Zero
            override suspend fun bringChildIntoView(localRect: () -> Rect?) { }
        }
    }
    val selectedSeasonFocusRequester = remember { FocusRequester() }
    val heroPlayButtonFocusRequester = remember { FocusRequester() }
    var synopsisTruncated by remember(meta.id, meta.description) { mutableStateOf(false) }
    // Iris : le synopsis est AU-DESSUS des actions, il ne s'intercale donc plus entre elles et la suite.
    val synopsisBelowActions = synopsisTruncated && !IRIS_DETAIL_ENABLED
    val heroPlayFocusRequester = if (synopsisBelowActions || !(shufflePoolEmpty || isPlayEnabled)) null else heroPlayButtonFocusRequester
    val randomEpisodeFocusRequester = remember { FocusRequester() }
    val castTabFocusRequester = remember { FocusRequester() }
    val moreLikeTabFocusRequester = remember { FocusRequester() }
    val trailerTabFocusRequester = remember { FocusRequester() }
    val collectionTabFocusRequester = remember { FocusRequester() }
    val ratingsTabFocusRequester = remember { FocusRequester() }
    val ratingsContentFocusRequester = remember { FocusRequester() }
    val ratingsGridFocusRequester = remember { FocusRequester() }
    val castSectionFocusRequester = remember { FocusRequester() }
    val moreLikeSectionFocusRequester = remember { FocusRequester() }
    val trailerSectionFocusRequester = remember { FocusRequester() }
    val collectionSectionFocusRequester = remember { FocusRequester() }
    val commentsTitleModeFocusRequester = remember { FocusRequester() }
    val commentsEpisodeModeFocusRequester = remember { FocusRequester() }
    val commentsRowEntryFocusRequester = remember { FocusRequester() }
    val networkSectionFocusRequester = remember { FocusRequester() }
    val productionSectionFocusRequester = remember { FocusRequester() }
    var pendingRestoreType by rememberSaveable { mutableStateOf<RestoreTarget?>(null) }
    var pendingRestoreEpisodeId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingRestoreCastPersonId by rememberSaveable { mutableStateOf<Int?>(null) }
    var pendingRestoreMoreLikeItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingRestoreCollectionItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingRestoreCompanyId by rememberSaveable { mutableStateOf<Int?>(null) }
    var restoreFocusToken by rememberSaveable { mutableIntStateOf(0) }
    // Season + direction (1 = focus first episode, -1 = focus last episode) requested by
    // pressing past the edge of the episode row. Resolved once the new season's episodes load.
    var pendingSeasonEdgeFocus by remember(meta.id) { mutableStateOf<Pair<Int, Int>?>(null) }
    var seasonEdgePageScroll by remember(meta.id) { mutableStateOf<Pair<Int, Int>?>(null) }
    var seasonEdgeFromSeason by remember(meta.id) { mutableStateOf<Int?>(null) }
    var seasonEdgeKeyLockAt by remember(meta.id) { mutableStateOf<Long?>(null) }
    val seasonEdgeFocusHolder = remember { FocusRequester() }
    var seasonEdgeHolderFocused by remember { mutableStateOf(false) }
    var commentsEntryFocusToken by rememberSaveable { mutableIntStateOf(0) }
    var companyRestoreToken by rememberSaveable { mutableIntStateOf(0) }
    var restoreOnNextResume by rememberSaveable { mutableStateOf(false) }
    var consumeReturnEpisodeFocusOnClear by rememberSaveable(meta.id) { mutableStateOf(false) }
    var initialHeroFocusRequested by rememberSaveable(meta.id) { mutableStateOf(false) }
    var showHeroPlayOptionsDialog by rememberSaveable(meta.id) { mutableStateOf(false) }
    var showRatingDialog by rememberSaveable(meta.id) { mutableStateOf(false) }
    val titleRatingMedia = remember(meta) { meta.ratingReference() }
    val titleRatingState by rememberRatingState(titleRatingMedia)
    var showSynopsisOverlay by rememberSaveable(meta.id) { mutableStateOf(false) }
    var showRandomEpisodeOverlay by rememberSaveable(meta.id) { mutableStateOf(false) }
    var randomEpisodePlaybackPending by rememberSaveable(meta.id) { mutableStateOf(false) }
    var stoppingShuffle by remember(meta.id) { mutableStateOf(false) }
    val showRandomEpisodeButton = remember(randomEpisodeEnabled, isSeries, meta.videos, episodeShuffle.enabled) {
        randomEpisodeEnabled && isSeries && (episodeShuffle.enabled || meta.videos.any {
            (it.season ?: 0) > 0 && (it.episode ?: 0) > 0
        })
    }
    LaunchedEffect(showRandomEpisodeButton) {
        if (!showRandomEpisodeButton) showRandomEpisodeOverlay = false
    }
    var lastReturnFocusRestoreId by rememberSaveable(
        meta.id,
        detailReturnEpisodeFocusRequest?.season,
        detailReturnEpisodeFocusRequest?.episode
    ) {
        mutableStateOf<String?>(null)
    }
    var returnEpisodeFocusDismissed by remember(
        meta.id,
        detailReturnEpisodeFocusRequest?.season,
        detailReturnEpisodeFocusRequest?.episode
    ) {
        mutableStateOf(false)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val childClosedEpoch = LocalDetailChildClosedEpoch.current
    val suppressDetailRowRelocation = pendingRestoreType == RestoreTarget.EPISODE
    val suppressRestoreBringIntoView =
        pendingRestoreType == RestoreTarget.COMPANY_OR_NETWORK ||
            pendingRestoreType == RestoreTarget.CAST_MEMBER ||
            pendingRestoreType == RestoreTarget.MORE_LIKE_THIS ||
            pendingRestoreType == RestoreTarget.COLLECTION
    val defaultBringIntoViewSpec = LocalBringIntoViewSpec.current
    val restoreNoScrollBringIntoViewSpec = remember {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(
                offset: Float,
                size: Float,
                containerSize: Float
            ): Float = 0f
        }
    }
    val detailPageBringIntoViewSpec = remember(defaultBringIntoViewSpec) {
        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        object : BringIntoViewSpec {
            override val scrollAnimationSpec = defaultBringIntoViewSpec.scrollAnimationSpec

            override fun calculateScrollDistance(
                offset: Float,
                size: Float,
                containerSize: Float
            ): Float {
                if (detailFastScrollingState.value) return 0f
                return keepFittingItemInView(
                    defaultBringIntoViewSpec.calculateScrollDistance(offset, size, containerSize),
                    offset,
                    size,
                    containerSize
                )
            }
        }
    }
    var seasonTabsHeightPx by remember { mutableIntStateOf(0) }
    val episodeRowHeightPx = remember { mutableIntStateOf(0) }
    val seasonEyebrowHeightPx = remember { mutableIntStateOf(0) }
    val detailRowBringIntoViewResponder = remember(suppressDetailRowRelocation) {
        object : BringIntoViewResponder {
            override fun calculateRectForParent(localRect: Rect): Rect {
                if (suppressDetailRowRelocation) return Rect.Zero
                val episodesHeight = episodeRowHeightPx.intValue
                if (seasonTabsHeightPx <= 0 || episodesHeight <= 0) return localRect
                val span = fitRevealSpan(
                    start = -seasonEyebrowHeightPx.intValue.toFloat(),
                    end = (seasonTabsHeightPx + episodesHeight).toFloat(),
                    mustEnd = seasonTabsHeightPx.toFloat(),
                    viewport = listState.layoutInfo.viewportSize.height.toFloat()
                )
                return Rect(localRect.left, span.start, localRect.right, span.endInclusive)
            }

            override suspend fun bringChildIntoView(localRect: () -> Rect?) { }
        }
    }
    var lastDetailDpadKey by rememberSaveable(meta.id) { mutableIntStateOf(0) }
    val tapScroll = remember { DetailTapScroll() }
    val episodeSynopsisBlockPx = remember { mutableIntStateOf(0) }
    val episodeRowShownSeason = remember(meta.id) { mutableIntStateOf(Int.MIN_VALUE) }
    var offscreenHeroFocusJob by remember { mutableStateOf<Job?>(null) }

    fun focusHeroFromOffscreen(): Boolean {
        if (offscreenHeroFocusJob?.isActive == true) return true
        if (listState.layoutInfo.visibleItemsInfo.any { it.key == "hero" }) return false
        offscreenHeroFocusJob = coroutineScope.launch {
            if (listState.firstVisibleItemIndex == 1) {
                listState.scroll { scrollBy(-(listState.firstVisibleItemScrollOffset + 2f)) }
            } else {
                listState.animateScrollToItem(0)
            }
            // Wait for hero composition/layout and truncated synopsis state to settle
            // before delegating to normal upward focus traversal.
            withFrameNanos { }
            withFrameNanos { }
            if (lastDetailDpadKey != KeyEvent.KEYCODE_DPAD_UP) return@launch
            if (!focusManager.moveFocus(FocusDirection.Up)) {
                listState.animateScrollToItem(0)
                runCatching { heroPlayButtonFocusRequester.requestFocus() }
            }
        }
        return true
    }
    val episodeRowStayVerticalResponder = remember(lastDetailDpadKey, pendingRestoreType) {
        object : BringIntoViewResponder {
            override fun calculateRectForParent(localRect: Rect): Rect {
                val stayVertical = pendingRestoreType == RestoreTarget.EPISODE ||
                    lastDetailDpadKey == KeyEvent.KEYCODE_DPAD_LEFT ||
                    lastDetailDpadKey == KeyEvent.KEYCODE_DPAD_RIGHT
                val rowBottom = episodeRowHeightPx.intValue.toFloat()
                if (!stayVertical && seasonTabsHeightPx > 0 && rowBottom > 0f) {
                    val viewport = listState.layoutInfo.viewportSize.height.toFloat()
                    val span = fitRevealSpan(
                        start = -(seasonTabsHeightPx + seasonEyebrowHeightPx.intValue).toFloat(),
                        end = rowBottom,
                        mustEnd = episodeRowMustEnd(
                            cardTop = localRect.top,
                            cardBottom = localRect.bottom,
                            rowBottom = rowBottom,
                            blockShown = episodeSynopsisBlockPx.intValue > 0,
                            viewport = viewport
                        ),
                        viewport = viewport
                    )
                    return Rect(localRect.left, span.start, localRect.right, span.endInclusive)
                }
                return episodeRowBringIntoViewRect(
                    localRect = localRect,
                    stayVertical = stayVertical,
                    rowBottom = rowBottom,
                    blockShown = episodeSynopsisBlockPx.intValue > 0
                )
            }

            override suspend fun bringChildIntoView(localRect: () -> Rect?) { }
        }
    }

    fun capturePageScroll() {
        savedRestoreScrollIndex = listState.firstVisibleItemIndex
        savedRestoreScrollOffset = listState.firstVisibleItemScrollOffset
    }

    fun pinDetailPageScroll() {
        if (pinnedPageIndex >= 0) return
        pinnedPageIndex = listState.firstVisibleItemIndex
        pinnedPageOffset = listState.firstVisibleItemScrollOffset
    }

    suspend fun animateDetailScrollTo(index: Int, offset: Int) {
        if (index < 0) return
        val currentIndex = listState.firstVisibleItemIndex
        val currentOffset = listState.firstVisibleItemScrollOffset
        if (currentIndex == index) {
            val delta = (offset - currentOffset).toFloat()
            if (kotlin.math.abs(delta) > 1f) {
                listState.animateScrollBy(delta, NuvioMotion.slowTween())
            }
            return
        }
        listState.animateScrollToItem(index, offset)
    }

    fun remainingDetailScrollPx(): Int {
        val info = listState.layoutInfo
        val lastVisible = info.visibleItemsInfo.lastOrNull() ?: return 0
        val tail = (lastVisible.offset + lastVisible.size - info.viewportEndOffset).coerceAtLeast(0)
        return if (lastVisible.index < info.totalItemsCount - 1) Int.MAX_VALUE else tail
    }

    fun allowCompanyPageScroll(): Boolean {
        val key = tapScroll.lastKey
        val vertical = key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN
        if (!vertical) return false
        if (key == KeyEvent.KEYCODE_DPAD_DOWN && tapScroll.rapidDown) return true
        return key == KeyEvent.KEYCODE_DPAD_UP && remainingDetailScrollPx() !in 1..200
    }

    fun onCompanyRowFocused(revealOverflowPx: Float) {
        if (!detailFastScrolling && tapScroll.rapidDown && tapScroll.lastKey == KeyEvent.KEYCODE_DPAD_DOWN) return
        pinDetailPageScroll()
        if (pendingRestoreType == RestoreTarget.COMPANY_OR_NETWORK) return
        if (tapScroll.lastKey == KeyEvent.KEYCODE_DPAD_UP) return
        val remaining = remainingDetailScrollPx()
        val distance = when {
            revealOverflowPx > 1f -> {
                if (remaining == Int.MAX_VALUE) revealOverflowPx else minOf(revealOverflowPx, remaining.toFloat())
            }
            remaining in 1..200 -> remaining.toFloat()
            (detailFastScrolling || tapScroll.lastKey == KeyEvent.KEYCODE_DPAD_DOWN) &&
                remaining != Int.MAX_VALUE && remaining > 0 -> remaining.toFloat()
            else -> 0f
        }
        if (distance <= 1f) return
        coroutineScope.launch {
            listState.animateScrollBy(distance, NuvioMotion.slowTween())
        }
    }

    fun restorePinnedDetailPageIfNudge() {
        val index = pinnedPageIndex
        val offset = pinnedPageOffset
        if (index < 0) return
        pinnedPageIndex = -1
        val currentIndex = listState.firstVisibleItemIndex
        val currentOffset = listState.firstVisibleItemScrollOffset
        val offsetDelta = kotlin.math.abs(currentOffset - offset)
        if (currentIndex != index || offsetDelta !in 1..200) return
        coroutineScope.launch {
            animateDetailScrollTo(index, offset)
        }
    }

    fun clearPendingRestore() {
        savedRestoreScrollIndex = -1
        savedRestoreScrollOffset = 0
        val shouldConsumeReturnFocus = consumeReturnEpisodeFocusOnClear
        pendingRestoreType = null
        pendingRestoreEpisodeId = null
        pendingRestoreCastPersonId = null
        pendingRestoreMoreLikeItemId = null
        pendingRestoreCollectionItemId = null
        pendingRestoreCompanyId = null
        restoreFocusToken = 0
        companyRestoreToken = 0
        restoreOnNextResume = false
        consumeReturnEpisodeFocusOnClear = false
        if (shouldConsumeReturnFocus) {
            onDetailReturnEpisodeFocusConsumed()
        }
    }

    fun dismissReturnEpisodeFocus() {
        val hasRequest = detailReturnEpisodeFocusRequest?.season != null &&
            detailReturnEpisodeFocusRequest.episode != null
        if (hasRequest || consumeReturnEpisodeFocusOnClear) {
            returnEpisodeFocusDismissed = true
            consumeReturnEpisodeFocusOnClear = false
            onDetailReturnEpisodeFocusConsumed()
        }
    }

    fun markHeroRestore() {
        restoreOnNextResume = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        pendingRestoreType = RestoreTarget.HERO
        pendingRestoreEpisodeId = null
        pendingRestoreCastPersonId = null
        pendingRestoreMoreLikeItemId = null
        pendingRestoreCollectionItemId = null
        pendingRestoreCompanyId = null
    }

    fun markEpisodeRestore(episodeId: String, restoreOnResume: Boolean = true) {
        restoreOnNextResume = restoreOnResume &&
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        restoreFocusToken = 0
        pendingRestoreType = RestoreTarget.EPISODE
        pendingRestoreEpisodeId = episodeId
        pendingRestoreCastPersonId = null
        pendingRestoreMoreLikeItemId = null
        pendingRestoreCollectionItemId = null
        pendingRestoreCompanyId = null
    }

    fun markCastMemberRestore(personId: Int) {
        capturePageScroll()
        restoreOnNextResume = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        restoreFocusToken = 0
        pendingRestoreType = RestoreTarget.CAST_MEMBER
        pendingRestoreEpisodeId = null
        pendingRestoreCastPersonId = personId
        pendingRestoreMoreLikeItemId = null
        pendingRestoreCollectionItemId = null
        pendingRestoreCompanyId = null
    }

    fun markMoreLikeThisRestore(itemId: String) {
        capturePageScroll()
        restoreOnNextResume = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        restoreFocusToken = 0
        pendingRestoreType = RestoreTarget.MORE_LIKE_THIS
        pendingRestoreEpisodeId = null
        pendingRestoreCastPersonId = null
        pendingRestoreMoreLikeItemId = itemId
        pendingRestoreCollectionItemId = null
        pendingRestoreCompanyId = null
    }

    fun markCollectionRestore(itemId: String) {
        capturePageScroll()
        restoreOnNextResume = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        restoreFocusToken = 0
        pendingRestoreType = RestoreTarget.COLLECTION
        pendingRestoreEpisodeId = null
        pendingRestoreCastPersonId = null
        pendingRestoreMoreLikeItemId = null
        pendingRestoreCollectionItemId = itemId
        pendingRestoreCompanyId = null
    }

    fun markCompanyRestore(companyId: Int) {
        capturePageScroll()
        restoreOnNextResume = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        pendingRestoreType = RestoreTarget.COMPANY_OR_NETWORK
        pendingRestoreEpisodeId = null
        pendingRestoreCastPersonId = null
        pendingRestoreMoreLikeItemId = null
        pendingRestoreCollectionItemId = null
        pendingRestoreCompanyId = companyId
    }

    LaunchedEffect(heroRestoreToken) {
        if (heroRestoreToken > 0) {
            markHeroRestore()
            restoreFocusToken += 1
        }
    }

    val childOverlayVisible = LocalDetailChildOverlayVisible.current
    fun launchPendingFocusRestore() {
        if (childOverlayVisible) return
        if (!restoreOnNextResume || pendingRestoreType == null) return
        restoreOnNextResume = false
        val index = savedRestoreScrollIndex
        val offset = savedRestoreScrollOffset
        val bumpCompany = pendingRestoreType == RestoreTarget.COMPANY_OR_NETWORK
        coroutineScope.launch {
            if (index >= 0) {
                animateDetailScrollTo(index, offset)
            }
            if (bumpCompany) {
                companyRestoreToken += 1
            }
            restoreFocusToken += 1
        }
    }

    LaunchedEffect(childClosedEpoch, childOverlayVisible) {
        if (childClosedEpoch > 0 && !childOverlayVisible) {
            launchPendingFocusRestore()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                randomEpisodePlaybackPending = false
                launchPendingFocusRestore()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var lastCastRowMetaId by remember { mutableStateOf(meta.id) }
    LaunchedEffect(meta.id) {
        if (lastCastRowMetaId == meta.id) return@LaunchedEffect
        lastCastRowMetaId = meta.id
        if (castRowListState.firstVisibleItemIndex != 0 ||
            castRowListState.firstVisibleItemScrollOffset != 0
        ) {
            castRowListState.scrollToItem(0)
        }
        if (moreLikeThisListState.firstVisibleItemIndex != 0 ||
            moreLikeThisListState.firstVisibleItemScrollOffset != 0
        ) {
            moreLikeThisListState.scrollToItem(0)
        }
        if (collectionListState.firstVisibleItemIndex != 0 ||
            collectionListState.firstVisibleItemScrollOffset != 0
        ) {
            collectionListState.scrollToItem(0)
        }
        if (commentsListState.firstVisibleItemIndex != 0 ||
            commentsListState.firstVisibleItemScrollOffset != 0
        ) {
            commentsListState.scrollToItem(0)
        }
    }

    LaunchedEffect(pendingSeasonEdgeFocus, selectedSeason, episodesForSeason) {
        val (targetSeason, direction) = pendingSeasonEdgeFocus ?: return@LaunchedEffect
        if (isSeasonEdgeSwitchStale(targetSeason, seasonEdgeFromSeason, selectedSeason, episodesForSeason)) {
            pendingSeasonEdgeFocus = null
            seasonEdgePageScroll = null
            return@LaunchedEffect
        }
        if (selectedSeason != targetSeason) return@LaunchedEffect
        val distinctEpisodes = episodesForSeason.distinctBy { it.id }
        val target = if (direction > 0) distinctEpisodes.firstOrNull() else distinctEpisodes.lastOrNull()
        pendingSeasonEdgeFocus = null
        target ?: return@LaunchedEffect
        markEpisodeRestore(target.id, restoreOnResume = false)
        restoreFocusToken += 1
        // Swapping the episode row drops focus for a moment, which lets the page scroll away from
        // the season tabs. Put the page back where it was once the new episode holds focus.
        // Launched outside this effect: clearing pendingSeasonEdgeFocus above restarts the effect.
        val (pageIndex, pageOffset) = seasonEdgePageScroll ?: return@LaunchedEffect
        seasonEdgePageScroll = null
        coroutineScope.launch {
            snapshotFlow { pendingRestoreType == RestoreTarget.EPISODE }.first { !it }
            listState.scrollToItem(pageIndex, pageOffset)
        }
    }

    LaunchedEffect(seasonEdgeKeyLockAt) {
        if (seasonEdgeKeyLockAt == null) return@LaunchedEffect
        withTimeoutOrNull(SEASON_EDGE_KEY_LOCK_MAX_MS) {
            snapshotFlow {
                pendingSeasonEdgeFocus == null && pendingRestoreType != RestoreTarget.EPISODE
            }.first { it }
        }
        if (seasonEdgeHolderFocused) {
            runCatching { selectedSeasonFocusRequester.requestFocus() }
                .onFailure { runCatching { heroPlayButtonFocusRequester.requestFocus() } }
        }
        seasonEdgeKeyLockAt = null
    }

    LaunchedEffect(
        pendingRestoreType,
        pendingRestoreEpisodeId,
        selectedSeason,
        seasons
    ) {
        if (pendingRestoreType != RestoreTarget.EPISODE) return@LaunchedEffect
        val episodeId = pendingRestoreEpisodeId ?: return@LaunchedEffect
        val targetSeason = meta.videos
            .firstOrNull { it.id == episodeId }
            ?.season
            ?.takeIf { it in seasons }
            ?: return@LaunchedEffect
        if (targetSeason != selectedSeason) {
            onSeasonSelected(targetSeason)
        }
    }

    LaunchedEffect(
        meta.id,
        detailReturnEpisodeFocusRequest?.season,
        detailReturnEpisodeFocusRequest?.episode,
        detailReturnEpisodeFocusRequest?.allowSeasonAdvance,
        returnEpisodeFocusDismissed,
        selectedSeason,
        nextToWatch?.nextSeason,
        nextToWatch?.nextVideoId,
        episodesForSeason.size,
        episodesForSeason.firstOrNull()?.id,
        meta.videos.size
    ) {
        if (!isSeries || returnEpisodeFocusDismissed) {
            return@LaunchedEffect
        }
        val request = detailReturnEpisodeFocusRequest
        if (request?.season == null || request.episode == null) {
            return@LaunchedEffect
        }
        val targetEpisode = resolveDetailReturnEpisodeFocusTarget(
            meta = meta,
            request = request
        )
        if (targetEpisode == null) {
            initialHeroFocusRequested = true
            return@LaunchedEffect
        }
        if (episodesForSeason.isEmpty()) {
            initialHeroFocusRequested = true
            return@LaunchedEffect
        }

        suspend fun applyReturnFocusStep(step: ReturnFocusStep) {
            when (step) {
                ReturnFocusStep.WaitForSeasonAdvance -> {
                    delay(RETURN_FOCUS_SEASON_ADVANCE_WAIT_MS)
                    // If nextToWatch advanced, this effect is cancelled and restarted.
                    // Otherwise fall through with the same snapshot as a fallback restore.
                    applyReturnFocusStep(
                        resolveReturnFocusStep(
                            playedSeason = targetEpisode.season,
                            playedEpisode = targetEpisode.episode,
                            selectedSeason = selectedSeason,
                            nextSeason = nextToWatch?.nextSeason,
                            availableSeasons = seasons,
                            allVideos = meta.videos,
                            requestedEpisodeId = targetEpisode.id,
                            episodesForSeason = episodesForSeason,
                            nextVideoId = nextToWatch?.nextVideoId,
                            alreadyRestoredId = lastReturnFocusRestoreId,
                            hasWaitedForSeasonAdvance = true,
                            allowWaitForSeasonAdvance = request.allowSeasonAdvance
                        )
                    )
                }
                is ReturnFocusStep.SelectSeason -> {
                    onSeasonSelected(step.season)
                }
                is ReturnFocusStep.RestoreEpisode -> {
                    lastReturnFocusRestoreId = step.episodeId
                    // Prevent the default hero autofocus from stealing focus after the episode restore completes.
                    initialHeroFocusRequested = true
                    consumeReturnEpisodeFocusOnClear = step.consumeRequest
                    markEpisodeRestore(step.episodeId, restoreOnResume = false)
                    restoreFocusToken += 1
                    if (seasons.isNotEmpty()) {
                        // Ensure the episodes row is composed before requesting focus on a card.
                        listState.scrollToItem(1)
                    }
                }
                ReturnFocusStep.Idle -> Unit
            }
        }

        applyReturnFocusStep(
            resolveReturnFocusStep(
                playedSeason = targetEpisode.season,
                playedEpisode = targetEpisode.episode,
                selectedSeason = selectedSeason,
                nextSeason = nextToWatch?.nextSeason,
                availableSeasons = seasons,
                allVideos = meta.videos,
                requestedEpisodeId = targetEpisode.id,
                episodesForSeason = episodesForSeason,
                nextVideoId = nextToWatch?.nextVideoId,
                alreadyRestoredId = lastReturnFocusRestoreId,
                hasWaitedForSeasonAdvance = false,
                allowWaitForSeasonAdvance = request.allowSeasonAdvance
            )
        )
    }

    // Track if scrolled past hero (first item)
    val isScrolledPastHero by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 ||
            (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset > 200)
        }
    }

    val belowHeroAlpha = animateFloatAsState(
        targetValue = if (isTrailerPlaying) 0f else 1f,
        animationSpec = tween(NuvioMotion.tokens.durations.overlay),
        label = "belowHeroFade"
    )

    LaunchedEffect(isScrolledPastHero) { onScrollPastHero(isScrolledPastHero) }
    if (IRIS_DETAIL_ENABLED) {
        val navAllowed = !isTrailerPlaying && !isScrolledPastHero
        DisposableEffect(navAllowed) {
            com.nuvio.tv.ui.iris.IrisDetailChrome.navAllowed = navAllowed
            onDispose { com.nuvio.tv.ui.iris.IrisDetailChrome.navAllowed = true }
        }
    }
    val people = if (secondaryReady) peopleState.value else DetailPeopleState(emptyList(), emptyList(), emptyList(), emptyList())
    val parentalGuide = if (secondaryReady) parentalGuideState.value else emptyList()
    val parentalGuidePending = secondaryReady && parentalGuidePendingState.value

    // Prepare cast only after the hero or explicit Down demand.
    val castMembersToShow = remember(people.castMembers, people.cast) {
        if (people.castMembers.isNotEmpty()) {
            people.castMembers
        } else {
            people.cast.map { name -> MetaCastMember(name = name) }
        }
    }
    val castPhotoContext = androidx.compose.ui.platform.LocalContext.current
    val castPhotoPx = with(androidx.compose.ui.platform.LocalDensity.current) { CastCardSize.roundToPx() }
    LaunchedEffect(castMembersToShow, castPhotoPx) {
        preloadCastPhotos(castPhotoContext, castMembersToShow, castPhotoPx)
    }

    fun isLeadCreditRole(role: String?): Boolean {
        val r = role?.trim().orEmpty()
        return r.equals("Creator", ignoreCase = true) ||
            r.equals("Director", ignoreCase = true) ||
            r.equals("Writer", ignoreCase = true)
    }

    val directorWriterMembers = remember(castMembersToShow) {
        val creators = castMembersToShow.filter { it.character.equals("Creator", ignoreCase = true) }
        val directors = castMembersToShow.filter { it.character.equals("Director", ignoreCase = true) }
        val writers = castMembersToShow.filter { it.character.equals("Writer", ignoreCase = true) }
        when {
            creators.isNotEmpty() -> creators
            directors.isNotEmpty() -> directors
            else -> writers
        }
    }

    val normalCastMembers = remember(castMembersToShow, directorWriterMembers) {
        val leadingKeys = directorWriterMembers.map {
            listOf(
                it.tmdbId?.toString().orEmpty(),
                it.name.trim().lowercase(),
                it.character.orEmpty().trim().lowercase()
            ).joinToString("|")
        }.toSet()
        castMembersToShow.filterNot {
            isLeadCreditRole(it.character) && listOf(
                it.tmdbId?.toString().orEmpty(),
                it.name.trim().lowercase(),
                it.character.orEmpty().trim().lowercase()
            ).joinToString("|") in leadingKeys
        }
    }
    val irisLeadNames = remember(directorWriterMembers) {
        directorWriterMembers.map { it.name.trim() }.filter { it.isNotBlank() }.distinct().take(2)
    }
    val irisCastNames = remember(normalCastMembers, irisLeadNames) {
        normalCastMembers.filterNot { isLeadCreditRole(it.character) }
            .map { it.name.trim() }.filter { it.isNotBlank() && it !in irisLeadNames }.distinct().take(3)
    }
    val isTvShow = remember(meta.type, meta.apiType) {
        meta.type == ContentType.SERIES ||
            meta.type == ContentType.TV ||
            isSeriesLikeType(meta.apiType, includeAnime = false)
    }
    val hasCastSection = directorWriterMembers.isNotEmpty() || normalCastMembers.isNotEmpty()
    val hasMoreLikeThisSection = moreLikeThis.isNotEmpty()
    // Iris, fiche film : « Dans le meme esprit » appartient au premier ecran, que nous dessinons.
    // Ce n'est donc plus un onglet d'Arc ; ses onglets (distribution, bande-annonce, saga)
    // commencent sous l'ecran. Les series gardent la page d'Arc pour l'instant.
    val irisOwnSimilarRow = IRIS_DETAIL_ENABLED && !isSeries
    val irisFirstRowFocus = moreLikeSectionFocusRequester.takeIf { irisOwnSimilarRow && hasMoreLikeThisSection }
    val hasTrailerSection = remember(meta.trailers) { meta.trailers.any { it.playbackKey != null } }
    val showEpisodeImdbRatings = detailImdbRatingsVisibility.showEpisodeRatings
    val visibleEpisodeImdbRatings = remember(
        secondaryReady,
        episodeImdbRatings,
        detailImdbRatingsVisibility,
        episodeProgressMap,
        watchedEpisodes
    ) {
        if (!secondaryReady) emptyMap() else episodeImdbRatings.filterKeys { episodeKey ->
            val isWatched = episodeProgressMap[episodeKey]?.isCompleted() == true ||
                watchedEpisodes.contains(episodeKey)
            detailImdbRatingsVisibility.showEpisodeRating(isWatched)
        }
    }
    val hasRatingsSection = isTvShow && showEpisodeImdbRatings && !IRIS_DETAIL_ENABLED // Iris : notes deja sur les cartes d'episode
    val strTabCast = stringResource(R.string.detail_tab_cast)
    val strTabRatings = stringResource(R.string.detail_tab_ratings)
    val strTabMoreLikeThis = stringResource(
        if (IRIS_DETAIL_ENABLED) R.string.iris_detail_more_like else R.string.detail_tab_more_like_this
    )
    val strTabTrailer = stringResource(R.string.detail_tab_trailer)
    val strTabCollection = stringResource(R.string.tmdb_collections_title)
    val irisSagaTabLabel = collectionName?.takeIf { it.isNotBlank() }?.let {
        stringResource(R.string.iris_detail_tab_saga, com.nuvio.tv.ui.iris.universes.irisSagaName(it))
    }
    val moreLikeThisSourceLabel = when (moreLikeThisSource) {
        MoreLikeThisSource.TMDB -> stringResource(R.string.detail_more_like_this_powered_by_tmdb)
        MoreLikeThisSource.TRAKT -> stringResource(R.string.detail_more_like_this_powered_by_trakt)
        MoreLikeThisSource.SIMKL -> stringResource(R.string.detail_more_like_this_powered_by_simkl)
        MoreLikeThisSource.WETRAKR -> stringResource(R.string.detail_more_like_this_powered_by_wetrakr)
        null -> null
    }
    val peopleTabItems = remember(
        irisOwnSimilarRow,
        hasCastSection,
        hasMoreLikeThisSection,
        hasTrailerSection,
        hasRatingsSection,
        collection,
        castTabFocusRequester,
        ratingsTabFocusRequester,
        moreLikeTabFocusRequester,
        trailerTabFocusRequester,
        collectionTabFocusRequester,
        collectionName
    ) {
        buildList {
            if (hasCastSection) {
                add(
                    PeopleTabItem(
                        tab = PeopleSectionTab.CAST,
                        label = strTabCast,
                        focusRequester = castTabFocusRequester
                    )
                )
            }
            if (hasRatingsSection) {
                add(
                    PeopleTabItem(
                        tab = PeopleSectionTab.RATINGS,
                        label = strTabRatings,
                        focusRequester = ratingsTabFocusRequester
                    )
                )
            }
            if (hasMoreLikeThisSection && !irisOwnSimilarRow) {
                add(
                    PeopleTabItem(
                        tab = PeopleSectionTab.MORE_LIKE_THIS,
                        label = strTabMoreLikeThis,
                        focusRequester = moreLikeTabFocusRequester
                    )
                )
            }
            // Iris (maquette validee le 17/12) : la saga avant la bande-annonce, « Saga Dune ».
            if (IRIS_DETAIL_ENABLED && collection.isNotEmpty()) {
                add(
                    PeopleTabItem(
                        tab = PeopleSectionTab.COLLECTION,
                        label = irisSagaTabLabel ?: strTabCollection,
                        focusRequester = collectionTabFocusRequester
                    )
                )
            }
            if (hasTrailerSection) {
                add(
                    PeopleTabItem(
                        tab = PeopleSectionTab.TRAILER,
                        label = strTabTrailer,
                        focusRequester = trailerTabFocusRequester
                    )
                )
            }
            if (!IRIS_DETAIL_ENABLED && collection.isNotEmpty()) {
                add(
                    PeopleTabItem(
                        tab = PeopleSectionTab.COLLECTION,
                        label = collectionName ?: strTabCollection,
                        focusRequester = collectionTabFocusRequester
                    )
                )
            }
        }
    }
    val availablePeopleTabs = remember(peopleTabItems) { peopleTabItems.map { it.tab } }
    // Iris (maquette 02) : sous le haut de la fiche, « Dans le meme esprit » vient d'abord.
    val irisFirstPeopleTab = if (IRIS_DETAIL_ENABLED && PeopleSectionTab.MORE_LIKE_THIS in availablePeopleTabs) {
        PeopleSectionTab.MORE_LIKE_THIS
    } else PeopleSectionTab.CAST
    val shouldSplitCollection = peopleTabItems.size > 3 && peopleTabItems.any { it.tab == PeopleSectionTab.COLLECTION }
    val visiblePeopleTabItems = (if (shouldSplitCollection) peopleTabItems.filterNot { it.tab == PeopleSectionTab.COLLECTION } else peopleTabItems)
        .let { items -> if (irisFirstPeopleTab == PeopleSectionTab.MORE_LIKE_THIS) items.sortedBy { if (it.tab == irisFirstPeopleTab) 0 else 1 } else items }
    val hasVisiblePeopleSection = visiblePeopleTabItems.isNotEmpty()
    val hasVisiblePeopleTabs = visiblePeopleTabItems.size > 1
    val showParentalGuide = parentalGuide.isNotEmpty() || parentalGuidePending
    val commentsItemIndex = remember(
        isSeries,
        seasons,
        hasVisiblePeopleSection,
        hasVisiblePeopleTabs,
        showParentalGuide
    ) {
        var index = 1
        if (isSeries && seasons.isNotEmpty()) {
            index += 2
        }
        if (showParentalGuide) index += 1
        if (hasVisiblePeopleSection) {
            if (hasVisiblePeopleTabs) index += 1
            index += 1
        }
        index
    }
    val initialPeopleTab = when {
        availablePeopleTabs.contains(irisFirstPeopleTab) -> irisFirstPeopleTab
        availablePeopleTabs.contains(PeopleSectionTab.CAST) -> PeopleSectionTab.CAST
        availablePeopleTabs.isNotEmpty() -> availablePeopleTabs.first()
        else -> PeopleSectionTab.RATINGS
    }
    var activePeopleTab by rememberSaveable(meta.id) { mutableStateOf(initialPeopleTab) }
    var peopleTabInteracted by rememberSaveable(meta.id) { mutableStateOf(false) }
    var seasonOptionsDialogSeason by remember { mutableStateOf<Int?>(null) }
    val seasonPosterStyle = remember(seasonPostersEnabled, meta, seasons) {
        if (!seasonPostersEnabled) {
            null
        } else {
            resolveSeasonPosters(meta, seasons)?.let { posters ->
                SeasonPosterTabsStyle(
                    posters = seasons.associateWith { season -> posters[season] ?: meta.poster }
                )
            }
        }
    }
    // Tracks whether the initial auto-scroll to the "next to play" episode has fired.
    // Once it fires, no more auto-scrolls happen for the lifetime of this detail screen.
    var initialEpisodeScrollDone by remember(meta.id) { mutableStateOf(false) }
    val episodeFocusRequestersBySeason = remember(meta.id) { mutableMapOf<Int, MutableMap<String, FocusRequester>>() }
    val seasonEpisodeFocusRequesters = remember(secondaryReady, selectedSeason, episodesForSeason) {
        if (!secondaryReady) return@remember mutableMapOf<String, FocusRequester>()
        val byEpisodeId = episodeFocusRequestersBySeason.getOrPut(selectedSeason) { mutableMapOf() }
        episodesForSeason.forEach { episode ->
            if (!byEpisodeId.containsKey(episode.id)) {
                byEpisodeId[episode.id] = FocusRequester()
            }
        }
        byEpisodeId.keys.retainAll(episodesForSeason.map { it.id }.toSet())
        byEpisodeId
    }
    val seasonDownFocusRequester = remember(selectedSeason, episodesForSeason, seasonEpisodeFocusRequesters, lastFocusedEpisodeIdBySeason[selectedSeason], nextToWatch, defaultSeriesVideo, pendingRestoreType, pendingRestoreEpisodeId) {
        val nextEpisodeId = if (pendingRestoreType == RestoreTarget.EPISODE) {
            null
        } else {
            nextToWatch?.nextVideoId
                ?: nextToWatch?.let { ntw -> episodesForSeason.firstOrNull { it.season == ntw.nextSeason && it.episode == ntw.nextEpisode }?.id }
                ?: defaultSeriesVideo?.id?.takeIf { defaultId -> episodesForSeason.any { it.id == defaultId } }
        }
        val preferredEpisodeId = lastFocusedEpisodeIdBySeason[selectedSeason]
            ?: nextEpisodeId?.takeIf { episodesForSeason.any { ep -> ep.id == it } }
        (preferredEpisodeId?.let { seasonEpisodeFocusRequesters[it] })
            ?: episodesForSeason.firstOrNull()?.id?.let { seasonEpisodeFocusRequesters[it] }
    }

    val activePeopleTabFocusRequester = visiblePeopleTabItems
        .firstOrNull { it.tab == activePeopleTab }
        ?.focusRequester
        ?: if (activePeopleTab == PeopleSectionTab.RATINGS && !hasVisiblePeopleTabs) {
            ratingsContentFocusRequester
        } else {
            castTabFocusRequester
        }
    val episodesDownFocusRequester = when {
        hasVisiblePeopleTabs -> activePeopleTabFocusRequester
        activePeopleTab == PeopleSectionTab.RATINGS -> ratingsContentFocusRequester
        else -> null
    }
    val commentsUpFocusRequester = when {
        shouldSplitCollection && collection.isNotEmpty() -> collectionSectionFocusRequester
        hasVisiblePeopleSection -> when (activePeopleTab) {
            PeopleSectionTab.CAST -> castSectionFocusRequester
            PeopleSectionTab.MORE_LIKE_THIS -> moreLikeSectionFocusRequester
            PeopleSectionTab.TRAILER -> trailerSectionFocusRequester
            PeopleSectionTab.COLLECTION -> collectionSectionFocusRequester
            PeopleSectionTab.RATINGS -> ratingsGridFocusRequester
        }
        isSeries -> seasonDownFocusRequester ?: heroPlayFocusRequester
        else -> heroPlayFocusRequester
    }
    val canToggleEpisodeComments = isSeries && episodesForSeason.isNotEmpty()
    val commentsSelectedModeFocusRequester =
        if (commentsMode == CommentsMode.EPISODE) commentsEpisodeModeFocusRequester else commentsTitleModeFocusRequester

    val visiblePeopleTabsList = visiblePeopleTabItems.map { it.tab }
    LaunchedEffect(visiblePeopleTabsList, pendingRestoreType, shouldSplitCollection) {
        if (!peopleTabInteracted && pendingRestoreType == null &&
            listState.firstVisibleItemIndex == 0 && irisFirstPeopleTab in visiblePeopleTabsList) {
            activePeopleTab = irisFirstPeopleTab
            return@LaunchedEffect
        }
        if (visiblePeopleTabsList.isEmpty() || activePeopleTab in visiblePeopleTabsList) return@LaunchedEffect
        if (pendingRestoreType == RestoreTarget.MORE_LIKE_THIS) return@LaunchedEffect
        if (pendingRestoreType == RestoreTarget.COLLECTION && !shouldSplitCollection) {
            return@LaunchedEffect
        }
        activePeopleTab = visiblePeopleTabsList.first()
    }

    LaunchedEffect(pendingRestoreType, shouldSplitCollection) {
        when (pendingRestoreType) {
            RestoreTarget.MORE_LIKE_THIS -> {
                if (!irisOwnSimilarRow) activePeopleTab = PeopleSectionTab.MORE_LIKE_THIS
            }
            RestoreTarget.COLLECTION -> {
                if (!shouldSplitCollection) {
                    activePeopleTab = PeopleSectionTab.COLLECTION
                }
            }
            RestoreTarget.CAST_MEMBER -> if (PeopleSectionTab.CAST in visiblePeopleTabsList) {
                activePeopleTab = PeopleSectionTab.CAST
            }
            else -> Unit
        }
    }

    // Backdrop alpha for crossfade
    val backgroundColor = NuvioTheme.colors.Background

    // Pre-compute gradient brushes once

    // Stable hero play callback
    val heroPlayClick = remember(heroVideo, meta.id, onEpisodeClick, onPlayClick, isPlayEnabled) {
        {
            if (isPlayEnabled) markHeroRestore()
            if (heroVideo != null) {
                onEpisodeClick(heroVideo)
            } else {
                onPlayClick(meta.id)
            }
        }
    }
    val heroPlayManualClick = remember(heroVideo, meta.id, onEpisodeManualPlayClick, onPlayManuallyClick, isPlayEnabled) {
        {
            if (isPlayEnabled) markHeroRestore()
            if (heroVideo != null) {
                onEpisodeManualPlayClick(heroVideo)
            } else {
                onPlayManuallyClick(meta.id)
            }
        }
    }
    val heroPlayStartFromBeginningClick = remember(heroVideo, meta.id, onEpisodeStartFromBeginningClick, onPlayStartFromBeginningClick, isPlayEnabled) {
        {
            if (isPlayEnabled) markHeroRestore()
            if (heroVideo != null) {
                onEpisodeStartFromBeginningClick(heroVideo)
            } else {
                onPlayStartFromBeginningClick(meta.id)
            }
        }
    }
    val episodeClick = remember(onEpisodeClick, canPlayEpisode) {
        { video: Video ->
            if (canPlayEpisode(video)) markEpisodeRestore(video.id)
            onEpisodeClick(video)
        }
    }
    val episodeManualClick = remember(onEpisodeManualPlayClick, canPlayEpisode) {
        { video: Video ->
            if (canPlayEpisode(video)) markEpisodeRestore(video.id)
            onEpisodeManualPlayClick(video)
        }
    }
    val episodeCommentsClick = remember(
        onCommentsEpisodeSelected,
        shouldShowCommentsSection
    ) {
        { video: Video ->
            if (shouldShowCommentsSection) {
                onCommentsEpisodeSelected(video)
                commentsEntryFocusToken += 1
            }
            Unit
        }
    }

    LaunchedEffect(commentsEntryFocusToken, shouldShowCommentsSection, commentsItemIndex) {
        if (commentsEntryFocusToken <= 0 || !shouldShowCommentsSection) return@LaunchedEffect
        listState.animateScrollToItem(commentsItemIndex)
    }

    LaunchedEffect(
        pendingRestoreType,
        pendingRestoreEpisodeId,
        initialHeroFocusRequested,
        isTrailerPlaying,
        detailReturnEpisodeFocusRequest?.season,
        detailReturnEpisodeFocusRequest?.episode
    ) {
        if (
            !initialHeroFocusRequested &&
            pendingRestoreType == null &&
            pendingRestoreEpisodeId == null &&
            detailReturnEpisodeFocusRequest?.season == null &&
            detailReturnEpisodeFocusRequest?.episode == null &&
            !isTrailerPlaying
        ) {
            repeat(3) {
                if (initialHeroFocusRequested) return@repeat
                heroPlayButtonFocusRequester.requestFocusAfterFrames()
                delay(80)
            }
        }
    }

    val heroDownTarget = when {
        IRIS_DETAIL_ENABLED && isSeries && seasonDownFocusRequester != null -> seasonDownFocusRequester
        isSeries && seasons.isNotEmpty() && !(seasons.size == 1 && meta.apiType.equals("other", true)) -> selectedSeasonFocusRequester
        isSeries && seasonDownFocusRequester != null -> seasonDownFocusRequester
        hasVisiblePeopleTabs -> activePeopleTabFocusRequester
        hasVisiblePeopleSection -> when (activePeopleTab) {
            PeopleSectionTab.CAST -> castSectionFocusRequester
            PeopleSectionTab.MORE_LIKE_THIS -> moreLikeSectionFocusRequester
            PeopleSectionTab.TRAILER -> trailerSectionFocusRequester
            PeopleSectionTab.COLLECTION -> collectionSectionFocusRequester
            PeopleSectionTab.RATINGS -> ratingsContentFocusRequester
        }
        shouldShowCommentsSection && canToggleEpisodeComments -> commentsSelectedModeFocusRequester
        else -> null
    }
    val heroDownHasMoreBelow = shouldShowCommentsSection || people.companies.isNotEmpty() || people.networks.isNotEmpty()
    val heroDownHasDestination = heroDownTarget != null || heroDownHasMoreBelow
    val currentHeroDownTarget by rememberUpdatedState(heroDownTarget)
    LaunchedEffect(pendingDown, secondaryReady, heroDownHasDestination) {
        val waitStart = SystemClock.uptimeMillis()
        fun decide() = heroDownMove(
            pending = pendingDown,
            secondaryReady = secondaryReady,
            hasDestination = heroDownHasDestination,
            fastScrolling = detailFastScrolling,
            moving = tapScroll.heroDownMoving,
            waitedMs = SystemClock.uptimeMillis() - waitStart
        )
        var move = decide()
        if (move == HeroDownMove.WAIT && secondaryReady && !heroDownHasDestination) {
            delay(HERO_DOWN_DESTINATION_WAIT_MS)
            move = decide()
        }
        when (move) {
            HeroDownMove.NONE, HeroDownMove.WAIT -> Unit
            HeroDownMove.DROP -> pendingDown = false
            HeroDownMove.MOVE -> {
                pendingDown = false
                tapScroll.heroDownMoving = true
                // Focus alone moves the page, so the bring-into-view spec is the only scroll.
                coroutineScope.launch {
                    try {
                        withFrameNanos { }
                        val target = currentHeroDownTarget
                        val rowBelowShown = listState.layoutInfo.visibleItemsInfo.any { it.index >= 1 }
                        if (target == null) {
                            detailFocusManager.moveFocus(FocusDirection.Down)
                        } else if (!rowBelowShown || !runCatching { target.requestFocus() }.getOrDefault(false)) {
                            if (!detailFocusManager.moveFocus(FocusDirection.Down)) {
                                target.requestFocusAfterFrames()
                            }
                        }
                    } finally {
                        tapScroll.heroDownMoving = false
                    }
                }
            }
        }
    }

    // Pre-compute screen dimensions to avoid BoxWithConstraints subcomposition overhead
    val localContext = LocalContext.current
    val localDensity = LocalDensity.current
    val isRtl = isRtlLayout()
    val backdropWidthPx = remember(localContext) { localContext.resources.displayMetrics.widthPixels.coerceAtLeast(1) }
    val backdropHeightPx = remember(localContext) { localContext.resources.displayMetrics.heightPixels.coerceAtLeast(1) }
    val leftGradientBitmap = remember(backgroundColor, backdropWidthPx, backdropHeightPx, isRtl) {
        val w = backdropWidthPx.coerceAtLeast(1)
        val bmp = android.graphics.Bitmap.createBitmap(w, 2, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        val fadeWidth = w * LEFT_GRADIENT_FADE_FRACTION
        // Iris : le voile horizontal du hero de l'accueil (.98 / .92 a 18 % / .72 a 35 % / .34 a
        // 52 % / .06 a 70 % de la largeur), ramene a la largeur du fondu. C'est lui qui donne a la
        // maquette 02 son cote gauche sombre, ou le texte se lit sur n'importe quelle image.
        val alphas = if (IRIS_DETAIL_ENABLED) {
            floatArrayOf(0.98f, 0.95f, 0.92f, 0.72f, 0.52f, 0.34f, 0.17f, 0.06f, 0f)
        } else {
            floatArrayOf(1f, 0.95f, 0.84f, 0.70f, 0.52f, 0.34f, 0.18f, 0.07f, 0f)
        }
        val stops = if (IRIS_DETAIL_ENABLED) {
            floatArrayOf(0f, 0.12f, 0.23f, 0.45f, 0.56f, 0.667f, 0.79f, 0.90f, 1f)
        } else {
            floatArrayOf(0f, 0.10f, 0.22f, 0.36f, 0.52f, 0.66f, 0.78f, 0.90f, 1f)
        }
        val colors = IntArray(alphas.size) { backgroundColor.copy(alpha = alphas[it]).toArgb() }
        val shader = if (isRtl) {
            android.graphics.LinearGradient(
                w.toFloat(), 0f, w - fadeWidth, 0f, colors, stops, android.graphics.Shader.TileMode.CLAMP
            )
        } else {
            android.graphics.LinearGradient(
                0f, 0f, fadeWidth, 0f, colors, stops, android.graphics.Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), 2f, android.graphics.Paint().apply {
            this.shader = shader
        })
        bmp.asImageBitmap()
    }
    val bottomGradientBitmap = remember(backgroundColor, backdropWidthPx, backdropHeightPx) {
        val h = backdropHeightPx.coerceAtLeast(1)
        val bmp = android.graphics.Bitmap.createBitmap(2, h, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        // Iris : UN voile vertical pour toute la hauteur. En haut, il assoit la barre de
        // navigation ; a partir de 30 % il descend vers le noir, atteint a 82 % -- mesure sur la
        // maquette 02, ou la rangee « Dans le meme esprit » est posee sur du noir, pas sur l'image.
        val alphas = if (IRIS_DETAIL_ENABLED) {
            floatArrayOf(0.66f, 0.40f, 0f, 0f, 0.16f, 0.42f, 0.70f, 0.88f, 0.97f, 1f, 1f)
        } else {
            floatArrayOf(0f, 0.05f, 0.18f, 0.38f, 0.60f, 0.78f, 0.91f, 0.97f, 1f)
        }
        val stops = if (IRIS_DETAIL_ENABLED) {
            floatArrayOf(0f, 0.07f, 0.15f, 0.30f, 0.40f, 0.50f, 0.60f, 0.68f, 0.75f, 0.82f, 1f)
        } else {
            floatArrayOf(0f, 0.10f, 0.22f, 0.36f, 0.52f, 0.66f, 0.78f, 0.90f, 1f)
        }
        val colors = IntArray(alphas.size) { backgroundColor.copy(alpha = alphas[it]).toArgb() }
        val startY = if (IRIS_DETAIL_ENABLED) 0f else h * 0.38f
        val shader = android.graphics.LinearGradient(
            0f, startY, 0f, h.toFloat(), colors, stops, android.graphics.Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, 2f, h.toFloat(), android.graphics.Paint().apply {
            this.shader = shader
        })
        bmp.asImageBitmap()
    }

    // Animated gradient alpha (moved outside subcomposition scope)

    // Always-composed bottom gradient alpha (avoids add/remove during scroll)

    Box(
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                randomEpisodePlaybackPending || shouldSwallowKeyDuringSeasonEdgeSwitch(
                    event.nativeKeyEvent.keyCode,
                    event.nativeKeyEvent.action,
                    seasonEdgeKeyLockAt,
                    SystemClock.uptimeMillis(),
                    seasonEdgeHolderFocused
                )
            }
    ) {
        Box(
            modifier = Modifier
                .size(1.dp)
                .focusRequester(seasonEdgeFocusHolder)
                .onFocusChanged { seasonEdgeHolderFocused = it.isFocused }
                .focusProperties { canFocus = seasonEdgeKeyLockAt != null }
                .focusable()
        )
        // Sticky background — backdrop or trailer
        BackdropLayer(
            trailerUrl = trailerUrl,
            trailerAudioUrl = trailerAudioUrl,
            isTrailerPlaying = isTrailerPlaying,
            isBackgroundTrailerPlaying = isBackgroundTrailerPlaying,
            pauseBackgroundTrailerOnScroll = pauseBackgroundTrailerOnScroll,
            isBackgroundTrailerRendered = isBackgroundTrailerRendered,
            onBackgroundTrailerRendered = onBackgroundTrailerRendered,
            isTrailerPaused = isTrailerPaused,
            showTrailerControls = showTrailerControls,
            trailerSeekToken = trailerSeekToken,
            trailerSeekDeltaMs = trailerSeekDeltaMs,
            onTrailerControlKey = onTrailerControlKey,
            onTrailerProgressChanged = onTrailerProgressChanged,
            onTrailerEnded = onTrailerEnded,
            isScrolledPastHero = isScrolledPastHero,
            leftGradient = leftGradientBitmap,
            bottomGradient = bottomGradientBitmap,
        )

        // Single scrollable column with hero + content
        val trailerContentAlpha = animateFloatAsState(
            targetValue = if (isTrailerPlaying) 0f else 1f,
            animationSpec = tween(durationMillis = 480),
            label = "detailContentTrailerFade"
        )
        val heroGlassSmoke = animateFloatAsState(
            targetValue = if (heroGlassOverTrailer(
                    isTrailerPlaying,
                    isBackgroundTrailerPlaying,
                    isBackgroundTrailerRendered,
                    pauseBackgroundTrailerOnScroll,
                    isScrolledPastHero
                )
            ) 1f else 0f,
            animationSpec = tween(durationMillis = 800),
            label = "heroGlassSmoke"
        )
        val revealSecondaryImmediately = secondaryDemanded || isScrolledPastHero || detailReturnEpisodeFocusRequest?.episode != null
        CompositionLocalProvider(
            // The hero grows to full height during a trailer; keep the list from
            // scrolling to follow the focused hero while it resizes.
            LocalBringIntoViewSpec provides if (suppressRestoreBringIntoView || isTrailerPlaying) {
                restoreNoScrollBringIntoViewSpec
            } else {
                detailPageBringIntoViewSpec
            },
            LocalGlassVideoSmoke provides heroGlassSmoke
        ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = trailerContentAlpha.value }
                .recompositionHighlighter()
                .fadeBelowHero(listState, belowHeroAlpha)
                .onPreviewKeyEvent { event ->
                    val native = event.nativeKeyEvent
                    if (native.action == KeyEvent.ACTION_DOWN) {
                        when (native.keyCode) {
                            KeyEvent.KEYCODE_DPAD_UP,
                            KeyEvent.KEYCODE_DPAD_DOWN,
                            KeyEvent.KEYCODE_DPAD_LEFT,
                            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                lastDetailDpadKey = native.keyCode
                                tapScroll.lastKey = native.keyCode
                                if (native.keyCode != KeyEvent.KEYCODE_DPAD_UP) {
                                    offscreenHeroFocusJob?.cancel()
                                }
                            }
                        }
                        if (pendingDown && cancelsWaitingHeroDown(native.keyCode)) {
                            pendingDown = false
                        }
                        if (native.keyCode == KeyEvent.KEYCODE_DPAD_DOWN && native.repeatCount == 0) {
                            val now = SystemClock.uptimeMillis()
                            tapScroll.rapidDown = now - tapScroll.lastDownAt <= RAPID_DOWN_TAP_MS
                            tapScroll.lastDownAt = now
                            if (detailQuickTapScrollAllowed(
                                    rapidDown = tapScroll.rapidDown,
                                    heroDownPending = pendingDown,
                                    heroDownMoving = tapScroll.heroDownMoving,
                                    pressTakenByHero = false
                                )
                            ) {
                                coroutineScope.launch {
                                    val beforeIndex = listState.firstVisibleItemIndex
                                    val beforeOffset = listState.firstVisibleItemScrollOffset
                                    repeat(2) { withFrameNanos { } }
                                    if (!detailQuickTapScrollAllowed(
                                            rapidDown = true,
                                            heroDownPending = pendingDown,
                                            heroDownMoving = tapScroll.heroDownMoving,
                                            pressTakenByHero = tapScroll.heroDownPressAt == now
                                        )
                                    ) {
                                        return@launch
                                    }
                                    val moved = listState.firstVisibleItemIndex != beforeIndex ||
                                        kotlin.math.abs(listState.firstVisibleItemScrollOffset - beforeOffset) > 2
                                    if (moved || listState.isScrollInProgress || !listState.canScrollForward) {
                                        return@launch
                                    }
                                    val remaining = remainingDetailScrollPx()
                                    val step = when {
                                        remaining <= 0 -> return@launch
                                        remaining == Int.MAX_VALUE -> with(localDensity) { 240.dp.toPx() }
                                        else -> remaining.toFloat()
                                    }
                                    listState.scroll { scrollBy(step) }
                                }
                            }
                        } else if (native.keyCode != KeyEvent.KEYCODE_DPAD_DOWN) {
                            tapScroll.rapidDown = false
                        }
                    }
                    false
                }
                .dpadVerticalFastScroll(
                    scrollableState = listState,
                    throttleHorizontalRepeats = false,
                    onFastScrollingChanged = { active ->
                        if (active) {
                            detailFastScrollToken += 1
                            detailFastScrolling = true
                            pinnedPageIndex = -1
                            pinnedPageOffset = 0
                        }
                    },
                    shouldHaltForward = {
                        val info = listState.layoutInfo
                        val lastIdx = info.totalItemsCount - 1
                        val lastVisible = info.visibleItemsInfo.lastOrNull { it.index == lastIdx }
                        lastIdx >= 0 && lastVisible != null &&
                            lastVisible.offset + lastVisible.size <= info.viewportEndOffset
                    },
                    resolveVerticalLanding = { sign ->
                        val layoutInfo = listState.layoutInfo
                        val visibleItems = layoutInfo.visibleItemsInfo
                        val lastIdx = layoutInfo.totalItemsCount - 1
                        val viewportEnd = layoutInfo.viewportEndOffset
                        val lastItemAtBottom = lastIdx >= 0 &&
                            visibleItems.lastOrNull { it.index == lastIdx }?.let {
                                it.offset + it.size <= viewportEnd
                            } == true
                        val upwardTopItem = if (sign < 0) {
                            visibleItems.firstOrNull()?.takeIf { it.offset > -it.size / 2 }
                        } else {
                            null
                        }
                        val target = when {
                            lastItemAtBottom -> visibleItems.lastOrNull { it.index == lastIdx }
                            upwardTopItem != null -> upwardTopItem
                            else -> visibleItems.firstOrNull { it.offset >= 0 }
                                ?: visibleItems.firstOrNull()
                        }
                        fun requesterForKey(key: Any?): FocusRequester? {
                            val name = key as? String ?: return null
                            return when {
                                name == "hero" -> heroPlayButtonFocusRequester
                                name == "season_tabs" -> selectedSeasonFocusRequester
                                name.startsWith("episodes_") ->
                                    seasonDownFocusRequester ?: selectedSeasonFocusRequester
                                name == "cast_more_like_tabs" -> activePeopleTabFocusRequester
                                name == "cast_or_more_like" -> when (activePeopleTab) {
                                    PeopleSectionTab.CAST -> castSectionFocusRequester
                                    PeopleSectionTab.MORE_LIKE_THIS -> moreLikeSectionFocusRequester
                                    PeopleSectionTab.TRAILER -> trailerSectionFocusRequester
                                    PeopleSectionTab.COLLECTION -> collectionSectionFocusRequester
                                    PeopleSectionTab.RATINGS -> ratingsContentFocusRequester
                                }
                                name == "collection_section" -> collectionSectionFocusRequester
                                name == "trakt_comments" -> when {
                                    commentState.value.comments.isNotEmpty() -> commentsRowEntryFocusRequester
                                    canToggleEpisodeComments -> commentsSelectedModeFocusRequester
                                    else -> commentsRowEntryFocusRequester
                                }
                                name == "networks" -> networkSectionFocusRequester
                                name == "production" -> productionSectionFocusRequester
                                else -> null
                            }
                        }
                        val primary = requesterForKey(target?.key)
                        val fallback = visibleItems.firstNotNullOfOrNull { item ->
                            requesterForKey(item.key)?.takeIf { it != primary }
                        }
                        val landingToken = detailFastScrollToken
                        coroutineScope.launch {
                            try {
                                val candidates = listOfNotNull(primary, fallback)
                                repeat(6) {
                                    for (requester in candidates) {
                                        val focused = runCatching {
                                            requester.requestFocus(FocusDirection.Enter)
                                        }.getOrDefault(false)
                                        if (focused) return@launch
                                    }
                                    withFrameNanos { }
                                }
                            } finally {
                                if (detailFastScrollToken == landingToken) {
                                    detailFastScrolling = false
                                }
                            }
                        }
                        null
                    }
                ),
            state = listState
        ) {
            // Hero as first item in the lazy column
            item(key = "hero", contentType = "hero") {
                // Iris : le hero reste compose quand on descend dans les episodes. Sinon la liste le
                // detruit hors de l'ecran et le reconstruit en entier (logo, notes, boutons, halos)
                // pendant l'animation de remontee : c'etait le lag en revenant vers le hero.
                // Sans risque ici : la cle « hero » est toujours a l'index 0 et ne quitte jamais la liste.
                val heroPin = androidx.compose.ui.layout.LocalPinnableContainer.current
                androidx.compose.runtime.DisposableEffect(heroPin) {
                    val handle = if (IRIS_DETAIL_ENABLED) heroPin?.pin() else null
                    onDispose { handle?.release() }
                }
                Box(modifier = Modifier.bringIntoViewResponder(heroNoScrollResponder).drawWithContent {
                    drawContent()
                    onHeroDrawn()
                }) {
                    val ratings = ratingState.value
                    val showStandardOverallRatings = overallRatingsVisibility.showStandardDetailRatings(ratings.active)
                    HeroContentSection(
                        meta = meta,
                        heroLogoUrl = heroLogoUrl,
                        nextEpisode = nextEpisode,
                        nextToWatch = nextToWatch,
                        onPlayClick = { if (shufflePoolEmpty) showRandomEpisodeOverlay = true else heroPlayClick() },
                        isPlayEnabled = shufflePoolEmpty || isPlayEnabled,
                        onPlayLongPress = if (!shufflePoolEmpty && isPlayEnabled && (showManualPlayOption || nextToWatch?.isResume == true)) {
                            { showHeroPlayOptionsDialog = true }
                        } else {
                            null
                        },
                        isInLibrary = isInLibrary,
                        isLibraryPending = isLibraryPending,
                        onToggleLibrary = onToggleLibrary,
                        onLibraryLongPress = onLibraryLongPress,
                        isMovieWatched = isMovieWatched,
                        isMovieWatchedPending = isMovieWatchedPending,
                        onToggleMovieWatched = onToggleMovieWatched,
                        ratingState = titleRatingState,
                        onRateClick = { showRatingDialog = true },
                        mdbListRatings = ratings.ratings.takeIf { ratings.active },
                        mdbListRatingOrder = mdbListRatingOrder,
                        sourceSignal = heroSourceSignal.value,
                        sourceLineEnabled = heroSourceLineEnabled,
                        hideMetaInfoImdb = !showStandardOverallRatings,
                        tmdbRating = ratings.tmdb.takeIf { showStandardOverallRatings },
                        showFullReleaseDate = showFullReleaseDate,
                        trailerAvailable = trailerButtonEnabled && !trailerUrl.isNullOrBlank(),
                        onTrailerClick = onTrailerButtonClick,
                        showRandomEpisodeButton = showRandomEpisodeButton,
                        onRandomEpisodeClick = {
                            if (!episodeShuffle.enabled) {
                                showRandomEpisodeOverlay = true
                            } else if (!stoppingShuffle) {
                                stoppingShuffle = true
                                coroutineScope.launch {
                                    try {
                                        onEpisodeShuffleChange(episodeShuffle.copy(enabled = false))
                                    } finally {
                                        stoppingShuffle = false
                                    }
                                }
                            }
                        },
                        episodeShuffle = episodeShuffle,
                        shuffleActionPending = stoppingShuffle,
                        randomEpisodeFocusRequester = randomEpisodeFocusRequester,
                        scoutTitle = if (com.nuvio.tv.domain.model.ScoutFeature.available) {
                            com.nuvio.tv.domain.model.ScoutTitle(meta.id, meta.apiType, meta.name, meta.poster)
                        } else null,
                        scoutAliasId = openedWithId,
                        hideLogoDuringTrailer = hideLogoDuringTrailer,
                        isTrailerPlaying = isTrailerPlaying,
                        playButtonFocusRequester = heroPlayButtonFocusRequester,
                        onChooseVersion = if (isPlayEnabled && !shufflePoolEmpty) heroPlayManualClick else null,
                        irisLeadNames = irisLeadNames,
                        irisCastNames = irisCastNames,
                        // Tant qu'on ne sait pas s'il y a des suggestions, la place leur est gardee.
                        irisFullScreen = irisOwnSimilarRow && (hasMoreLikeThisSection || !moreLikeThisResolved),
                        irisFullScreenModifier = Modifier.fillParentMaxHeight(),
                        irisFirstRowTitle = strTabMoreLikeThis,
                        irisFirstRowFocus = irisFirstRowFocus,
                        irisFirstRow = if (irisOwnSimilarRow && hasMoreLikeThisSection) {
                            {
                                MoreLikeThisSection(
                                    items = moreLikeThis,
                                    listState = moreLikeThisListState,
                                    sourceLabel = null,
                                    posterCardCornerRadius = posterCardCornerRadiusDp.dp,
                                    upFocusRequester = heroPlayFocusRequester,
                                    downFocusRequester = null,
                                    sectionFocusRequester = moreLikeSectionFocusRequester,
                                    restoreItemId = if (!childOverlayVisible && pendingRestoreType == RestoreTarget.MORE_LIKE_THIS) pendingRestoreMoreLikeItemId else null,
                                    restoreFocusToken = if (pendingRestoreType == RestoreTarget.MORE_LIKE_THIS) restoreFocusToken else 0,
                                    blockDefaultRestore = pendingRestoreType != null && pendingRestoreType != RestoreTarget.MORE_LIKE_THIS,
                                    lastFocusedItemId = lastFocusedMoreLikeItemId,
                                    onLastFocusedItemIdChange = { lastFocusedMoreLikeItemId = it },
                                    onRestoreFocusHandled = {
                                        clearPendingRestore()
                                    },
                                    isItemWatched = { item -> relatedWatchedStatus["${item.id}|${item.apiType}"] == true },
                                    onItemFocused = {
                                        restorePinnedDetailPageIfNudge()
                                    },
                                    onItemClick = { item ->
                                        markMoreLikeThisRestore(item.id)
                                        onNavigateToDetail(item.id, item.apiType, null)
                                    },
                                    windowResetKey = meta.id,
                                    onItemLongPress = { item ->
                                        onPosterLongPress(item)
                                    }
                                )
                            }
                        } else null,
                        onMoveDownFromActions = if (synopsisBelowActions) {
                            null
                        } else {
                            {
                                secondaryDemanded = true
                                onSecondaryContentRequested()
                                tapScroll.heroDownPressAt = tapScroll.lastDownAt
                                pendingDown = true
                            }
                        },
                        onHeroActionFocused = {
                            if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
                                coroutineScope.launch {
                                    listState.animateScrollToItem(0)
                                }
                            }
                            initialHeroFocusRequested = true
                            if (pendingRestoreType != RestoreTarget.HERO) {
                                clearPendingRestore()
                            }
                        },
                        restorePlayFocusToken = (if (pendingRestoreType == RestoreTarget.HERO) restoreFocusToken else 0) +
                                restorePlayFocusAfterTrailerBackToken,
                        onPlayFocusRestored = {
                            onPlayButtonFocused()
                            initialHeroFocusRequested = true
                            clearPendingRestore()
                        },
                        onShowFullDescription = { showSynopsisOverlay = true },
                        onTruncationChanged = { synopsisTruncated = it },
                        onActionsFocusChanged = onHeroActionsFocusChanged,
                        detailButtonLabels = detailButtonLabels
                    )
                }
            }

            if (secondaryReady) {
                // Season tabs and episodes for series
                val showSeasonTabs = isSeries && seasons.isNotEmpty() && !(seasons.size == 1 && meta.apiType.equals("other", ignoreCase = true))
                val showEpisodesRow = isSeries && seasons.isNotEmpty()
                if (showSeasonTabs && !IRIS_DETAIL_ENABLED) {
                    detailSection(key = "season_tabs", contentType = "season_tabs", immediate = revealSecondaryImmediately) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .onSizeChanged { seasonEyebrowHeightPx.intValue = it.height }
                                    .padding(start = detailStartInset, end = NuvioTheme.spacing.xxxl)
                            ) {
                                PanelEyebrow(text = stringResource(R.string.detail_eyebrow_episodes))
                            }
                            Box(
                                modifier = Modifier
                                    .onSizeChanged { seasonTabsHeightPx = it.height }
                                    .bringIntoViewResponder(detailRowBringIntoViewResponder)
                                    .onPreviewKeyEvent { event ->
                                        val native = event.nativeKeyEvent
                                        native.keyCode == KeyEvent.KEYCODE_DPAD_UP &&
                                            native.action == KeyEvent.ACTION_DOWN &&
                                            native.repeatCount == 0 &&
                                            focusHeroFromOffscreen()
                                    }
                            ) {
                            SeasonTabs(
                                seasons = seasons,
                                selectedSeason = selectedSeason,
                                onSeasonSelected = { season ->
                                    dismissReturnEpisodeFocus()
                                    onSeasonSelected(season)
                                },
                                onSeasonLongPress = { seasonOptionsDialogSeason = it },
                                selectedTabFocusRequester = selectedSeasonFocusRequester,
                                upFocusRequester = heroPlayFocusRequester,
                                downFocusRequester = seasonDownFocusRequester,
                                isFocusEnabled = pendingRestoreType != RestoreTarget.EPISODE,
                                posterStyle = seasonPosterStyle
                            )
                            }
                        }
                    }
                }
                if (showEpisodesRow) {
                    detailSection(key = if (IRIS_DETAIL_ENABLED) "episodes_iris" else "episodes_$selectedSeason", contentType = "episodes", immediate = revealSecondaryImmediately) {
                        val seasonOrder = remember(seasons) { seasonTabOrder(seasons) }
                        val seasonFade = remember {
                            val shown = episodeRowShownSeason.intValue
                            Animatable(if (shown != Int.MIN_VALUE && shown != selectedSeason) 0f else 1f)
                        }
                        SideEffect { episodeRowShownSeason.intValue = selectedSeason }
                        LaunchedEffect(Unit) {
                            if (seasonFade.value < 1f) seasonFade.animateTo(1f, tween(180))
                        }
                        val visibleEpisodeRestoreId = if (pendingRestoreType == RestoreTarget.EPISODE) {
                            resolveVisibleEpisodeRestoreId(
                                requestedId = pendingRestoreEpisodeId,
                                episodesForSeason = episodesForSeason,
                                nextVideoId = nextToWatch?.nextVideoId
                            )
                        } else {
                            null
                        }
                        Box(
                            modifier = Modifier
                                .graphicsLayer {
                                    compositingStrategy = CompositingStrategy.ModulateAlpha
                                    alpha = seasonFade.value
                                }
                                .onSizeChanged { episodeRowHeightPx.intValue = it.height }
                                .bringIntoViewResponder(episodeRowStayVerticalResponder)
                                .onPreviewKeyEvent { event ->
                                    val native = event.nativeKeyEvent
                                    !showSeasonTabs &&
                                        native.keyCode == KeyEvent.KEYCODE_DPAD_UP &&
                                        native.action == KeyEvent.ACTION_DOWN &&
                                        native.repeatCount == 0 &&
                                        focusHeroFromOffscreen()
                                }
                        ) {
                            val arcSeasonEdge: (Int) -> Boolean = onSeasonEdgeReached@{ direction ->
                                    if (pendingSeasonEdgeFocus != null) return@onSeasonEdgeReached true
                                    if (pendingRestoreType == RestoreTarget.EPISODE) {
                                        return@onSeasonEdgeReached false
                                    }
                                    val currentIndex = seasonOrder.indexOf(selectedSeason)
                                    val targetSeason = seasonOrder.getOrNull(currentIndex + direction)
                                    if (currentIndex < 0 || targetSeason == null) return@onSeasonEdgeReached false
                                    dismissReturnEpisodeFocus()
                                    seasonEdgePageScroll = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
                                    seasonEdgeFromSeason = selectedSeason
                                    seasonEdgeKeyLockAt = SystemClock.uptimeMillis()
                                    // The row is a new list item per season, so the focused card goes away.
                                    runCatching { seasonEdgeFocusHolder.requestFocus() }
                                    pendingSeasonEdgeFocus = targetSeason to direction
                                    onSeasonSelected(targetSeason)
                                    true
                                }
                            val arcRestoreHandled: () -> Unit = {
                                    val isStaleEpisodeRestore =
                                        pendingRestoreType == RestoreTarget.EPISODE &&
                                            pendingRestoreEpisodeId != null &&
                                            visibleEpisodeRestoreId != null &&
                                            pendingRestoreEpisodeId != visibleEpisodeRestoreId
                                    if (!isStaleEpisodeRestore) {
                                        clearPendingRestore()
                                    }
                                }
                            val arcEpisodeFocused: (Video) -> Unit = { focusedEpisode ->
                                    lastFocusedEpisodeIdBySeason[selectedSeason] = focusedEpisode.id
                                    onEpisodeFocusedForPrefetch(focusedEpisode)
                                    if (lastDetailDpadKey == KeyEvent.KEYCODE_DPAD_UP && !showSeasonTabs) {
                                        val episodeListItemIndex = 1 + if (showSeasonTabs) 1 else 0
                                        val episodeItem = listState.layoutInfo.visibleItemsInfo
                                            .firstOrNull { it.index == episodeListItemIndex }
                                        if (episodeItem == null || episodeItem.offset < 0) {
                                            coroutineScope.launch {
                                                listState.animateScrollToItem(episodeListItemIndex)
                                            }
                                        }
                                    }
                                }
                            val arcScrollToEpisodeId: String? = if (lastFocusedEpisodeIdBySeason[selectedSeason] != null) {
                                    null
                                } else if (!initialEpisodeScrollDone && pendingRestoreType != RestoreTarget.EPISODE) {
                                    val ntwId = nextToWatch?.nextVideoId
                                        ?: nextToWatch?.let { ntw -> episodesForSeason.firstOrNull { it.season == ntw.nextSeason && it.episode == ntw.nextEpisode }?.id }
                                    if (ntwId != null) {
                                        ntwId
                                    } else if (nextToWatch != null) {
                                        // nextToWatch resolved but target is in a different season — mark done and fall through.
                                        initialEpisodeScrollDone = true
                                        defaultSeriesVideo?.id?.takeIf { defaultId -> episodesForSeason.any { it.id == defaultId } }
                                    } else {
                                        // nextToWatch not yet calculated — emit null so LaunchedEffect waits.
                                        null
                                    }
                                } else if (lastFocusedEpisodeIdBySeason[selectedSeason] == null && !initialEpisodeScrollDone && pendingRestoreType != RestoreTarget.EPISODE) {
                                    // Initial scroll not yet done; fall back to default only if user hasn't focused anything yet.
                                    defaultSeriesVideo?.id?.takeIf { defaultId -> episodesForSeason.any { it.id == defaultId } }
                                } else null
                            if (IRIS_DETAIL_ENABLED) {
                                // Iris (maquettes 07 / 08) : notre dessin, les donnees et le focus d'Arc.
                                val irisSc = com.nuvio.tv.ui.iris.rememberIrisScale()
                                val irisSeasonCounts = remember(meta.videos) {
                                    meta.videos.distinctBy { it.id }.groupingBy { it.season ?: -1 }.eachCount()
                                }
                                val irisWatchedInSeason = episodesForSeason.distinctBy { it.id }.count { v ->
                                    val k = v.season?.let { s -> v.episode?.let { e -> s to e } }
                                    k != null && (episodeProgressMap[k]?.isCompleted() == true || watchedEpisodes.contains(k))
                                }
                                Row(Modifier.padding(start = detailStartInset)) {
                                    if (showSeasonTabs) {
                                        com.nuvio.tv.ui.iris.detail.IrisSeasonRail(
                                            sc = irisSc,
                                            seasons = seasonOrder,
                                            selectedSeason = selectedSeason,
                                            episodeCount = { s -> irisSeasonCounts[s] ?: 0 },
                                            isFullyWatched = isSeasonFullyWatched,
                                            onSeasonSelected = { season ->
                                                dismissReturnEpisodeFocus()
                                                onSeasonSelected(season)
                                            },
                                            onSeasonLongPress = { seasonOptionsDialogSeason = it },
                                            selectedFocusRequester = selectedSeasonFocusRequester,
                                            rightFocusRequester = seasonDownFocusRequester,
                                            upFocusRequester = heroPlayFocusRequester,
                                            onUpFromTop = { focusHeroFromOffscreen() },
                                            isFocusEnabled = pendingRestoreType != RestoreTarget.EPISODE,
                                            height = 360
                                        )
                                        Spacer(Modifier.width(irisSc.d(com.nuvio.tv.ui.iris.detail.IRIS_SEASON_RAIL_GAP)))
                                    }
                                    Column(Modifier.weight(1f)) {
                                        com.nuvio.tv.ui.iris.detail.IrisSeasonHeader(
                                            sc = irisSc,
                                            season = selectedSeason,
                                            watched = irisWatchedInSeason,
                                            total = episodesForSeason.distinctBy { it.id }.size
                                        )
                                        Box(
                                            Modifier.onPreviewKeyEvent { event ->
                                                val native = event.nativeKeyEvent
                                                native.keyCode == KeyEvent.KEYCODE_DPAD_UP &&
                                                    native.action == KeyEvent.ACTION_DOWN &&
                                                    native.repeatCount == 0 &&
                                                    focusHeroFromOffscreen()
                                            }
                                        ) {
                                            androidx.compose.runtime.key(selectedSeason) {
                                                com.nuvio.tv.ui.iris.detail.IrisEpisodesRow(
                                                    sc = irisSc,
                                                    episodes = episodesForSeason,
                                                    episodeProgressMap = episodeProgressMap,
                                                    episodeRatings = visibleEpisodeImdbRatings,
                                                    watchedEpisodes = watchedEpisodes,
                                                    rewatchedEpisodes = rewatchEpisodes,
                                                    episodeWatchedPendingKeys = episodeWatchedPendingKeys,
                                                    blurUnwatchedEpisodes = blurUnwatchedEpisodes,
                                                    episodeOptionsOverlayStyle = episodeOptionsOverlayStyle,
                                                    onEpisodeClick = episodeClick,
                                                    canPlayEpisode = canPlayEpisode,
                                                    onEpisodeManualPlayClick = episodeManualClick,
                                                    onEpisodeStartFromBeginningClick = { video ->
                                                        if (canPlayEpisode(video)) markEpisodeRestore(video.id)
                                                        onEpisodeStartFromBeginningClick(video)
                                                    },
                                                    onToggleEpisodeWatched = onToggleEpisodeWatched,
                                                    onMarkEpisodeRewatched = onMarkEpisodeRewatched,
                                                    onUnmarkEpisodeRewatched = onUnmarkEpisodeRewatched,
                                                    showManualPlayOption = showManualPlayOption,
                                                    onMarkSeasonWatched = onMarkSeasonWatched,
                                                    onMarkSeasonUnwatched = onMarkSeasonUnwatched,
                                                    isSeasonFullyWatched = isSeasonFullyWatched(selectedSeason),
                                                    selectedSeason = selectedSeason,
                                                    onOpenEpisodeComments = episodeCommentsClick,
                                                    showOpenEpisodeComments = shouldShowCommentsSection,
                                                    onMarkPreviousEpisodesWatched = onMarkPreviousEpisodesWatched,
                                                    upFocusRequester = heroPlayFocusRequester,
                                                    downFocusRequester = episodesDownFocusRequester,
                                                    leftFocusRequester = if (showSeasonTabs) selectedSeasonFocusRequester else null,
                                                    episodeFocusRequesters = seasonEpisodeFocusRequesters,
                                                    restoreEpisodeId = visibleEpisodeRestoreId,
                                                    restoreFocusToken = if (pendingRestoreType == RestoreTarget.EPISODE) restoreFocusToken else 0,
                                                    onRestoreFocusHandled = arcRestoreHandled,
                                                    onEpisodeFocused = arcEpisodeFocused,
                                                    scrollToEpisodeId = arcScrollToEpisodeId,
                                                    onScrollToEpisodeHandled = { initialEpisodeScrollDone = true },
                                                    anchorEpisodeId = lastFocusedEpisodeIdBySeason[selectedSeason],
                                                    windowResetKey = meta.id,
                                                    ratingMedia = { video -> meta.ratingReference(video) },
                                                    // A gauche du premier episode, on rejoint la colonne des saisons ;
                                                    // a droite du dernier, la saison suivante, comme chez Arc.
                                                    onSeasonEdgeReached = { direction ->
                                                        if (direction < 0 && showSeasonTabs) false else arcSeasonEdge(direction)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            } else
                            EpisodesRow(
                                episodes = episodesForSeason,
                                episodeProgressMap = episodeProgressMap,
                                episodeRatings = visibleEpisodeImdbRatings,
                                watchedEpisodes = watchedEpisodes,
                                rewatchedEpisodes = rewatchEpisodes,
                                episodeWatchedPendingKeys = episodeWatchedPendingKeys,
                                blurUnwatchedEpisodes = blurUnwatchedEpisodes,
                                episodeOptionsOverlayStyle = episodeOptionsOverlayStyle,
                                showFocusedSynopsis = episodeSynopsisUnderRow,
                                onSynopsisBlockHeightChanged = { episodeSynopsisBlockPx.intValue = it },
                                posterCardCornerRadiusDp = posterCardCornerRadiusDp,
                                onEpisodeClick = episodeClick,
                                canPlayEpisode = canPlayEpisode,
                                onEpisodeManualPlayClick = episodeManualClick,
                                onEpisodeStartFromBeginningClick = { video ->
                                    if (canPlayEpisode(video)) markEpisodeRestore(video.id)
                                    onEpisodeStartFromBeginningClick(video)
                                },
                                showManualPlayOption = showManualPlayOption,
                                onToggleEpisodeWatched = onToggleEpisodeWatched,
                                onMarkEpisodeRewatched = onMarkEpisodeRewatched,
                                onUnmarkEpisodeRewatched = onUnmarkEpisodeRewatched,
                                onMarkSeasonWatched = onMarkSeasonWatched,
                                onMarkSeasonUnwatched = onMarkSeasonUnwatched,
                                isSeasonFullyWatched = isSeasonFullyWatched(selectedSeason),
                                selectedSeason = selectedSeason,
                                onOpenEpisodeComments = episodeCommentsClick,
                                showOpenEpisodeComments = shouldShowCommentsSection,
                                onMarkPreviousEpisodesWatched = onMarkPreviousEpisodesWatched,
                                upFocusRequester = if (showSeasonTabs) selectedSeasonFocusRequester else heroPlayFocusRequester,
                                downFocusRequester = episodesDownFocusRequester,
                                episodeFocusRequesters = seasonEpisodeFocusRequesters,
                                onSeasonEdgeReached = arcSeasonEdge,
                                restoreEpisodeId = visibleEpisodeRestoreId,
                                restoreFocusToken = if (pendingRestoreType == RestoreTarget.EPISODE) restoreFocusToken else 0,
                                onRestoreFocusHandled = arcRestoreHandled,
                                onEpisodeFocused = arcEpisodeFocused,
                                scrollToEpisodeId = arcScrollToEpisodeId,
                                onScrollToEpisodeHandled = {
                                    initialEpisodeScrollDone = true
                                },
                                anchorEpisodeId = lastFocusedEpisodeIdBySeason[selectedSeason],
                                windowResetKey = meta.id,
                                ratingMedia = { video -> meta.ratingReference(video) }
                            )
                        }
                    }
                }

                // Iris : le guide parental quitte le premier ecran, il passe sous les onglets.
                // Il ne prend pas le focus : aucune navigation n'en depend.
                if (showParentalGuide && !IRIS_DETAIL_ENABLED) {
                    detailSection(key = "parental_guide", contentType = "parental_guide", immediate = revealSecondaryImmediately) {
                        ParentalGuideSlot(entries = parentalGuide)
                    }
                }

                // Cast / More like this section
                if (hasVisiblePeopleSection) {
                    if (hasVisiblePeopleTabs) {
                        detailSection(key = "cast_more_like_tabs", contentType = "horizontal_row", immediate = revealSecondaryImmediately) {
                            val tabsCanFocusArc = pendingRestoreType != RestoreTarget.COMPANY_OR_NETWORK
                            val tabsUpArc = irisFirstRowFocus ?: seasonDownFocusRequester ?: heroPlayFocusRequester
                            val tabsContentArc = when (activePeopleTab) {
                                    PeopleSectionTab.CAST -> castSectionFocusRequester
                                    PeopleSectionTab.MORE_LIKE_THIS -> moreLikeSectionFocusRequester
                                    PeopleSectionTab.TRAILER -> trailerSectionFocusRequester
                                    PeopleSectionTab.COLLECTION -> collectionSectionFocusRequester
                                    PeopleSectionTab.RATINGS -> ratingsContentFocusRequester
                                }
                            val onTabFocusedArc: (PeopleSectionTab) -> Unit = { tab ->
                                    peopleTabInteracted = true
                                    val lockedTab = when (pendingRestoreType) {
                                        RestoreTarget.MORE_LIKE_THIS -> PeopleSectionTab.MORE_LIKE_THIS
                                        RestoreTarget.COLLECTION -> {
                                            if (shouldSplitCollection) null else PeopleSectionTab.COLLECTION
                                        }
                                        RestoreTarget.CAST_MEMBER -> PeopleSectionTab.CAST
                                        RestoreTarget.COMPANY_OR_NETWORK -> activePeopleTab
                                        else -> null
                                    }
                                    if (lockedTab == null || tab == lockedTab) {
                                        activePeopleTab = tab
                                    }
                                }
                            if (IRIS_DETAIL_ENABLED) {
                                // Iris (maquette 07) : nos onglets, le contrat d'Arc.
                                val irisSc = com.nuvio.tv.ui.iris.rememberIrisScale()
                                com.nuvio.tv.ui.iris.detail.IrisDetailTabs(
                                    sc = irisSc,
                                    tabs = visiblePeopleTabItems.map {
                                        com.nuvio.tv.ui.iris.detail.IrisDetailTab(it.tab, it.label, it.focusRequester)
                                    },
                                    activeId = activePeopleTab,
                                    canFocus = tabsCanFocusArc,
                                    upFocusRequester = tabsUpArc,
                                    contentFocusRequester = tabsContentArc,
                                    onTabFocused = { id -> (id as? PeopleSectionTab)?.let(onTabFocusedArc) },
                                    modifier = Modifier.padding(start = detailStartInset, top = irisSc.d(18), bottom = irisSc.d(6))
                                )
                            } else PeopleSectionTabs(
                                activeTab = activePeopleTab,
                                tabs = visiblePeopleTabItems,
                                tabsCanFocus = tabsCanFocusArc,
                                upFocusRequester = tabsUpArc,
                                contentFocusRequester = tabsContentArc,
                                onTabFocused = onTabFocusedArc
                            )
                        }
                    }

                    detailSection(key = "cast_or_more_like", contentType = "horizontal_row", immediate = revealSecondaryImmediately) {
                        val visiblePeopleTabsList = visiblePeopleTabItems.map { it.tab }
                        val visiblePeopleSection = if (hasVisiblePeopleTabs) {
                            activePeopleTab
                        } else {
                            visiblePeopleTabsList.first()
                        }
                        val hasItemsBelow = people.networks.isNotEmpty() || people.companies.isNotEmpty() || (shouldSplitCollection && collection.isNotEmpty())
                        var castSectionHeightPx by remember { mutableIntStateOf(0) }
                        val castSectionHeight = with(LocalDensity.current) { castSectionHeightPx.toDp() }

                        androidx.compose.runtime.key(visiblePeopleSection) {
                            when (visiblePeopleSection) {
                                PeopleSectionTab.CAST -> {
                                    CastSection(
                                        cast = normalCastMembers,
                                        listState = castRowListState,
                                        title = if (hasVisiblePeopleTabs) "" else strTabCast,
                                        leadingCast = directorWriterMembers,
                                        upFocusRequester = if (hasVisiblePeopleTabs) castTabFocusRequester else seasonDownFocusRequester ?: heroPlayFocusRequester,
                                        downFocusRequester = if (shouldShowCommentsSection && canToggleEpisodeComments) commentsSelectedModeFocusRequester else null,
                                        sectionFocusRequester = castSectionFocusRequester,
                                        restorePersonId = if (!childOverlayVisible && pendingRestoreType == RestoreTarget.CAST_MEMBER) pendingRestoreCastPersonId else null,
                                        restoreFocusToken = if (pendingRestoreType == RestoreTarget.CAST_MEMBER) restoreFocusToken else 0,
                                        blockDefaultRestore = pendingRestoreType != null && pendingRestoreType != RestoreTarget.CAST_MEMBER,
                                        lastFocusedPersonKey = lastFocusedCastKey,
                                        onLastFocusedPersonKeyChange = { lastFocusedCastKey = it },
                                        onRestoreFocusHandled = {
                                            clearPendingRestore()
                                        },
                                        onCastMemberFocused = {
                                            restorePinnedDetailPageIfNudge()
                                        },
                                        windowResetKey = meta.id,
                                        onCastMemberClick = { member ->
                                            member.tmdbId?.let { id ->
                                                markCastMemberRestore(id)
                                                val preferCrew = member.character.equals("Creator", ignoreCase = true) ||
                                                    member.character.equals("Director", ignoreCase = true) ||
                                                    member.character.equals("Writer", ignoreCase = true)
                                                onNavigateToCastDetail(id, member.name, preferCrew)
                                            }
                                        },
                                        modifier = Modifier.onSizeChanged { castSectionHeightPx = it.height }
                                    )
                                }

                                PeopleSectionTab.MORE_LIKE_THIS -> {
                                    MoreLikeThisSection(
                                        items = moreLikeThis,
                                        listState = moreLikeThisListState,
                                        sourceLabel = moreLikeThisSourceLabel,
                                        posterCardCornerRadius = posterCardCornerRadiusDp.dp,
                                        upFocusRequester = if (hasVisiblePeopleTabs) moreLikeTabFocusRequester else seasonDownFocusRequester ?: heroPlayFocusRequester,
                                        downFocusRequester = if (shouldShowCommentsSection && canToggleEpisodeComments) commentsSelectedModeFocusRequester else null,
                                        sectionFocusRequester = moreLikeSectionFocusRequester,
                                        restoreItemId = if (!childOverlayVisible && pendingRestoreType == RestoreTarget.MORE_LIKE_THIS) pendingRestoreMoreLikeItemId else null,
                                        restoreFocusToken = if (pendingRestoreType == RestoreTarget.MORE_LIKE_THIS) restoreFocusToken else 0,
                                        blockDefaultRestore = pendingRestoreType != null && pendingRestoreType != RestoreTarget.MORE_LIKE_THIS,
                                        lastFocusedItemId = lastFocusedMoreLikeItemId,
                                        onLastFocusedItemIdChange = { lastFocusedMoreLikeItemId = it },
                                        onRestoreFocusHandled = {
                                            clearPendingRestore()
                                        },
                                        isItemWatched = { item -> relatedWatchedStatus["${item.id}|${item.apiType}"] == true },
                                        onItemFocused = {
                                            restorePinnedDetailPageIfNudge()
                                        },
                                        onItemClick = { item ->
                                            markMoreLikeThisRestore(item.id)
                                            onNavigateToDetail(item.id, item.apiType, null)
                                        },
                                        windowResetKey = meta.id,
                                        onItemLongPress = { item ->
                                            onPosterLongPress(item)
                                        }
                                    )
                                }

                                PeopleSectionTab.TRAILER -> {
                                    TrailerSection(
                                        trailers = meta.trailers,
                                        listState = trailerListState,
                                        fallbackThumbnail = meta.backdropUrl,
                                        posterCardCornerRadius = posterCardCornerRadiusDp.dp,
                                        upFocusRequester = if (hasVisiblePeopleTabs) trailerTabFocusRequester else seasonDownFocusRequester ?: heroPlayFocusRequester,
                                        downFocusRequester = when {
                                            shouldSplitCollection && collection.isNotEmpty() -> collectionSectionFocusRequester
                                            shouldShowCommentsSection && canToggleEpisodeComments -> commentsSelectedModeFocusRequester
                                            else -> null
                                        },
                                        sectionFocusRequester = trailerSectionFocusRequester,
                                        restoreTrailerId = if (restoreSharedTrailerFocusToken > 0) selectedSharedTrailer?.playbackKey else null,
                                        restoreFocusToken = restoreSharedTrailerFocusToken,
                                        lastFocusedTrailerId = lastFocusedTrailerId,
                                        onLastFocusedTrailerIdChange = { lastFocusedTrailerId = it },
                                        onRestoreFocusHandled = onSharedTrailerFocusRestored,
                                        windowResetKey = meta.id,
                                        onTrailerClick = { trailer ->
                                            onSharedTrailerSelected(trailer)
                                        }
                                    )
                                }

                                PeopleSectionTab.COLLECTION -> {
                                    CollectionSection(
                                        items = collection,
                                        listState = collectionListState,
                                        posterCardCornerRadius = posterCardCornerRadiusDp.dp,
                                        upFocusRequester = if (hasVisiblePeopleTabs) collectionTabFocusRequester else seasonDownFocusRequester ?: heroPlayFocusRequester,
                                        downFocusRequester = if (shouldShowCommentsSection && canToggleEpisodeComments) commentsSelectedModeFocusRequester else null,
                                        sectionFocusRequester = collectionSectionFocusRequester,
                                        restoreItemId = if (!childOverlayVisible && pendingRestoreType == RestoreTarget.COLLECTION) pendingRestoreCollectionItemId else null,
                                        restoreFocusToken = if (pendingRestoreType == RestoreTarget.COLLECTION) restoreFocusToken else 0,
                                        blockDefaultRestore = pendingRestoreType != null && pendingRestoreType != RestoreTarget.COLLECTION,
                                        lastFocusedItemId = lastFocusedCollectionItemId,
                                        onLastFocusedItemIdChange = { lastFocusedCollectionItemId = it },
                                        onRestoreFocusHandled = {
                                            clearPendingRestore()
                                        },
                                        isItemWatched = { item -> relatedWatchedStatus["${item.id}|${item.apiType}"] == true },
                                        onItemFocused = {
                                            restorePinnedDetailPageIfNudge()
                                        },
                                        onItemClick = { item ->
                                            markCollectionRestore(item.id)
                                            onNavigateToDetail(item.id, item.apiType, null)
                                        },
                                        windowResetKey = meta.id,
                                        onItemLongPress = { item ->
                                            onPosterLongPress(item)
                                        },
                                        irisSagaName = collectionName,
                                        irisCurrentId = meta.id,
                                        irisCurrentName = meta.name,
                                        irisCurrentYear = meta.releaseInfo
                                    )
                                }

                                PeopleSectionTab.RATINGS -> {
                                    EpisodeRatingsSection(
                                        episodes = meta.videos,
                                        ratings = visibleEpisodeImdbRatings,
                                        isLoading = isEpisodeRatingsLoading,
                                        error = episodeRatingsError,
                                        title = if (hasVisiblePeopleTabs) "" else strTabRatings,
                                        upFocusRequester = if (hasVisiblePeopleTabs) {
                                            ratingsTabFocusRequester
                                        } else {
                                            seasonDownFocusRequester ?: heroPlayFocusRequester
                                        },
                                        downFocusRequester = if (shouldShowCommentsSection && canToggleEpisodeComments) commentsSelectedModeFocusRequester else null,
                                        firstItemFocusRequester = ratingsContentFocusRequester,
                                        ratingsGridFocusRequester = ratingsGridFocusRequester,
                                        modifier = Modifier.heightIn(min = if (!hasItemsBelow) castSectionHeight else NuvioTheme.spacing.none)
                                    )
                                }
                            }
                        }
                    }
                }

                if (showParentalGuide && IRIS_DETAIL_ENABLED) {
                    detailSection(key = "parental_guide", contentType = "parental_guide", immediate = revealSecondaryImmediately) {
                        ParentalGuideSlot(entries = parentalGuide)
                    }
                }

                // Collection as separate section when there are too many tabs
                if (shouldSplitCollection && collection.isNotEmpty()) {
                    detailSection(key = "collection_section", contentType = "horizontal_row", immediate = revealSecondaryImmediately) {
                        CollectionSection(
                            items = collection,
                            listState = collectionListState,
                            title = collectionName ?: strTabCollection,
                            posterCardCornerRadius = posterCardCornerRadiusDp.dp,
                            upFocusRequester = if (hasVisiblePeopleSection) {
                                when (activePeopleTab) {
                                    PeopleSectionTab.CAST -> castSectionFocusRequester
                                    PeopleSectionTab.MORE_LIKE_THIS -> moreLikeSectionFocusRequester
                                    PeopleSectionTab.TRAILER -> trailerSectionFocusRequester
                                    PeopleSectionTab.RATINGS -> ratingsContentFocusRequester
                                    else -> seasonDownFocusRequester ?: heroPlayFocusRequester
                                }
                            } else {
                                seasonDownFocusRequester ?: heroPlayFocusRequester
                            },
                            sectionFocusRequester = collectionSectionFocusRequester,
                            restoreItemId = if (!childOverlayVisible && pendingRestoreType == RestoreTarget.COLLECTION) pendingRestoreCollectionItemId else null,
                            restoreFocusToken = if (pendingRestoreType == RestoreTarget.COLLECTION) restoreFocusToken else 0,
                            blockDefaultRestore = pendingRestoreType != null && pendingRestoreType != RestoreTarget.COLLECTION,
                            lastFocusedItemId = lastFocusedCollectionItemId,
                            onLastFocusedItemIdChange = { lastFocusedCollectionItemId = it },
                            onRestoreFocusHandled = {
                                clearPendingRestore()
                            },
                            onItemFocused = {
                                restorePinnedDetailPageIfNudge()
                            },
                            onItemClick = { item ->
                                markCollectionRestore(item.id)
                                onNavigateToDetail(item.id, item.apiType, null)
                            },
                            isItemWatched = { item -> relatedWatchedStatus["${item.id}|${item.apiType}"] == true },
                            windowResetKey = meta.id,
                            onItemLongPress = { item ->
                                onPosterLongPress(item)
                            },
                            irisSagaName = collectionName,
                            irisCurrentId = meta.id,
                            irisCurrentName = meta.name,
                            irisCurrentYear = meta.releaseInfo
                        )
                    }
                }

                if (shouldShowCommentsSection) {
                    detailSection(key = "trakt_comments", contentType = "horizontal_row", immediate = revealSecondaryImmediately) {
                        val comments = commentState.value
                        CommentsSection(
                            comments = comments.comments,
                            commentsMode = commentsMode,
                            canToggleEpisodeComments = canToggleEpisodeComments,
                            titleModeFocusRequester = commentsTitleModeFocusRequester,
                            episodeModeFocusRequester = commentsEpisodeModeFocusRequester,
                            selectedEpisode = commentsEpisodeTarget,
                            allEpisodes = meta.videos.filter { it.season != null && it.episode != null },
                            selectedSeason = selectedSeason,
                            availableSeasons = seasons,
                            isLoading = comments.loading,
                            isLoadingMore = comments.loadingMore,
                            canLoadMore = comments.canLoadMore,
                            error = comments.error,
                            upFocusRequester = commentsUpFocusRequester,
                            entryFocusToken = commentsEntryFocusToken,
                            onEntryFocusHandled = {
                                commentsEntryFocusToken = 0
                            },
                            onRetry = onRetryComments,
                            onLoadMore = onLoadMoreComments,
                            onCommentsModeSelected = onCommentsModeSelected,
                            onEpisodeSelected = onCommentsEpisodeSelected,
                            onCommentClick = onCommentClick,
                            listState = commentsListState,
                            windowResetKey = meta.id,
                            rowEntryFocusRequester = commentsRowEntryFocusRequester,
                            modifier = Modifier
                        )
                    }
                }

                if (isTvShow) {
                    if (people.networks.isNotEmpty()) {
                        detailSection(key = "networks", contentType = "horizontal_row", immediate = revealSecondaryImmediately) {
                            CompanyLogosSection(
                                title = stringResource(R.string.detail_section_network),
                                companies = people.networks,
                                listState = networkLogosListState,
                                restoreCompanyId = if (!childOverlayVisible && pendingRestoreType == RestoreTarget.COMPANY_OR_NETWORK) pendingRestoreCompanyId else null,
                                restoreFocusToken = if (pendingRestoreType == RestoreTarget.COMPANY_OR_NETWORK) restoreFocusToken else 0,
                                lastFocusedCompanyId = lastFocusedNetworkCompanyId,
                                onLastFocusedCompanyIdChange = { lastFocusedNetworkCompanyId = it },
                                onRestoreFocusHandled = { clearPendingRestore() },
                                onCompanyFocused = { overflow -> onCompanyRowFocused(overflow) },
                                upFocusRequester = if (shouldShowCommentsSection) {
                                    commentsRowEntryFocusRequester
                                } else {
                                    commentsUpFocusRequester
                                },
                                sectionFocusRequester = networkSectionFocusRequester,
                                allowPageScroll = ::allowCompanyPageScroll,
                                windowResetKey = meta.id,
                                onCompanyClick = { company ->
                                    company.tmdbId?.let { entityId ->
                                        markCompanyRestore(entityId)
                                        onNavigateToTmdbEntityBrowse("network", entityId, company.name, meta.apiType)
                                    }
                                }
                            )
                        }
                    }

                    if (people.companies.isNotEmpty()) {
                        detailSection(key = "production", contentType = "horizontal_row", immediate = revealSecondaryImmediately) {
                            CompanyLogosSection(
                                title = stringResource(R.string.detail_section_production),
                                companies = people.companies,
                                listState = productionLogosListState,
                                restoreCompanyId = if (!childOverlayVisible && pendingRestoreType == RestoreTarget.COMPANY_OR_NETWORK) pendingRestoreCompanyId else null,
                                restoreFocusToken = if (pendingRestoreType == RestoreTarget.COMPANY_OR_NETWORK) restoreFocusToken else 0,
                                lastFocusedCompanyId = lastFocusedProductionCompanyId,
                                onLastFocusedCompanyIdChange = { lastFocusedProductionCompanyId = it },
                                onRestoreFocusHandled = { clearPendingRestore() },
                                onCompanyFocused = { overflow -> onCompanyRowFocused(overflow) },
                                upFocusRequester = when {
                                    shouldShowCommentsSection && people.networks.isEmpty() -> commentsRowEntryFocusRequester
                                    people.networks.isEmpty() -> commentsUpFocusRequester
                                    else -> null
                                },
                                sectionFocusRequester = productionSectionFocusRequester,
                                allowPageScroll = ::allowCompanyPageScroll,
                                windowResetKey = meta.id,
                                onCompanyClick = { company ->
                                    company.tmdbId?.let { entityId ->
                                        markCompanyRestore(entityId)
                                        onNavigateToTmdbEntityBrowse("company", entityId, company.name, meta.apiType)
                                    }
                                }
                            )
                        }
                    }
                } else {
                    if (people.companies.isNotEmpty()) {
                        detailSection(key = "production", contentType = "horizontal_row", immediate = revealSecondaryImmediately) {
                            CompanyLogosSection(
                                title = stringResource(R.string.detail_section_production),
                                companies = people.companies,
                                listState = productionLogosListState,
                                restoreCompanyId = if (!childOverlayVisible && pendingRestoreType == RestoreTarget.COMPANY_OR_NETWORK) pendingRestoreCompanyId else null,
                                restoreFocusToken = if (pendingRestoreType == RestoreTarget.COMPANY_OR_NETWORK) restoreFocusToken else 0,
                                lastFocusedCompanyId = lastFocusedProductionCompanyId,
                                onLastFocusedCompanyIdChange = { lastFocusedProductionCompanyId = it },
                                onRestoreFocusHandled = { clearPendingRestore() },
                                onCompanyFocused = { overflow -> onCompanyRowFocused(overflow) },
                                upFocusRequester = if (shouldShowCommentsSection) {
                                    commentsRowEntryFocusRequester
                                } else {
                                    commentsUpFocusRequester
                                },
                                sectionFocusRequester = productionSectionFocusRequester,
                                allowPageScroll = ::allowCompanyPageScroll,
                                windowResetKey = meta.id,
                                onCompanyClick = { company ->
                                    company.tmdbId?.let { entityId ->
                                        markCompanyRestore(entityId)
                                        onNavigateToTmdbEntityBrowse("company", entityId, company.name, meta.apiType)
                                    }
                                }
                            )
                        }
                    }

                    if (people.networks.isNotEmpty()) {
                        detailSection(key = "networks", contentType = "horizontal_row", immediate = revealSecondaryImmediately) {
                            CompanyLogosSection(
                                title = stringResource(R.string.detail_section_network),
                                companies = people.networks,
                                listState = networkLogosListState,
                                restoreCompanyId = if (!childOverlayVisible && pendingRestoreType == RestoreTarget.COMPANY_OR_NETWORK) pendingRestoreCompanyId else null,
                                restoreFocusToken = if (pendingRestoreType == RestoreTarget.COMPANY_OR_NETWORK) restoreFocusToken else 0,
                                lastFocusedCompanyId = lastFocusedNetworkCompanyId,
                                onLastFocusedCompanyIdChange = { lastFocusedNetworkCompanyId = it },
                                onRestoreFocusHandled = { clearPendingRestore() },
                                onCompanyFocused = { overflow -> onCompanyRowFocused(overflow) },
                                upFocusRequester = when {
                                    shouldShowCommentsSection && people.companies.isEmpty() -> commentsRowEntryFocusRequester
                                    people.companies.isEmpty() -> commentsUpFocusRequester
                                    else -> null
                                },
                                sectionFocusRequester = networkSectionFocusRequester,
                                allowPageScroll = ::allowCompanyPageScroll,
                                windowResetKey = meta.id,
                                onCompanyClick = { company ->
                                    company.tmdbId?.let { entityId ->
                                        markCompanyRestore(entityId)
                                        onNavigateToTmdbEntityBrowse("network", entityId, company.name, meta.apiType)
                                    }
                                }
                            )
                        }
                    }
                }
            } // Secondary content is not prefetched/composed during entry.
        }
        }

        seasonOptionsDialogSeason?.let { season ->
            val hasPreviousSeasons = remember(season, seasons) {
                seasons.any { it != 0 && it < season }
            }
            SeasonOptionsDialog(
                season = season,
                isFullyWatched = isSeasonFullyWatched(season),
                hasPreviousSeasons = hasPreviousSeasons,
                onDismiss = { seasonOptionsDialogSeason = null },
                onMarkSeasonWatched = {
                    onMarkSeasonWatched(season)
                    seasonOptionsDialogSeason = null
                },
                onMarkSeasonUnwatched = {
                    onMarkSeasonUnwatched(season)
                    seasonOptionsDialogSeason = null
                },
                onMarkPreviousSeasonsWatched = {
                    onMarkPreviousSeasonsWatched(season)
                    seasonOptionsDialogSeason = null
                }
            )
        }

        if (showRatingDialog && titleRatingState.isAvailable) {
            RatingDialog(
                media = titleRatingMedia,
                title = meta.name,
                state = titleRatingState,
                onDismiss = { showRatingDialog = false }
            )
        }

        if (showHeroPlayOptionsDialog && isPlayEnabled) {
            PlayManualOverrideDialog(
                title = meta.name,
                subtitle = nextToWatch?.displayText ?: stringResource(R.string.hero_play),
                onDismiss = { showHeroPlayOptionsDialog = false },
                showPlayManually = showManualPlayOption,
                onPlayManually = {
                    showHeroPlayOptionsDialog = false
                    heroPlayManualClick()
                },
                showStartFromBeginning = nextToWatch?.isResume == true,
                onStartFromBeginning = {
                    showHeroPlayOptionsDialog = false
                    heroPlayStartFromBeginningClick()
                }
            )
        }

        if (showRandomEpisodeOverlay && showRandomEpisodeButton) {
            EpisodeShuffleDialog(
                meta = meta,
                shuffleSettings = episodeShuffle,
                onSaveSettings = onEpisodeShuffleChange,
                watchedEpisodes = watchedEpisodes,
                episodeProgress = episodeProgressMap,
                blurUnwatchedEpisodes = blurUnwatchedEpisodes,
                showManualPlayOption = showManualPlayOption,
                onDismiss = {
                    showRandomEpisodeOverlay = false
                    coroutineScope.launch { randomEpisodeFocusRequester.requestFocusAfterFrames() }
                },
                onPlay = { video ->
                    if (canPlayEpisode(video)) {
                        randomEpisodePlaybackPending = true
                        showRandomEpisodeOverlay = false
                        video.season?.let(onSeasonSelected)
                    }
                    episodeClick(video)
                },
                onPlayManually = { video ->
                    if (canPlayEpisode(video)) {
                        randomEpisodePlaybackPending = true
                        showRandomEpisodeOverlay = false
                        video.season?.let(onSeasonSelected)
                    }
                    episodeManualClick(video)
                },
                onStartFromBeginning = { video ->
                    if (canPlayEpisode(video)) {
                        randomEpisodePlaybackPending = true
                        showRandomEpisodeOverlay = false
                        video.season?.let(onSeasonSelected)
                        markEpisodeRestore(video.id)
                    }
                    onEpisodeStartFromBeginningClick(video)
                }
            )
        }

        selectedComment?.let { review ->
            val comments = commentState.value
            val selectedCommentIndex = comments.comments.indexOfFirst { it.id == review.id }
            CommentOverlay(
                review = review,
                episode = if (commentsMode == CommentsMode.EPISODE) commentsEpisodeTarget else null,
                canNavigatePrevious = selectedCommentIndex > 0,
                canNavigateNext = selectedCommentIndex >= 0 && (
                    selectedCommentIndex < comments.comments.lastIndex || comments.canLoadMore || comments.loadingMore
                ),
                isLoadingNext = comments.loadingMore,
                transitionDirection = commentOverlayDirection,
                onPrevious = onShowPreviousComment,
                onNext = onShowNextComment,
                onDismiss = onDismissCommentOverlay
            )
        }

        if (isSharedTrailerOverlayVisible) {
            SharedTrailerOverlay(
                title = selectedSharedTrailer?.name?.takeIf { it.isNotBlank() }
                    ?: selectedSharedTrailer?.type?.takeIf { it.isNotBlank() }
                    ?: stringResource(R.string.detail_tab_trailer),
                trailerUrl = sharedTrailerUrl,
                trailerAudioUrl = sharedTrailerAudioUrl,
                isLoading = isSharedTrailerLoading,
                errorMessage = sharedTrailerErrorMessage,
                onDismiss = onDismissSharedTrailer,
                onRetry = onRetrySharedTrailer
            )
        }

        meta.description?.takeIf { showSynopsisOverlay && it.isNotBlank() }?.let { synopsis ->
            SynopsisOverlay(
                title = meta.name,
                description = synopsis,
                onDismiss = { showSynopsisOverlay = false }
            )
        }
        if (randomEpisodePlaybackPending) {
            PlaybackHandoffBackdrop(backdropUrl = meta.backdropUrl ?: meta.poster)
        }
    }
}

/** A fresh press towards the start edge. It leaves Details only from the hero buttons, when nothing further that way takes focus. */
internal fun isDetailEdgeBackPress(
    action: Int,
    keyCode: Int,
    repeatCount: Int,
    isRtl: Boolean,
    overlayOpen: Boolean
): Boolean {
    val backKey = if (isRtl) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
    return action == KeyEvent.ACTION_DOWN && keyCode == backKey && repeatCount == 0 && !overlayOpen
}

internal fun detailEdgePressGoesBack(moved: Boolean, focusInHeroActions: Boolean): Boolean =
    !moved && focusInHeroActions

internal enum class HeroDownMove { NONE, WAIT, DROP, MOVE }

/** Down from the hero buttons: wait for the page below, let a held Down drag keep the scroll, or move focus once. [waitedMs] counts while the loaded page has nowhere to go. */
internal fun heroDownMove(
    pending: Boolean,
    secondaryReady: Boolean,
    hasDestination: Boolean,
    fastScrolling: Boolean,
    moving: Boolean,
    waitedMs: Long
): HeroDownMove = when {
    !pending -> HeroDownMove.NONE
    fastScrolling || moving -> HeroDownMove.DROP
    !secondaryReady -> HeroDownMove.WAIT
    !hasDestination -> if (waitedMs >= HERO_DOWN_DESTINATION_WAIT_MS) HeroDownMove.DROP else HeroDownMove.WAIT
    else -> HeroDownMove.MOVE
}

/** Any other D-pad key or OK means the viewer has moved on, so a waiting Down from the hero is let go. */
internal fun cancelsWaitingHeroDown(keyCode: Int): Boolean = when (keyCode) {
    KeyEvent.KEYCODE_DPAD_UP,
    KeyEvent.KEYCODE_DPAD_LEFT,
    KeyEvent.KEYCODE_DPAD_RIGHT,
    KeyEvent.KEYCODE_DPAD_CENTER,
    KeyEvent.KEYCODE_ENTER,
    KeyEvent.KEYCODE_NUMPAD_ENTER -> true
    else -> false
}

/** The quick second-Down scroll stays out of the way while a Down from the hero is still moving focus. */
internal fun detailQuickTapScrollAllowed(
    rapidDown: Boolean,
    heroDownPending: Boolean,
    heroDownMoving: Boolean,
    pressTakenByHero: Boolean
): Boolean = rapidDown && !heroDownPending && !heroDownMoving && !pressTakenByHero

@Composable
private fun LoadingPlayKeyCatcher(onPlay: () -> Unit) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(focusRequester) { focusRequester.requestFocusAfterFrames() }
    Box(
        modifier = Modifier
            .size(1.dp)
            .focusRequester(focusRequester)
            .onKeyEvent { keyEvent ->
                val native = keyEvent.nativeKeyEvent
                if (!isPlayKey(native.keyCode)) return@onKeyEvent false
                if (native.action == KeyEvent.ACTION_UP) onPlay()
                true
            }
            .focusable()
    )
}

@Composable
private fun PlaybackHandoffBackdrop(backdropUrl: String?) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (!backdropUrl.isNullOrBlank()) {
            val context = LocalContext.current
            val density = LocalDensity.current
            val configuration = LocalConfiguration.current
            val widthPx = remember(configuration, density) {
                with(density) { configuration.screenWidthDp.dp.roundToPx() }
            }
            val heightPx = remember(configuration, density) {
                with(density) { configuration.screenHeightDp.dp.roundToPx() }
            }
            val request = remember(context, backdropUrl, widthPx, heightPx) {
                ImageRequest.Builder(context)
                    .data(backdropUrl)
                    .crossfade(false)
                    .size(width = widthPx, height = heightPx)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopEnd
            )
        }
    }
}

/**
 * Fades the rows below the hero item while a full-screen trailer plays. On screens
 * taller than the hero (lower-density TV boxes) the next row would otherwise sit over
 * the trailer.
 */
private fun Modifier.fadeBelowHero(
    listState: LazyListState,
    alpha: State<Float>
): Modifier = drawWithCache {
    val layerPaint = Paint()
    onDrawWithContent {
        val belowHeroAlpha = alpha.value
        if (belowHeroAlpha >= 1f) {
            drawContent()
            return@onDrawWithContent
        }
        val heroBottom = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.key == "hero" }
            ?.let { (it.offset + it.size).toFloat() }
            ?: 0f
        clipRect(bottom = heroBottom) { this@onDrawWithContent.drawContent() }
        if (belowHeroAlpha > 0f) {
            layerPaint.alpha = belowHeroAlpha
            drawContext.canvas.saveLayer(Rect(0f, heroBottom, size.width, size.height), layerPaint)
            clipRect(top = heroBottom) { this@onDrawWithContent.drawContent() }
            drawContext.canvas.restore()
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PlayManualOverrideDialog(
    title: String,
    subtitle: String?,
    onDismiss: () -> Unit,
    showPlayManually: Boolean = true,
    onPlayManually: () -> Unit,
    showStartFromBeginning: Boolean = false,
    onStartFromBeginning: () -> Unit = {}
) {
    val primaryFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        primaryFocusRequester.requestFocus()
    }

    NuvioDialog(
        onDismiss = onDismiss,
        title = title,
        subtitle = subtitle
    ) {
        if (showPlayManually) {
            PanelActionRow(
                label = stringResource(R.string.play_manually),
                onClick = onPlayManually,
                focusRequester = primaryFocusRequester
            )
        }

        if (showStartFromBeginning) {
            PanelActionRow(
                label = stringResource(R.string.cw_action_start_from_beginning),
                onClick = onStartFromBeginning,
                focusRequester = if (!showPlayManually) primaryFocusRequester else null
            )
        }
    }
}

@Composable
private fun PersistentDetailBackdrop(
    url: String?, owner: String?, hidden: Boolean, scrolledPastHero: Boolean,
    contentAlpha: () -> Float,
    onLoaded: (String?) -> Unit, onFailed: (String?) -> Unit
) {
    val context = LocalContext.current
    val artworkAccent = com.nuvio.tv.ui.v2.appearance.LocalArtworkAccent.current
    if (owner != null) com.nuvio.tv.ui.v2.appearance.ObserveArtworkAccent(owner, url)
    val request = remember(context, url) {
        ImageRequest.Builder(context).data(url).crossfade(false)
            .apply { url?.let(com.nuvio.tv.ui.screens.home.HeroImageRequests::backdropKey)?.let { placeholderMemoryCacheKey(it) } }
            .size(context.resources.displayMetrics.widthPixels.coerceAtLeast(1),
                context.resources.displayMetrics.heightPixels.coerceAtLeast(1)).build()
    }
    val targetAlpha = if (hidden) 0f else if (scrolledPastHero) 0.15f else 1f
    val alpha = remember { Animatable(targetAlpha) }
    val wasHidden = remember { mutableStateOf(hidden) }
    LaunchedEffect(hidden, scrolledPastHero) {
        val reappearing = wasHidden.value && !hidden
        wasHidden.value = hidden
        val fadeMillis = if (scrolledPastHero) 300 else 800
        when {
            // The trailer fades in on top first, and fades out over a backdrop that is already back.
            hidden -> alpha.animateTo(0f, tween(fadeMillis, delayMillis = fadeMillis))
            reappearing && !scrolledPastHero -> alpha.snapTo(1f)
            else -> alpha.animateTo(targetAlpha, tween(fadeMillis))
        }
    }
    AsyncImage(model = request, contentDescription = null,
        modifier = Modifier.fillMaxSize().graphicsLayer {
            this.alpha = alpha.value * contentAlpha()
            // One picture, no crossfade: fading each draw looks the same as fading a layer, without the layer.
            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
        }.v2GlassSource(),
        onSuccess = {
            artworkAccent?.imageLoaded(url)
            onLoaded(url)
            com.nuvio.tv.core.performance.DetailEntryTrace.mark("backdrop_loaded")
        },
        onError = { onFailed(url) }, contentScale = ContentScale.Crop, alignment = Alignment.TopEnd)
}

@Composable
private fun BackdropLayer(
    trailerUrl: String?,
    trailerAudioUrl: String?,
    isTrailerPlaying: Boolean,
    isBackgroundTrailerPlaying: Boolean,
    pauseBackgroundTrailerOnScroll: Boolean,
    isBackgroundTrailerRendered: Boolean,
    onBackgroundTrailerRendered: () -> Unit,
    isTrailerPaused: Boolean = false,
    showTrailerControls: Boolean,
    trailerSeekToken: Int,
    trailerSeekDeltaMs: Long,
    onTrailerControlKey: (keyCode: Int, action: Int, repeatCount: Int) -> Boolean,
    onTrailerProgressChanged: (Long, Long) -> Unit,
    onTrailerEnded: () -> Unit,
    isScrolledPastHero: Boolean,
    leftGradient: ImageBitmap,
    bottomGradient: ImageBitmap,
) {
    val isBackgroundTrailerPaused =
        isBackgroundTrailerPlaying && pauseBackgroundTrailerOnScroll && isScrolledPastHero
    val isBackgroundTrailerVisible = isBackgroundTrailerPlaying && !isBackgroundTrailerPaused
    val isTrailerPlaybackPaused =
        isTrailerPaused || isBackgroundTrailerPaused || LocalDetailChildOverlayVisible.current
    val isAnyTrailerPlaying = isTrailerPlaying || isBackgroundTrailerPlaying
    val trailerAlphaState = animateFloatAsState(
        targetValue = when {
            isTrailerPlaying -> 1f
            !isBackgroundTrailerVisible || !isBackgroundTrailerRendered -> 0f
            isScrolledPastHero -> 0.15f
            else -> 1f
        },
        animationSpec = tween(durationMillis = if (isScrolledPastHero) 300 else 800),
        label = "trailerFade"
    )
    val gradientAlphaState = animateFloatAsState(
        targetValue = if ((isTrailerPlaying && isBackgroundTrailerRendered) || isScrolledPastHero) 0f else 1f,
        animationSpec = tween(durationMillis = if (isScrolledPastHero) 300 else 800),
        label = "gradientFade"
    )
    Box(modifier = Modifier.fillMaxSize()) {
        TrailerPlayer(
            trailerUrl = trailerUrl,
            trailerAudioUrl = trailerAudioUrl,
            isPlaying = isTrailerPlaying || isBackgroundTrailerPlaying,
            isPaused = isTrailerPlaybackPaused,
            seekRequestToken = if (showTrailerControls) trailerSeekToken else 0,
            seekDeltaMs = if (showTrailerControls) trailerSeekDeltaMs else 0L,
            onRemoteKey = onTrailerControlKey,
            onProgressChanged = onTrailerProgressChanged,
            onEnded = onTrailerEnded,
            onFirstFrameRendered = onBackgroundTrailerRendered,
            cropToFill = isBackgroundTrailerPlaying,
            autoCropLetterbox = isBackgroundTrailerPlaying,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (isAnyTrailerPlaying) trailerAlphaState.value else 1f
                    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                }
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    onDrawBehind {
                        if (gradientAlphaState.value > 0f) {
                            val srcWidth = kotlin.math.ceil(leftGradient.width * LEFT_GRADIENT_FADE_FRACTION).toInt()
                                .coerceIn(1, leftGradient.width)
                            val dstWidth = kotlin.math.ceil(size.width * srcWidth / leftGradient.width).toInt()
                            val rtl = layoutDirection == LayoutDirection.Rtl
                            drawImage(
                                leftGradient,
                                srcOffset = androidx.compose.ui.unit.IntOffset(
                                    if (rtl) leftGradient.width - srcWidth else 0,
                                    0
                                ),
                                srcSize = androidx.compose.ui.unit.IntSize(srcWidth, leftGradient.height),
                                dstOffset = androidx.compose.ui.unit.IntOffset(
                                    if (rtl) size.width.toInt() - dstWidth else 0,
                                    0
                                ),
                                dstSize = androidx.compose.ui.unit.IntSize(dstWidth, size.height.toInt()),
                                alpha = gradientAlphaState.value,
                                filterQuality = androidx.compose.ui.graphics.FilterQuality.Low
                            )
                            if (IRIS_DETAIL_ENABLED) {
                                // Deux pixels de large, etires : un seul rectangle texture de plus.
                                drawImage(
                                    bottomGradient,
                                    srcOffset = androidx.compose.ui.unit.IntOffset.Zero,
                                    srcSize = androidx.compose.ui.unit.IntSize(bottomGradient.width, bottomGradient.height),
                                    dstOffset = androidx.compose.ui.unit.IntOffset.Zero,
                                    dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()),
                                    alpha = gradientAlphaState.value,
                                    filterQuality = androidx.compose.ui.graphics.FilterQuality.Low
                                )
                            }
                        }
                    }
                }
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
private fun PeopleSectionTabs(
    activeTab: PeopleSectionTab,
    tabs: List<PeopleTabItem>,
    tabsCanFocus: Boolean = true,
    upFocusRequester: FocusRequester? = null,
    contentFocusRequester: FocusRequester? = null,
    onTabFocused: (PeopleSectionTab) -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (IRIS_DETAIL_ENABLED) 2.dp else 20.dp, start = detailStartInset, end = NuvioTheme.spacing.xxxl),
        verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)
    ) {
        @Composable
        fun androidx.compose.foundation.layout.RowScope.renderTabs(items: List<PeopleTabItem>) {
            items.forEachIndexed { index, item ->
                if (index > 0) {
                    Spacer(
                        modifier = Modifier
                            .padding(horizontal = if (IRIS_DETAIL_ENABLED) 14.dp else 10.dp)
                            .width(1.dp)
                            .height(if (IRIS_DETAIL_ENABLED) 18.dp else 16.dp)
                            .background(NuvioTheme.colors.TextPrimary.copy(alpha = 0.45f))
                    )
                }

                PeopleSectionTabButton(
                    label = item.label,
                    selected = activeTab == item.tab,
                    canFocus = tabsCanFocus,
                    focusRequester = item.focusRequester,
                    upFocusRequester = upFocusRequester,
                    downFocusRequester = contentFocusRequester,
                    onFocused = { onTabFocused(item.tab) }
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            renderTabs(tabs)
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PeopleSectionTabButton(
    label: String,
    selected: Boolean,
    canFocus: Boolean = true,
    focusRequester: FocusRequester,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    onFocused: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }

    Card(
        onClick = onFocused,
        modifier = Modifier
            .focusRequester(focusRequester)
            .focusProperties {
                this.canFocus = canFocus
                if (upFocusRequester != null) {
                    up = upFocusRequester
                }
                if (downFocusRequester != null) {
                    down = downFocusRequester
                }
            }
            .onFocusChanged { state ->
                val focusedNow = state.isFocused
                isFocused = focusedNow
                if (focusedNow) {
                    onFocused()
                }
            }
            .semantics {
                role = Role.Tab
                this.selected = selected
            },
        colors = CardDefaults.colors(
            containerColor = Color.Transparent,
            focusedContainerColor = Color.Transparent
        ),
        border = CardDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(NuvioTheme.spacing.none, Color.Transparent),
                shape = RoundedCornerShape(NuvioTheme.radii.xl)
            )
        ),
        scale = CardDefaults.scale(focusedScale = 1.03f)
    ) {
        // Iris : l'onglet courant EST le titre de section de la maquette (28 px, 500). Au focus,
        // un filet d'accent le souligne : chez Arc le focus d'un onglet se voyait a peine.
        val irisAccent = com.nuvio.tv.ui.iris.LocalIrisTheme.current.accent
        val irisStyle = if (IRIS_DETAIL_ENABLED) {
            val sc = com.nuvio.tv.ui.iris.rememberIrisScale()
            androidx.compose.ui.text.TextStyle(
                fontFamily = com.nuvio.tv.ui.iris.IrisFont,
                fontSize = sc.irisSp(28),
                lineHeight = sc.irisSp(36),
                fontWeight = if (selected || isFocused) FontWeight.Medium else FontWeight.Normal
            )
        } else null
        Text(
            text = label,
            style = irisStyle ?: MaterialTheme.typography.titleLarge,
            color = when {
                isFocused -> NuvioTheme.colors.TextPrimary
                selected -> NuvioTheme.colors.TextPrimary.copy(alpha = 0.92f)
                else -> NuvioTheme.colors.TextPrimary.copy(alpha = 0.55f)
            },
            modifier = Modifier
                .padding(horizontal = NuvioTheme.spacing.xxs, vertical = NuvioTheme.spacing.xxs)
                .then(
                    if (IRIS_DETAIL_ENABLED) Modifier.drawWithContent {
                        drawContent()
                        if (isFocused) {
                            val t = 3.dp.toPx()
                            drawRect(
                                irisAccent,
                                topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - t),
                                size = androidx.compose.ui.geometry.Size(size.width, t)
                            )
                        }
                    } else Modifier
                )
        )
    }
}
