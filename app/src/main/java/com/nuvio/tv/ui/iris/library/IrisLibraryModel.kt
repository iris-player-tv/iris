package com.nuvio.tv.ui.iris.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.core.network.NetworkResult
import com.nuvio.tv.domain.model.LibraryEntry
import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.domain.model.WatchedItem
import com.nuvio.tv.domain.repository.LibraryRepository
import com.nuvio.tv.domain.repository.MetaRepository
import com.nuvio.tv.domain.repository.WatchProgressRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Une serie suivie, telle que la rangee « Mes series » la montre (maquette 12).
 *
 * `watched` / `total` ne sont remplis que si on les CONNAIT : le total vient de la fiche deja en
 * cache (jamais d'appel reseau par carte), le compte des vus de la source de progression. Sinon
 * la carte dit seulement le dernier episode vu -- jamais un « 0 / ? » invente.
 */
data class IrisFollowedSeries(
    val id: String,
    val type: String,
    val name: String,
    val image: String?,
    val logo: String?,
    val season: Int?,
    val episode: Int?,
    val watched: Int?,
    val total: Int?,
    val lastActivity: Long
)

/**
 * Une ligne de l'historique : un film ou un episode, vu en entier OU commence. Arc ne garde dans
 * ses « watched items » que ce qui est termine, et sans image ; l'historique d'IRIS y ajoute les
 * seances commencees (la progression) et va chercher l'affiche du titre.
 */
data class IrisHistoryEntry(
    val id: String,
    val type: String,
    val title: String,
    val season: Int?,
    val episode: Int?,
    val at: Long,
    val image: String?
)

/**
 * LA BIBLIOTHEQUE D'IRIS (maquette 12). Aucune donnee nouvelle : la progression, la liste et
 * l'historique viennent des depots d'Arc, avec la source que le profil a choisie (Nuvio Sync,
 * Simkl, Trakt...). Null = pas encore charge ; vide = vraiment rien.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class IrisLibraryViewModel @Inject constructor(
    progressRepository: WatchProgressRepository,
    libraryRepository: LibraryRepository,
    private val metaRepository: MetaRepository
) : ViewModel() {

    val resume: StateFlow<List<WatchProgress>?> = progressRepository.continueWatching
        // Arc ne trie pas cette liste : le plus recent d'abord, comme la maquette.
        .map { list -> list.filter { it.isInProgress() }.sortedByDescending { it.lastWatched }.take(RESUME_MAX) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** La liste ; un titre sans logo prend celui de sa fiche deja en cache (maquette 12 : des logos). */
    val saved: StateFlow<List<LibraryEntry>?> = libraryRepository.libraryItems
        .map { list ->
            withContext(Dispatchers.Default) {
                list.map { e ->
                    if (!e.logo.isNullOrBlank()) e
                    else runCatching { metaRepository.getCachedMeta(e.type, e.id) }.getOrNull()?.logo
                        ?.takeIf { it.isNotBlank() }?.let { e.copy(logo = it) } ?: e
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Affiches trouvees pour l'historique, par titre (id) : une seule demande par titre. */
    private val historyPosters = MutableStateFlow<Map<String, String>>(emptyMap())
    private val posterRequested = HashSet<String>()

    val history: StateFlow<List<IrisHistoryEntry>?> = combine(
        progressRepository.watchedItems,
        progressRepository.allProgress,
        historyPosters
    ) { watched, progress, posters ->
        withContext(Dispatchers.Default) { buildHistory(watched, progress, posters) }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun buildHistory(
        watched: List<WatchedItem>,
        progress: List<WatchProgress>,
        posters: Map<String, String>
    ): List<IrisHistoryEntry> {
        // Une image par titre : celle que la progression connait deja, sinon la fiche en cache,
        // sinon celle qu'on est alle chercher.
        val progressImage = progress.groupBy { it.contentId }.mapValues { (_, list) ->
            list.firstNotNullOfOrNull { it.poster?.takeIf(String::isNotBlank) }
        }
        val byKey = LinkedHashMap<String, IrisHistoryEntry>()
        fun add(e: IrisHistoryEntry) {
            val key = e.id + ":" + e.season + ":" + e.episode
            val old = byKey[key]
            if (old == null || e.at > old.at) byKey[key] = e.copy(title = e.title.ifBlank { old?.title.orEmpty() })
        }
        watched.forEach { w ->
            add(IrisHistoryEntry(w.contentId, w.contentType, w.title, w.season, w.episode, w.watchedAt, w.poster))
        }
        // Une ligne de progression a zero (episode suivant prepare, rien de lu) n'est pas un visionnage.
        progress.filter { it.lastWatched > 0L && (it.position > 0L || (it.progressPercent ?: 0f) > 0f) }.forEach { p ->
            add(IrisHistoryEntry(p.contentId, p.contentType, p.name, p.season, p.episode, p.lastWatched, p.poster))
        }
        val entries = byKey.values.sortedByDescending { it.at }.take(HISTORY_MAX).map { e ->
            if (!e.image.isNullOrBlank()) e
            else e.copy(
                image = progressImage[e.id]
                    ?: runCatching { metaRepository.getCachedMeta(e.type, e.id) }.getOrNull()?.poster?.takeIf(String::isNotBlank)
                    ?: posters[e.id]
            )
        }
        val missing = entries.filter { it.image.isNullOrBlank() }.distinctBy { it.id }
        if (missing.isNotEmpty()) viewModelScope.launch { fetchPosters(missing) }
        return entries.filter { it.title.isNotBlank() }
    }

    /** Les affiches manquantes, titre par titre, via les addons de metadonnees (comme une fiche). */
    private suspend fun fetchPosters(entries: List<IrisHistoryEntry>) {
        val todo = synchronized(posterRequested) {
            entries.filter { posterRequested.add(it.id) }.take(POSTER_FETCH_MAX)
        }
        todo.forEach { e ->
            val type = if (e.type.equals("movie", ignoreCase = true)) "movie" else "series"
            val poster = withTimeoutOrNull(POSTER_TIMEOUT_MS) {
                runCatching {
                    metaRepository.getMetaFromAllAddons(type, e.id).first { it !is NetworkResult.Loading }
                }.getOrNull()
            }?.let { (it as? NetworkResult.Success)?.data?.let { m -> m.poster ?: m.background } }
            if (!poster.isNullOrBlank()) historyPosters.value = historyPosters.value + (e.id to poster)
        }
    }

    /**
     * Les logos des titres (la « typo » du film) pour les cartes qui n'en ont pas : d'abord la fiche
     * deja en cache, sinon une seule demande par titre aux addons de metadonnees, comme une fiche.
     * Une carte sans logo garde son titre en texte.
     */
    private val _logos = MutableStateFlow<Map<String, String>>(emptyMap())
    val logos: StateFlow<Map<String, String>> = _logos
    private val logoRequested = HashSet<String>()

    fun requestLogos(items: List<Pair<String, String>>) {
        val todo = synchronized(logoRequested) {
            items.distinctBy { it.first }.filter { logoRequested.add(it.first) }.take(LOGO_FETCH_MAX)
        }
        if (todo.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            todo.forEach { (id, rawType) ->
                val type = if (rawType.equals("movie", ignoreCase = true)) "movie" else "series"
                val logo = runCatching { metaRepository.getCachedMeta(type, id) }.getOrNull()?.logo
                    ?.takeIf { it.isNotBlank() }
                    ?: withTimeoutOrNull(POSTER_TIMEOUT_MS) {
                        runCatching {
                            metaRepository.getMetaFromAllAddons(type, id).first { it !is NetworkResult.Loading }
                        }.getOrNull()
                    }?.let { (it as? NetworkResult.Success)?.data?.logo }?.takeIf { it.isNotBlank() }
                if (logo != null) _logos.update { it + (id to logo) }
            }
        }
    }

    val series: StateFlow<List<IrisFollowedSeries>?> = combine(
        progressRepository.allProgress,
        libraryRepository.libraryItems
    ) { progress, saved -> progress to saved }
        .distinctUntilChanged()
        .mapLatest { (progress, saved) ->
            withContext(Dispatchers.Default) {
                val watchedByShow = runCatching { progressRepository.getWatchedShowEpisodes() }.getOrDefault(emptyMap())
                buildSeries(progress, saved, watchedByShow)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun buildSeries(
        progress: List<WatchProgress>,
        saved: List<LibraryEntry>,
        watchedByShow: Map<String, Set<Pair<Int, Int>>>
    ): List<IrisFollowedSeries> {
        // La derniere activite de chaque serie : son episode le plus recent.
        val latest = progress
            .filter { !it.contentType.equals("movie", ignoreCase = true) && it.season != null }
            .groupBy { it.contentId }
            .mapValues { (_, list) -> list.maxBy { it.lastWatched } }
        val savedSeries = saved.filter { !it.type.equals("movie", ignoreCase = true) }
        val ids = (latest.values.sortedByDescending { it.lastWatched }.map { it.contentId } +
            savedSeries.sortedByDescending { it.listedAt }.map { it.id }).distinct()
        return ids.take(SERIES_MAX).mapNotNull { id ->
            val last = latest[id]
            val entry = savedSeries.firstOrNull { it.id == id }
            val type = last?.contentType ?: entry?.type ?: return@mapNotNull null
            val meta = runCatching { metaRepository.getCachedMeta(type, id) }.getOrNull()
            val season = last?.season
            val watchedSet = watchedByShow[id].orEmpty()
            val total = season?.let { s ->
                meta?.videos?.count { it.season == s && (it.episode ?: 0) > 0 }?.takeIf { it > 0 }
            }
            val watched = if (season != null && total != null) watchedSet.count { it.first == season } else null
            IrisFollowedSeries(
                id = id,
                type = type,
                // Une serie sans nom connu n'est pas montree : une carte vide n'apprend rien.
                name = listOf(last?.name, entry?.name, meta?.name).firstOrNull { !it.isNullOrBlank() }
                    ?: return@mapNotNull null,
                image = listOf(meta?.background, last?.backdrop, entry?.background, entry?.landscapePoster,
                    meta?.poster, last?.poster, entry?.poster).firstOrNull { !it.isNullOrBlank() },
                logo = meta?.logo ?: last?.logo ?: entry?.logo,
                season = season,
                episode = last?.episode,
                watched = watched?.coerceAtMost(total ?: watched),
                total = total,
                lastActivity = last?.lastWatched ?: entry?.listedAt ?: 0L
            )
        }
    }

    private companion object {
        const val RESUME_MAX = 30
        const val HISTORY_MAX = 200
        const val POSTER_FETCH_MAX = 40
        const val POSTER_TIMEOUT_MS = 8_000L
        const val SERIES_MAX = 40
        const val LOGO_FETCH_MAX = 120
    }
}
