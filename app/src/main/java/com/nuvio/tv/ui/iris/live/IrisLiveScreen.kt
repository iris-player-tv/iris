package com.nuvio.tv.ui.iris.live

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.ui.iris.IrisButton
import com.nuvio.tv.ui.iris.IrisCard
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.IrisText
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.irisFocusProgress
import com.nuvio.tv.ui.iris.irisFocusable
import com.nuvio.tv.ui.iris.irisHalo
import com.nuvio.tv.ui.iris.rememberIrisScale
import com.nuvio.tv.ui.iris.s
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.delay

/**
 * LE LIVE D'IRIS (maquette 14, specification 14-live.md).
 *
 * Le grand evenement en haut, la rangee des chaines, puis « A ne pas manquer ». Tout vient de
 * l'addon du Live tel qu'il repond : nom, ligue, heure de debut, chaine et logos ne sont
 * affiches que s'ils sont dans la reponse. Les horaires de fin et l'emission en cours viennent
 * du guide des programmes (IrisEpg), jamais devines ; pas de badge « en direct » repete sur
 * les chaines (24/7 ne prouve pas que le flux repond).
 *
 * OK lance le flux tout de suite ; s'il ne vient pas, un message le dit.
 */
@Composable
fun IrisLiveScreen(
    onPlay: (IrisLivePlay.Ready) -> Unit,
    onOpenDetail: (id: String, type: String) -> Unit,
    onSeeAllChannels: (catalogId: String, addonId: String, type: String) -> Unit,
    onManage: () -> Unit,
    viewModel: IrisLiveViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playing by viewModel.playing.collectAsStateWithLifecycle()
    val art by viewModel.art.collectAsStateWithLifecycle()
    val channelList by viewModel.channelList.collectAsStateWithLifecycle()
    val guide by viewModel.guide.collectAsStateWithLifecycle()
    val onAir by viewModel.onAir.collectAsStateWithLifecycle()
    val guideArt by viewModel.guideArt.collectAsStateWithLifecycle()
    val now by viewModel.clock.collectAsStateWithLifecycle()
    // « Toutes les chaines » (maquette B) s'ouvre DANS le Live : Retour y revient.
    var showGuide by rememberSaveable { mutableStateOf(false) }
    var failed by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(failed) {
        if (failed != null) {
            delay(FAILED_MESSAGE_MS)
            failed = null
        }
    }
    val play: (MetaPreview) -> Unit = { item ->
        viewModel.play(item) { result ->
            when (result) {
                is IrisLivePlay.Ready -> onPlay(result)
                is IrisLivePlay.Failed -> failed = liveName(result.item.name)
            }
        }
    }

    // La commande vocale (« Mets TF1 ») : la chaine part des que la liste est la.
    val asked by com.nuvio.tv.ui.iris.voice.IrisVoice.pendingChannel.collectAsStateWithLifecycle()
    LaunchedEffect(asked, channelList, state.channelsSource) {
        val id = asked ?: return@LaunchedEffect
        if (state.channelsSource == null) return@LaunchedEffect
        val channel = channelList.firstOrNull { c -> c.variants.any { it.id == id } } ?: return@LaunchedEffect
        com.nuvio.tv.ui.iris.voice.IrisVoice.pendingChannel.value = null
        play(channel.item)
    }

    IrisText {
        BoxWithConstraints(Modifier.fillMaxSize().background(IrisColors.bg)) {
            val sc = rememberIrisScale(maxWidth.value, maxHeight.value)
            when {
                // Avant que les addons soient connus, on montre deja les chaines gardees sur la box.
                !state.ready && channelList.isEmpty() -> Unit
                state.ready && state.addon == null -> NoSource(sc, onManage)
                showGuide && channelList.isNotEmpty() -> Box(Modifier.fillMaxSize()) {
                    IrisChannelsGuide(sc, channelList, guide, now, playing, onPlay = play, onBack = { showGuide = false })
                    failed?.let { name -> FailedToast(sc, name, Modifier.align(Alignment.BottomCenter)) }
                }
                else -> {
                    val events = remember(state.events.items) { sortEvents(state.events.items.orEmpty()) }
                    // En haut, l'evenement le plus parlant : un vrai match avec sa ligue, du foot de
                    // preference ; a egalite, l'ordre (en cours, puis heure de debut).
                    // Un match diffuse sur une chaine francaise du guide passe devant : c'est lui qu'on
                    // peut regarder, et le guide en donne le visuel officiel (1920x1080).
                    val hero = remember(events, onAir, guideArt) {
                        events.maxByOrNull { e ->
                            val aired = onAir[e.id]
                            heroScore(e) + when {
                                aired?.programme?.image != null -> 20
                                guideArt[e.id]?.image != null -> 15
                                aired != null -> 10
                                else -> 0
                            }
                        }
                    }
                    val others = events.filter { it !== hero }
                    val heroImage = hero?.let(::liveImage)
                    val guideImage = hero?.let { onAir[it.id]?.programme?.image ?: guideArt[it.id]?.image }

                    // Le visuel de la chaine qui diffuse le match (maquette A) : plein cadre, fondu a
                    // gauche sous le texte et en bas vers les rangees.
                    if (guideImage != null) {
                        Box(Modifier.align(Alignment.TopStart).fillMaxWidth().height(sc.d(660))) {
                            Crossfade(guideImage, animationSpec = tween(500), label = "liveHeroGuide") { url ->
                                AsyncImage(
                                    model = url, contentDescription = null, contentScale = ContentScale.Crop,
                                    alignment = BiasAlignment(0f, -0.4f), modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                                0f to IrisColors.bg, .28f to IrisColors.bg.copy(alpha = .92f),
                                .6f to IrisColors.bg.copy(alpha = .35f), .8f to Color.Transparent
                            )))
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                                .6f to Color.Transparent, 1f to IrisColors.bg
                            )))
                        }
                    }

                    // Sans visuel du guide : en haut a droite, fondu vers le noir comme sur l'accueil.
                    // Il commence SOUS la barre : l'image de la source porte son propre « LIVE » en
                    // haut a droite, qui passait sous l'horloge ; et son heure en bas est fondue.
                    // Les photos des deux equipes (TheSportsDB) quand on les a ; sinon l'image de la source.
                    val heroArt = hero?.let { art[it.id] }
                    // Sans image du guide : la scene « VS » (maquette C) aux couleurs des deux equipes,
                    // ou autour du logo de la competition ; l'ancien visuel seulement si on n'a rien.
                    val heroLeagueLogo = hero?.let { LiveFacts.of(it).leagueLogo }
                    val heroTeams = hero?.let { liveTeams(it.name) }
                    val versus = guideImage == null && hero != null && (
                        heroTeams != null || heroArt?.leagueBadge != null || heroLeagueLogo != null
                        )
                    if (versus) {
                        Box(Modifier.align(Alignment.TopStart).fillMaxWidth().height(sc.d(660))) {
                            IrisLiveVersus(
                                sc, heroArt, heroTeams?.first, heroTeams?.second, heroLeagueLogo,
                                Modifier.offset(x = sc.d(640))
                            )
                            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                                0f to IrisColors.bg, .33f to IrisColors.bg, .40f to IrisColors.bg.copy(alpha = .85f),
                                .58f to Color.Transparent
                            )))
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                                0f to IrisColors.bg.copy(alpha = .6f), .16f to Color.Transparent,
                                .78f to Color.Transparent, 1f to IrisColors.bg
                            )))
                        }
                    }
                    val photos = if (guideImage != null || versus) emptyList() else listOfNotNull(heroArt?.homeFanart, heroArt?.awayFanart)
                        .ifEmpty { listOfNotNull(heroImage?.takeIf { it.isNotBlank() }) }
                    if (photos.isNotEmpty()) {
                        Box(Modifier.align(Alignment.TopEnd).padding(top = sc.d(96)).width(sc.d(1000)).height(sc.d(520))) {
                            Crossfade(photos, animationSpec = tween(500), label = "liveHero") { shown ->
                                Box(Modifier.fillMaxSize()) {
                                    Row(Modifier.fillMaxSize()) {
                                        shown.forEach { url ->
                                            AsyncImage(
                                                model = url, contentDescription = null, contentScale = ContentScale.Crop,
                                                modifier = Modifier.weight(1f).fillMaxHeight()
                                            )
                                        }
                                    }
                                    // La couture entre les deux photos, fondue.
                                    if (shown.size == 2) Box(
                                        Modifier.align(Alignment.Center).width(sc.d(180)).fillMaxHeight()
                                            .background(Brush.horizontalGradient(
                                                0f to Color.Transparent, .5f to IrisColors.bg.copy(alpha = .6f), 1f to Color.Transparent
                                            ))
                                    )
                                }
                            }
                            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                                0f to IrisColors.bg, .35f to IrisColors.bg.copy(alpha = .55f), 1f to Color.Transparent
                            )))
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                                0f to IrisColors.bg.copy(alpha = .35f), .25f to Color.Transparent,
                                .62f to IrisColors.bg.copy(alpha = .55f), .85f to IrisColors.bg, 1f to IrisColors.bg
                            )))
                        }
                    }

                    Column(Modifier.fillMaxSize().padding(top = sc.d(124))) {
                        Box(Modifier.height(sc.d(446)).fillMaxWidth().padding(start = sc.d(80))) {
                            when {
                                hero != null -> {
                                    // Le match retrouve dans le guide : on le lance sur la chaine francaise.
                                    val aired = onAir[hero.id]
                                    Hero(
                                        sc, hero, aired, now,
                                        playing == hero.id || (aired != null && playing == aired.channel.item.id),
                                        { play(aired?.channel?.item ?: hero) },
                                        { onOpenDetail(hero.id, hero.apiType) }
                                    )
                                }
                                state.events.items == null -> Unit
                                else -> Message(
                                    sc,
                                    stringResource(if (state.events.failed) R.string.iris_live_events_error else R.string.iris_live_events_none),
                                    stringResource(R.string.iris_live_events_hint)
                                )
                            }
                        }

                        // Les chaines : un acces rapide. La page rangee par theme s'ouvre par la PREMIERE
                        // carte de la rangee : le petit lien a droite du titre etait introuvable a la croix.
                        RowHeader(sc, stringResource(R.string.iris_live_channels), null)
                        val loaded = state.channels.items
                        val channels = channelList
                        when {
                            // Pas encore la, ou en train d'etre rangees : rien, surtout pas « aucune chaine ».
                            channels.isEmpty() && (loaded == null || loaded.isNotEmpty()) -> Spacer(Modifier.height(sc.d(216)))
                            channels.isEmpty() -> Box(Modifier.height(sc.d(216)).padding(start = sc.d(80))) {
                                Message(
                                    sc,
                                    stringResource(if (state.channels.failed) R.string.iris_live_channels_error else R.string.iris_live_channels_none),
                                    null
                                )
                            }
                            else -> LazyRow(
                                contentPadding = PaddingValues(start = sc.d(52), end = sc.d(52), top = sc.d(10), bottom = sc.d(10)),
                                horizontalArrangement = Arrangement.spacedBy(sc.d(16))
                            ) {
                                item(key = "all-channels") { AllChannelsCard(sc, channels.size) { showGuide = true } }
                                items(channels, key = { "c:" + it.item.id }) { channel ->
                                    ChannelCard(sc, channel, guide[channel.item.id], now, playing == channel.item.id) { play(channel.item) }
                                }
                            }
                        }

                        if (others.isNotEmpty()) {
                            Spacer(Modifier.height(sc.d(22)))
                            RowHeader(sc, stringResource(R.string.iris_live_upcoming), null)
                            LazyRow(
                                contentPadding = PaddingValues(start = sc.d(44), end = sc.d(44), top = sc.d(10), bottom = sc.d(10)),
                                horizontalArrangement = Arrangement.spacedBy(sc.d(32))
                            ) {
                                items(others, key = { "e:" + it.id }) { event ->
                                    val aired = onAir[event.id]
                                    val busy = playing == event.id || (aired != null && playing == aired.channel.item.id)
                                    EventCard(sc, event, art[event.id], aired, busy) { play(aired?.channel?.item ?: event) }
                                }
                            }
                        }
                    }

                    failed?.let { name -> FailedToast(sc, name, Modifier.align(Alignment.BottomCenter)) }
                }
            }
        }
    }
}

