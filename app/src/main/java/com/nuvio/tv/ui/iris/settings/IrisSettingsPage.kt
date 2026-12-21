package com.nuvio.tv.ui.iris.settings

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.R
import com.nuvio.tv.core.build.AppFeaturePolicy
import com.nuvio.tv.core.build.IssueReports
import com.nuvio.tv.domain.model.ExperienceMode
import com.nuvio.tv.ui.components.NuvioNoticePill
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.IrisWordmark
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.irisFocusProgress
import com.nuvio.tv.ui.iris.irisFocusable
import com.nuvio.tv.ui.iris.irisHalo
import com.nuvio.tv.ui.iris.rememberIrisScale
import com.nuvio.tv.ui.iris.s
import com.nuvio.tv.ui.screens.settings.AtmosphereSettingsViewModel
import com.nuvio.tv.ui.screens.settings.AtmosphereTrip
import com.nuvio.tv.ui.screens.settings.ExperienceModeSettingsViewModel
import com.nuvio.tv.ui.screens.settings.IntegrationSettingsSection
import com.nuvio.tv.ui.screens.settings.LocalSettingsJump
import com.nuvio.tv.ui.screens.settings.ProfileSettingsViewModel
import com.nuvio.tv.ui.screens.settings.QualityRulesTrip
import com.nuvio.tv.ui.screens.settings.SETTINGS_PANE_SETTLE_MS
import com.nuvio.tv.ui.screens.settings.SettingsCategory
import com.nuvio.tv.ui.screens.settings.SettingsDetailPane
import com.nuvio.tv.ui.screens.settings.SettingsJumpState
import com.nuvio.tv.ui.screens.settings.SettingsSearchContent
import com.nuvio.tv.ui.screens.settings.SettingsSearchEntry
import com.nuvio.tv.ui.screens.settings.atmospherePageWanted
import com.nuvio.tv.ui.screens.settings.optionsFocusGoesToMenu
import com.nuvio.tv.ui.screens.settings.visibleSettingsCategories
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Les sept entrees du rail (maquette 13) et les pages de reglages d'Arc que chacune porte.
 *
 * AUCUN REGLAGE D'ARC N'EST PERDU : ses seize categories sont toutes rangees ici. Une entree qui
 * en porte plusieurs les propose en onglets au-dessus du panneau ; « General » ouvre les siennes
 * depuis ses lignes a chevron.
 */
private enum class IrisSettingsTab(val categories: List<SettingsCategory>) {
    GENERAL(listOf(SettingsCategory.SEARCH, SettingsCategory.ADVANCED, SettingsCategory.BACKUP, SettingsCategory.EXPERIENCE)),
    PLAYBACK(listOf(SettingsCategory.PLAYBACK)),
    APPEARANCE(listOf(SettingsCategory.APPEARANCE, SettingsCategory.LAYOUT)),
    CONTENT(listOf(SettingsCategory.CONTENT_DISCOVERY, SettingsCategory.SCOUT)),
    SERVICES(listOf(SettingsCategory.INTEGRATION, SettingsCategory.TRACKING)),
    PROFILE(listOf(SettingsCategory.ACCOUNT, SettingsCategory.PROFILES)),
    ABOUT(listOf(SettingsCategory.ABOUT, SettingsCategory.REPORT, SettingsCategory.DEBUG))
}

/** Les pages d'Arc ouvertes depuis les lignes a chevron de « General », dans l'ordre des lignes. */
private val GeneralPages = listOf(SettingsCategory.SEARCH, SettingsCategory.ADVANCED, SettingsCategory.BACKUP)

/** Ce que le panneau doit mettre sous le focus. */
private sealed interface PaneTarget {
    /** Le premier controle de notre page « General ». */
    data object General : PaneTarget
    /** La ligne a chevron de « General » qui avait ouvert cette page. */
    data class GeneralRow(val category: SettingsCategory) : PaneTarget
    /** La premiere ligne d'une page de reglages d'Arc. */
    data class Content(val category: SettingsCategory) : PaneTarget
    /** La page « Ce soir » (les envies de l'accueil), et la ligne de « General » qui l'ouvre. */
    data object Tonight : PaneTarget
    data object TonightRow : PaneTarget
}

private data class ModeLoad(val mode: ExperienceMode?, val loaded: Boolean)

private const val PANE_FOCUS_DELAY_MS = 120L
private const val PANE_FOCUS_WINDOW_MS = 300L
private const val PANE_SWAP_FOCUS_WINDOW_MS = 2_000L

