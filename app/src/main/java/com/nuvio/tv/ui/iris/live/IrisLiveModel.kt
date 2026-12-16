package com.nuvio.tv.ui.iris.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.core.network.NetworkResult
import com.nuvio.tv.domain.model.Addon
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.repository.AddonRepository
import com.nuvio.tv.domain.repository.CatalogRepository
import com.nuvio.tv.domain.repository.StreamRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import android.net.Uri
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Les deux catalogues du Live (specification 14) : evenements en cours, chaines 24/7. */
internal const val IRIS_LIVE_EVENTS = "nuvio_sports_live"
internal const val IRIS_LIVE_CHANNELS = "nuvio_sports_networks"

/**
 * Les sources reconnues, de la preferee a la plus ancienne. Evenements : « Sports Streams »
 * (catalogue `sports_live`), puis Nuvio Live Sports. Chaines : TvVoo (catalogue `vavoo_tv_<pays>`),
 * puis Nuvio Live Sports filtre sur la France. Chaque rangee prend sa propre source : les deux
 * peuvent venir de deux addons differents.
 */
data class IrisLiveSource(val addon: Addon, val catalogId: String, val extra: Map<String, String>)

private fun findSource(addons: List<Addon>, rules: List<Pair<(String) -> Boolean, Map<String, String>>>): IrisLiveSource? {
    for ((matches, extra) in rules) {
        for (addon in addons) {
            if (!addon.enabled) continue
            val catalog = addon.catalogs.firstOrNull { matches(it.id) } ?: continue
            return IrisLiveSource(addon, catalog.id, extra)
        }
    }
    return null
}

internal fun liveEventsSource(addons: List<Addon>): IrisLiveSource? = findSource(
    addons,
    listOf({ id: String -> id == "sports_live" } to emptyMap<String, String>(), { id: String -> id == IRIS_LIVE_EVENTS } to emptyMap<String, String>())
)

internal fun liveChannelsSource(addons: List<Addon>): IrisLiveSource? = findSource(
    addons,
    listOf(
        { id: String -> id.startsWith("vavoo_tv_") } to emptyMap<String, String>(),
        // genre=France : filtre observe sur ce catalogue (specification 14).
        { id: String -> id == IRIS_LIVE_CHANNELS } to mapOf("genre" to "France")
    )
)

/** Une rangee du Live : null = en chargement, vide = rien de la source, `failed` = erreur. */
data class IrisLiveRow(val items: List<MetaPreview>? = null, val failed: Boolean = false)

data class IrisLiveState(
    /** False tant que la liste des addons n'est pas connue ; true + addon null = aucune source. */
    val ready: Boolean = false,
    val eventsSource: IrisLiveSource? = null,
    val channelsSource: IrisLiveSource? = null,
    val events: IrisLiveRow = IrisLiveRow(),
    val channels: IrisLiveRow = IrisLiveRow()
) {
    /** Une source au moins : sans aucune, l'ecran propose d'ouvrir la gestion des addons. */
    val addon: Addon? get() = eventsSource?.addon ?: channelsSource?.addon
}

/** Ce qu'un OK sur une carte a donne : le flux a lancer, ou rien (message a l'ecran). */
sealed interface IrisLivePlay {
    data class Ready(val item: MetaPreview, val stream: Stream, val url: String) : IrisLivePlay
    data class Failed(val item: MetaPreview) : IrisLivePlay
}

/**
 * LE LIVE D'IRIS (maquette 14). La source est l'addon qui porte les catalogues
 * `nuvio_sports_live` / `nuvio_sports_networks` (Nuvio Live Sports), reconnu a ses catalogues et
 * pas a son identifiant. Aucune donnee inventee : pas d'heure de fin, pas de diffuseur deduit.
 *
 * OK lance le flux de CET addon directement (son resource `stream`), sans passer par la page des
 * sources : ni debrideur, ni mode Cinema / Precision, ni choix VFF a intercaler.
 */