/** « TF1 ne repond pas pour l'instant. » */
@Composable
private fun FailedToast(sc: IrisScale, name: String, modifier: Modifier) {
    Box(
        modifier.padding(bottom = sc.d(40))
            .clip(RoundedCornerShape(sc.d(16)))
            .background(IrisColors.card)
            .border(sc.d(1), IrisColors.border, RoundedCornerShape(sc.d(16)))
            .padding(horizontal = sc.d(28), vertical = sc.d(16))
    ) {
        Text(
            stringResource(R.string.iris_live_play_failed, name), color = IrisColors.t1,
            fontFamily = IrisFont, fontSize = sc.s(22), letterSpacing = sc.s(0), maxLines = 1
        )
    }
}

/** Le haut de la maquette : statut, competition, match, heure, chaine, deux boutons. */
@Composable
private fun Hero(
    sc: IrisScale,
    event: MetaPreview,
    aired: IrisEventOnAir?,
    now: Long,
    loading: Boolean,
    onPlay: () -> Unit,
    onDetails: () -> Unit
) {
    val facts = remember(event) { LiveFacts.of(event) }
    val name = liveName(event.name)
    Column {
        if (facts.live) {
            LivePill(sc)
            Spacer(Modifier.height(sc.d(18)))
        }
        Text(
            facts.league ?: name, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(60),
            fontWeight = FontWeight.Bold, letterSpacing = sc.s(-1), maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(sc.d(1000))
        )
        if (facts.league != null) {
            Text(
                name, color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(34),
                letterSpacing = sc.s(0), maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(sc.d(1000))
            )
        }
        Spacer(Modifier.height(sc.d(if (aired != null) 20 else 26)))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (facts.leagueLogo != null) {
                AsyncImage(
                    model = facts.leagueLogo, contentDescription = null, contentScale = ContentScale.Fit,
                    modifier = Modifier.size(sc.d(96))
                )
                Spacer(Modifier.width(sc.d(26)))
                Box(Modifier.width(sc.d(1)).height(sc.d(84)).background(Color.White.copy(alpha = .18f)))
                Spacer(Modifier.width(sc.d(26)))
            }
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Retrouve dans le guide : les vrais horaires et la vraie chaine.
                    val start = if (aired != null) timeRange(aired.programme) else startTime(event)
                    if (start != null) {
                        Text(
                            start, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(30),
                            letterSpacing = sc.s(0), maxLines = 1
                        )
                        Spacer(Modifier.width(sc.d(26)))
                    }
                    val logoUrl = aired?.let { channelLogo(it.channel.item) } ?: facts.channelLogo
                    if (logoUrl != null) {
                        Box(
                            Modifier.clip(RoundedCornerShape(sc.d(10)))
                                .background(Color.White.copy(alpha = .08f))
                                .padding(horizontal = sc.d(14), vertical = sc.d(6))
                        ) {
                            AsyncImage(
                                model = logoUrl, contentDescription = aired?.channel?.name ?: facts.channel,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.height(sc.d(30)).width(sc.d(110))
                            )
                        }
                    }
                }
                val category = facts.category
                if (aired != null) {
                    Spacer(Modifier.height(sc.d(12)))
                    IrisLiveProgress(sc, progress(aired.programme, now), Modifier.width(sc.d(300)))
                    aired.next?.let { next ->
                        Spacer(Modifier.height(sc.d(10)))
                        Text(
                            stringResource(R.string.iris_live_next, hhmm(next.start), next.title), color = IrisColors.t3,
                            fontFamily = IrisFont, fontSize = sc.s(20), letterSpacing = sc.s(0), maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.width(sc.d(600))
                        )
                    }
                } else if (category != null) {
                    Spacer(Modifier.height(sc.d(12)))
                    Text(
                        category, color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(22),
                        letterSpacing = sc.s(0), maxLines = 1
                    )
                }
            }
        }
        val summary = aired?.programme?.description
        if (summary != null) {
            Spacer(Modifier.height(sc.d(14)))
            Text(
                summary, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(21), lineHeight = sc.s(28),
                letterSpacing = sc.s(0), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(sc.d(820))
            )
        }
        Spacer(Modifier.height(sc.d(if (aired != null) 22 else 34)))
        Row(horizontalArrangement = Arrangement.spacedBy(sc.d(22)), verticalAlignment = Alignment.CenterVertically) {
            IrisButton(
                sc,
                when {
                    loading -> stringResource(R.string.iris_live_opening)
                    aired != null -> stringResource(R.string.iris_live_watch_on, aired.channel.name)
                    else -> stringResource(R.string.iris_live_watch_now)
                },
                IrisIcons.Play, true, onClick = onPlay
            )
            IrisButton(sc, stringResource(R.string.iris_hero_details), IrisIcons.Info, false, onClick = onDetails)
        }
    }
}

