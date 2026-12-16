package com.nuvio.tv.ui.iris.live

import androidx.annotation.StringRes
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.MetaPreview

/**
 * LE RANGEMENT DES CHAINES (maquette B, validee le 16/12).
 *
 * La TNT d'abord, dans l'ordre de ses numeros (numerotation de l'Arcom en vigueur depuis le
 * 6 juin 2025 : France 4 sur le 4, le bloc info de 13 a 16, Gulli sur le 12 ; Canal+ a quitte la
 * TNT). Puis les autres par theme, d'apres le genre que la source donne a chaque chaine. Une
 * chaine sans genre va dans « Autres ».
 */
enum class IrisChannelTheme(@StringRes val label: Int) {
    TNT(R.string.iris_live_theme_tnt),
    SPORT(R.string.iris_live_theme_sport),
    CINEMA(R.string.iris_live_theme_cinema),
    SERIES(R.string.iris_live_theme_series),
    INFO(R.string.iris_live_theme_info),
    KIDS(R.string.iris_live_theme_kids),
    DOCS(R.string.iris_live_theme_docs),
    MUSIC(R.string.iris_live_theme_music),
    OTHER(R.string.iris_live_theme_other)
}

/** Une chaine telle qu'IRIS l'affiche : son nom propre, son numero TNT, son theme, son guide. */
data class IrisChannel(
    val item: MetaPreview,
    val name: String,
    val number: Int?,
    val theme: IrisChannelTheme,
    /** L'identifiant de la chaine dans le guide des programmes ; null = pas de programme. */
    val epgId: String?
)

/** Ce que le guide dit d'une chaine a l'instant : l'emission en cours et la suivante. */
data class IrisNowNext(val now: IrisProgramme?, val next: IrisProgramme?)

private val TNT_NUMBERS: Map<String, Int> = mapOf(
    "tf1" to 1, "france2" to 2, "france3" to 3, "france4" to 4, "france5" to 5, "m6" to 6,
    "arte" to 7, "lcp" to 8, "lachaineparlementaire" to 8, "lcppublicsenat" to 8, "publicsenat" to 8,
    "w9" to 9, "tmc" to 10, "tfx" to 11, "gulli" to 12, "bfmtv" to 13, "cnews" to 14, "lci" to 15,
    "franceinfo" to 16, "cstar" to 17, "t18" to 18, "novo19" to 19, "tf1seriesfilms" to 20,
    "lequipe" to 21, "lequipe21" to 21, "6ter" to 22, "rmcstory" to 23, "rmcdecouverte" to 24,
    "cherie25" to 25, "parispremiere" to 26
)

/** Des noms de la source qui ne ressemblent pas a ceux du guide. */
private val EPG_ALIASES: Map<String, String> = mapOf(
    "tfx" to "nt1",
    "rmcstory" to "numero23",
    "lequipe" to "lequipe21",
    "cstar" to "cstar",
    "franceinfo" to "franceinfo",
    "13emerue" to "13erue",
    "lcp" to "lachaineparlementaire"
)

/**
 * Le nom propre d'une chaine : sans les variantes (« HD », « FHD », « (BACKUP) ») ni la mention
 * « [LIVE DURING EVENTS ONLY] » que la source colle a certains flux.
 */
private val CHANNEL_SUFFIX = Regex(
    """(\s*\[[^\]]*\]|\s+(FHD|UHD|4K|HD\+?|SD|HEVC|\(BACKUP\)|\(\d+\)))+\s*$""",
    RegexOption.IGNORE_CASE
)

internal fun channelBaseName(raw: String): String = CHANNEL_SUFFIX.replace(liveName(raw).trim(), "").trim()

/** Le genre de la source -> le theme d'IRIS. */
private fun themeOf(item: MetaPreview): IrisChannelTheme {
    val genres = item.genres.map { it.lowercase() }
    return when {
        "sport" in genres -> IrisChannelTheme.SPORT
        "movies" in genres -> IrisChannelTheme.CINEMA
        "news" in genres -> IrisChannelTheme.INFO
        "kids" in genres -> IrisChannelTheme.KIDS
        "documentary" in genres -> IrisChannelTheme.DOCS
        "music" in genres -> IrisChannelTheme.MUSIC
        "entertainment" in genres || "general" in genres || "lifestyle" in genres -> IrisChannelTheme.SERIES
        else -> IrisChannelTheme.OTHER
    }
}