@HiltViewModel
class IrisLiveViewModel @Inject constructor(
    addonRepository: AddonRepository,
    private val catalogRepository: CatalogRepository,
    private val streamRepository: StreamRepository
) : ViewModel() {
    private val _state = MutableStateFlow(IrisLiveState())
    val state: StateFlow<IrisLiveState> = _state.asStateFlow()
    private val _playing = MutableStateFlow<String?>(null)
    /** L'identifiant de la carte dont le flux est demande, pour l'indiquer a l'ecran. */
    val playing: StateFlow<String?> = _playing.asStateFlow()
    private var loadJobs = emptyList<Job>()
    private var playJob: Job? = null
    private var artJob: Job? = null
    private val _art = MutableStateFlow<Map<String, IrisMatchArt>>(emptyMap())
    /** Les images TheSportsDB des matchs, par identifiant d'evenement ; absent = pas trouve. */
    val art: StateFlow<Map<String, IrisMatchArt>> = _art.asStateFlow()

    init {
        viewModelScope.launch {
            addonRepository.getInstalledAddons()
                .map { addons -> liveEventsSource(addons) to liveChannelsSource(addons) }
                .distinctUntilChanged { a, b ->
                    a.first?.addon?.baseUrl == b.first?.addon?.baseUrl && a.first?.catalogId == b.first?.catalogId &&
                        a.second?.addon?.baseUrl == b.second?.addon?.baseUrl && a.second?.catalogId == b.second?.catalogId
                }
                .collect { (eventsFrom, channelsFrom) ->
                    loadJobs.forEach { it.cancel() }
                    _state.value = IrisLiveState(ready = true, eventsSource = eventsFrom, channelsSource = channelsFrom)
                    load(eventsFrom, channelsFrom)
                }
        }
    }

    fun refresh() {
        val current = _state.value
        if (current.addon == null) return
        loadJobs.forEach { it.cancel() }
        _state.value = current.copy(events = IrisLiveRow(), channels = IrisLiveRow())
        load(current.eventsSource, current.channelsSource)
    }

    private fun load(eventsFrom: IrisLiveSource?, channelsFrom: IrisLiveSource?) {
        loadJobs = listOfNotNull(
            if (eventsFrom != null) catalog(eventsFrom) { row ->
                _state.value = _state.value.copy(events = row)
                row.items?.let(::fetchArt)
            } else null,
            channels(channelsFrom)
        )
    }

    /**
     * Les chaines, toutes les pages (la source en sert 100 par page ; on s'arrete a la premiere
     * page incomplete, sans compter en dur). Triees : les grandes chaines nationales d'abord, puis
     * celles qui ont un logo, puis les autres, chacune dans l'ordre de la source.
     */
    private fun channels(from: IrisLiveSource?): Job = viewModelScope.launch {
        val source = from
        val descriptor = source?.addon?.catalogs?.firstOrNull { it.id == source?.catalogId }
        val addon = source?.addon
        if (source == null || addon == null || descriptor == null) {
            _state.value = _state.value.copy(channels = IrisLiveRow(items = emptyList()))
            return@launch
        }
        val all = LinkedHashMap<String, MetaPreview>()
        var skip = 0
        for (page in 0 until CHANNEL_PAGES_MAX) {
            val result = runCatching {
                catalogRepository.getCatalog(
                    addonBaseUrl = addon.baseUrl,
                    addonId = addon.id,
                    addonName = addon.displayName,
                    catalogId = descriptor.id,
                    catalogName = descriptor.name,
                    type = descriptor.apiType,
                    skip = skip,
                    extraArgs = source.extra,
                    supportsSkip = true
                ).first { it !is NetworkResult.Loading }
            }.getOrNull()
            val items = (result as? NetworkResult.Success)?.data?.items
            if (items == null) {
                if (all.isEmpty()) _state.value = _state.value.copy(channels = IrisLiveRow(items = emptyList(), failed = true))
                break
            }
            val before = all.size
            items.forEach { all.putIfAbsent(it.id, it) }
            _state.value = _state.value.copy(channels = IrisLiveRow(items = sortChannels(distinctChannels(all.values.toList()))))
            if (items.size < CHANNEL_PAGE || all.size == before) break
            skip += items.size
        }
        if (all.isEmpty() && _state.value.channels.items == null) {
            _state.value = _state.value.copy(channels = IrisLiveRow(items = emptyList()))
        }
    }

    /** Les images des matchs : photos des deux equipes pour celui du haut, visuel pour les autres. */
    private fun fetchArt(items: List<MetaPreview>) {
        artJob?.cancel()
        artJob = viewModelScope.launch {
            val sorted = sortEvents(items)
            val hero = sorted.maxByOrNull(::heroScore)
            val order = listOfNotNull(hero) + sorted.filter { it !== hero }
            order.filter { liveTeams(it.name) != null }.take(ART_EVENTS_MAX).forEach { event ->
                val (home, away) = liveTeams(event.name) ?: return@forEach
                val found = IrisSportsArt.match(home, away, withFanart = event === hero) ?: return@forEach
                _art.value = _art.value + (event.id to found)
            }
        }
    }

    private fun catalog(source: IrisLiveSource, set: (IrisLiveRow) -> Unit): Job =
        viewModelScope.launch {
            val addon = source.addon
            val extra = source.extra
            val descriptor = addon.catalogs.firstOrNull { it.id == source.catalogId }
            if (descriptor == null) {
                set(IrisLiveRow(items = emptyList()))
                return@launch
            }
            catalogRepository.getCatalog(
                addonBaseUrl = addon.baseUrl,
                addonId = addon.id,
                addonName = addon.displayName,
                catalogId = descriptor.id,
                catalogName = descriptor.name,
                type = descriptor.apiType,
                extraArgs = extra
            ).collect { result ->
                when (result) {
                    is NetworkResult.Success -> set(IrisLiveRow(items = result.data.items))
                    is NetworkResult.Error -> if (_state.value.events.items == null) set(IrisLiveRow(items = emptyList(), failed = true))
                    else -> Unit
                }
            }
        }

    private companion object {
        const val CHANNEL_PAGE = 100
        const val CHANNEL_PAGES_MAX = 10
        const val ART_EVENTS_MAX = 12
    }

    /** Demande le flux d'une carte a l'addon du Live ; le premier lien lisible gagne. */
    fun play(item: MetaPreview, onResult: (IrisLivePlay) -> Unit) {
        // Le flux se demande a l'addon de la rangee d'ou vient la carte.
        val current = _state.value
        val isChannel = current.channels.items?.any { it.id == item.id } == true
        val addon = (if (isChannel) current.channelsSource?.addon else current.eventsSource?.addon)
            ?: current.addon ?: return onResult(IrisLivePlay.Failed(item))
        playJob?.cancel()
        _playing.value = item.id
        playJob = viewModelScope.launch {
            val result = runCatching { streamRepository.getStreamsFromAddon(addon, item.apiType, item.id) }.getOrNull()
            val streams = (result as? NetworkResult.Success)?.data.orEmpty()
            val stream = streams.firstOrNull { !it.getStreamUrl().isNullOrBlank() }
            _playing.value = null
            onResult(
                if (stream != null) IrisLivePlay.Ready(item, stream, stream.getStreamUrl()!!)
                else IrisLivePlay.Failed(item)
            )
        }
    }
}