/** Le statut que la source donne elle-meme (`releaseInfo` = LIVE). */
@Composable
private fun LivePill(sc: IrisScale) {
    val shape = RoundedCornerShape(sc.d(20))
    Row(
        Modifier.clip(shape).background(IrisColors.danger.copy(alpha = .16f))
            .border(sc.d(1.5f), IrisColors.danger, shape)
            .padding(horizontal = sc.d(16), vertical = sc.d(6)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(sc.d(10)).clip(CircleShape).background(IrisColors.danger))
        Spacer(Modifier.width(sc.d(10)))
        Text(
            stringResource(R.string.iris_live_now), color = IrisColors.t1, fontFamily = IrisFont,
            fontSize = sc.s(20), fontWeight = FontWeight.Medium, letterSpacing = sc.s(0), maxLines = 1
        )
    }
}

/** Le titre de rangee de la maquette 14 : un trait d'accent, le libelle, et « Voir toutes » a droite. */
@Composable
private fun RowHeader(sc: IrisScale, title: String, onSeeAll: (() -> Unit)?) {
    val theme = LocalIrisTheme.current
    Row(
        Modifier.fillMaxWidth().padding(start = sc.d(46), end = sc.d(52)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(sc.d(4)).height(sc.d(26)).background(theme.accent))
        Spacer(Modifier.width(sc.d(18)))
        Text(
            title, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(28),
            fontWeight = FontWeight.Medium, letterSpacing = sc.s(0), maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        if (onSeeAll != null) SeeAll(sc, onSeeAll)
    }
}

@Composable
private fun SeeAll(sc: IrisScale, onClick: () -> Unit) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(sc.d(12))
    Row(
        Modifier.onFocusChanged { focused = it.isFocused }
            .irisFocusable(onClick)
            .clip(shape)
            .border(sc.d(if (focused) 3f else 0f), if (focused) theme.focusBorder else Color.Transparent, shape)
            .padding(horizontal = sc.d(14), vertical = sc.d(6)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.iris_live_see_all_channels), color = if (focused) IrisColors.t1 else IrisColors.t2,
            fontFamily = IrisFont, fontSize = sc.s(20), letterSpacing = sc.s(0), maxLines = 1
        )
        Spacer(Modifier.width(sc.d(8)))
        Icon(IrisIcons.ChevronRight, null, Modifier.size(sc.d(20)), tint = if (focused) IrisColors.t1 else IrisColors.t2)
    }
}

