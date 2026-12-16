package com.nuvio.tv.ui.iris.live

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.irisFocusable
import com.nuvio.tv.ui.iris.s
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * « TOUTES LES CHAINES » (maquette B, validee le 16/12).
 *
 * A gauche les themes ; au centre une ligne par chaine (numero, logo, emission en cours et sa
 * barre, « Ensuite ») ; a droite un panneau qui suit la chaine en focus (image de l'emission,
 * resume). OK lance la chaine. Pas de grille horaire : maintenant et ensuite seulement.
 *
 * Gauche depuis une ligne revient sur le theme EN COURS (et pas sur celui qui se trouve a la
 * meme hauteur, qui changerait la liste) ; Droite depuis les themes revient sur la derniere
 * ligne visitee.
 */
@Composable
internal fun IrisChannelsGuide(
    sc: IrisScale,
    channels: List<IrisChannel>,
    guide: Map<String, IrisNowNext>,
    now: Long,
    playing: String?,
    onPlay: (MetaPreview) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val themes = remember(channels) {
        IrisChannelTheme.entries.mapNotNull { theme ->
            val count = channels.count { it.theme == theme }
            if (count > 0) theme to count else null
        }
    }
    var themeName by rememberSaveable { mutableStateOf(themes.firstOrNull()?.first?.name) }
    val theme = themes.firstOrNull { it.first.name == themeName }?.first ?: themes.firstOrNull()?.first
    val shown = remember(channels, theme) { channels.filter { it.theme == theme } }
    var selectedId by remember(theme) { mutableStateOf(shown.firstOrNull()?.item?.id) }
    val selected = shown.firstOrNull { it.item.id == selectedId } ?: shown.firstOrNull()
    val listState = remember(theme) { LazyListState() }
    val listFocus = remember { FocusRequester() }
    val railFocus = remember { HashMap<IrisChannelTheme, FocusRequester>() }

    LaunchedEffect(Unit) {
        repeat(2) { withFrameNanos { } }
        runCatching { listFocus.requestFocus() }
    }

    Box(Modifier.fillMaxSize()) {
        // Les themes.
        Column(Modifier.offset(x = sc.d(68), y = sc.d(128)).width(sc.d(330))) {
            Text(
                stringResource(R.string.iris_live_all_channels), color = IrisColors.t1, fontFamily = IrisFont,
                fontSize = sc.s(34), fontWeight = FontWeight.Bold, letterSpacing = sc.s(0), maxLines = 1
            )
            Spacer(Modifier.height(sc.d(22)))
            themes.forEach { (entry, count) ->
                val requester = railFocus.getOrPut(entry) { FocusRequester() }
                ThemeEntry(
                    sc, stringResource(entry.label), count, entry == theme,
                    modifier = Modifier.focusRequester(requester).focusProperties { right = listFocus },
                    onFocused = { if (entry != theme) themeName = entry.name }
                )
                Spacer(Modifier.height(sc.d(6)))
            }
        }

        // La liste du theme.
        Column(Modifier.offset(x = sc.d(430), y = sc.d(128)).width(sc.d(990)).fillMaxHeight().padding(bottom = sc.d(128 + 36))) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.width(sc.d(4)).height(sc.d(30)).background(LocalIrisTheme.current.accent))
                Spacer(Modifier.width(sc.d(16)))
                Text(
                    theme?.let { stringResource(it.label) }.orEmpty(), color = IrisColors.t1, fontFamily = IrisFont,
                    fontSize = sc.s(28), fontWeight = FontWeight.SemiBold, letterSpacing = sc.s(0),
                    maxLines = 1, modifier = Modifier.weight(1f)
                )
                Text(
                    dayAndTime(now), color = IrisColors.t3, fontFamily = IrisFont, fontSize = sc.s(18),
                    letterSpacing = sc.s(0), maxLines = 1
                )
            }
            Spacer(Modifier.height(sc.d(18)))
            val back = theme?.let { railFocus[it] }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().focusRequester(listFocus).focusRestorer(),
                verticalArrangement = Arrangement.spacedBy(sc.d(10)),
                contentPadding = PaddingValues(top = sc.d(6), bottom = sc.d(40))
            ) {
                itemsIndexed(shown, key = { _, channel -> channel.item.id }) { _, channel ->
                    ChannelLine(
                        sc, channel, guide[channel.item.id], now, playing == channel.item.id,
                        modifier = if (back != null) Modifier.focusProperties { left = back } else Modifier,
                        onFocused = { selectedId = channel.item.id },
                        onClick = { onPlay(channel.item) }
                    )
                }
            }
        }

        // Le panneau de la chaine en focus.
        if (selected != null) {
            ChannelPanel(
                sc, selected, guide[selected.item.id], now,
                Modifier.offset(x = sc.d(sc.w - 468), y = sc.d(128)).width(sc.d(400))
            )
        }
    }
}