/**
 * Une chaine par nom : TvVoo liste chaque chaine en plusieurs variantes (« EUROSPORT 1 »,
 * « EUROSPORT 1 FHD », « EUROSPORT 1 HD », « (BACKUP) »). On garde la premiere, celle de la source.
 */
private val CHANNEL_VARIANT = Regex("""(\s+(FHD|UHD|4K|HD|SD|HEVC|\(BACKUP\)|\(\d+\)))+\s*$""", RegexOption.IGNORE_CASE)

internal fun distinctChannels(items: List<MetaPreview>): List<MetaPreview> =
    items.distinctBy { CHANNEL_VARIANT.replace(it.name.trim(), "").uppercase() }

/**
 * Le logo d'une chaine : celui que la source donne a part (TvVoo, PNG transparent), sinon le PNG
 * qu'elle met dans son image (`url=`, Nuvio Live Sports), sinon rien.
 */
internal fun channelLogo(item: MetaPreview): String? {
    item.logo?.takeIf { it.startsWith("https://") }?.let { return it }
    val image = liveImage(item) ?: return null
    return runCatching { Uri.parse(image).getQueryParameter("url") }.getOrNull()
        ?.takeIf { it.startsWith("https://") }
}

/** Les grandes chaines nationales, dans l'ordre de la maquette 14, reconnues a leur fichier de logo. */
private val CHANNEL_PRIORITY = listOf(
    "tf1-", "france-2-", "france-3-", "m6-fr", "canal-plus-sport", "canal-plus-fr", "france-4-", "france-5-",
    "arte-", "rmc-sport", "lequipe", "eurosport", "bfm-tv", "lci-", "c-news", "c8-", "w9-", "tmc-",
    "6ter-", "rmc-story", "rmc-decouverte", "canal-plus"
)

internal fun sortChannels(items: List<MetaPreview>): List<MetaPreview> =
    items.withIndex().sortedWith(
        compareBy<IndexedValue<MetaPreview>>({ indexed ->
            val file = channelLogo(indexed.value)?.substringAfterLast('/')
            when {
                file == null -> CHANNEL_PRIORITY.size + 1
                else -> CHANNEL_PRIORITY.indexOfFirst { file.startsWith(it) }.takeIf { it >= 0 } ?: CHANNEL_PRIORITY.size
            }
        }, { it.index })
    ).map { it.value }
