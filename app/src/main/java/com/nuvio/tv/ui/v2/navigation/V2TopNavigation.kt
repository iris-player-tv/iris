package com.nuvio.tv.ui.v2.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nuvio.tv.DrawerItem
import com.nuvio.tv.LocalContentFocusRequester
import com.nuvio.tv.LocalSidebarExpanded
import com.nuvio.tv.R
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.iris.IrisText
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.IrisWordmark
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.irisFocusProgress
import com.nuvio.tv.ui.iris.irisFocusable
import com.nuvio.tv.ui.iris.irisHalo
import com.nuvio.tv.ui.iris.s
import com.nuvio.tv.ui.navigation.Screen
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.util.rememberRawSvgPainter
import com.nuvio.tv.ui.v2.components.AvatarModel
import com.nuvio.tv.ui.v2.components.NuvioAvatar

val LocalV2TopChrome = staticCompositionLocalOf { false }

/** Les pages dessinees par Iris : leur image passe SOUS la barre, elles n'ont donc aucun retrait. */
private val irisFullBleedRoutes = setOf(
    Screen.Home.route, Screen.IrisUniverses.route, Screen.IrisLive.route, Screen.IrisPreview.route,
    Screen.Library.route
)

/** L'ordre de la maquette : Accueil, Recherche, Univers, Bibliothèque, Live. */
private val irisTabOrder = listOf(
    Screen.Home.route, Screen.Search.route, Screen.IrisUniverses.route,
    Screen.Library.route, Screen.IrisLive.route
)

/**
 * LA NAVIGATION GLOBALE D'IRIS (maquette 01, decision v1.2).
 *
 * Mesures en pixels du referentiel 1920 x 1080 : barre a y = 20, marges 68, hauteur 64 ;
 * logo, puis cinq onglets (icone 32 + libelle 24/500) ; a droite l'engrenage des parametres,
 * l'avatar du profil et l'heure. L'onglet courant est une pilule (bordure d'accent) ; l'onglet
 * en focus porte la bordure claire et le halo, comme tout le reste d'Iris.
 *
 * Les Parametres ne sont PAS un onglet : c'est le bouton engrenage. Les destinations d'Arc
 * que l'utilisateur a activees (Calendrier, Decouvrir, Scout) restent accessibles, a la suite
 * des cinq onglets -- on ne retire aucune fonction.
 *
 * Le graphe de navigation, le retour, la restauration du focus : c'est le code d'Arc, intact.
 */