@Composable
private fun ThemeEntry(
    sc: IrisScale,
    label: String,
    count: Int,
    current: Boolean,
    modifier: Modifier,
    onFocused: () -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(sc.d(14))
    Row(
        modifier
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .irisFocusable(onClick = onFocused)
            .fillMaxWidth().height(sc.d(58))
            .clip(shape)
            .background(if (current) theme.accent.copy(alpha = .12f) else Color.Transparent)
            .border(
                sc.d(if (focused) 3f else 1f),
                when {
                    focused -> theme.focusBorder
                    current -> theme.accent.copy(alpha = .35f)
                    else -> Color.Transparent
                },
                shape
            )
            .padding(horizontal = sc.d(22)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label, color = if (current || focused) IrisColors.t1 else IrisColors.t2, fontFamily = IrisFont,
            fontSize = sc.s(22), fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
            letterSpacing = sc.s(0), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
        )
        Text(count.toString(), color = IrisColors.t3, fontFamily = IrisFont, fontSize = sc.s(17), letterSpacing = sc.s(0))
    }
}

/** Une ligne : numero, logo, emission en cours avec sa barre, puis « Ensuite ». */
@Composable
private fun ChannelLine(
    sc: IrisScale,
    channel: IrisChannel,
    guide: IrisNowNext?,
    now: Long,
    loading: Boolean,
    modifier: Modifier,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(sc.d(14))
    val current = guide?.now
    Row(
        modifier
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .irisFocusable(onClick)
            .fillMaxWidth().height(sc.d(88))
            .clip(shape)
            .background(if (focused) LineFocused else IrisColors.panel)
            .border(sc.d(if (focused) 3f else 1f), if (focused) theme.focusBorder else IrisColors.border, shape)
            .padding(horizontal = sc.d(22)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            channel.number?.toString().orEmpty(), color = IrisColors.t3, fontFamily = IrisFont,
            fontSize = sc.s(20), letterSpacing = sc.s(0), maxLines = 1,
            modifier = Modifier.width(sc.d(34))
        )
        Spacer(Modifier.width(sc.d(22)))
        ChannelLogo(sc, channel, Modifier.width(sc.d(112)).height(sc.d(56)), sc.s(17))
        Spacer(Modifier.width(sc.d(22)))
        Column(Modifier.width(sc.d(470))) {
            Text(
                current?.title ?: channel.name, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(22),
                fontWeight = FontWeight.SemiBold, letterSpacing = sc.s(0), maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(sc.d(8)))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        loading -> stringResource(R.string.iris_live_opening)
                        current != null -> timeRange(current)
                        else -> stringResource(R.string.iris_live_no_guide)
                    },
                    color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(17), letterSpacing = sc.s(0),
                    maxLines = 1, modifier = Modifier.width(sc.d(150))
                )
                if (current != null) IrisLiveProgress(sc, progress(current, now), Modifier.width(sc.d(200)))
            }
        }
        val next = guide?.next
        Text(
            if (next != null) stringResource(R.string.iris_live_next, hhmm(next.start), next.title) else "",
            color = IrisColors.t3, fontFamily = IrisFont, fontSize = sc.s(18), letterSpacing = sc.s(0),
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
        )
    }
}

