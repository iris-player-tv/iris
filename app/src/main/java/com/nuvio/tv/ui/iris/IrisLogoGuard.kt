package com.nuvio.tv.ui.iris

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.core.tmdb.TmdbService
import com.nuvio.tv.data.remote.api.TmdbApi
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject

/**
 * LES LOGOS QUEBECOIS MARQUES « FRANCE » (17/12).
 *
 * Sur TMDB, un logo porte une langue et un pays, et ce sont des contributeurs qui les saisissent.
 * Cas vecu : The Nice Guys. En France, le film est sorti sous son titre anglais ; « Les Bons
 * Gars », c'est le Quebec. Mais le seul logo « fr » de TMDB est le quebecois, marque fr-FR --
 * et les addons de metadonnees (AIOMetadata, Catalogue FR) le servent comme logo francais.
 *
 * La regle, verifiable sans lire l'image :
 *  - si la France a GARDE LE TITRE ORIGINAL (le titre fr-FR de TMDB est le titre original), un
 *    logo en francais est forcement une traduction venue d'ailleurs : on prend le logo original ;
 *  - un logo marque fr-CA est remplace par un logo francais d'un autre pays, sinon l'original.
 * Ce qu'elle ne voit pas : un logo quebecois mal marque quand la France a AUSSI traduit le titre
 * (Very Bad Trip / Lendemain de veille). Il faudrait lire le texte de l'image.
 *
 * Une question a TMDB par logo, puis la reponse est gardee sur l'appareil : la 2e fois, la
 * correction est immediate, et toute carte qui montre le meme logo en profite.
 */