@Composable
fun V2TopNavigation(
    navigationContent: @Composable (Boolean) -> Unit,
    currentRoute: String?,
    rootRoutes: Set<String>,
    items: List<DrawerItem>,
    selectedRoute: String?,
    profile: AvatarModel?,
    onNavigate: (String) -> Unit,
    onSwitchProfile: () -> Unit,
    onExit: () -> Unit
) {
    // L'accueil de demonstration porte la meme barre que le vrai : c'est le meme ecran.
    val demo = currentRoute == Screen.IrisPreview.route
    // La fiche porte la barre (maquette 02), sauf quand elle dit le contraire : bande-annonce en
    // plein ecran, ou page descendue sous le hero.
    val detail = currentRoute == Screen.Detail.route
    // La page des sources la porte aussi (maquettes 09 et 10), quand c'est bien elle qui est affichee.
    val sources = currentRoute == Screen.Stream.route
    // Les parametres ont leur propre rail (maquette 13) : la barre n'y est pas, Retour en sort.
    val settingsPage = currentRoute == Screen.Settings.route
    val visible = !settingsPage && (demo || currentRoute in rootRoutes || currentRoute == Screen.Calendar.route ||
        (detail && com.nuvio.tv.ui.iris.IrisDetailChrome.navAllowed) ||
        (sources && com.nuvio.tv.ui.iris.IrisDetailChrome.sourcesNav))
    // Le calendrier s'ouvre depuis la bibliotheque : c'est elle qui reste allumee.
    val shownRoute = when {
        demo -> Screen.Home.route
        // Sur une fiche, aucun onglet n'est « la page courante ».
        detail || sources -> null
        currentRoute == Screen.Calendar.route -> Screen.Library.route
        else -> selectedRoute
    }
    val contentFocus = remember { FocusRequester() }
    val routes = items.map { it.route }
    val routeFocus = remember(routes) { routes.associateWith { FocusRequester() } }
    var lastRoute by remember { mutableStateOf(selectedRoute) }
    var navFocused by remember { mutableStateOf(false) }
    var returnToContent by remember { mutableStateOf(false) }
    val entryFocus = routeFocus[lastRoute?.takeIf { it != Screen.Calendar.route }] ?: routeFocus[shownRoute] ?: routeFocus.values.first()

    // Destination BackHandlers are composed later and retain priority for sheets/settings.
    // Sur une fiche, Retour revient en arriere : c'est la fiche (ou le graphe) qui le traite.
    BackHandler(enabled = visible && !detail && !sources) {
        if (navFocused) onExit() else entryFocus.requestFocus()
    }
    // En quittant les parametres par Retour, la page retrouvee reprend le focus, comme apres
    // un choix dans la barre.
    var wasOnSettings by remember { mutableStateOf(false) }
    LaunchedEffect(currentRoute) {
        if (wasOnSettings && !settingsPage && currentRoute in rootRoutes) returnToContent = true
        wasOnSettings = settingsPage
    }
    LaunchedEffect(returnToContent, currentRoute) {
        if (returnToContent) {
            repeat(2) { withFrameNanos { } }
            contentFocus.requestFocus()
            returnToContent = false
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sc = com.nuvio.tv.ui.iris.rememberIrisScale(maxWidth.value, maxHeight.value)
        val fullBleed = detail || sources || currentRoute in irisFullBleedRoutes
        Box(Modifier.fillMaxSize().padding(top = if (visible && !fullBleed) sc.d(104) else sc.d(0))
            .focusRequester(contentFocus).focusRestorer()
            .focusProperties {
                this.onExit = {
                    if (visible && requestedFocusDirection == FocusDirection.Up) entryFocus.requestFocus()
                }
            }.focusGroup()) {
            CompositionLocalProvider(LocalContentFocusRequester provides contentFocus,
                LocalSidebarExpanded provides navFocused,
                LocalV2TopChrome provides visible) {
                navigationContent(true)
            }
        }
        if (visible) {
            // Sur une page d'Arc, un voile garde la barre lisible. Les pages d'Iris posent le leur.
            if (!fullBleed) {
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(sc.d(150))
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .7f), Color.Transparent))))
            }
            val tabs = remember(items) {
                val byRoute = items.associateBy { it.route }
                irisTabOrder.mapNotNull { byRoute[it] } +
                    items.filter { it.route !in irisTabOrder && it.route != Screen.Settings.route && it.route != Screen.Calendar.route }
            }
            val settings = remember(items) { items.firstOrNull { it.route == Screen.Settings.route } }
            IrisText {
            Row(
                Modifier.fillMaxWidth().offset(y = sc.d(20)).padding(horizontal = sc.d(68)).height(sc.d(64))
                    .onFocusChanged { navFocused = it.hasFocus }.focusGroup(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IrisWordmark(sc)
                Spacer(Modifier.width(sc.d(36)))
                // Les onglets prennent la place restante et defilent s'ils sont trop nombreux
                // (Calendrier, Decouvrir et Scout actives ensemble) : l'engrenage, l'avatar et
                // l'heure gardent toujours leur place a droite.
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                tabs.forEach { item ->
                    IrisNavTab(
                        sc = sc,
                        label = irisTabLabel(item),
                        icon = irisTabIcon(item.route) ?: item.icon,
                        iconRes = item.iconRes,
                        selected = item.route == shownRoute,
                        onFocused = { lastRoute = item.route },
                        onClick = {
                            onNavigate(item.route)
                            returnToContent = true
                        },
                        modifier = Modifier.focusRequester(routeFocus.getValue(item.route))
                            .focusProperties { down = contentFocus }
                    )
                    Spacer(Modifier.width(sc.d(12)))
                }
                }
                Spacer(Modifier.width(sc.d(26)))
                if (settings != null) {
                    IrisNavRound(
                        sc = sc,
                        selected = settings.route == shownRoute,
                        onFocused = { lastRoute = settings.route },
                        onClick = {
                            onNavigate(settings.route)
                            returnToContent = true
                        },
                        modifier = Modifier.focusRequester(routeFocus.getValue(settings.route))
                            .focusProperties { down = contentFocus }
                    ) { tint -> Icon(IrisIcons.Settings, stringResource(R.string.nav_settings), Modifier.size(sc.d(26)), tint = tint) }
                    Spacer(Modifier.width(sc.d(26)))
                }
                if (profile != null) {
                    IrisNavRound(
                        sc = sc,
                        selected = false,
                        onFocused = {},
                        onClick = onSwitchProfile,
                        modifier = Modifier.focusProperties { down = contentFocus }
                    ) { NuvioAvatar(profile, sc.d(44), description = profile.name) }
                    Spacer(Modifier.width(sc.d(26)))
                }
                // L'heure se reveille a la minute ronde suivante, pas toutes les secondes.
                var maintenant by remember { mutableStateOf(java.time.LocalTime.now()) }
                LaunchedEffect(Unit) {
                    while (true) {
                        val t = java.time.LocalTime.now()
                        maintenant = t
                        kotlinx.coroutines.delay(
                            ((60 - t.second) * 1000L - t.nano / 1_000_000L).coerceAtLeast(1_000L)
                        )
                    }
                }
                Text(
                    maintenant.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")),
                    color = IrisColors.t2,
                    fontFamily = IrisFont,
                    fontSize = sc.s(24),
                    fontWeight = FontWeight.Medium
                )
            }
            }
        }
    }
}