/**
 * LA PAGE PARAMETRES D'IRIS (maquette 13).
 *
 * Ce qui est a nous : le cadre (rail, en-tete, pastille d'etat, onglets) et la page « General ».
 * Ce qui reste a Arc : le DETAIL de chaque page de reglages, affiche tel quel dans notre panneau
 * par `SettingsDetailPane`, avec ses lignes, ses dialogues, ses sous-pages (Atmosphere, regles
 * de qualite, services connectes) et sa recherche. La page d'Arc elle-meme (`SettingsScreen`)
 * n'est ni modifiee ni affichee.
 *
 * LE FOCUS, en clair :
 *  - sur le rail, haut / bas change de categorie ; le panneau suit apres un court delai, pour
 *    ne pas construire six pages en traversant le rail ;
 *  - Droite ou OK entre dans le panneau, sur sa premiere ligne ;
 *  - Gauche ou Retour revient au rail, sur la categorie en cours ; Retour depuis le rail quitte
 *    les parametres ;
 *  - une page ouverte DEPUIS le panneau remplace la ligne qui avait le focus : le focus lui est
 *    remis a la main (`handFocus`), et le rail, qui le recoit un instant, n'y voit pas un
 *    deplacement de l'utilisateur tant qu'aucune touche n'a ete pressee.
 */