/**
 * Une chaine (maquette A, validee le 16/12) : le logo, puis « numero · nom », l'emission en
 * cours, ses horaires et sa barre d'avancement. Sans guide pour cette chaine, le nom seul.
 * Pas de point rouge « en direct » : une chaine 24/7 n'est pas la preuve que son flux repond.
 */
@Composable
private fun ChannelCard(sc: IrisScale, channel: IrisChannel, guide: IrisNowNext?, now: Long, loading: Boolean, onClick: () -> Unit) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(14))
    val current = guide?.now
    Column(
        Modifier.onFocusChanged { focused = it.isFocused }
            .irisFocusable(onClick)
            .graphicsLayer { val s = 1f + 0.04f * p; scaleX = s; scaleY = s }
            .width(sc.d(218)).height(sc.d(196))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(14), sc.d(20))
            .clip(shape)
            .background(IrisColors.card)
            .border(sc.d(if (focused) 3f else 1f), if (focused) theme.focusBorder else IrisColors.cardBorder, shape)
            .padding(start = sc.d(16), end = sc.d(16), top = sc.d(14), bottom = sc.d(14))
    ) {
        ChannelLogo(sc, channel, Modifier.fillMaxWidth().height(sc.d(70)).padding(horizontal = sc.d(18)), sc.s(22))
        Spacer(Modifier.height(sc.d(10)))
        if (current != null) {
            Text(
                listOfNotNull(channel.number?.toString(), channel.name).joinToString(" · "), color = IrisColors.t3,
                fontFamily = IrisFont, fontSize = sc.s(15), letterSpacing = sc.s(0), maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                current.title, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(19),
                fontWeight = FontWeight.SemiBold, letterSpacing = sc.s(0), maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = sc.d(4))
            )
        } else {
            Text(
                channel.name, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(19),
                fontWeight = FontWeight.Medium, letterSpacing = sc.s(0), maxLines = 2, lineHeight = sc.s(24),
                overflow = TextOverflow.Ellipsis
            )
        }
        val sub = when {
            loading -> stringResource(R.string.iris_live_opening)
            current != null -> timeRange(current)
            else -> null
        }
        if (sub != null) {
            Text(
                sub, color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(16),
                letterSpacing = sc.s(0), maxLines = 1, modifier = Modifier.padding(top = sc.d(3))
            )
        }
        if (current != null) {
            Spacer(Modifier.weight(1f))
            IrisLiveProgress(sc, progress(current, now), Modifier.fillMaxWidth())
        }
    }
}

