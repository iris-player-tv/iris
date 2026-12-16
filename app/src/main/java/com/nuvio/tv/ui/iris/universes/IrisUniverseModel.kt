package com.nuvio.tv.ui.iris.universes

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.R
import com.nuvio.tv.core.iris.IrisFilmProgress
import com.nuvio.tv.core.iris.IrisSagaFilmRef
import com.nuvio.tv.core.iris.IrisSagaProgress
import com.nuvio.tv.core.iris.IrisSagaProgressCalc
import com.nuvio.tv.core.tmdb.TmdbIdStore
import com.nuvio.tv.core.tmdb.TmdbService
import com.nuvio.tv.data.local.CollectionsDataStore
import com.nuvio.tv.data.remote.api.TmdbApi
import com.nuvio.tv.domain.model.AddonCatalogCollectionSource
import com.nuvio.tv.domain.model.Collection
import com.nuvio.tv.domain.model.CollectionFolder
import com.nuvio.tv.domain.model.TmdbCollectionMediaType
import com.nuvio.tv.domain.model.TmdbCollectionSource
import com.nuvio.tv.domain.model.TmdbCollectionSourceType
import com.nuvio.tv.domain.repository.WatchProgressRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * UNE saga, telle que l'Univers la montre. Elle vient des collections du profil, jamais d'une
 * liste codee en dur :
 *  - une source TMDB de type COLLECTION, ou un catalogue « saga-<id> » de Catalogue FR (son
 *    identifiant EST celui de la collection TMDB) -- les deux designent la meme saga ;
 *  - une LISTE TMDB rangee dans une collection de sagas : c'est ainsi qu'on corrigeait l'ordre
 *    des films (Harry Potter, James Bond…). Son ordre est celui de la liste.
 * `key` les distingue : « c86311 » (collection) ou « l8714128 » (liste).
 */
@Immutable
data class IrisSaga(
    val key: String,
    val tmdbId: Int,
    val list: Boolean,
    /** Le nom donne dans la collection ; null pour un catalogue d'addon (TMDB le fournira). */
    val title: String?,
    /** Le dossier qui la range (« Action et aventure ») : c'est lui qui fait les rangees. */
    val shelfId: String,
    val shelfTitle: String
)

/** Ce que TMDB dit d'une saga : une requete, gardee sur le disque. */
@Immutable
data class IrisSagaInfo(
    val name: String?,
    val overview: String?,
    val backdrop: String?,
    val poster: String?,
    val films: List<IrisSagaFilm>,
    val fetchedAt: Long = 0L
) {
    val firstYear: Int? get() = films.mapNotNull { it.year }.minOrNull()
    val lastYear: Int? get() = films.mapNotNull { it.year }.maxOrNull()
}

/**
 * Le logo d'une saga en francais (fanart.tv, sinon TMDB) ; `url` vide = aucun trouve, on
 * re-verifie apres [LOGO_RECHECK_MS].
 */
@Immutable
data class IrisSagaLogo(val url: String, val checkedAt: Long)

@Immutable
data class IrisSagaFilm(
    val tmdbId: Int,
    val title: String,
    val year: Int?,
    val released: String?,
    val poster: String?,
    val backdrop: String?,
    val overview: String?
) {
    /** L'identifiant que la fiche d'Arc sait ouvrir (le meme que ses sources TMDB). */
    val itemId: String get() = "tmdb:$tmdbId"
}

/** Retirer une saga du haut de l'Univers : pour un temps, ou pour de bon. */
enum class IrisSagaHide { LATER, NEVER }

/**
 * Une saga retiree, et depuis quand. « Plus tard » dure [HIDE_LATER_MS] ; les deux tombent des
 * qu'un de ses films est relance apres coup (voir [IrisSagaStore.sagasFromHistory]).
 */
@Immutable
data class IrisSagaHidden(val mode: IrisSagaHide, val at: Long) {
    fun active(now: Long): Boolean = mode == IrisSagaHide.NEVER || now - at < HIDE_LATER_MS
}

/** Ce que seule la page d'une saga demande : la duree, le logo, la collection du film. */
@Immutable
data class IrisFilmExtra(val runtime: Int?, val logo: String?, val collection: Int?)

private val SAGA_CATALOG = Regex("""^saga-(\d+)$""")

private fun CollectionFolder.collectionSagaIds(): List<Pair<Int, String?>> = sources.mapNotNull { source ->
    when (source) {
        is TmdbCollectionSource ->
            if (source.sourceType == TmdbCollectionSourceType.COLLECTION && source.tmdbId != null) {
                source.tmdbId to source.title.takeIf { it.isNotBlank() }
            } else null
        is AddonCatalogCollectionSource ->
            SAGA_CATALOG.matchEntire(source.catalogId)?.groupValues?.get(1)?.toIntOrNull()?.let { it to null }
        else -> null
    }
}

/** Une collection de sagas : elle en contient au moins une, ou son nom le dit. */
private fun Collection.holdsSagaCollection(): Boolean =
    folders.any { it.holdsSagas() } || "saga" in irisFold(title) || "saga" in irisFold(id)

