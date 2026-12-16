package com.nuvio.tv.core.iris

import com.nuvio.tv.BuildConfig
import com.nuvio.tv.core.tmdb.TmdbService
import com.nuvio.tv.core.usenet.NewznabProtocol
import com.nuvio.tv.core.usenet.UsenetRelease
import com.nuvio.tv.core.usenet.UsenetSearchRequest
import com.nuvio.tv.data.remote.api.TmdbApi
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/**
 * L'ERREUR D'IDENTITE : un addon sert parfois le fichier d'un AUTRE film (*Mufasa* sur la fiche
 * du *Roi Lion*, vu le 18/11). C'est le premier barreau de l'echelle des etats degrades.
 *
 * Aucun moteur nouveau : le jugement est celui qu'Arc applique deja a ses resultats Usenet
 * (NewznabProtocol.idResultsOf), qui compare le nom du fichier a TOUS les noms du film --
 * titre, titre original, titres alternatifs et traductions -- et a son annee. Sans cette liste
 * complete, « Le.Roi.Lion.1994 » declencherait une alerte contre « The Lion King » : dans ce
 * cas on ne juge pas. « Inconnu » n'est jamais « suspect ».
 *
 * Les SERIES sont jugees sur la saison et l'episode ecrits dans le nom (S02E05, 2x05, pack de
 * saison), avec la regle d'Arc pour Usenet : un nom sans numero passe.
 */
@Singleton
class IrisIdentityCheck @Inject constructor(
    private val tmdb: TmdbService,
    private val tmdbApi: TmdbApi
) {
    private val cache = ConcurrentHashMap<String, UsenetSearchRequest>()

    /** Tous les noms d'un film, ou null quand on ne peut pas les connaitre (pas de cle, pas de reseau). */
    suspend fun movieNames(videoId: String, type: String): UsenetSearchRequest? {
        cache[videoId]?.let { return it }
        if (BuildConfig.TMDB_API_KEY.isBlank()) return null
        return try {
            val id = tmdb.ensureTmdbId(videoId, type)?.toIntOrNull() ?: return null
            val names = tmdbApi.getMovieNames(id, BuildConfig.TMDB_API_KEY).body() ?: return null
            val alternative = names.alternativeTitles?.movieTitles ?: return null
            val translated = names.translations?.translations ?: return null
            val title = names.title ?: return null
            UsenetSearchRequest(
                title = title,
                originalTitle = names.originalTitle?.takeIf { it.isNotBlank() && !it.equals(title, ignoreCase = true) },
                otherTitles = (alternative.mapNotNull { it.title } + translated.mapNotNull { it.data?.title })
                    .filter { it.isNotBlank() }.distinct(),
                year = names.releaseDate?.take(4)?.toIntOrNull()
            ).also { cache[videoId] = it }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Ce qu'on attend du fichier pour [videoId] : un film (ses noms) ou un episode (saison et
     * numero). Null quand on ne peut rien juger. Ne bloque jamais plus de [NAMES_TIMEOUT_MS].
     */
    suspend fun target(videoId: String?, type: String?, season: Int?, episode: Int?): IrisIdentityTarget? {
        if (season != null && episode != null) return IrisIdentityTarget(season = season, episode = episode)
        if (videoId.isNullOrBlank() || !type.equals("movie", ignoreCase = true)) return null
        val names = withTimeoutOrNull(NAMES_TIMEOUT_MS) { movieNames(videoId, "movie") } ?: return null
        return IrisIdentityTarget(movie = names)
    }

    companion object {
        private const val NAMES_TIMEOUT_MS = 1_500L

        /**
         * Vrai quand [releaseName] nomme manifestement un autre film que [movie]. Un nom vide,
         * sans annee ou brouille passe : on n'alerte que sur une contradiction ecrite.
         */
        fun isAnotherMovie(movie: UsenetSearchRequest?, releaseName: String?): Boolean {
            if (movie == null || releaseName.isNullOrBlank()) return false
            val release = UsenetRelease(title = releaseName, nzbUrl = "")
            return NewznabProtocol.idResultsOf(movie, listOf(release)).isEmpty()
        }
    }
}

/**
 * Le titre attendu, pour juger chaque lien AVANT de le lancer (maquette 03, premier barreau :
 * « Fichier incorrect -- bloque la lecture »).
 */
data class IrisIdentityTarget(
    val movie: UsenetSearchRequest? = null,
    val season: Int? = null,
    val episode: Int? = null
) {
    private val isEpisode: Boolean get() = season != null && episode != null

    fun isSuspect(releaseName: String?): Boolean {
        if (releaseName.isNullOrBlank()) return false
        if (season != null && episode != null) {
            val request = UsenetSearchRequest(season = season, episode = episode, series = true)
            return !NewznabProtocol.matches(UsenetRelease(title = releaseName, nzbUrl = ""), request, idSearch = true)
        }
        return IrisIdentityCheck.isAnotherMovie(movie, releaseName)
    }

    fun isSuspect(stream: com.nuvio.tv.domain.model.Stream): Boolean =
        isSuspect(IrisVersionReader.releaseNameOf(stream))

    /**
     * Les liens qu'on peut lancer sans se tromper de titre. Un FILM dont tous les liens designent
     * un autre film n'en garde aucun : la lecture automatique s'arrete et la liste s'ouvre.
     * Un EPISODE dont TOUS les liens contredisent le numero, c'est la numerotation qui differe
     * (animes en numerotation absolue, saisons decoupees autrement) : on ne juge pas.
     */
    fun filter(streams: List<com.nuvio.tv.domain.model.Stream>): List<com.nuvio.tv.domain.model.Stream> {
        val kept = streams.filterNot(::isSuspect)
        if (kept.size == streams.size) return streams
        if (kept.isEmpty() && isEpisode) return streams
        return kept
    }
}