/**
 * La porte de « Toutes les chaines » : la premiere carte de la rangee, de la taille d'une chaine,
 * atteinte d'un seul « bas » depuis le hero. Icone et libelle dans l'accent, le nombre en dessous.
 */
@Composable
private fun AllChannelsCard(sc: IrisScale, count: Int, onClick: () -> Unit) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(14))
    Column(
        Modifier.onFocusChanged { focused = it.isFocused }
            .irisFocusable(onClick)
            .graphicsLayer { val s = 1f + 0.04f * p; scaleX = s; scaleY = s }
            .width(sc.d(218)).height(sc.d(196))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(14), sc.d(20))
            .clip(shape)
            .background(theme.accent.copy(alpha = .10f))
            .border(sc.d(if (focused) 3f else 1f), if (focused) theme.focusBorder else theme.accent.copy(alpha = .45f), shape)
            .padding(sc.d(18)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(IrisIcons.ListVideo, null, Modifier.size(sc.d(52)), tint = theme.accent)
        Spacer(Modifier.height(sc.d(16)))
        Text(
            stringResource(R.string.iris_live_all_channels), color = IrisColors.t1, fontFamily = IrisFont,
            fontSize = sc.s(21), fontWeight = FontWeight.SemiBold, letterSpacing = sc.s(0), maxLines = 1,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(sc.d(4)))
        Text(
            stringResource(R.string.iris_live_channel_count, count), color = IrisColors.t3, fontFamily = IrisFont,
            fontSize = sc.s(17), letterSpacing = sc.s(0), maxLines = 1, textAlign = TextAlign.Center
        )
    }
}