/** Les sagas d'un profil, dans l'ordre de ses collections. */
fun extractSagas(collections: List<Collection>): List<IrisSaga> {
    val seen = HashSet<String>()
    val out = ArrayList<IrisSaga>()
    collections.forEach { collection ->
        val sagaCollection = collection.holdsSagaCollection()
        collection.folders.forEach { folder ->
            val found = ArrayList<Triple<Boolean, Int, String?>>()
            folder.collectionSagaIds().forEach { (id, title) -> found += Triple(false, id, title) }
            if (sagaCollection) {
                folder.sources.forEach { source ->
                    if (source is TmdbCollectionSource && source.sourceType == TmdbCollectionSourceType.LIST &&
                        source.tmdbId != null && source.mediaType == TmdbCollectionMediaType.MOVIE
                    ) found += Triple(true, source.tmdbId, source.title.takeIf { it.isNotBlank() })
                }
            }
            if (found.isEmpty()) return@forEach
            // L'ancienne disposition : une tuile par saga. Le dossier porte alors le nom de la
            // saga, et c'est la collection qui fait la rangee.
            val single = found.size == 1
            val shelfId = if (single) collection.id else folder.id
            val shelfTitle = if (single) collection.title else folder.title
            found.forEach { (list, id, title) ->
                val key = (if (list) "l" else "c") + id
                if (seen.add(key)) {
                    out += IrisSaga(key, id, list, if (single) folder.title.ifBlank { title ?: "" }.ifBlank { null } else title, shelfId, shelfTitle)
                }
            }
        }
    }
    // Le Marvel Cinematic Universe en entier, devant la premiere saga Marvel du profil : aucune
    // collection TMDB ne le contient, et l'ordre de l'histoire traverse toutes les sagas Marvel.
    val marvel = out.indexOfFirst { !it.list && it.tmdbId in MCU_COLLECTIONS }
    if (marvel >= 0) {
        val m = out[marvel]
        out.add(marvel, IrisSaga(MCU_SAGA_KEY, 0, false, MCU_TITLE, m.shelfId, m.shelfTitle))
    }
    return out
}

/** Un dossier qui contient au moins une saga TMDB (collection ou catalogue « saga-<id> »). */
fun CollectionFolder.holdsSagas(): Boolean = sources.any { source ->
    (source is TmdbCollectionSource && source.sourceType == TmdbCollectionSourceType.COLLECTION) ||
        (source is AddonCatalogCollectionSource && SAGA_CATALOG.matches(source.catalogId))
}

/** Les dossiers des collections de sagas (listes comprises) : ils ne sont pas des « collections ». */
internal fun sagaFolderIds(collections: List<Collection>): Set<String> =
    collections.filter { it.holdsSagaCollection() }.flatMap { c -> c.folders.map { c.id + "/" + it.id } }.toSet()