object IrisLogoGuard {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun tmdbApi(): TmdbApi
        fun tmdbService(): TmdbService
    }

    private const val FILE = "iris_logo_guard"
    private const val KEY = "decisions"
    private const val MAX_KEPT = 3000

    /** Logo -> logo a montrer ; une chaine vide = le logo est bon. Lu par les ecrans (Compose). */
    private var decisions by mutableStateOf<Map<String, String>>(emptyMap())
    private val pending = ConcurrentHashMap.newKeySet<String>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var loaded = false
    /** Deux verifications a la fois : une rangee inconnue ne lance pas 60 requetes d'un coup. */
    private val gate = Semaphore(2)
    @Volatile private var saveJob: Job? = null

    /** Le logo a afficher : la correction si on la connait, sinon le logo tel quel. */
    fun corrected(url: String?): String? {
        if (url.isNullOrBlank()) return url
        return decisions[url]?.takeIf { it.isNotEmpty() } ?: url
    }

    /** Lance la verification d'un logo TMDB, une seule fois par logo. Sans effet sur les autres. */
    fun check(context: Context, contentId: String?, type: String?, url: String?) {
        if (url.isNullOrBlank() || contentId.isNullOrBlank() || !url.contains("image.tmdb.org")) return
        load(context)
        if (decisions.containsKey(url) || !pending.add(url)) return
        val app = context.applicationContext
        scope.launch {
            try {
                val deps = EntryPointAccessors.fromApplication(app, Deps::class.java)
                val decision = gate.withPermit { decide(deps, contentId, type, url) } ?: return@launch
                record(url, decision)
                saveSoon(app)
            } catch (_: Exception) {
                // Reseau ou TMDB indisponible : on reessaiera a la prochaine apparition.
            } finally {
                pending.remove(url)
            }
        }
    }

    /**
     * PAR FILM, pour les images de La Regie, qui ont le titre DESSINE dedans : leur serveur prend
     * le logo francais de TMDB, donc il tombe sur le meme logo quebecois. On ne peut pas retoucher
     * l'image ; on sait seulement dire « ce film a un logo francais faux, voici le bon ». La carte
     * prend alors le fond du film avec ce logo par-dessus.
     */
    fun titleFix(contentId: String?, type: String?): String? =
        contentId?.let { decisions[titleKey(it, type)] }?.takeIf { it.isNotEmpty() }

    fun checkTitle(context: Context, contentId: String?, type: String?) {
        if (contentId.isNullOrBlank()) return
        load(context)
        val key = titleKey(contentId, type)
        if (decisions.containsKey(key) || !pending.add(key)) return
        val app = context.applicationContext
        scope.launch {
            try {
                val deps = EntryPointAccessors.fromApplication(app, Deps::class.java)
                val decision = gate.withPermit { decide(deps, contentId, type, null) } ?: return@launch
                record(key, decision)
                saveSoon(app)
            } catch (_: Exception) {
            } finally {
                pending.remove(key)
            }
        }
    }

    /**
     * LE LOGO D'UN FILM QUI N'EN A PAS (les films d'une saga arrivent de TMDB sans logo).
     * Meme regle que le reste : francais de France d'abord, le titre d'origine quand la France
     * l'a garde, jamais le logo quebecois. Garde sur l'appareil comme les corrections.
     */
    fun logoFor(contentId: String?): String? =
        contentId?.let { decisions["logo:movie:$it"] }?.takeIf { it.isNotEmpty() }

    fun fetchLogo(context: Context, contentId: String?) {
        if (contentId.isNullOrBlank()) return
        load(context)
        val key = "logo:movie:$contentId"
        if (decisions.containsKey(key) || !pending.add(key)) return
        val app = context.applicationContext
        scope.launch {
            try {
                val deps = EntryPointAccessors.fromApplication(app, Deps::class.java)
                val logo = gate.withPermit { pickLogo(deps, contentId) } ?: return@launch
                record(key, logo)
                saveSoon(app)
            } catch (_: Exception) {
            } finally {
                pending.remove(key)
            }
        }
    }

    /** null = pas de reponse (on reessaiera) ; "" = aucun logo ; sinon l'adresse du logo. */
    private suspend fun pickLogo(deps: Deps, contentId: String): String? {
        val tmdbId = deps.tmdbService().ensureTmdbId(contentId, "movie")?.toIntOrNull() ?: return ""
        val key = BuildConfig.TMDB_API_KEY
        val api = deps.tmdbApi()
        val details = api.getMovieDetails(tmdbId, key, "fr-FR").takeIf { it.isSuccessful }?.body() ?: return null
        val original = details.originalLanguage?.lowercase() ?: "en"
        val keptOriginal = original != "fr" && details.title != null && details.originalTitle != null &&
            norm(details.title!!) == norm(details.originalTitle!!)
        val languages = listOf("fr", original, "en", "null").distinct().joinToString(",")
        val logos = api.getMovieImages(tmdbId, key, languages).takeIf { it.isSuccessful }?.body()?.logos.orEmpty()
            .filter { !it.filePath.isNullOrBlank() }
        val french = logos.firstOrNull { it.iso6391?.lowercase() == "fr" && it.iso31661?.uppercase() != "CA" }
        val inOriginal = logos.firstOrNull { it.iso6391?.lowercase() == original }
        val chosen = (if (keptOriginal) inOriginal ?: french else french ?: inOriginal)
            ?: logos.firstOrNull { it.iso6391?.lowercase() == "en" }
            ?: logos.firstOrNull { it.iso6391 == null }
            ?: return ""
        return "https://image.tmdb.org/t/p/w500" + chosen.filePath
    }

    private fun titleKey(id: String, type: String?): String =
        "title2:" + (if (type?.lowercase() in setOf("series", "tv", "show")) "tv" else "movie") + ":" + id

    @Synchronized private fun record(key: String, decision: String) {
        decisions = (decisions + (key to decision)).let {
            if (it.size > MAX_KEPT) it.entries.drop(it.size - MAX_KEPT).associate { e -> e.key to e.value } else it
        }
    }

    /**
     * null = pas de reponse (on reessaiera) ; "" = logo bon ; sinon l'adresse du bon logo.
     * [url] null : on juge le logo francais que TMDB met en tete (celui que prend La Regie).
     */
    private suspend fun decide(deps: Deps, contentId: String, type: String?, url: String?): String? {
        val file = url?.let { "/" + it.substringAfterLast('/') }
        val tv = type?.lowercase() in setOf("series", "tv", "show")
        val media = if (tv) "tv" else "movie"
        val tmdbId = deps.tmdbService().ensureTmdbId(contentId, media)?.toIntOrNull() ?: return ""
        val key = BuildConfig.TMDB_API_KEY
        val api = deps.tmdbApi()
        val details = (if (tv) api.getTvDetails(tmdbId, key, "fr-FR") else api.getMovieDetails(tmdbId, key, "fr-FR"))
            .takeIf { it.isSuccessful }?.body() ?: return null
        val original = details.originalLanguage?.lowercase() ?: return ""
        if (original == "fr") return ""
        val frenchTitle = details.title ?: details.name
        val originalTitle = details.originalTitle ?: details.originalName
        val keptOriginal = frenchTitle != null && originalTitle != null && norm(frenchTitle) == norm(originalTitle)
        val languages = listOf("fr", original, "en", "null").distinct().joinToString(",")
        val logos = (if (tv) api.getTvImages(tmdbId, key, languages) else api.getMovieImages(tmdbId, key, languages))
            .takeIf { it.isSuccessful }?.body()?.logos.orEmpty()
            .filter { !it.filePath.isNullOrBlank() }
        val shown = (if (file != null) logos.firstOrNull { it.filePath == file }
            else logos.firstOrNull { it.iso6391?.lowercase() == "fr" }) ?: return ""
        if (shown.iso6391?.lowercase() != "fr") return ""
        val quebec = shown.iso31661?.uppercase() == "CA"
        // Carte de La Regie (url null) : la remplacer lui fait perdre ses badges (4K, DV, VFF, note)
        // dessines dans l'image. On ne le fait donc que pour un logo MARQUE quebecois. Le cas « la France
        // a garde le titre original » frappait tous les blockbusters au titre identique (Spider-Man…),
        // dont le logo « fr » est simplement l'affiche francaise : retire le 19/12.
        if (url == null && !quebec) return ""
        if (!keptOriginal && !quebec) return ""
        val otherFrench = if (keptOriginal) null else logos.firstOrNull {
            it.iso6391?.lowercase() == "fr" && it.iso31661?.uppercase() != "CA" && it.filePath != file
        }
        val better = otherFrench
            ?: logos.firstOrNull { it.iso6391?.lowercase() == original }
            ?: logos.firstOrNull { it.iso6391?.lowercase() == "en" }
            ?: logos.firstOrNull { it.iso6391 == null }
            ?: return ""
        return (url?.substringBeforeLast('/') ?: "https://image.tmdb.org/t/p/w500") + better.filePath
    }

    private fun norm(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).lowercase().filter { it.isLetterOrDigit() }

    private fun load(context: Context) {
        if (loaded) return
        loaded = true
        val raw = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null) ?: return
        runCatching {
            val o = JSONObject(raw)
            decisions = o.keys().asSequence().associateWith { o.getString(it) } + decisions
        }
    }

    /** Une seule ecriture groupee, pas une reecriture complete du fichier a chaque logo. */
    @Synchronized private fun saveSoon(context: Context) {
        if (saveJob?.isActive == true) return
        saveJob = scope.launch { delay(5_000); save(context) }
    }

    private fun save(context: Context) {
        val o = JSONObject()
        decisions.forEach { (k, v) -> o.put(k, v) }
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, o.toString()).apply()
    }
}