/** Une carte large de « A ne pas manquer » : logo, competition, match, heure ; le visuel a droite. */
@Composable
private fun EventCard(
    sc: IrisScale,
    event: MetaPreview,
    matchArt: IrisMatchArt?,
    aired: IrisEventOnAir?,
    loading: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalIrisTheme.current
    val facts = remember(event) { LiveFacts.of(event) }
    var focused by remember { mutableStateOf(false) }
    val p by irisFocusProgress(focused)
    val shape = RoundedCornerShape(sc.d(14))
    // Le visuel du match aux couleurs des deux equipes (TheSportsDB), sinon l'image de la source.
    val image = matchArt?.thumb ?: liveImage(event)
    Box(
        Modifier.onFocusChanged { focused = it.isFocused }
            .irisFocusable(onClick)
            .graphicsLayer { val s = 1f + 0.04f * p; scaleX = s; scaleY = s }
            .width(sc.d(594)).height(sc.d(154))
            .irisHalo(theme.accent, { theme.halo * p }, sc.d(14), sc.d(20))
            .clip(shape)
            .background(IrisColors.card)
            .border(sc.d(if (focused) 3f else 1f), if (focused) theme.focusBorder else IrisColors.cardBorder, shape)
    ) {
        if (!image.isNullOrBlank()) {
            Box(Modifier.align(Alignment.CenterEnd).width(sc.d(300)).fillMaxHeight()) {
                AsyncImage(model = image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to IrisColors.card, .55f to IrisColors.card.copy(alpha = .35f), 1f to Color.Transparent)))
            }
        }
        Row(Modifier.fillMaxSize().padding(horizontal = sc.d(26)), verticalAlignment = Alignment.CenterVertically) {
            val logo = facts.leagueLogo ?: matchArt?.homeBadge ?: facts.channelLogo
            if (logo != null) {
                AsyncImage(model = logo, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.size(sc.d(76)))
                Spacer(Modifier.width(sc.d(22)))
                Box(Modifier.width(sc.d(1)).height(sc.d(90)).background(Color.White.copy(alpha = .14f)))
                Spacer(Modifier.width(sc.d(22)))
            }
            Column(Modifier.width(sc.d(330))) {
                val name = liveName(event.name)
                Text(
                    facts.league ?: name, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(24),
                    fontWeight = FontWeight.SemiBold, letterSpacing = sc.s(0), maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                val second = if (facts.league != null) name else facts.category
                if (second != null) {
                    Spacer(Modifier.height(sc.d(4)))
                    Text(
                        second, color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(20),
                        letterSpacing = sc.s(0), maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                // Retrouve dans le guide : « 21:00 – 23:00 · beIN SPORTS 1 ».
                val start = if (aired != null) timeRange(aired.programme) + " · " + aired.channel.name else startTime(event)
                if (start != null || loading) {
                    Spacer(Modifier.height(sc.d(8)))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(IrisIcons.Clock, null, Modifier.size(sc.d(20)), tint = IrisColors.t2)
                        Spacer(Modifier.width(sc.d(8)))
                        Text(
                            if (loading) stringResource(R.string.iris_live_opening) else start.orEmpty(),
                            color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(20), letterSpacing = sc.s(0), maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Message(sc: IrisScale, title: String, hint: String?) {
    Column(Modifier.padding(top = sc.d(40))) {
        Text(
            title, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(30),
            fontWeight = FontWeight.SemiBold, letterSpacing = sc.s(0)
        )
        if (hint != null) {
            Spacer(Modifier.height(sc.d(8)))
            Text(hint, color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(22), letterSpacing = sc.s(0))
        }
    }
}

/** Aucune source de direct : le dire, et ouvrir la gestion des addons existante. */
@Composable
private fun NoSource(sc: IrisScale, onManage: () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            stringResource(R.string.iris_live_empty), color = IrisColors.t1, fontFamily = IrisFont,
            fontSize = sc.s(28), fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(sc.d(12)))
        Text(stringResource(R.string.iris_live_empty_hint), color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(22))
        Spacer(Modifier.height(sc.d(28)))
        IrisButton(sc, stringResource(R.string.iris_home_open_addons), null, true, onClick = onManage)
    }
}

/**
 * Ce que la reponse de l'addon dit d'un evenement. La ligue et la categorie sont dans la
 * description (« 🏆 League: … », « 📅 Category: … ») ; les logos de ligue et de chaine sont les
 * parametres `lb` / `cb` de l'image qu'il fabrique. Rien n'est devine : absent = non affiche.
 */
internal data class LiveFacts(
    val live: Boolean,
    val league: String?,
    val category: String?,
    val leagueLogo: String?,
    val channel: String?,
    val channelLogo: String?
) {
    companion object {
        fun of(item: MetaPreview): LiveFacts {
            val lines = item.description.orEmpty().lines()
            fun field(key: String): String? = lines.firstOrNull { it.contains("$key:") }
                ?.substringAfter("$key:")?.trim()?.takeIf { it.isNotEmpty() }
            val query = runCatching { Uri.parse(liveImage(item) ?: "") }.getOrNull()
            fun param(key: String): String? = runCatching { query?.getQueryParameter(key) }.getOrNull()
                ?.takeIf { it.startsWith("https://") }
            val channelLogo = param("cb")
            val category = field("Category")
                ?.takeUnless { it.equals("OTHER", ignoreCase = true) || it.equals("NETWORKS", ignoreCase = true) }
                ?.replace('_', ' ')?.lowercase(Locale.ROOT)?.replaceFirstChar { it.titlecase(Locale.ROOT) }
            return LiveFacts(
                live = item.releaseInfo.equals("LIVE", ignoreCase = true),
                league = field("League"),
                category = category,
                leagueLogo = param("lb"),
                // Le nom de chaine n'est fiable que s'il vient avec son logo (sinon c'est souvent « HD »).
                channel = if (channelLogo != null) runCatching { query?.getQueryParameter("ch") }.getOrNull() else null,
                channelLogo = channelLogo
            )
        }
    }
}

/**
 * L'image telle que l'ADDON l'a donnee. `poster` peut avoir ete remplace par le modele d'affiches
 * personnalisees du profil (la regie), qui ne sert pas les chaines TV : la carte restait vide, et
 * les logos `lb` / `cb` lus dans l'adresse disparaissaient avec. `rawPosterUrl` garde l'original.
 */
internal fun liveImage(item: MetaPreview): String? =
    listOf(item.rawPosterUrl, item.background, item.poster).firstOrNull { !it.isNullOrBlank() }

/** « 🔴 LIVE: Bhutan vs Bahrain » → « Bhutan vs Bahrain » ; « 📺 Canal+ Sport 360 » → « Canal+ Sport 360 ». */
internal fun liveName(raw: String): String =
    raw.replace(LIVE_PREFIX, "").trim().ifEmpty { raw }

/** Compilee une fois : liveName est appelee pour chacune des 740 chaines a chaque rangement. */
private val LIVE_PREFIX = Regex("^[^\\p{L}\\p{N}]*(LIVE\\s*:\\s*)?", RegexOption.IGNORE_CASE)

private fun parseStart(item: MetaPreview): Date? {
    val raw = item.released ?: return null
    return listOf("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", "yyyy-MM-dd'T'HH:mm:ss'Z'").firstNotNullOfOrNull { pattern ->
        runCatching {
            SimpleDateFormat(pattern, Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("UTC") }.parse(raw)
        }.getOrNull()
    }
}

/** L'heure de debut, en heure locale ; rien si la source ne la donne pas. */
private fun startTime(item: MetaPreview): String? =
    parseStart(item)?.let { SimpleDateFormat("HH:mm", Locale.FRANCE).format(it) }

internal fun heroScore(item: MetaPreview): Int {
    val facts = LiveFacts.of(item)
    val name = liveName(item.name)
    var score = 0
    if (Regex("\\s(vs\\.?|v|-|–)\\s", RegexOption.IGNORE_CASE).containsMatchIn(name)) score += 4
    if (facts.leagueLogo != null) score += 2
    if (facts.league != null) score += 1
    if (facts.category.equals("Football", ignoreCase = true)) score += 3
    return score
}

/** En cours d'abord, puis par heure de debut ; sans heure a la fin, dans l'ordre de la source. */
internal fun sortEvents(items: List<MetaPreview>): List<MetaPreview> =
    items.withIndex().sortedWith(
        compareBy<IndexedValue<MetaPreview>>(
            { if (it.value.releaseInfo.equals("LIVE", ignoreCase = true)) 0 else 1 },
            { parseStart(it.value)?.time ?: Long.MAX_VALUE },
            { it.index }
        )
    ).map { it.value }

private const val FAILED_MESSAGE_MS = 4_000L
