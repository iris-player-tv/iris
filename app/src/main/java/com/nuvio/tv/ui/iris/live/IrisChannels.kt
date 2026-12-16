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

/**
 * Une chaine telle qu'IRIS l'affiche : son nom propre, son numero TNT, son theme, son guide.
 * [variants] = tous les flux que la source donne pour elle (« HD », « FHD », « (BACKUP) », « 4K »,
 * autres orthographes), le meilleur d'abord : si l'un ne repond pas, on essaie le suivant.
 */
data class IrisChannel(
    val item: MetaPreview,
    val name: String,
    val number: Int?,
    val theme: IrisChannelTheme,
    /** L'identifiant de la chaine dans le guide des programmes ; null = pas de programme. */
    val epgId: String?,
    val variants: List<MetaPreview> = listOf(item)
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
 * Les mentions de qualite et de secours que la source colle au nom, OU QU'ELLES SOIENT
 * (« TF 1 ULTRA 4K », « CANAL+ 4K ULTRA », « AMAZON PRIME 1 HD+ », « [LIVE DURING EVENTS ONLY] »).
 *
 * LES « 4K » DE LA SOURCE SONT FAUSSES (constate sur la tele le 16/12 : le panneau du lecteur
 * affiche du 1080p). On n'affiche donc jamais la mention, et ces flux passent en secours, apres la
 * version normale.
 */
private val CHANNEL_TAGS = Regex(
    """\[[^\]]*\]|\((BACKUP|\d+)\)|(?<![\w+])(FHD|UHD|4K|ULTRA|HD\+|HD|SD|HEVC)(?![\w+])""",
    RegexOption.IGNORE_CASE
)
private val SPACES = Regex("""\s+""")

internal fun channelBaseName(raw: String): String =
    CHANNEL_TAGS.replace(liveName(raw), " ").replace(SPACES, " ").trim()

/**
 * La source ecrit la meme chaine de plusieurs facons (« CINE FRISSON », « CINE+ FRISSION 4K »,
 * « CINE+ ISSON », « CANAL PLUS C NEMA » avec l'accent perdu, « TFI » pour TF1…). Releve sur sa
 * liste du 16/12 : cle normalisee de la source -> cle retenue.
 */
private val SPELLINGS: Map<String, String> = mapOf(
    "cheri25" to "cherie25", "tfi" to "tf1", "tf1seriesetfilm" to "tf1seriesfilms", "equipe" to "lequipe",
    "canal" to "canalplus", "canalpluscnema" to "canalpluscinema", "canalpluscinemas" to "canalpluscinema",
    "canalsport" to "canalplussport", "canalseries" to "canalplusseries", "canaldecale" to "canalplusdecale",
    "canalfamily" to "canalplusfamily",
    "cineplusfrission" to "cineplusfrisson", "cineplusisson" to "cineplusfrisson", "classicc" to "cineplusclassic",
    "natgeo" to "nationalgeographic", "natgeowild" to "nationalgeographicwild",
    "nationalgeowild" to "nationalgeographicwild",
    "nickelodeonjr" to "nickelodeonjunior", "nickjunior" to "nickelodeonjunior", "nickelodeon4teen" to "nickelodeonteen",
    "seasons" to "season", "rtsdeux" to "rts2", "rtsune" to "rts1", "toutelhistoire" to "toutehistoire",
    "histoiretv" to "histoire", "novelastv" to "novelas", "scienceetvietv" to "scienceetvie", "warnertv" to "warner",
    "ushuaiatv" to "ushuaia", "golfpluschannel" to "golfplus", "golf" to "golfplus", "discoverychannel" to "discovery",
    "eentertainment" to "e", "bfm" to "bfmtv", "comedie" to "comedieplus", "infosport" to "infosportplus",
    "polar" to "polarplus", "cinpolar" to "polarplus", "cinepluspolarplus" to "polarplus", "mtvfrance" to "mtv",
    "rfmtvmusic" to "rfmtv", "berberetelevision" to "berberetv", "cgtnfrancais" to "cgtn",
    "automotolachaine" to "automoto", "abmoteurs" to "automoto",
    "tv5mondefrancebelgiquesuissemonaco" to "tv5monde", "tv5mondeeurope" to "tv5monde",
    "investigationdiscovery" to "discoveryinvestigation"
)

/** La cle d'une chaine, toutes orthographes de la source ramenees a une seule. */
internal fun channelKey(name: String): String {
    var key = SPELLINGS[epgKey(name)] ?: epgKey(name)
    if (key.startsWith("multisports")) key = "multisport" + key.removePrefix("multisports")
    if (key.startsWith("cina")) key = "cine" + key.removePrefix("cina")
    // Les « Cine ... » sont les Cine+ ; les « Planete ... », les Planete+.
    if (key.startsWith("cine") && !key.startsWith("cineplus") && !key.startsWith("cinema")) {
        key = "cineplus" + key.removePrefix("cine")
    }
    if (key.startsWith("planete") && !key.startsWith("planeteplus")) key = "planeteplus" + key.removePrefix("planete")
    return SPELLINGS[key] ?: key
}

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

private val TRAILING_NUMBER = Regex("""(\d+)$""")

/** La chaine du guide qui correspond, par le nom. */
private fun epgIdByName(name: String, key: String, epg: IrisEpgData): String? {
    val index = epg.index
    for (candidate in listOf(epgKey(name), key, EPG_ALIASES[key])) {
        if (candidate != null) index[candidate]?.let { return it }
    }
    return null
}

/**
 * La chaine du guide : par le nom, sinon par le fichier du logo. Le logo est partage par toute
 * une famille (« RMC SPORT 5 » a 16 ont celui de RMC Sport 1) : pour une chaine numerotee, il ne
 * vaut que s'il porte le meme numero.
 */
private fun epgIdOf(name: String, key: String, item: MetaPreview, epg: IrisEpgData?): String? {
    if (epg == null) return null
    epgIdByName(name, key, epg)?.let { return it }
    val file = channelLogo(item)?.substringAfterLast('/')?.substringBeforeLast('.')
        ?.removeSuffix("-fr")?.let(::epgKey) ?: return null
    val number = TRAILING_NUMBER.find(key)?.value
    if (number != null && !file.endsWith(number)) return null
    return epg.index[file]
}

private val FAKE_4K = Regex("""(?<![\w+])(4K|UHD|ULTRA)(?![\w+])""", RegexOption.IGNORE_CASE)

/** Le rang d'un flux parmi ceux d'une chaine : la version normale, le secours, la « 4K », l'evenementiel. */
private fun variantRank(raw: String): Int = when {
    raw.contains('[') -> 3
    FAKE_4K.containsMatchIn(raw) -> 2
    raw.contains("BACKUP", ignoreCase = true) -> 1
    else -> 0
}

/**
 * Une chaine par cle (toutes orthographes et variantes reunies), puis une par chaine du guide
 * quand le NOM y mene (deux noms differents pour la meme chaine). Rangee : la TNT par numero, puis
 * les autres par theme, dans l'ordre de la source.
 */
internal fun buildChannels(items: List<MetaPreview>, epg: IrisEpgData?): List<IrisChannel> {
    val preferred = items.withIndex().sortedWith(compareBy({ variantRank(it.value.name) }, { it.index })).map { it.value }
    val groups = LinkedHashMap<String, Pair<String, MutableList<MetaPreview>>>()
    for (item in preferred) {
        val name = channelBaseName(item.name).ifEmpty { liveName(item.name) }
        val key = channelKey(name)
        if (key.isEmpty()) continue
        groups.getOrPut(key) { name to ArrayList() }.second += item
    }
    val byGuide = HashMap<String, Int>()
    val merged = ArrayList<Triple<String, String, MutableList<MetaPreview>>>()
    for ((key, group) in groups) {
        val (name, variants) = group
        val sameAs = epg?.let { epgIdByName(name, key, it) }?.let { byGuide[it] }
        if (sameAs != null) {
            merged[sameAs].third += variants
            continue
        }
        epg?.let { epgIdByName(name, key, it) }?.let { byGuide[it] = merged.size }
        merged += Triple(key, name, variants)
    }
    val channels = merged.map { (key, name, variants) ->
        val item = variants.first()
        val number = TNT_NUMBERS[key]
        val epgId = epgIdOf(name, key, item, epg)
        IrisChannel(
            item = item,
            // Le nom du guide est mieux ecrit (« France 2 » plutot que « FRANCE 2 »).
            name = epgId?.let { epg?.channels?.get(it)?.firstOrNull() }?.trimEnd(':', ' ')?.ifEmpty { null } ?: name,
            number = number,
            theme = if (number != null) IrisChannelTheme.TNT else themeOf(item),
            epgId = epgId,
            variants = variants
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