/** La chaine du guide qui correspond : par le nom, puis par le fichier du logo. */
private fun epgIdOf(name: String, item: MetaPreview, epg: IrisEpgData?): String? {
    if (epg == null) return null
    val key = epgKey(name)
    val index = epg.index
    index[key]?.let { return it }
    EPG_ALIASES[key]?.let { alias -> index[alias]?.let { return it } }
    val file = channelLogo(item)?.substringAfterLast('/')?.substringBeforeLast('.')
        ?.removeSuffix("-fr")?.let(::epgKey)
    return file?.let { index[it] }
}

/**
 * Une chaine par nom, la variante « normale » d'abord (un flux « [LIVE DURING EVENTS ONLY] »
 * n'emet que pendant les matchs), puis rangee : la TNT par numero, puis les autres par theme,
 * dans l'ordre de la source.
 */
internal fun buildChannels(items: List<MetaPreview>, epg: IrisEpgData?): List<IrisChannel> {
    val preferred = items.withIndex().sortedBy { (index, item) ->
        (if (item.name.contains('[')) 1_000_000 else 0) + index
    }.map { it.value }
    val seen = HashSet<String>()
    val channels = ArrayList<IrisChannel>()
    for (item in preferred) {
        val name = channelBaseName(item.name).ifEmpty { liveName(item.name) }
        val key = epgKey(name)
        if (key.isEmpty() || !seen.add(key)) continue
        val number = TNT_NUMBERS[key]
        val epgId = epgIdOf(name, item, epg)
        channels += IrisChannel(
            item = item,
            // Le nom du guide est mieux ecrit (« France 2 » plutot que « FRANCE 2 »).
            name = epgId?.let { epg?.channels?.get(it)?.firstOrNull() }?.trimEnd(':', ' ')?.ifEmpty { null } ?: name,
            number = number,
            theme = if (number != null) IrisChannelTheme.TNT else themeOf(item),
            epgId = epgId
        )
    }
    val order = items.withIndex().associate { it.value.id to it.index }
    return channels.sortedWith(
        compareBy<IrisChannel>({ it.number ?: Int.MAX_VALUE }, { it.theme.ordinal }, { order[it.item.id] ?: Int.MAX_VALUE })
    )
}

/** L'emission en cours et la suivante de chaque chaine qui a un guide. */
internal fun guideFor(channels: List<IrisChannel>, epg: IrisEpgData?, now: Long): Map<String, IrisNowNext> {
    if (epg == null) return emptyMap()
    val out = HashMap<String, IrisNowNext>()
    for (channel in channels) {
        val id = channel.epgId ?: continue
        val (current, next) = epg.nowNext(id, now)
        if (current != null || next != null) out[channel.item.id] = IrisNowNext(current, next)
    }
    return out
}

/**
 * Le match du Live retrouve dans le guide : une emission en cours (ou qui commence dans l'heure)
 * dont le titre contient les deux equipes, sur une chaine qu'on sait lire.
 */
data class IrisEventOnAir(val channel: IrisChannel, val programme: IrisProgramme, val next: IrisProgramme?)

private fun teamWords(team: String): List<String> =
    team.split(Regex("[^\\p{L}\\p{N}]+")).map(::epgKey).filter { it.length >= 4 }

internal fun eventsOnAir(
    events: List<MetaPreview>,
    channels: List<IrisChannel>,
    epg: IrisEpgData?,
    now: Long
): Map<String, IrisEventOnAir> {
    if (epg == null || events.isEmpty()) return emptyMap()
    val withGuide = channels.filter { it.epgId != null }
    // Les emissions candidates : en cours ou qui commencent dans l'heure.
    val candidates = withGuide.mapNotNull { channel ->
        val list = epg.programmes[channel.epgId] ?: return@mapNotNull null
        val at = list.indexOfFirst { it.stop > now && it.start <= now + 60 * 60 * 1000L }
        if (at < 0) null else Triple(channel, list[at], list.getOrNull(at + 1))
    }.map { (channel, programme, next) -> Triple(channel, programme, next) to epgKey(programme.title + " " + programme.subtitle.orEmpty()) }
    val out = HashMap<String, IrisEventOnAir>()
    for (event in events) {
        val (home, away) = liveTeams(event.name) ?: continue
        val homeWords = teamWords(home)
        val awayWords = teamWords(away)
        if (homeWords.isEmpty() || awayWords.isEmpty()) continue
        val found = candidates.firstOrNull { (_, text) ->
            homeWords.any { it in text } && awayWords.any { it in text }
        } ?: continue
        val (channel, programme, next) = found.first
        out[event.id] = IrisEventOnAir(channel, programme, next)
    }
    return out
}
