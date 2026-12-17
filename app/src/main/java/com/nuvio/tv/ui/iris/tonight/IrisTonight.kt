package com.nuvio.tv.ui.iris.tonight

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.R
import com.nuvio.tv.core.catalog.BuiltInCatalogProvider
import com.nuvio.tv.core.scout.ScoutAnswers
import com.nuvio.tv.core.scout.ScoutMood
import com.nuvio.tv.core.scout.ScoutPickDetail
import com.nuvio.tv.core.scout.ScoutPicksFinder
import com.nuvio.tv.core.scout.ScoutTime
import com.nuvio.tv.core.scout.ScoutTune
import com.nuvio.tv.core.scout.ScoutWatch
import com.nuvio.tv.core.scout.ScoutWhy
import com.nuvio.tv.core.scout.scoutOrderPicks
import com.nuvio.tv.core.scout.scoutWhy
import com.nuvio.tv.domain.model.Addon
import com.nuvio.tv.domain.model.CatalogRow
import com.nuvio.tv.domain.model.Collection
import com.nuvio.tv.domain.model.CollectionFolder
import com.nuvio.tv.domain.model.PosterShape
import com.nuvio.tv.domain.model.ScoutPick
import com.nuvio.tv.domain.model.ScoutPool
import com.nuvio.tv.domain.model.TmdbCollectionFilters
import com.nuvio.tv.ui.iris.IrisIcons
import com.nuvio.tv.ui.iris.home.IrisHeroKind
import com.nuvio.tv.ui.iris.home.IrisHeroModel
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * « CE SOIR, ON REGARDE QUOI ? » -- maquettes 15 (rangee d'accueil) et 16 (la page).
 *
 * Ce n'est PAS un second moteur : tout passe par celui de Scout (ScoutPicksFinder) -- son
 * vivier de gouts, ses filtres TMDB, ses exclusions (deja vu, commence, note, genres ecartes),
 * son ordre et son cache d'un jour. Iris ne fait que choisir quelle question poser pour
 * chaque envie, et dessiner la reponse.
 */
enum class IrisEnvie(val code: String, @StringRes val label: Int, @StringRes val hint: Int, val art: String?) {
    FOR_ME("pour-moi", R.string.iris_envie_for_me, R.string.iris_envie_for_me_hint, "acclaim_top"),
    CINEMA("soiree-cinema", R.string.iris_envie_cinema, R.string.iris_envie_cinema_hint, "mood_epic"),
    SHORT("film-court", R.string.iris_envie_short, R.string.iris_envie_short_hint, "length_90"),
    EPISODE("petit-episode", R.string.iris_envie_episode, R.string.iris_envie_episode_hint, "length_quick_episode"),
    FEEL_GOOD("bonne-humeur", R.string.iris_envie_feel_good, R.string.iris_envie_feel_good_hint, "mood_feel_good"),
    SURPRISE("surprends-moi", R.string.iris_envie_surprise, R.string.iris_envie_surprise_hint, null),
    GEMS("pepites", R.string.iris_envie_gems, R.string.iris_envie_gems_hint, "acclaim_gems"),
    FAMILY("en-famille", R.string.iris_envie_family, R.string.iris_envie_family_hint, "mood_laugh"),
    CHILLS("frissons", R.string.iris_envie_chills, R.string.iris_envie_chills_hint, "mood_scary");

    val icon: ImageVector
        get() = when (this) {
            FOR_ME -> IrisIcons.Sparkles
            CINEMA -> IrisIcons.Film
            SHORT -> IrisIcons.Clock
            EPISODE -> IrisIcons.Tv
            FEEL_GOOD -> IrisIcons.Smile
            SURPRISE -> IrisIcons.Shuffle
            GEMS -> IrisIcons.Gem
            FAMILY -> IrisIcons.Users
            CHILLS -> IrisIcons.Ghost
        }

    /** L'image fournie avec l'application (celle des tuiles de Scout), quand il y en a une. */
    val cover: String? get() = art?.let { "file:///android_asset/scout_art/$it.webp" }

    companion object {
        /** Les tuiles de l'accueil : sept au plus, choisies dans les parametres (IrisEnvieHome). */
        val home: List<IrisEnvie> get() = IrisEnvieHome.list.value
        fun of(code: String?): IrisEnvie? = entries.firstOrNull { it.code == code }
    }
}

/** « Toutes mes envies » : la tuile qui ouvre la page sur toutes les envies. */
const val IRIS_ENVIE_ALL = "toutes"
const val IRIS_TONIGHT_COLLECTION = "iris_tonight"

/** La 1re proposition d'une envie, telle que le hero de l'accueil la montre. */
data class IrisTonightPreview(val pick: ScoutPick, val logo: String?, val detail: ScoutPickDetail?)

/** 1 h 40 a 3 h, grand spectacle, bien notes -- sans etre trop exigeant sur la note. */
private val CINEMA_FILTERS = TmdbCollectionFilters(
    withRuntimeGte = 100,
    withRuntimeLte = 180,
    withGenres = "28|12|878|14|10752|36|37",
    voteAverageGte = 7.0,
    voteCountGte = 1000
)
private const val DAY_MS = 24L * 60 * 60 * 1000
private const val ROW_SIZE = 20

@Singleton
class IrisTonight @Inject constructor(private val finder: ScoutPicksFinder) {
    private val memory = ConcurrentHashMap<String, Pair<Long, List<ScoutPick>>>()
    private val locks = ConcurrentHashMap<String, Mutex>()

    private fun rowKey(envie: IrisEnvie) = "iris_tonight_${envie.code}"

    /** Les propositions d'une envie : gardees un jour (cache de Scout), deja vus ecartes. */
    suspend fun picks(envie: IrisEnvie): List<ScoutPick> {
        val lock = locks.getOrPut(envie.code) { Mutex() }
        return lock.withLock {
            val now = System.currentTimeMillis()
            memory[envie.code]?.takeIf { now - it.first < DAY_MS }?.let { return@withLock it.second }
            val kept = runCatching { finder.keptRow(rowKey(envie)) }.getOrNull()
            if (!kept.isNullOrEmpty()) {
                memory[envie.code] = now to kept
                return@withLock kept
            }
            val built = runCatching { build(envie) }.getOrDefault(emptyList())
            if (built.isNotEmpty()) {
                memory[envie.code] = now to built
                runCatching { finder.keepRow(rowKey(envie), built) }
            }
            built
        }
    }

    /** Ce qui est deja en memoire ou dans le cache du jour de Scout, sans rien demander au reseau. */
    suspend fun cached(envie: IrisEnvie): List<ScoutPick>? {
        val now = System.currentTimeMillis()
        memory[envie.code]?.takeIf { now - it.first < DAY_MS }?.let { return it.second }
        return runCatching { finder.keptRow(rowKey(envie)) }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    suspend fun preview(envie: IrisEnvie): IrisTonightPreview? {
        val pick = picks(envie).firstOrNull() ?: return null
        return IrisTonightPreview(pick, logo(pick), detail(pick))
    }

    suspend fun detail(pick: ScoutPick): ScoutPickDetail? = runCatching { finder.detail(pick, false) }.getOrNull()

    suspend fun logo(pick: ScoutPick): String? = runCatching { finder.logo(pick) }.getOrNull()

    private suspend fun build(envie: IrisEnvie): List<ScoutPick> {
        if (finder.pool() == null) runCatching { finder.refreshPool() }
        val pool = finder.pool()
        val exclusions = finder.exclusions()
        // Le meme ordre toute la journee, un autre demain.
        val seed = System.currentTimeMillis() / DAY_MS * 31 + envie.ordinal
        val candidates = candidates(envie, pool)
        val ordered = if (envie == IrisEnvie.SURPRISE) {
            candidates.distinctBy { it.key }.filterNot(exclusions::blocks).shuffled(Random(seed))
        } else scoutOrderPicks(candidates, pool, exclusions, seed)
        return ordered.filter { !it.backdrop.isNullOrBlank() }.take(ROW_SIZE)
    }

    private suspend fun twoPages(fetch: suspend (Int) -> List<ScoutPick>): List<ScoutPick> =
        runCatching { fetch(1) }.getOrDefault(emptyList()) + runCatching { fetch(2) }.getOrDefault(emptyList())

    private suspend fun candidates(envie: IrisEnvie, pool: ScoutPool?): List<ScoutPick> = when (envie) {
        IrisEnvie.FOR_ME -> pool?.picked.orEmpty()
        IrisEnvie.GEMS -> pool?.gems.orEmpty().ifEmpty {
            twoPages { finder.fetch(ScoutAnswers(tunes = setOf(ScoutTune.HIDDEN_GEMS)), it, false) }
        }
        IrisEnvie.SURPRISE -> finder.surprisePool().ifEmpty { pool?.picked.orEmpty() }
        IrisEnvie.SHORT -> twoPages { finder.fetch(ScoutAnswers(watch = ScoutWatch.MOVIE, time = ScoutTime.SHORT), it, false) }
        IrisEnvie.CINEMA -> twoPages { finder.discoverMovies(CINEMA_FILTERS, it, "popularity.desc") } +
            runCatching { finder.discoverMovies(CINEMA_FILTERS, 1, "vote_count.desc") }.getOrDefault(emptyList())
        IrisEnvie.EPISODE -> twoPages { finder.fetch(ScoutAnswers(watch = ScoutWatch.SERIES, time = ScoutTime.QUICK_EPISODES), it, false) }
        IrisEnvie.FEEL_GOOD -> twoPages { finder.fetch(ScoutAnswers(mood = ScoutMood.FEEL_GOOD), it, false) }
        IrisEnvie.FAMILY -> twoPages { finder.fetch(ScoutAnswers(family = true), it, false) }
        IrisEnvie.CHILLS -> {
            val scary = twoPages { finder.fetch(ScoutAnswers(mood = ScoutMood.SCARY), it, false) }
            val edge = twoPages { finder.fetch(ScoutAnswers(mood = ScoutMood.EDGE), it, false) }
            (0 until maxOf(scary.size, edge.size)).flatMap { i -> listOfNotNull(scary.getOrNull(i), edge.getOrNull(i)) }
        }
    }
}

/** La raison, seulement ce que Scout peut affirmer. */
fun irisTonightReason(context: Context, pick: ScoutPick, detail: ScoutPickDetail?): String? =
    when (val why = scoutWhy(pick, detail)) {
        is ScoutWhy.Close -> context.getString(R.string.iris_tonight_why_close, why.name)
        ScoutWhy.Gem -> context.getString(R.string.iris_tonight_why_gem)
        ScoutWhy.WellRated -> context.getString(R.string.iris_tonight_why_rated)
        ScoutWhy.Finished -> context.getString(R.string.iris_tonight_why_finished)
        ScoutWhy.SuitsEveryone -> context.getString(R.string.iris_tonight_why_everyone)
        ScoutWhy.New -> null
    }

private val GENRES_FR = mapOf(
    28 to "Action", 12 to "Aventure", 16 to "Animation", 35 to "Comédie", 80 to "Crime", 99 to "Documentaire",
    18 to "Drame", 10751 to "Familial", 14 to "Fantastique", 36 to "Histoire", 27 to "Horreur", 10402 to "Musique",
    9648 to "Mystère", 10749 to "Romance", 878 to "Science-fiction", 10770 to "Téléfilm", 53 to "Thriller",
    10752 to "Guerre", 37 to "Western", 10759 to "Action & aventure", 10762 to "Enfants", 10765 to "Science-fiction & fantastique",
    10768 to "Guerre & politique", 10764 to "Téléréalité"
)
private val GENRES_EN = mapOf(
    28 to "Action", 12 to "Adventure", 16 to "Animation", 35 to "Comedy", 80 to "Crime", 99 to "Documentary",
    18 to "Drama", 10751 to "Family", 14 to "Fantasy", 36 to "History", 27 to "Horror", 10402 to "Music",
    9648 to "Mystery", 10749 to "Romance", 878 to "Science Fiction", 10770 to "TV Movie", 53 to "Thriller",
    10752 to "War", 37 to "Western", 10759 to "Action & Adventure", 10762 to "Kids", 10765 to "Sci-Fi & Fantasy",
    10768 to "War & Politics", 10764 to "Reality"
)

fun irisGenreNames(ids: List<Int>, max: Int = 2): String {
    val names = if (Locale.getDefault().language == "fr") GENRES_FR else GENRES_EN
    return ids.mapNotNull { names[it] }.take(max).joinToString(" / ")
}

/** « 2 h 44 », « 45 min ». */
fun irisMinutes(minutes: Int): String =
    if (minutes >= 60) "${minutes / 60} h ${"%02d".format(minutes % 60)}" else "$minutes min"

/** « 7,6 » en francais, « 7.6 » en anglais. */
fun irisRating(rating: Float): String = String.format(Locale.getDefault(), "%.1f", rating)

/** Annee, genres, duree (ou saisons), note : la ligne d'infos d'une proposition. */
fun irisPickMeta(context: Context, pick: ScoutPick, detail: ScoutPickDetail?): List<String> = listOfNotNull(
    pick.released?.take(4)?.takeIf { it.length == 4 },
    irisGenreNames(pick.genres).takeIf { it.isNotBlank() },
    if (pick.tv) detail?.seasons?.let { context.resources.getQuantityString(R.plurals.iris_tonight_seasons, it, it) }
    else detail?.minutes?.takeIf { it > 0 }?.let(::irisMinutes),
    pick.rating?.takeIf { it > 0f }?.let { "★ " + irisRating(it) }
)

/** Le hero de l'accueil quand une envie a le focus (maquette 15). */
fun irisTonightHero(context: Context, envie: IrisEnvie?, preview: IrisTonightPreview?): IrisHeroModel {
    val label = envie?.let { context.getString(it.label) } ?: context.getString(R.string.iris_envie_all)
    val kicker = context.getString(R.string.iris_tonight_kicker) + " · " + label
    if (preview == null) {
        return IrisHeroModel(
            title = label,
            // Pas d'illustration de Scout en attendant la proposition : un fond noir.
            backdrop = null,
            synopsis = envie?.let { context.getString(it.hint) } ?: context.getString(R.string.iris_envie_all_hint),
            kind = IrisHeroKind.NONE,
            kicker = kicker
        )
    }
    val pick = preview.pick
    return IrisHeroModel(
        title = pick.name,
        logo = preview.logo,
        backdrop = pick.backdrop,
        meta = irisPickMeta(context, pick, preview.detail),
        synopsis = pick.overview.orEmpty(),
        kind = IrisHeroKind.NONE,
        // Pour une serie, la fin estimee est celle d'un episode : c'est la question posee.
        runtimeMinutes = preview.detail?.minutes,
        kicker = kicker,
        reason = irisTonightReason(context, pick, preview.detail) ?: ""
    )
}

/** L'accueil : la 1re proposition de chaque envie, demandee au focus (une requete, un jour de cache). */
private const val COVER_FETCH_DELAY_MS = 1_500L

@HiltViewModel
class IrisTonightHomeViewModel @Inject constructor(private val tonight: IrisTonight) : ViewModel() {
    private val _previews = MutableStateFlow<Map<String, IrisTonightPreview>>(emptyMap())
    val previews: StateFlow<Map<String, IrisTonightPreview>> = _previews.asStateFlow()
    /**
     * L'image de chaque tuile (maquette 15) : un film de l'envie, le 2e pour ne pas doubler le
     * hero. D'abord le cache du jour ; ce qui manque est demande juste apres, sans attendre
     * le focus -- une fois par jour et par envie, le resultat est garde par Scout.
     */
    private val _covers = MutableStateFlow<Map<String, String>>(emptyMap())
    val covers: StateFlow<Map<String, String>> = _covers.asStateFlow()
    private var job: Job? = null

    init {
        viewModelScope.launch {
            // Suit le choix des envies : une envie ajoutee dans les parametres a aussi son image.
            IrisEnvieHome.list.collectLatest { home ->
                home.filter { it.code !in _covers.value }
                    .forEach { envie -> tonight.cached(envie)?.let { cover(envie, it) } }
                // L'accueil se charge d'abord ; les envies sans cache viennent ensuite, une par une.
                delay(COVER_FETCH_DELAY_MS)
                home.filter { it.code !in _covers.value }.forEach { envie ->
                    runCatching { tonight.picks(envie) }.getOrNull()
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { cover(envie, it) }
                }
            }
        }
    }

    private fun cover(envie: IrisEnvie, picks: List<ScoutPick>) {
        val url = (picks.getOrNull(1) ?: picks.firstOrNull())?.backdrop?.takeIf { it.isNotBlank() } ?: return
        val sized = url.replace(Regex("/t/p/[^/]+/"), "/t/p/w780/")
        _covers.update { it + (envie.code to sized) }
    }

    fun load(envie: IrisEnvie) {
        if (_previews.value.containsKey(envie.code)) return
        job?.cancel()
        job = viewModelScope.launch {
            tonight.preview(envie)?.let { p -> _previews.update { it + (envie.code to p) } }
            tonight.cached(envie)?.let { cover(envie, it) }
        }
    }
}

/** La page : une envie a la fois, les puces changent la selection sans ouvrir d'ecran. */
@HiltViewModel
class IrisTonightViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val tonight: IrisTonight
) : ViewModel() {
    private val _envie = MutableStateFlow(IrisEnvie.of(savedStateHandle.get<String>("envie")) ?: IrisEnvie.FOR_ME)
    val envie: StateFlow<IrisEnvie> = _envie.asStateFlow()
    /** Null pendant le chargement ; vide = rien pour cette envie ce soir. */
    private val _picks = MutableStateFlow<List<ScoutPick>?>(null)
    val picks: StateFlow<List<ScoutPick>?> = _picks.asStateFlow()
    private val _details = MutableStateFlow<Map<String, ScoutPickDetail>>(emptyMap())
    val details: StateFlow<Map<String, ScoutPickDetail>> = _details.asStateFlow()
    private val _logos = MutableStateFlow<Map<String, String>>(emptyMap())
    /** "" = pas de logo pour ce titre. */
    val logos: StateFlow<Map<String, String>> = _logos.asStateFlow()
    private val askedDetails = ConcurrentHashMap.newKeySet<String>()
    private val askedLogos = ConcurrentHashMap.newKeySet<String>()
    private var loadJob: Job? = null

    init {
        load()
    }

    fun choose(envie: IrisEnvie) {
        if (envie == _envie.value) return
        _envie.value = envie
        load()
    }

    private fun load() {
        loadJob?.cancel()
        _picks.value = null
        val envie = _envie.value
        loadJob = viewModelScope.launch { _picks.value = tonight.picks(envie) }
    }

    fun detail(pick: ScoutPick) {
        if (!askedDetails.add(pick.key)) return
        viewModelScope.launch {
            tonight.detail(pick)?.let { d -> _details.update { it + (pick.key to d) } }
        }
    }

    fun logo(pick: ScoutPick) {
        if (!askedLogos.add(pick.key)) return
        viewModelScope.launch {
            val logo = tonight.logo(pick).orEmpty()
            _logos.update { it + (pick.key to logo) }
        }
    }
}

/**
 * La rangee « Ce soir, on regarde quoi ? » de l'accueil : une collection integree, comme les
 * tuiles de Scout. Elle se deplace et se masque dans « Réorganiser l'accueil » d'Arc ; sans
 * reglage, elle se place juste apres « Reprendre la lecture ».
 */
@Singleton
class IrisTonightRows @Inject constructor(
    @ApplicationContext private val context: Context
) : BuiltInCatalogProvider {
    override val addons: Flow<List<Addon>> = flowOf(emptyList())

    init {
        IrisEnvieHome.load(context)
    }

    // Suit le choix des envies : l'accueil relit la rangee des qu'il change.
    override val collections: Flow<List<Collection>> = IrisEnvieHome.list.map { listOf(collection(it)) }

    override val defaultFirstKeys: List<String> get() = listOf("collection_$IRIS_TONIGHT_COLLECTION")

    override val defaultFirstRank: Int get() = 0

    override fun collectionForFolders(collectionId: String): Collection? =
        collection().takeIf { collectionId == IRIS_TONIGHT_COLLECTION }

    override fun handles(baseUrl: String?): Boolean = false

    override fun ownsAddon(addonId: String?): Boolean = false

    override suspend fun catalog(
        addonBaseUrl: String,
        addonId: String,
        addonName: String,
        catalogId: String,
        catalogName: String,
        type: String,
        skip: Int,
        extraArgs: Map<String, String>,
        posterPattern: String
    ): CatalogRow = throw IllegalStateException("Iris : la rangee Ce soir n'a pas de catalogue")

    private fun collection(home: List<IrisEnvie> = IrisEnvie.home): Collection = Collection(
        id = IRIS_TONIGHT_COLLECTION,
        title = context.getString(R.string.iris_tonight_row),
        showAllTab = false,
        folders = home.map { envie ->
            CollectionFolder(
                id = envie.code,
                title = context.getString(envie.label),
                tileShape = PosterShape.LANDSCAPE
            )
        } + CollectionFolder(
            id = IRIS_ENVIE_ALL,
            title = context.getString(R.string.iris_envie_all),
            tileShape = PosterShape.LANDSCAPE
        )
    )
}

@Module
@InstallIn(SingletonComponent::class)
abstract class IrisTonightModule {
    @Binds
    @IntoSet
    abstract fun provider(provider: IrisTonightRows): BuiltInCatalogProvider
}