@Composable
fun IrisSettingsPage(
    onNavigateToAddons: () -> Unit = {},
    onNavigateToPlugins: () -> Unit = {},
    onNavigateToScoutTaste: () -> Unit = {},
    onNavigateToScoutRoute: (String) -> Unit = {},
    onNavigateToWatchParty: () -> Unit = {},
    onNavigateToAuthQrSignIn: () -> Unit = {},
    onNavigateToManageProfiles: () -> Unit = {},
    onNavigateToSupportersContributors: () -> Unit = {},
    onNavigateToLicensesAttributions: () -> Unit = {},
    profileViewModel: ProfileSettingsViewModel = hiltViewModel(),
    experienceModeViewModel: ExperienceModeSettingsViewModel = hiltViewModel()
) {
    val isPrimary by profileViewModel.isPrimaryProfileActive.collectAsStateWithLifecycle()
    val modeLoad by remember(experienceModeViewModel) {
        experienceModeViewModel.mode.map { ModeLoad(it, true) }
    }.collectAsStateWithLifecycle(initialValue = ModeLoad(null, false))
    if (!modeLoad.loaded) {
        Box(Modifier.fillMaxSize().background(IrisColors.bg))
        return
    }
    val essential = modeLoad.mode == ExperienceMode.ESSENTIAL
    val visible = remember(isPrimary, essential) {
        visibleSettingsCategories(
            isPrimaryProfile = isPrimary,
            isEssentialMode = essential,
            isDebugBuild = BuildConfig.IS_DEBUG_BUILD,
            reportsAvailable = IssueReports.available
        )
    }
    val tabs = remember(visible) {
        IrisSettingsTab.entries.filter { it == IrisSettingsTab.GENERAL || it.categories.any { c -> c in visible } }
    }

    // L'entree du rail, la page d'Arc affichee (null = notre page « General »), et si
    // l'utilisateur etait dans le panneau : gardes a travers un aller-retour vers un ecran
    // qu'une page ouvre (addons, profils, connexion).
    var tabName by rememberSaveable { mutableStateOf(IrisSettingsTab.GENERAL.name) }
    var shownName by rememberSaveable { mutableStateOf<String?>(null) }
    var inPane by rememberSaveable { mutableStateOf(false) }
    // La page « Ce soir » tient la place de « General » dans le panneau quand elle est ouverte.
    var tonightOpen by rememberSaveable { mutableStateOf(false) }
    val tab = tabs.firstOrNull { it.name == tabName } ?: IrisSettingsTab.GENERAL
    val shown: SettingsCategory? = shownName?.let { name -> tab.categories.firstOrNull { it.name == name && it in visible } }
        ?: tab.takeIf { it != IrisSettingsTab.GENERAL }?.categories?.firstOrNull { it in visible }

    // La recherche de reglages d'Arc et son saut jusqu'a la ligne trouvee.
    val settingsJump = remember { SettingsJumpState() }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchReturnKey by remember { mutableStateOf<Int?>(null) }
    var returnToSearch by remember { mutableStateOf(false) }
    val searchListState = rememberLazyListState()

    val railFocus = remember { IrisSettingsTab.entries.associateWith { FocusRequester() } }
    // « Debogage » n'a pas de premiere ligne designee : le focus y entre par le panneau.
    val contentFocus = remember {
        SettingsCategory.entries.filter { it != SettingsCategory.DEBUG }.associateWith { FocusRequester() }
    }
    val chipFocus = remember { SettingsCategory.entries.associateWith { FocusRequester() } }
    val generalFocus = remember { FocusRequester() }
    val generalRowFocus = remember { GeneralPages.associateWith { FocusRequester() } }
    val tonightFocus = remember { FocusRequester() }
    val tonightRowFocus = remember { FocusRequester() }
    val paneGroup = remember { FocusRequester() }
    val hubFocus = remember { FocusRequester() }
    val debridFocus = remember { FocusRequester() }
    val usenetFocus = remember { FocusRequester() }
    val tmdbFocus = remember { FocusRequester() }
    val mdbListFocus = remember { FocusRequester() }
    val animeSkipFocus = remember { FocusRequester() }

    // Les sous-pages d'Arc : services connectes, regles de qualite (Lecture), Atmosphere (Apparence).
    var integrationSection by remember { mutableStateOf(IntegrationSettingsSection.Hub) }
    var integrationHubReturn by remember { mutableStateOf(IntegrationSettingsSection.Hub) }
    var qualityRulesTrip by remember { mutableStateOf(QualityRulesTrip.None) }
    val atmosphereViewModel: AtmosphereSettingsViewModel = hiltViewModel()
    val heldRowReturning by atmosphereViewModel.heldRowReturning.collectAsStateWithLifecycle()
    val searchViewModel: com.nuvio.tv.ui.screens.settings.SettingsSearchViewModel = hiltViewModel()
    val simklConnected by searchViewModel.simklConnected.collectAsStateWithLifecycle()
    var atmosphereTrip by remember {
        mutableStateOf(
            if (atmospherePageWanted(atmosphereViewModel.triedThemeWaiting)) AtmosphereTrip.Out else AtmosphereTrip.None
        )
    }

    var pending by remember { mutableStateOf<PaneTarget?>(null) }
    var focusRequestId by remember { mutableLongStateOf(0L) }
    // Une page ouverte depuis le panneau : la ligne qui avait le focus disparait, le rail le
    // recoit de lui-meme. Tant qu'aucune touche n'est pressee, ce n'est pas un retour au rail.
    var handover by remember { mutableStateOf(false) }
    var keyDowns by remember { mutableIntStateOf(0) }
    var handoverKeys by remember { mutableIntStateOf(-1) }
    var paneHasFocus by remember { mutableStateOf(false) }
    var railInside by remember { mutableStateOf(false) }
    var chipsFocused by remember { mutableStateOf(false) }
    // Ce que le panneau affiche vraiment : il suit le rail avec un court retard.
    var paneTab by remember { mutableStateOf(tab) }
    var paneShown by remember { mutableStateOf(shown) }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val focusRail: () -> Unit = {
        val target = railFocus.getValue(tab)
        if (!runCatching { target.requestFocus() }.getOrDefault(false)) {
            scope.launch {
                repeat(12) {
                    withFrameNanos { }
                    if (runCatching { target.requestFocus() }.getOrDefault(false)) return@launch
                }
            }
        }
    }
    val handFocus: (PaneTarget, Boolean) -> Unit = { target, swap ->
        inPane = true
        handover = swap
        handoverKeys = keyDowns
        pending = target
        focusRequestId += 1L
    }
    val show: (IrisSettingsTab, SettingsCategory?) -> Unit = { t, category ->
        if (category != SettingsCategory.PLAYBACK) qualityRulesTrip = QualityRulesTrip.None
        if (category != SettingsCategory.APPEARANCE) atmosphereTrip = AtmosphereTrip.None
        if (category == SettingsCategory.INTEGRATION && shown != SettingsCategory.INTEGRATION) {
            integrationSection = IntegrationSettingsSection.Hub
            integrationHubReturn = IntegrationSettingsSection.Hub
        }
        tabName = t.name
        shownName = category?.name
        tonightOpen = false
    }
    val homeTarget: () -> PaneTarget = { if (tonightOpen) PaneTarget.Tonight else PaneTarget.General }
    val enterPane: () -> Unit = {
        paneTab = tab
        paneShown = shown
        handFocus(shown?.let { PaneTarget.Content(it) } ?: homeTarget(), false)
    }
    val handingOver: () -> Boolean = { handover && pending != null && keyDowns == handoverKeys }
    val onTabFocused: (IrisSettingsTab) -> Unit = focused@{ t ->
        if (handingOver()) return@focused
        val entering = !railInside
        railInside = true
        // En arrivant sur le rail depuis le panneau, on retombe sur la categorie en cours, pas
        // sur l'entree qui se trouve a la hauteur de la ligne quittee.
        if (entering && t != tab) {
            runCatching { railFocus.getValue(tab).requestFocus() }
            return@focused
        }
        returnToSearch = false
        settingsJump.giveUp()
        inPane = false
        if (pending != null) {
            pending = null
            focusRequestId += 1L
        }
        if (t != tab) {
            show(t, t.takeIf { it != IrisSettingsTab.GENERAL }?.categories?.firstOrNull { it in visible })
        }
    }
    val onChipFocused: (SettingsCategory) -> Unit = { category ->
        if (!handingOver() && category != shown) {
            show(tab, category)
            paneTab = tab
            paneShown = category
        }
    }
    val openSearchResult: (SettingsSearchEntry, String, Int) -> Unit = { entry, title, key ->
        searchReturnKey = key
        returnToSearch = true
        qualityRulesTrip = if (entry.qualityRules) QualityRulesTrip.Out else QualityRulesTrip.None
        atmosphereTrip = if (entry.atmosphere) AtmosphereTrip.Out else AtmosphereTrip.None
        if (entry.category == SettingsCategory.INTEGRATION) {
            integrationSection = entry.integration ?: IntegrationSettingsSection.Hub
            integrationHubReturn = entry.integration ?: IntegrationSettingsSection.Hub
        }
        tabName = (IrisSettingsTab.entries.firstOrNull { entry.category in it.categories } ?: IrisSettingsTab.GENERAL).name
        shownName = entry.category.name
        settingsJump.start(entry, title)
        handFocus(PaneTarget.Content(entry.category), true)
    }

    // Retour, du moins prioritaire au plus prioritaire (le dernier declare est interroge le
    // premier) : sortir du panneau ; revenir a « General » depuis une de ses pages ; revenir a
    // la recherche depuis un resultat. Les pages d'Arc declarent les leurs plus bas encore.
    BackHandler(enabled = paneHasFocus) {
        paneHasFocus = false
        focusRail()
    }
    BackHandler(enabled = paneHasFocus && tab == IrisSettingsTab.GENERAL && shown != null) {
        val from = shown
        show(IrisSettingsTab.GENERAL, null)
        handFocus(if (from != null && from in GeneralPages) PaneTarget.GeneralRow(from) else PaneTarget.General, true)
    }
    BackHandler(enabled = paneHasFocus && tab == IrisSettingsTab.GENERAL && shown == null && tonightOpen) {
        tonightOpen = false
        handFocus(PaneTarget.TonightRow, true)
    }
    BackHandler(enabled = returnToSearch && paneHasFocus) {
        returnToSearch = false
        qualityRulesTrip = QualityRulesTrip.None
        atmosphereTrip = AtmosphereTrip.None
        integrationSection = IntegrationSettingsSection.Hub
        integrationHubReturn = IntegrationSettingsSection.Hub
        tabName = IrisSettingsTab.GENERAL.name
        shownName = SettingsCategory.SEARCH.name
        handFocus(PaneTarget.Content(SettingsCategory.SEARCH), true)
    }

    LaunchedEffect(Unit) {
        when {
            // Retour de l'essai d'un theme Atmosphere sur l'accueil : sa ligne reprend le focus seule.
            heldRowReturning -> {
                inPane = true
                tabName = IrisSettingsTab.APPEARANCE.name
                shownName = SettingsCategory.APPEARANCE.name
            }
            inPane -> handFocus(shown?.let { PaneTarget.Content(it) } ?: homeTarget(), true)
            else -> focusRail()
        }
    }

    LaunchedEffect(focusRequestId) {
        if (pending == null || keyDowns != handoverKeys) handover = false
        val target = pending ?: return@LaunchedEffect
        // Un resultat de recherche : la ligne trouvee prend le focus elle-meme une fois construite.
        if (target is PaneTarget.Content && settingsJump.target?.entry?.category == target.category) {
            snapshotFlow { settingsJump.target }.first { it == null }
            if (settingsJump.landedTitle != null) {
                pending = null
                handover = false
                return@LaunchedEffect
            }
        }
        delay(PANE_FOCUS_DELAY_MS)
        val window = if (handover) PANE_SWAP_FOCUS_WINDOW_MS else PANE_FOCUS_WINDOW_MS
        val deadline = System.nanoTime() + window * 1_000_000L
        var landed = false
        var wanted = true
        while (!landed && wanted && System.nanoTime() < deadline) {
            val requester = when (target) {
                PaneTarget.General -> generalFocus
                PaneTarget.Tonight -> tonightFocus
                PaneTarget.TonightRow -> tonightRowFocus
                is PaneTarget.GeneralRow -> generalRowFocus[target.category]
                is PaneTarget.Content -> if (target.category == SettingsCategory.INTEGRATION) {
                    val section = if (integrationSection == IntegrationSettingsSection.Hub) integrationHubReturn else integrationSection
                    when (section) {
                        IntegrationSettingsSection.Hub -> contentFocus[target.category]
                        IntegrationSettingsSection.Debrid -> debridFocus
                        IntegrationSettingsSection.Usenet -> usenetFocus
                        IntegrationSettingsSection.Tmdb -> tmdbFocus
                        IntegrationSettingsSection.MdbList -> mdbListFocus
                        IntegrationSettingsSection.AnimeSkip -> animeSkipFocus
                    }
                } else {
                    contentFocus[target.category]
                }
            }
            wanted = requester != null
            landed = requester?.let { runCatching { it.requestFocus() }.getOrDefault(false) } ?: false
            if (!landed && wanted) withFrameNanos { }
        }
        // Une page sans premiere ligne designee, ou qui n'a pas fini de se construire : le focus
        // entre par le panneau, ou descend des onglets s'il y est.
        var frames = 0
        while (!landed && frames < 30) {
            landed = if (chipsFocused) {
                focusManager.moveFocus(FocusDirection.Down)
            } else {
                runCatching { paneGroup.requestFocus() }.getOrDefault(false)
            }
            if (!landed) withFrameNanos { }
            frames += 1
        }
        pending = null
        handover = false
    }

    LaunchedEffect(tab, shown, inPane, focusRequestId) {
        if (paneTab != tab || paneShown != shown) {
            if (railInside && !inPane && pending == null) delay(SETTINGS_PANE_SETTLE_MS)
            paneTab = tab
            paneShown = shown
        }
    }

    var jumpUnavailable by remember { mutableStateOf(false) }
    LaunchedEffect(settingsJump.target?.id) {
        val id = settingsJump.target?.id ?: return@LaunchedEffect
        delay(3_000L)
        if (settingsJump.target?.id == id) {
            settingsJump.giveUp()
            jumpUnavailable = true
        }
    }
    LaunchedEffect(jumpUnavailable) {
        if (jumpUnavailable) {
            delay(5_000L)
            jumpUnavailable = false
        }
    }
    LaunchedEffect(settingsJump.landedTitle) {
        if (settingsJump.landedTitle == null) return@LaunchedEffect
        delay(1_600L)
        settingsJump.clearLanded()
    }

    val tonightRow = IrisGeneralRow(
        icon = IrisIcons.Sparkles,
        title = stringResource(R.string.iris_tonight_row),
        subtitle = stringResource(R.string.iris_envies_row_sub),
        focus = tonightRowFocus,
        onClick = {
            tonightOpen = true
            handFocus(PaneTarget.Tonight, true)
        }
    )
    // Le guide des programmes du Live : sa date, et OK pour le retelecharger (decision du 21/12).
    val guideContext = androidx.compose.ui.platform.LocalContext.current
    val guideScope = androidx.compose.runtime.rememberCoroutineScope()
    val guideFocus = remember { FocusRequester() }
    val guideStatus by com.nuvio.tv.ui.iris.live.IrisEpg.status.collectAsState()
    LaunchedEffect(Unit) { com.nuvio.tv.ui.iris.live.IrisEpg.cached(guideContext) }
    val guideDate = guideStatus.fetchedAt?.let {
        java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault())
            .format(java.time.format.DateTimeFormatter.ofPattern("d MMMM, HH:mm", java.util.Locale.getDefault()))
    }
    val guideRow = IrisGeneralRow(
        icon = IrisIcons.Live,
        title = stringResource(R.string.iris_settings_guide_title),
        subtitle = when {
            guideStatus.busy -> stringResource(R.string.iris_settings_guide_busy)
            guideStatus.failed -> stringResource(R.string.iris_settings_guide_failed)
            guideDate != null -> stringResource(R.string.iris_settings_guide_date, guideDate)
            else -> stringResource(R.string.iris_settings_guide_none)
        },
        focus = guideFocus,
        onClick = {
            if (!guideStatus.busy) guideScope.launch { com.nuvio.tv.ui.iris.live.IrisEpg.fresh(guideContext, force = true) }
        }
    )
    val generalRows = listOf(tonightRow, guideRow) + GeneralPages.filter { it in visible }.map { category ->
        IrisGeneralRow(
            icon = when (category) {
                SettingsCategory.SEARCH -> IrisIcons.Search
                SettingsCategory.ADVANCED -> IrisIcons.Wrench
                else -> IrisIcons.Archive
            },
            title = stringResource(
                when (category) {
                    SettingsCategory.SEARCH -> R.string.settings_search_title
                    SettingsCategory.ADVANCED -> R.string.settings_advanced
                    else -> R.string.backup_title
                }
            ),
            subtitle = stringResource(
                when (category) {
                    SettingsCategory.SEARCH -> R.string.settings_search_subtitle
                    SettingsCategory.ADVANCED -> R.string.settings_advanced_subtitle
                    else -> R.string.backup_subtitle
                }
            ),
            focus = generalRowFocus.getValue(category),
            onClick = {
                show(IrisSettingsTab.GENERAL, category)
                handFocus(PaneTarget.Content(category), true)
            }
        )
    }

    CompositionLocalProvider(LocalSettingsJump provides settingsJump) {
        BoxWithConstraints(
            Modifier.fillMaxSize().background(IrisColors.bg).onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) keyDowns += 1
                false
            }
        ) {
            val sc = rememberIrisScale(maxWidth.value, maxHeight.value)
            val theme = LocalIrisTheme.current
            // La lueur chaude des coins de la maquette : deux degrades fixes, aucun flou.
            Box(
                Modifier.fillMaxSize().drawBehind {
                    drawRect(
                        Brush.radialGradient(
                            listOf(theme.accent.copy(alpha = .17f), Color.Transparent),
                            center = Offset(size.width, 0f),
                            radius = size.width * 0.40f
                        )
                    )
                    drawRect(
                        Brush.radialGradient(
                            listOf(theme.accent.copy(alpha = .12f), Color.Transparent),
                            center = Offset(0f, size.height),
                            radius = size.width * 0.26f
                        )
                    )
                }
            )
            Row(Modifier.fillMaxSize()) {
                // LE RAIL : 382 de large, le logo puis les entrees, la premiere a 179 du haut.
                Column(
                    Modifier.width(sc.d(382)).fillMaxHeight()
                        .background(Color(0xFF040404).copy(alpha = .62f))
                        .drawBehind {
                            drawRect(
                                Color.White.copy(alpha = .05f),
                                topLeft = Offset(size.width - 1.5f, 0f),
                                size = Size(1.5f, size.height)
                            )
                        }
                ) {
                    Box(Modifier.height(sc.d(179)).padding(start = sc.d(60), top = sc.d(26))) {
                        IrisWordmark(sc, height = 100)
                    }
                    Column(
                        Modifier
                            .padding(start = sc.d(21))
                            .onFocusChanged { if (!it.hasFocus) railInside = false }
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight) {
                                    enterPane()
                                    true
                                } else {
                                    false
                                }
                            }
                            .focusRestorer(railFocus.getValue(tab))
                            .focusGroup(),
                        verticalArrangement = Arrangement.spacedBy(sc.d(13))
                    ) {
                        tabs.forEach { t ->
                            RailItem(
                                sc = sc,
                                icon = when (t) {
                                    IrisSettingsTab.GENERAL -> IrisIcons.Settings
                                    IrisSettingsTab.PLAYBACK -> IrisIcons.Resume
                                    IrisSettingsTab.APPEARANCE -> IrisIcons.Monitor
                                    IrisSettingsTab.CONTENT -> IrisIcons.Sliders
                                    IrisSettingsTab.SERVICES -> IrisIcons.HardDrive
                                    IrisSettingsTab.PROFILE -> IrisIcons.User
                                    IrisSettingsTab.ABOUT -> IrisIcons.Info
                                },
                                label = stringResource(
                                    when (t) {
                                        IrisSettingsTab.GENERAL -> R.string.iris_settings_tab_general
                                        IrisSettingsTab.PLAYBACK -> R.string.settings_playback
                                        IrisSettingsTab.APPEARANCE -> R.string.appearance_title
                                        IrisSettingsTab.CONTENT -> R.string.iris_settings_tab_content
                                        IrisSettingsTab.SERVICES -> R.string.iris_settings_tab_services
                                        IrisSettingsTab.PROFILE -> R.string.iris_settings_tab_profile
                                        IrisSettingsTab.ABOUT -> R.string.about_title
                                    }
                                ),
                                selected = t == tab,
                                onFocused = { onTabFocused(t) },
                                onClick = enterPane,
                                modifier = Modifier.focusRequester(railFocus.getValue(t))
                            )
                        }
                    }
                }

                Box(Modifier.weight(1f).fillMaxHeight()) {
                    // L'EN-TETE : le titre a 429 du bord gauche de l'ecran, la pastille a 30 du droit.
                    Column(Modifier.padding(start = sc.d(47), top = sc.d(4))) {
                        Text(
                            stringResource(R.string.iris_settings_title),
                            color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(60),
                            fontWeight = FontWeight.Bold, letterSpacing = sc.s(-1), lineHeight = sc.s(70),
                            maxLines = 1, softWrap = false
                        )
                        Text(
                            stringResource(R.string.iris_settings_subtitle),
                            color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(27),
                            fontWeight = FontWeight.Normal, letterSpacing = sc.s(0),
                            maxLines = 1, softWrap = false
                        )
                    }
                    StatusPill(sc, Modifier.align(Alignment.TopEnd).padding(top = sc.d(28), end = sc.d(30)))

                    // LE PANNEAU : de 419 a 1890, a partir de 153. La marge de 24 laisse aux halos
                    // la place de deborder sans etre rognes par le defilement.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(start = sc.d(13), top = sc.d(129), end = sc.d(6))
                            .focusRequester(paneGroup)
                            .onFocusChanged { state ->
                                paneHasFocus = state.hasFocus
                                if (state.hasFocus && heldRowReturning) inPane = true
                                if (optionsFocusGoesToMenu(state.hasFocus, inPane, heldRowReturning)) focusRail()
                            }
                            .onKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                                    if (!focusManager.moveFocus(FocusDirection.Left)) {
                                        inPane = false
                                        focusRail()
                                    }
                                    true
                                } else {
                                    false
                                }
                            }
                            .focusGroup()
                    ) {
                        val category = paneShown
                        if (category == null && tonightOpen) {
                            IrisTonightSettings(sc = sc, firstFocus = tonightFocus)
                        } else if (category == null) {
                            IrisSettingsGeneral(sc = sc, firstFocus = generalFocus, rows = generalRows)
                        } else {
                            val chips = if (paneTab == IrisSettingsTab.GENERAL) emptyList() else paneTab.categories.filter { it in visible }
                            Column(Modifier.fillMaxSize().padding(start = sc.d(24), top = sc.d(24), end = sc.d(24), bottom = sc.d(20))) {
                                if (chips.size > 1) {
                                    Row(
                                        Modifier
                                            .onFocusChanged { chipsFocused = it.hasFocus }
                                            .focusRestorer(chipFocus.getValue(category))
                                            .focusGroup(),
                                        horizontalArrangement = Arrangement.spacedBy(sc.d(12))
                                    ) {
                                        chips.forEach { chip ->
                                            Chip(
                                                sc = sc,
                                                label = categoryLabel(chip),
                                                selected = chip == category,
                                                onFocused = { onChipFocused(chip) },
                                                onClick = { handFocus(PaneTarget.Content(chip), true) },
                                                modifier = Modifier.focusRequester(chipFocus.getValue(chip))
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(sc.d(18)))
                                }
                                Box(Modifier.weight(1f).fillMaxWidth()) {
                                    SettingsDetailPane(
                                        selectedCategory = category,
                                        isCurrent = paneTab == tab && paneShown == shown,
                                        isEssentialMode = essential,
                                        // Sur les onglets, la page ne doit pas reprendre le focus a chaque changement.
                                        allowDetailAutofocus = inPane && !(chipsFocused && chips.size > 1),
                                        contentFocusRequesters = contentFocus,
                                        experienceModeViewModel = experienceModeViewModel,
                                        integrationSection = integrationSection,
                                        onSelectIntegrationSection = { section ->
                                            if (section != IntegrationSettingsSection.Hub) integrationHubReturn = section
                                            integrationSection = section
                                            handFocus(PaneTarget.Content(SettingsCategory.INTEGRATION), true)
                                        },
                                        onIntegrationSectionBack = {
                                            integrationSection = IntegrationSettingsSection.Hub
                                            handFocus(PaneTarget.Content(SettingsCategory.INTEGRATION), true)
                                        },
                                        qualityRulesTrip = qualityRulesTrip,
                                        onOpenConnectedServices = {
                                            qualityRulesTrip = QualityRulesTrip.Out
                                            handFocus(PaneTarget.Content(SettingsCategory.PLAYBACK), true)
                                        },
                                        onCloseQualityRules = {
                                            qualityRulesTrip = QualityRulesTrip.Back
                                            handFocus(PaneTarget.Content(SettingsCategory.PLAYBACK), true)
                                        },
                                        atmosphereTrip = atmosphereTrip,
                                        detailHasFocus = paneHasFocus,
                                        onOpenAtmosphere = {
                                            atmosphereTrip = AtmosphereTrip.Out
                                            handFocus(PaneTarget.Content(SettingsCategory.APPEARANCE), true)
                                        },
                                        onCloseAtmosphere = {
                                            atmosphereTrip = AtmosphereTrip.Back
                                            handFocus(PaneTarget.Content(SettingsCategory.APPEARANCE), true)
                                        },
                                        integrationHubReturnSection = integrationHubReturn,
                                        integrationHubFocusRequester = hubFocus,
                                        integrationDebridFocusRequester = debridFocus,
                                        integrationUsenetFocusRequester = usenetFocus,
                                        integrationTmdbFocusRequester = tmdbFocus,
                                        integrationMdbListFocusRequester = mdbListFocus,
                                        integrationAnimeSkipFocusRequester = animeSkipFocus,
                                        onNavigateToManageProfiles = onNavigateToManageProfiles,
                                        onNavigateToAddons = onNavigateToAddons,
                                        onNavigateToPlugins = onNavigateToPlugins,
                                        onNavigateToScoutTaste = onNavigateToScoutTaste,
                                        onNavigateToScoutRoute = onNavigateToScoutRoute,
                                        onNavigateToWatchParty = onNavigateToWatchParty,
                                        onNavigateToAuthQrSignIn = onNavigateToAuthQrSignIn,
                                        onNavigateToSupportersContributors = onNavigateToSupportersContributors,
                                        onNavigateToLicensesAttributions = onNavigateToLicensesAttributions,
                                        returnToSearch = returnToSearch,
                                        searchPane = { requester ->
                                            SettingsSearchContent(
                                                query = searchQuery,
                                                onQueryChange = {
                                                    searchQuery = it
                                                    searchReturnKey = null
                                                },
                                                visibleCategories = visible,
                                                isEssentialMode = essential,
                                                simklConnected = simklConnected,
                                                listState = searchListState,
                                                returnKey = searchReturnKey,
                                                initialFocusRequester = requester,
                                                onOpen = openSearchResult
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (jumpUnavailable) {
                NuvioNoticePill(
                    text = stringResource(R.string.settings_search_unavailable),
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = sc.d(40)),
                    maxLines = 2
                )
            }
        }
    }
}

/** Le nom qu'Arc donne a chacune de ses pages : c'est le libelle de son onglet. */
@Composable
private fun categoryLabel(category: SettingsCategory): String = stringResource(
    when (category) {
        SettingsCategory.SEARCH -> R.string.settings_search_rail
        SettingsCategory.ACCOUNT -> R.string.settings_account
        SettingsCategory.PROFILES -> R.string.settings_profiles
        SettingsCategory.APPEARANCE -> R.string.appearance_title
        SettingsCategory.LAYOUT -> R.string.settings_layout
        SettingsCategory.CONTENT_DISCOVERY -> R.string.settings_content_discovery
        SettingsCategory.PLAYBACK -> R.string.settings_playback
        SettingsCategory.SCOUT -> R.string.scout_title
        SettingsCategory.INTEGRATION -> R.string.settings_integration
        SettingsCategory.TRACKING -> R.string.settings_tracking_title
        SettingsCategory.ADVANCED -> R.string.settings_advanced
        SettingsCategory.BACKUP -> R.string.backup_title
        SettingsCategory.REPORT -> R.string.report_panel_title
        SettingsCategory.ABOUT -> R.string.about_title
        SettingsCategory.DEBUG -> R.string.settings_debug
        SettingsCategory.EXPERIENCE -> R.string.settings_experience
    }
)

/**
 * Une entree du rail : 342 x 72, rayon 18, icone 34 a 43 du bord, libelle en 27.
 * En focus : fond dore sombre, bordure claire et halo (c'est « General » sur la maquette).
 * Choisie mais sans le focus (on est dans le panneau) : un voile d'accent et un lisere.
 */
@Composable
private fun RailItem(
    sc: IrisScale,
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(18))
    val base = Color(0xFF15120D)
    Row(
        modifier
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .irisFocusable(onClick)
            .width(sc.d(342)).height(sc.d(72))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(18), sc.d(22))
            .clip(shape)
            .then(
                when {
                    focused -> Modifier.background(
                        Brush.verticalGradient(listOf(lerp(base, theme.accent, .36f), lerp(base, theme.accentDark, .14f)))
                    )
                    selected -> Modifier.background(theme.accent.copy(alpha = .12f))
                    else -> Modifier
                }
            )
            .border(
                sc.d(if (focused) 3f else if (selected) 1.5f else 0f) * theme.border,
                when {
                    focused -> theme.focusBorder
                    selected -> theme.accent.copy(alpha = .45f)
                    else -> Color.Transparent
                },
                shape
            )
            .padding(start = sc.d(43), end = sc.d(16)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(sc.d(34)), tint = IrisColors.t1)
        Spacer(Modifier.width(sc.d(32)))
        Text(
            label, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(27),
            fontWeight = if (focused || selected) FontWeight.SemiBold else FontWeight.Normal,
            letterSpacing = sc.s(0), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis
        )
    }
}

/** Un onglet du panneau : hauteur 54, texte 22. Le focus le choisit, OK entre dans sa page. */
@Composable
private fun Chip(
    sc: IrisScale,
    label: String,
    selected: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(27))
    Box(
        modifier
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .irisFocusable(onClick)
            .height(sc.d(54))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(27), sc.d(18))
            .clip(shape)
            .background(if (selected) theme.accent.copy(alpha = .16f) else Color(0xFF111111).copy(alpha = .92f))
            .border(
                sc.d(if (focused) 3f else 1.5f) * theme.border,
                when {
                    focused -> theme.focusBorder
                    selected -> theme.accent.copy(alpha = .6f)
                    else -> Color.White.copy(alpha = .09f)
                },
                shape
            )
            .padding(horizontal = sc.d(28)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label, color = if (selected) theme.accentLight else IrisColors.t1, fontFamily = IrisFont,
            fontSize = sc.s(22), fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            letterSpacing = sc.s(0), maxLines = 1, softWrap = false
        )
    }
}

/**
 * La pastille d'etat : le reseau, et la version REELLE de l'application. Le reseau est lu une
 * fois a l'ouverture de la page -- pas de verification continue.
 */
@Composable
private fun StatusPill(sc: IrisScale, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val online = remember {
        runCatching {
            val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            manager.getNetworkCapabilities(manager.activeNetwork)
                ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        }.getOrDefault(false)
    }
    val shape = RoundedCornerShape(sc.d(22))
    Row(
        modifier.height(sc.d(68)).clip(shape).background(Color(0xFF101010).copy(alpha = .9f))
            .border(sc.d(1.5f), Color.White.copy(alpha = .08f), shape)
            .padding(horizontal = sc.d(30)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(IrisIcons.Wifi, null, Modifier.size(sc.d(30)), tint = if (online) IrisColors.t1 else IrisColors.t3)
        Spacer(Modifier.width(sc.d(16)))
        Text(
            stringResource(if (online) R.string.iris_settings_online else R.string.iris_settings_offline),
            color = if (online) IrisColors.t1 else IrisColors.t3, fontFamily = IrisFont, fontSize = sc.s(23),
            fontWeight = FontWeight.Medium, letterSpacing = sc.s(0), maxLines = 1, softWrap = false
        )
        Spacer(Modifier.width(sc.d(26)))
        Box(Modifier.width(sc.d(1.5f)).height(sc.d(28)).background(Color.White.copy(alpha = .16f)))
        Spacer(Modifier.width(sc.d(26)))
        Text(
            "v" + BuildConfig.VERSION_NAME,
            color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(22),
            fontWeight = FontWeight.Normal, letterSpacing = sc.s(0), maxLines = 1, softWrap = false
        )
    }
}