/** Pour comparer une recherche a un nom : minuscules, sans accents. */
fun irisFold(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase(Locale.ROOT)

private val SAGA_SUFFIX = Regex("""\s*([-–:]\s*)?(la\s+)?(saga|collection)\s*$""", RegexOption.IGNORE_CASE)
private val SAGA_PREFIX = Regex("""^(saga|collection)\s+""", RegexOption.IGNORE_CASE)

/** « Pirates des Caraïbes - Saga » → « Pirates des Caraïbes ». */
fun irisSagaName(raw: String): String =
    raw.replace(SAGA_SUFFIX, "").replace(SAGA_PREFIX, "").trim().ifBlank { raw }

internal fun irisToday(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

internal fun IrisSagaFilm.isReleased(today: String): Boolean = !released.isNullOrBlank() && released <= today

private const val IMG = "https://image.tmdb.org/t/p/"
private const val STALE_MS = 7L * 24 * 60 * 60 * 1000
private const val LOGO_RECHECK_MS = 14L * 24 * 60 * 60 * 1000
/** Date des regles de logo actuelles : une absence constatee avant est re-verifiee tout de suite. */
private const val LOGO_RULES_AT = 1797422400000L
private const val FANART_MOVIES = "https://webservice.fanart.tv/v3.2/movies/"
private const val FILE_NAME = "iris/sagas.json"
private const val PREFS_FILE = "iris/saga-prefs.json"
private const val HIDE_LATER_MS = 14L * 24 * 60 * 60 * 1000

/** La saga « Marvel Cinematic Universe », construite film par film ([IrisChronology.MCU]). */
const val MCU_SAGA_KEY = "mcu"
private const val MCU_TITLE = "Marvel Cinematic Universe"
/** La societe Marvel Studios chez TMDB (son logo sert a la saga MCU). */
private const val MARVEL_STUDIOS = 420
/** Les collections TMDB des films Marvel Studios : leur presence fait apparaitre la saga MCU. */
private val MCU_COLLECTIONS = setOf(86311, 131292, 131295, 131296, 284433, 422834, 529892, 531241, 618529, 623911)

/** L'ordre choisi pour une saga : la MCU s'ouvre dans l'ordre de l'histoire, les autres de sortie. */
fun irisChronoOn(key: String, prefs: Map<String, Boolean>): Boolean = prefs[key] ?: (key == MCU_SAGA_KEY)

/** Les infos, avec l'ordre de l'histoire la ou il est choisi. */
fun irisOrdered(infos: Map<String, IrisSagaInfo>, prefs: Map<String, Boolean>): Map<String, IrisSagaInfo> =
    infos.mapValues { (key, info) ->
        if (irisChronoOn(key, prefs)) IrisChronology.reorder(info.films)?.let { info.copy(films = it) } ?: info else info
    }

/**
 * Le cache des sagas, partage par l'Univers, la page d'une saga et la recherche.
 *
 * PERFORMANCES (175 sagas) : rien n'est charge en masse. Une saga n'est demandee a TMDB que
 * quand sa carte est composee (donc visible), trois requetes au plus en meme temps, et ce qui
 * est appris reste sur le disque (`iris/sagas.json`) : au lancement suivant, l'Univers repart
 * de la. Les correspondances TMDB → IMDb viennent du magasin d'Arc (`TmdbIdStore`), lui aussi
 * sur le disque ; on ne demande au reseau que celles qu'on n'a jamais vues.
 */
@Singleton
class IrisSagaStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: TmdbApi,
    private val tmdbService: TmdbService,
    private val idStore: TmdbIdStore,
    private val http: OkHttpClient,
    watchProgress: WatchProgressRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val file = File(context.filesDir, FILE_NAME)
    private val prefsFile = File(context.filesDir, PREFS_FILE)
    private val loaded = CompletableDeferred<Unit>()

    private val _infos = MutableStateFlow<Map<String, IrisSagaInfo>>(emptyMap())
    val infos: StateFlow<Map<String, IrisSagaInfo>> = _infos.asStateFlow()
    private val _extras = MutableStateFlow<Map<Int, IrisFilmExtra>>(emptyMap())
    val extras: StateFlow<Map<Int, IrisFilmExtra>> = _extras.asStateFlow()
    /** tmdbId → IMDb ; "" = TMDB n'en a pas ; absent = pas encore connu. */
    private val _imdb = MutableStateFlow<Map<Int, String>>(emptyMap())
    val imdb: StateFlow<Map<Int, String>> = _imdb.asStateFlow()
    /** sagaKey → logo en francais (ou son absence verifiee). */
    private val _logos = MutableStateFlow<Map<String, IrisSagaLogo>>(emptyMap())
    val logos: StateFlow<Map<String, IrisSagaLogo>> = _logos.asStateFlow()
    /** sagaKey → ordre de l'histoire (true) ou de sortie (false) ; absent = le defaut. */
    private val _chrono = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val chrono: StateFlow<Map<String, Boolean>> = _chrono.asStateFlow()
    /** Les sagas retirees du haut de l'Univers. */
    private val _hidden = MutableStateFlow<Map<String, IrisSagaHidden>>(emptyMap())
    val hidden: StateFlow<Map<String, IrisSagaHidden>> = _hidden.asStateFlow()

    /** Null tant que l'historique n'a pas repondu : inconnu n'est pas zero. */
    val watched: StateFlow<Set<String>?> = watchProgress.observeWatchedMovieIds()
        .map<Set<String>, Set<String>?> { it }
        .catch { emit(emptySet()) }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), null)

    val started: StateFlow<Map<String, IrisFilmProgress>> = watchProgress.allProgress
        .map { list ->
            list.filter { it.contentType.equals("movie", ignoreCase = true) && it.isInProgress() }
                .associate { p ->
                    p.contentId to IrisFilmProgress(
                        fraction = p.progressPercentage,
                        remainingMinutes = if (p.duration > 0) (p.remainingTime / 60_000L).toInt() else null
                    )
                }
        }
        .catch { emit(emptyMap()) }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Les films de l'historique, du plus recent au plus ancien, avec leur date. */
    private val recentMovies = watchProgress.allProgress
        .map { list ->
            list.filter { it.contentType.equals("movie", ignoreCase = true) }
                .sortedByDescending { it.lastWatched }
                .distinctBy { it.contentId }
                .take(12)
                .map { it.contentId to it.lastWatched }
        }

    private val infoGate = Semaphore(3)
    private val idGate = Semaphore(3)
    private val extraGate = Semaphore(3)
    private val logoGate = Semaphore(4)
    private val pendingLogos = ConcurrentHashMap.newKeySet<String>()
    private val pendingInfo = ConcurrentHashMap.newKeySet<String>()
    private val pendingIds = ConcurrentHashMap.newKeySet<Int>()
    private val pendingExtras = ConcurrentHashMap.newKeySet<Int>()
    private var saveJob: Job? = null
    private val saveLock = Any()

    init {
        scope.launch {
            runCatching { readDisk() }
            runCatching { readPrefs() }
            // Les IMDb deja connus d'Arc, d'un coup et sans reseau.
            runCatching {
                val known = HashMap<Int, String>()
                idStore.load().forEach { (key, imdb) ->
                    if (key.endsWith(":movie")) key.substringBefore(':').toIntOrNull()?.let { known[it] = imdb }
                }
                if (known.isNotEmpty()) _imdb.update { known + it }
            }
            loaded.complete(Unit)
        }
    }

    private fun language(): String = Locale.getDefault().toLanguageTag().ifBlank { "fr-FR" }

    /** Demande une saga ; `ids` : apprendre aussi les IMDb de ses films (pour la progression). */
    fun request(saga: IrisSaga, ids: Boolean = true) {
        scope.launch {
            loaded.await()
            val have = _infos.value[saga.key]
            val info = if (have == null || System.currentTimeMillis() - have.fetchedAt > STALE_MS) {
                fetch(saga) ?: have
            } else have
            if (info != null) fetchLogo(saga, info)
            if (info != null && ids) resolveIds(info)
        }
    }

    /**
     * Les logos de toutes les sagas, dans l'ordre donne (les rangees du haut d'abord). Sans ca,
     * un logo n'etait demande que pour une saga pas encore connue, ou ouverte : apres un premier
     * passage, presque toutes les tuiles restaient en texte. Une saga deja tranchee ne coute rien.
     */
    fun requestLogos(sagas: List<IrisSaga>) {
        sagas.forEach { saga ->
            scope.launch {
                loaded.await()
                val info = _infos.value[saga.key] ?: fetch(saga) ?: return@launch
                fetchLogo(saga, info)
            }
        }
    }

    /** Durees et logos des films d'une saga : seulement quand on l'ouvre. */
    fun requestExtras(info: IrisSagaInfo) {
        scope.launch {
            loaded.await()
            info.films.forEach { film -> if (!_extras.value.containsKey(film.tmdbId)) fetchExtra(film.tmdbId) }
        }
    }

    /**
     * Les sagas de l'historique, la plus recente d'abord : celle dont on a lance ou vu un film
     * en dernier. On remonte les 12 derniers films ; pour chacun, une saga deja connue qui le
     * contient (listes comprises), sinon sa collection TMDB.
     */
    suspend fun sagasFromHistory(sagas: List<IrisSaga>, onFound: (IrisSaga) -> Unit = {}): List<IrisSaga> {
        loaded.await()
        val recent = withTimeoutOrNull(4_000) { recentMovies.first() } ?: return emptyList()
        val byCollection = sagas.filter { !it.list && it.key != MCU_SAGA_KEY }.associateBy { it.tmdbId }
        val out = LinkedHashSet<IrisSaga>()
        for ((contentId, watchedAt) in recent) {
            val tmdbId = contentId.removePrefix("tmdb:").toIntOrNull()
                ?: (if (contentId.startsWith("tt")) runCatching { tmdbService.imdbToTmdb(contentId, "movie") }.getOrNull() else null)
                ?: continue
            // La saga propre au film d'abord (Thor plutot que la MCU entiere).
            val holds = { s: IrisSaga -> _infos.value[s.key]?.films?.any { it.tmdbId == tmdbId } == true }
            val found = sagas.firstOrNull { it.key != MCU_SAGA_KEY && holds(it) } ?: sagas.firstOrNull(holds)
                ?: (_extras.value[tmdbId] ?: fetchExtra(tmdbId))?.collection?.let(byCollection::get)
                ?: continue
            // Un film relance apres le retrait d'une saga la fait revenir.
            _hidden.value[found.key]?.let { if (watchedAt > it.at) unhide(found.key) }
            if (out.add(found)) onFound(found)
        }
        return out.toList()
    }

    private suspend fun fetch(saga: IrisSaga): IrisSagaInfo? {
        if (!pendingInfo.add(saga.key)) return null
        return try {
            infoGate.withPermit {
                when {
                    saga.key == MCU_SAGA_KEY -> fetchMcu()
                    saga.list -> fetchList(saga.tmdbId)
                    else -> fetchCollection(saga.tmdbId)
                }
            }
                ?.also { info ->
                    _infos.update { it + (saga.key to info) }
                    scheduleSave()
                }
        } finally {
            pendingInfo.remove(saga.key)
        }
    }

    private suspend fun fetchCollection(id: Int): IrisSagaInfo? {
        val body = runCatching { api.getCollectionDetails(id, BuildConfig.TMDB_API_KEY, language()).body() }
            .getOrNull() ?: return null
        val films = body.parts.orEmpty().mapNotNull { part ->
            val title = part.title?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            IrisSagaFilm(
                tmdbId = part.id,
                title = title,
                year = part.releaseDate?.take(4)?.toIntOrNull(),
                released = part.releaseDate?.takeIf { it.isNotBlank() },
                poster = part.posterPath?.let { IMG + "w342" + it },
                backdrop = part.backdropPath?.let { IMG + "w780" + it },
                overview = part.overview?.takeIf { it.isNotBlank() }
            )
        }
            // L'ordre de sortie, que Nuvio ne sait pas donner : les films sans date (annonces)
            // passent a la fin.
            .sortedWith(compareBy<IrisSagaFilm> { it.released == null }.thenBy { it.released })
        return IrisSagaInfo(
            name = body.name?.takeIf { it.isNotBlank() },
            overview = body.overview?.takeIf { it.isNotBlank() },
            backdrop = body.backdropPath?.let { IMG + "w1280" + it },
            poster = body.posterPath?.let { IMG + "w342" + it },
            films = films,
            fetchedAt = System.currentTimeMillis()
        )
    }

    /**
     * La saga MCU : ses films un par un (aucune collection TMDB ne les reunit), rendus dans
     * l'ordre de sortie comme les autres ; l'ordre de l'histoire vient de [IrisChronology]. Si
     * plus d'un film sur quatre manque, on redemandera plutot que de garder une saga trouee.
     */
    private suspend fun fetchMcu(): IrisSagaInfo? {
        val details = IrisChronology.MCU.map { id ->
            id to runCatching { api.getMovieDetails(id, BuildConfig.TMDB_API_KEY, language()).body() }.getOrNull()
        }
        val films = details.mapNotNull { (id, d) ->
            val title = d?.title?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            IrisSagaFilm(
                tmdbId = id,
                title = title,
                year = d.releaseDate?.take(4)?.toIntOrNull(),
                released = d.releaseDate?.takeIf { it.isNotBlank() },
                poster = d.posterPath?.let { IMG + "w342" + it },
                backdrop = d.backdropPath?.let { IMG + "w780" + it },
                overview = d.overview?.takeIf { it.isNotBlank() }
            )
        }.sortedWith(compareBy<IrisSagaFilm> { it.released == null }.thenBy { it.released })
        if (films.size * 4 < IrisChronology.MCU.size * 3) return null
        return IrisSagaInfo(
            name = MCU_TITLE,
            overview = context.getString(R.string.iris_saga_mcu_overview),
            backdrop = details.firstOrNull { it.first == 299534 }?.second?.backdropPath?.let { IMG + "w1280" + it }
                ?: films.firstOrNull { it.backdrop != null }?.backdrop,
            poster = films.firstOrNull { it.poster != null }?.poster,
            films = films,
            fetchedAt = System.currentTimeMillis()
        )
    }

    /** Une liste TMDB : ses films DANS L'ORDRE DE LA LISTE (c'est pour lui qu'elle existe). */
    private suspend fun fetchList(id: Int): IrisSagaInfo? {
        val first = runCatching { api.getListDetails(id, BuildConfig.TMDB_API_KEY, language(), 1).body() }
            .getOrNull() ?: return null
        val items = first.items.orEmpty().toMutableList()
        val pages = (first.totalPages ?: 1).coerceAtMost(3)
        for (page in 2..pages) {
            runCatching { api.getListDetails(id, BuildConfig.TMDB_API_KEY, language(), page).body() }
                .getOrNull()?.items?.let { items += it }
        }
        val films = items
            .filter { it.mediaType == null || it.mediaType == "movie" }
            .mapNotNull { item ->
                val title = (item.title ?: item.name)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                IrisSagaFilm(
                    tmdbId = item.id,
                    title = title,
                    year = item.releaseDate?.take(4)?.toIntOrNull(),
                    released = item.releaseDate?.takeIf { it.isNotBlank() },
                    poster = item.posterPath?.let { IMG + "w342" + it },
                    backdrop = item.backdropPath?.let { IMG + "w780" + it },
                    overview = item.overview?.takeIf { it.isNotBlank() }
                )
            }
            .distinctBy { it.tmdbId }
        if (films.isEmpty()) return null
        return IrisSagaInfo(
            name = first.name?.takeIf { it.isNotBlank() },
            overview = first.description?.takeIf { it.isNotBlank() },
            backdrop = items.firstOrNull { it.backdropPath != null }?.backdropPath?.let { IMG + "w1280" + it },
            poster = items.firstOrNull { it.posterPath != null }?.posterPath?.let { IMG + "w342" + it },
            films = films,
            fetchedAt = System.currentTimeMillis()
        )
    }

    /**
     * Le titre de la saga dans sa vraie typo, en francais : d'abord fanart.tv (logos de la
     * collection TMDB, tries par langue), sinon le logo TMDB francais du film qui porte le nom
     * de la saga (« Harry Potter à l'école des sorciers » pour Harry Potter). Rien de sur :
     * le nom reste en texte, plutot que « Piège de cristal » sur la tuile Die Hard.
     * Un echec reseau n'est pas retenu : on redemandera.
     */
    private suspend fun fetchLogo(saga: IrisSaga, info: IrisSagaInfo) {
        if (saga.key == MCU_SAGA_KEY) return fetchMarvelLogo(saga)
        _logos.value[saga.key]?.let { known ->
            if (known.url.isNotEmpty() ||
                (known.checkedAt >= LOGO_RULES_AT && System.currentTimeMillis() - known.checkedAt < LOGO_RECHECK_MS)
            ) return
        }
        if (!pendingLogos.add(saga.key)) return
        try {
            val found = logoGate.withPermit {
                val fanart = fanartLogo(saga, info)
                if (!fanart.isNullOrEmpty()) return@withPermit fanart
                val tmdb = tmdbLogo(saga, info)
                if (!tmdb.isNullOrEmpty()) return@withPermit tmdb
                // Le francais d'abord ; l'anglais seulement si la marque s'ecrit pareil.
                val brand = fanartLogo(saga, info, sameBrand = true)
                when {
                    !brand.isNullOrEmpty() -> brand
                    fanart == null || tmdb == null || brand == null -> null
                    else -> ""
                }
            } ?: return
            _logos.update { it + (saga.key to IrisSagaLogo(found, System.currentTimeMillis())) }
            scheduleSave()
        } finally {
            pendingLogos.remove(saga.key)
        }
    }

    /**
     * La saga MCU n'a ni collection TMDB ni fiche fanart.tv : son logo est celui de la societe
     * Marvel Studios (TMDB, societe 420), le plus large et le mieux note. La tuile le recolore
     * (voir MARVEL_LOGO_FILTER) : son « STUDIOS » est noir.
     */
    private suspend fun fetchMarvelLogo(saga: IrisSaga) {
        _logos.value[saga.key]?.let { known ->
            if (known.url.isNotEmpty() || System.currentTimeMillis() - known.checkedAt < LOGO_RECHECK_MS) return
        }
        if (!pendingLogos.add(saga.key)) return
        try {
            val url = logoGate.withPermit {
                val request = Request.Builder()
                    .url("https://api.themoviedb.org/3/company/$MARVEL_STUDIOS/images?api_key=${BuildConfig.TMDB_API_KEY}")
                    .build()
                runCatching {
                    http.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) return@use null
                        val logos = JSONObject(response.body?.string() ?: return@use null).optJSONArray("logos")
                            ?: return@use ""
                        (0 until logos.length()).map { logos.getJSONObject(it) }
                            .filter { it.optDouble("aspect_ratio") in 3.5..5.5 && it.optString("file_path").isNotBlank() }
                            .maxByOrNull { it.optDouble("vote_average") }
                            ?.let { IMG + "w500" + it.optString("file_path") } ?: ""
                    }
                }.getOrNull()
            } ?: return
            _logos.update { it + (saga.key to IrisSagaLogo(url, System.currentTimeMillis())) }
            scheduleSave()
        } finally {
            pendingLogos.remove(saga.key)
        }
    }

    /**
     * L'adresse du logo, "" si fanart.tv n'en a pas en francais, null si une requete a echoue.
     * D'abord la fiche de la COLLECTION (« Alien – La Collection », « Indiana Jones –
     * L'Intégrale ») : elle se demande par l'identifiant TMDB de la collection, SANS
     * `source=tmdb_collection` -- cette option renvoie le premier film. Sinon, le premier film.
     */
    private fun fanartLogo(saga: IrisSaga, info: IrisSagaInfo, sameBrand: Boolean = false): String? {
        val key = BuildConfig.FANART_API_KEY.takeIf { it.isNotBlank() } ?: return ""
        val name = irisSagaName(saga.title ?: info.name ?: "")
        // Une liste TMDB n'a pas de fiche chez fanart.tv : son premier film.
        val firstFilm = if (saga.list) info.films.firstOrNull()?.tmdbId?.toString() ?: return ""
            else "${saga.tmdbId}?source=tmdb_collection"
        if (sameBrand) {
            // Dernier recours avant le texte : le logo anglais du premier film, si la marque
            // s'ecrit pareil en francais (« Star Trek », « My Hero Academia », « Evangelion »).
            return fanartFrenchLogo(key, firstFilm, expectCollection = null, sameName = name, sameBrand = true)
        }
        if (saga.list) return fanartFrenchLogo(key, firstFilm, expectCollection = null)
        val collection = fanartFrenchLogo(key, saga.tmdbId.toString(), expectCollection = saga.tmdbId, sameName = name)
        if (!collection.isNullOrEmpty()) return collection
        val film = fanartFrenchLogo(key, firstFilm, expectCollection = null)
        return when {
            !film.isNullOrEmpty() -> film
            collection == null || film == null -> null
            else -> ""
        }
    }

    /**
     * Le meilleur logo francais d'une fiche fanart.tv. `expectCollection` : la fiche doit etre
     * cette collection (un film qui aurait le meme numero TMDB ne compte pas). `sameName` : sans
     * logo francais, un logo anglais est accepte si le nom de la saga s'ecrit pareil dans les deux
     * langues (« Harry Potter Collection », « John Wick Collection ») -- il se lit en francais.
     * `sameBrand` : il suffit que le nom de la saga, sans parentheses, figure dans celui de la
     * fiche (« Evangelion » dans « Evangelion 1.0 : You Are (Not) Alone »). Un logo sans langue
     * (lang vide ou "00") est toujours accepte apres le francais.
     */
    private fun fanartFrenchLogo(
        key: String, path: String, expectCollection: Int?, sameName: String? = null, sameBrand: Boolean = false
    ): String? {
        val request = Request.Builder().url(FANART_MOVIES + path).header("api-key", key).build()
        return runCatching {
            http.newCall(request).execute().use { response ->
                if (response.code == 404) return@use ""
                if (!response.isSuccessful) return@use null
                val root = JSONObject(response.body?.string() ?: return@use null)
                if (expectCollection != null && (root.optString("tmdb_id") != expectCollection.toString() ||
                        !root.optString("name").contains("collection", ignoreCase = true))
                ) return@use ""
                fun inLang(name: String, lang: String): List<JSONObject> {
                    val arr = root.optJSONArray(name) ?: return emptyList()
                    return (0 until arr.length()).map { arr.getJSONObject(it) }
                        .filter { it.optString("lang") == lang }
                        .sortedByDescending { it.optString("likes").toIntOrNull() ?: 0 }
                }
                val english = sameName?.takeIf { it.isNotBlank() }?.let { name ->
                    val theirs = irisFold(irisSagaName(root.optString("name"))).trim()
                    val ours = irisFold(name).replace(Regex("""\(.*?\)"""), " ").trim()
                    theirs == ours || (sameBrand && ours.length >= 4 &&
                        " ${theirs.replace(Regex("[^a-z0-9]+"), " ")} ".contains(" ${ours.replace(Regex("[^a-z0-9]+"), " ")} "))
                } == true
                (inLang("hdmovielogo", "fr") + inLang("movielogo", "fr") +
                    inLang("hdmovielogo", "") + inLang("movielogo", "") +
                    inLang("hdmovielogo", "00") + inLang("movielogo", "00") +
                    (if (english) inLang("hdmovielogo", "en") + inLang("movielogo", "en") else emptyList())
                ).firstNotNullOfOrNull { logo ->
                    logo.optString("url").takeIf { it.startsWith("https://assets.fanart.tv/fanart/") }
                }?.replace("/fanart/", "/bigpreview/") ?: ""
            }
        }.getOrNull()
    }

    /** Le logo TMDB francais du film qui porte le nom de la saga ; "" s'il n'y en a pas, null en echec. */
    private suspend fun tmdbLogo(saga: IrisSaga, info: IrisSagaInfo): String? {
        val name = irisFold(irisSagaName(saga.title ?: info.name ?: "")).trim()
        if (name.isEmpty()) return ""
        val film = info.films.firstOrNull { irisFold(it.title).startsWith(name) } ?: return ""
        val images = runCatching { api.getMovieImages(film.tmdbId, BuildConfig.TMDB_API_KEY, "fr").body() }
            .getOrNull() ?: return null
        return images.logos.orEmpty()
            .firstOrNull { it.iso6391 == "fr" && !it.filePath.isNullOrBlank() }
            ?.filePath?.let { IMG + "w500" + it } ?: ""
    }

    private suspend fun resolveIds(info: IrisSagaInfo) {
        val today = irisToday()
        for (film in info.films) {
            if (!film.isReleased(today)) continue
            val id = film.tmdbId
            if (_imdb.value.containsKey(id) || !pendingIds.add(id)) continue
            try {
                idGate.withPermit {
                    val imdb = runCatching { tmdbService.tmdbToImdb(id, "movie") }.getOrNull()
                    // Null veut dire « pas d'IMDb » OU « le reseau a echoue » : seul le magasin
                    // d'Arc sait faire la difference. Un echec reste inconnu.
                    val value = imdb ?: if (idStore.hasNoImdbId("$id:movie")) "" else null
                    if (value != null) _imdb.update { it + (id to value) }
                }
            } finally {
                pendingIds.remove(id)
            }
        }
    }

    private suspend fun fetchExtra(id: Int): IrisFilmExtra? {
        _extras.value[id]?.let { return it }
        if (!pendingExtras.add(id)) return null
        return try {
            extraGate.withPermit {
                val details = runCatching { api.getMovieDetails(id, BuildConfig.TMDB_API_KEY, language()).body() }
                    .getOrNull() ?: return@withPermit null
                val lang = Locale.getDefault().language.ifBlank { "fr" }
                val logos = runCatching { api.getMovieImages(id, BuildConfig.TMDB_API_KEY, "$lang,en,null").body() }
                    .getOrNull()?.logos.orEmpty().filter { !it.filePath.isNullOrBlank() }
                val logo = (logos.firstOrNull { it.iso6391 == lang } ?: logos.firstOrNull { it.iso6391 == "en" }
                    ?: logos.firstOrNull())?.filePath?.let { IMG + "w500" + it }
                IrisFilmExtra(
                    runtime = details.runtime?.takeIf { it > 0 },
                    logo = logo,
                    collection = details.belongsToCollection?.id
                )
            }?.also { extra ->
                _extras.update { it + (id to extra) }
                scheduleSave()
            }
        } finally {
            pendingExtras.remove(id)
        }
    }

    fun setChrono(key: String, on: Boolean) {
        _chrono.update { it + (key to on) }
        savePrefs()
    }

    fun hide(key: String, mode: IrisSagaHide) {
        _hidden.update { it + (key to IrisSagaHidden(mode, System.currentTimeMillis())) }
        savePrefs()
    }

    private fun unhide(key: String) {
        _hidden.update { it - key }
        savePrefs()
    }

    private fun savePrefs() {
        scope.launch {
            synchronized(saveLock) {
                runCatching {
                    val chrono = JSONObject()
                    _chrono.value.forEach { (k, v) -> chrono.put(k, v) }
                    val hidden = JSONObject()
                    _hidden.value.forEach { (k, h) -> hidden.put(k, JSONObject().put("m", h.mode.name).put("t", h.at)) }
                    prefsFile.parentFile?.mkdirs()
                    val tmp = File(prefsFile.parentFile, prefsFile.name + ".tmp")
                    tmp.writeText(JSONObject().put("v", 1).put("chrono", chrono).put("hidden", hidden).toString())
                    if (!tmp.renameTo(prefsFile)) { prefsFile.delete(); tmp.renameTo(prefsFile) }
                }
            }
        }
    }

    private fun readPrefs() {
        if (!prefsFile.exists()) return
        val root = JSONObject(prefsFile.readText())
        root.optJSONObject("chrono")?.let { o ->
            val map = HashMap<String, Boolean>()
            o.keys().forEach { k -> map[k] = o.optBoolean(k) }
            _chrono.update { map + it }
        }
        root.optJSONObject("hidden")?.let { o ->
            val map = HashMap<String, IrisSagaHidden>()
            o.keys().forEach { k ->
                val h = o.getJSONObject(k)
                val mode = runCatching { IrisSagaHide.valueOf(h.optString("m")) }.getOrNull() ?: return@forEach
                map[k] = IrisSagaHidden(mode, h.optLong("t"))
            }
            _hidden.update { map + it }
        }
    }

    private fun scheduleSave() {
        synchronized(saveLock) {
            saveJob?.cancel()
            saveJob = scope.launch {
                delay(1_500)
                runCatching { writeDisk() }
            }
        }
    }

    private fun writeDisk() {
        val root = JSONObject().put("v", 1)
        val sagas = JSONObject()
        _infos.value.forEach { (key, info) ->
            val films = JSONArray()
            info.films.forEach { f ->
                films.put(JSONObject().put("i", f.tmdbId).put("t", f.title).putOpt("r", f.released)
                    .putOpt("p", f.poster).putOpt("b", f.backdrop).putOpt("o", f.overview))
            }
            sagas.put(key, JSONObject().putOpt("n", info.name).putOpt("o", info.overview)
                .putOpt("b", info.backdrop).putOpt("p", info.poster).put("t", info.fetchedAt).put("f", films))
        }
        root.put("sagas", sagas)
        val extras = JSONObject()
        _extras.value.forEach { (id, e) ->
            extras.put(id.toString(), JSONObject().putOpt("rt", e.runtime).putOpt("lg", e.logo).putOpt("co", e.collection))
        }
        root.put("films", extras)
        val logos = JSONObject()
        _logos.value.forEach { (key, logo) -> logos.put(key, JSONObject().put("u", logo.url).put("t", logo.checkedAt)) }
        root.put("logos", logos)
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(root.toString())
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }

    private fun readDisk() {
        if (!file.exists()) return
        val root = JSONObject(file.readText())
        val sagas = root.optJSONObject("sagas")
        if (sagas != null) {
            val map = HashMap<String, IrisSagaInfo>()
            sagas.keys().forEach { key ->
                val o = sagas.getJSONObject(key)
                val arr = o.optJSONArray("f") ?: JSONArray()
                val films = (0 until arr.length()).map { i ->
                    val f = arr.getJSONObject(i)
                    val released = f.optStringOrNull("r")
                    IrisSagaFilm(
                        tmdbId = f.getInt("i"),
                        title = f.optString("t"),
                        year = released?.take(4)?.toIntOrNull(),
                        released = released,
                        poster = f.optStringOrNull("p"),
                        backdrop = f.optStringOrNull("b"),
                        overview = f.optStringOrNull("o")
                    )
                }
                map[key] = IrisSagaInfo(o.optStringOrNull("n"), o.optStringOrNull("o"), o.optStringOrNull("b"),
                    o.optStringOrNull("p"), films, o.optLong("t"))
            }
            _infos.update { map + it }
        }
        val films = root.optJSONObject("films")
        if (films != null) {
            val map = HashMap<Int, IrisFilmExtra>()
            films.keys().forEach { key ->
                val o = films.getJSONObject(key)
                val id = key.toIntOrNull() ?: return@forEach
                map[id] = IrisFilmExtra(
                    runtime = if (o.has("rt")) o.optInt("rt") else null,
                    logo = o.optStringOrNull("lg"),
                    collection = if (o.has("co")) o.optInt("co") else null
                )
            }
            _extras.update { map + it }
        }
        val logos = root.optJSONObject("logos")
        if (logos != null) {
            val map = HashMap<String, IrisSagaLogo>()
            logos.keys().forEach { key ->
                val o = logos.getJSONObject(key)
                map[key] = IrisSagaLogo(o.optString("u"), o.optLong("t"))
            }
            _logos.update { map + it }
        }
    }
}