/** Le panneau de droite : l'image de l'emission, son titre, ses horaires, son resume. */
@Composable
private fun ChannelPanel(sc: IrisScale, channel: IrisChannel, guide: IrisNowNext?, now: Long, modifier: Modifier) {
    val shape = RoundedCornerShape(sc.d(18))
    val current = guide?.now
    Column(
        modifier.clip(shape).background(IrisColors.panel).border(sc.d(1), IrisColors.border, shape)
    ) {
        Box(Modifier.fillMaxWidth().height(sc.d(225)).background(IrisColors.card), contentAlignment = Alignment.Center) {
            var failed by remember(current?.image) { mutableStateOf(false) }
            val image = current?.image
            if (image != null && !failed) {
                AsyncImage(
                    model = image, contentDescription = null, contentScale = ContentScale.Crop,
                    onError = { failed = true }, modifier = Modifier.fillMaxSize()
                )
            } else {
                ChannelLogo(sc, channel, Modifier.width(sc.d(200)).height(sc.d(110)), sc.s(28))
            }
        }
        Column(Modifier.padding(start = sc.d(24), end = sc.d(24), top = sc.d(22), bottom = sc.d(26))) {
            if (current != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(sc.d(9)).clip(CircleShape).background(IrisColors.danger))
                    Spacer(Modifier.width(sc.d(10)))
                    Text(
                        stringResource(R.string.iris_live_now_on, channel.name), color = IrisColors.danger,
                        fontFamily = IrisFont, fontSize = sc.s(17), fontWeight = FontWeight.SemiBold,
                        letterSpacing = sc.s(0), maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(sc.d(10)))
                Text(
                    current.title, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(30),
                    fontWeight = FontWeight.Bold, letterSpacing = sc.s(0), lineHeight = sc.s(36),
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(sc.d(6)))
                Text(
                    listOfNotNull(timeRange(current), current.category).joinToString(" · "),
                    color = IrisColors.t2, fontFamily = IrisFont, fontSize = sc.s(18), letterSpacing = sc.s(0), maxLines = 1
                )
                Spacer(Modifier.height(sc.d(14)))
                IrisLiveProgress(sc, progress(current, now), Modifier.fillMaxWidth())
                val text = current.description ?: current.subtitle
                if (text != null) {
                    Spacer(Modifier.height(sc.d(16)))
                    Text(
                        text, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(19),
                        lineHeight = sc.s(27), letterSpacing = sc.s(0), maxLines = 7, overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    channel.name, color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(30),
                    fontWeight = FontWeight.Bold, letterSpacing = sc.s(0), maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(sc.d(8)))
                Text(
                    stringResource(R.string.iris_live_no_guide), color = IrisColors.t2, fontFamily = IrisFont,
                    fontSize = sc.s(18), letterSpacing = sc.s(0)
                )
            }
            Spacer(Modifier.height(sc.d(22)))
            // Rappel du geste, au dessin du bouton principal : c'est OK sur la ligne qui lance.
            Box(
                Modifier.fillMaxWidth().height(sc.d(58)).clip(RoundedCornerShape(sc.d(18)))
                    .background(Brush.horizontalGradient(listOf(LocalIrisTheme.current.accentLight, LocalIrisTheme.current.accent, LocalIrisTheme.current.accentDark))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "▶  " + stringResource(R.string.iris_live_watch_channel, channel.name), color = IrisColors.onAccent,
                    fontFamily = IrisFont, fontSize = sc.s(22), fontWeight = FontWeight.SemiBold, letterSpacing = sc.s(0),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Le logo d'une chaine, sinon son nom. */
@Composable
internal fun ChannelLogo(sc: IrisScale, channel: IrisChannel, modifier: Modifier, fallbackSize: androidx.compose.ui.unit.TextUnit) {
    val logo = channelLogo(channel.item)
    var failed by remember(logo) { mutableStateOf(false) }
    Box(modifier, contentAlignment = Alignment.Center) {
        if (logo != null && !failed) {
            AsyncImage(
                model = logo, contentDescription = channel.name, contentScale = ContentScale.Fit,
                onError = { failed = true }, modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                channel.name, color = IrisColors.t1, fontFamily = IrisFont, fontSize = fallbackSize,
                fontWeight = FontWeight.Bold, letterSpacing = sc.s(0), maxLines = 2, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** La barre d'avancement d'une emission, au degrade de l'accent. */
@Composable
internal fun IrisLiveProgress(sc: IrisScale, fraction: Float, modifier: Modifier) {
    val theme = LocalIrisTheme.current
    Box(modifier.height(sc.d(5)).clip(RoundedCornerShape(sc.d(4))).background(Color.White.copy(alpha = .18f))) {
        Box(
            Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight()
                .background(Brush.horizontalGradient(listOf(theme.accentDark, theme.accentLight)))
        )
    }
}

internal fun progress(programme: IrisProgramme, now: Long): Float {
    val length = (programme.stop - programme.start).coerceAtLeast(1L)
    return ((now - programme.start).toFloat() / length).coerceIn(0f, 1f)
}

/** La surface « elevee » des jetons de la DA. */
private val LineFocused = Color(0xFF1C1C1C)

private val clockFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)

internal fun hhmm(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(clockFormat)

internal fun timeRange(programme: IrisProgramme): String = hhmm(programme.start) + " – " + hhmm(programme.stop)

private fun dayAndTime(now: Long): String {
    val locale = Locale.getDefault()
    val day = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("EEEE d MMMM", locale))
    return "$day · ${hhmm(now)}"
}