@Composable
private fun irisTabLabel(item: DrawerItem): String = when (item.route) {
    Screen.Home.route -> stringResource(R.string.iris_nav_home)
    Screen.Search.route -> stringResource(R.string.iris_nav_search)
    Screen.IrisUniverses.route -> stringResource(R.string.iris_nav_universes)
    Screen.Library.route -> stringResource(R.string.iris_nav_library)
    Screen.IrisLive.route -> stringResource(R.string.iris_nav_live)
    else -> item.label
}

private fun irisTabIcon(route: String): ImageVector? = when (route) {
    Screen.Home.route -> IrisIcons.Home
    Screen.Search.route -> IrisIcons.Search
    Screen.IrisUniverses.route -> IrisIcons.Layers
    Screen.Library.route -> IrisIcons.Bookmark
    Screen.IrisLive.route -> IrisIcons.Live
    else -> null
}

/**
 * Un onglet : icone 30 au trait, libelle 24. L'onglet courant est une PILULE complete (rayon
 * = demi-hauteur), bordure d'accent, libelle blanc en 600 ; les autres sont en gris clair.
 * Mesure sur la maquette : le libelle courant n'est PAS dore, et les autres ne sont pas gris
 * moyen -- c'est ce qui donnait a la barre un air eteint.
 */
@Composable
private fun IrisNavTab(
    sc: IrisScale,
    label: String,
    icon: ImageVector?,
    iconRes: Int?,
    selected: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val isSelected = selected
    val shape = RoundedCornerShape(percent = 50)
    val content = if (focused || selected) IrisColors.t1 else Color(0xFFD9D9D9)
    Row(
        modifier
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .irisFocusable(onClick)
            .semantics { this.selected = isSelected }
            .graphicsLayer { val s = 1f + 0.02f * p; scaleX = s; scaleY = s }
            .height(sc.d(60))
            // L'onglet courant garde un halo discret au repos : la pilule de la maquette luit.
            .irisHalo(theme.accent, { theme.halo * (if (isSelected) 0.35f + 0.65f * p else p) }, sc.d(30), sc.d(16))
            .clip(shape)
            .then(if (selected || focused) Modifier.background(Color(0xFF0C0A08).copy(alpha = .62f)) else Modifier)
            .then(
                when {
                    focused -> Modifier.border(sc.d(3) * theme.border, theme.focusBorder, shape)
                    selected -> Modifier.border(sc.d(2) * theme.border, theme.accent.copy(alpha = .8f), shape)
                    else -> Modifier
                }
            )
            .padding(horizontal = sc.d(30)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            icon != null -> Icon(icon, null, Modifier.size(sc.d(32)), tint = content)
            iconRes != null -> Icon(rememberRawSvgPainter(iconRes, sc.d(32)), null, Modifier.size(sc.d(32)), tint = content)
        }
        Spacer(Modifier.width(sc.d(16)))
        Text(label, color = content, fontFamily = IrisFont, fontSize = sc.s(24),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1, softWrap = false)
    }
}

/** Un bouton rond de 48 : l'engrenage, l'avatar. */
@Composable
private fun IrisNavRound(
    sc: IrisScale,
    selected: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier,
    content: @Composable (Color) -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    Box(
        modifier
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .irisFocusable(onClick)
            .graphicsLayer { val s = 1f + 0.04f * p; scaleX = s; scaleY = s }
            .size(sc.d(48))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(24), sc.d(18))
            .clip(CircleShape)
            .background(Color(0xFF2A2A2A))
            .border(
                sc.d(if (focused) 3 else 2),
                when {
                    focused -> theme.focusBorder
                    selected -> theme.accent.copy(alpha = .55f)
                    else -> Color(0xFF3F3F3F)
                },
                CircleShape
            ),
        contentAlignment = Alignment.Center
    ) { content(if (selected && !focused) theme.accent else Color(0xFFCFCFCF)) }
}