private fun JSONObject.optStringOrNull(name: String): String? =
    if (has(name) && !isNull(name)) optString(name).takeIf { it.isNotBlank() } else null

/** La progression d'une saga, ou null tant que l'historique n'a pas repondu. */
internal fun sagaProgress(
    info: IrisSagaInfo,
    watched: Set<String>?,
    started: Map<String, IrisFilmProgress>,
    imdb: Map<Int, String>,
    extras: Map<Int, IrisFilmExtra>,
    today: String
): IrisSagaProgress? {
    if (watched == null) return null
    return IrisSagaProgressCalc.compute(info.refs(extras), { imdb[it] }, watched, started, today)
}

internal fun IrisSagaInfo.refs(extras: Map<Int, IrisFilmExtra>): List<IrisSagaFilmRef> =
    films.map { IrisSagaFilmRef(it.tmdbId, it.released, extras[it.tmdbId]?.runtime) }

/** Ou l'Univers s'ouvre : la saga en cours, ou a defaut une saga a commencer. */
@Immutable
data class IrisSagaLandingChoice(val key: String, val fromHistory: Boolean)

@HiltViewModel
class IrisUniversesViewModel @Inject constructor(
    collectionsDataStore: CollectionsDataStore,
    private val store: IrisSagaStore,
    savedStateHandle: SavedStateHandle
) : ViewModel() {
    /** La saga d'une page de saga (route iris_saga/{sagaKey}) ; null sur l'Univers. */
    val sagaKey: String? = savedStateHandle.get<String>("sagaKey")

    /** Null tant que le profil n'a pas repondu : on n'affiche pas « aucune saga » a tort. */
    val collections: StateFlow<List<Collection>?> = collectionsDataStore.collections
        .map<List<Collection>, List<Collection>?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Les infos dans l'ordre choisi pour chaque saga (sortie, liste ou histoire). */
    val infos: StateFlow<Map<String, IrisSagaInfo>> = combine(store.infos, store.chrono) { i, c -> irisOrdered(i, c) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, irisOrdered(store.infos.value, store.chrono.value))
    val chrono: StateFlow<Map<String, Boolean>> = store.chrono
    val hidden: StateFlow<Map<String, IrisSagaHidden>> = store.hidden
    val extras: StateFlow<Map<Int, IrisFilmExtra>> = store.extras
    val imdb: StateFlow<Map<Int, String>> = store.imdb
    val logos: StateFlow<Map<String, IrisSagaLogo>> = store.logos
    val watched: StateFlow<Set<String>?> = store.watched
    val started: StateFlow<Map<String, IrisFilmProgress>> = store.started

    private val _landing = MutableStateFlow<IrisSagaLandingChoice?>(null)
    val landing: StateFlow<IrisSagaLandingChoice?> = _landing.asStateFlow()
    private val _fromHistory = MutableStateFlow<List<String>>(emptyList())
    /** Les sagas reperees dans l'historique : elles ouvrent la rangee « Commencées ». */
    val fromHistory: StateFlow<List<String>> = _fromHistory.asStateFlow()

    private var landingAsked = false
    private var allSagas: List<IrisSaga> = emptyList()

    private fun shown(key: String): Boolean = store.hidden.value[key]?.active(System.currentTimeMillis()) != true

    /** La saga du haut : la plus recente de l'historique qui n'est pas retiree, sinon la premiere du profil. */
    private fun nextLanding(): IrisSagaLandingChoice? =
        _fromHistory.value.firstOrNull(::shown)?.let { IrisSagaLandingChoice(it, true) }
            ?: allSagas.firstOrNull { shown(it.key) }?.let { IrisSagaLandingChoice(it.key, false) }

    /** Retire la saga du haut ; la suivante prend sa place tout de suite. */
    fun hideSaga(key: String, mode: IrisSagaHide) {
        store.hide(key, mode)
        if (_landing.value?.key == key) _landing.value = nextLanding()
    }

    fun setChrono(key: String, on: Boolean) {
        store.setChrono(key, on)
    }

    /** L'Univers seulement (pas la recherche, qui partage ce modele) : on remonte l'historique. */
    fun prepareLanding() {
        if (landingAsked || sagaKey != null) return
        landingAsked = true
        viewModelScope.launch {
            val sagas = extractSagas(collections.filterNotNull().first())
            allSagas = sagas
            if (sagas.isEmpty()) return@launch
            // Ce que l'historique revele arrive au fil de l'eau. La premiere saga trouvee dans
            // les 2,5 s ouvre l'Univers ; passe ce delai, on ouvre sur la premiere saga du profil
            // (avec « Commencer ») et on ne bascule plus : rien ne saute sous les yeux.
            launch {
                store.sagasFromHistory(sagas) { found ->
                    if (_landing.value == null && shown(found.key)) _landing.value = IrisSagaLandingChoice(found.key, true)
                    _fromHistory.update { it + found.key }
                    store.request(found)
                }
            }
            delay(2_500)
            if (_landing.value == null) _landing.value = nextLanding()
        }
    }

    /** Demande les infos d'une saga (sans effet si elles sont deja la ou en route). */
    fun request(saga: IrisSaga) {
        store.request(saga)
    }

    fun requestExtras(info: IrisSagaInfo) {
        store.requestExtras(info)
    }

    fun requestLogos(sagas: List<IrisSaga>) {
        store.requestLogos(sagas)
    }
}
