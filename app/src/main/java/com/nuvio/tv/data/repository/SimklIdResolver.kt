package com.nuvio.tv.data.repository

import android.util.Log
import kotlinx.coroutines.CancellationException
import com.nuvio.tv.data.simkl.SimklApiConfiguration
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

private data class RedirectResult(val type: String, val simklId: Long)

private fun parseRedirectLocation(location: String): RedirectResult? {
    val segments = location.substringBefore('?').split('/')
    val typeIndex = segments.indexOfLast { it == "anime" || it == "tv" || it == "movies" }
    val type = segments.getOrNull(typeIndex) ?: return null
    val id = segments.getOrNull(typeIndex + 1)?.toLongOrNull() ?: return null
    return RedirectResult(type, id)
}

@Singleton
class SimklIdResolver @Inject constructor(
    @Named("simkl") private val okHttpClient: OkHttpClient,
    private val simklConfig: SimklApiConfiguration
) {
    private val clientId = simklConfig.clientId
    private val appName = simklConfig.appName
    private val appVersion = simklConfig.appVersion

    data class ResolvedIds(
        val simklId: Long,
        val type: String,
        val mal: String? = null,
        val anilist: String? = null,
        val kitsu: String? = null,
        val imdb: String? = null,
        val tvdbSeason: Int? = null,
        val tmdb: String? = null,
        val tvdb: String? = null
    )

    data class EpisodeMapping(
        val animeEpisode: Int,
        val tvdbSeason: Int,
        val tvdbEpisode: Int
    )

    private val idsCache = ConcurrentHashMap<String, ResolvedIds?>()
    private val episodeCache = ConcurrentHashMap<Long, List<EpisodeMapping>>()
    private val irisRelatedCache = ConcurrentHashMap<Long, List<Long>>()
    private val animeSeasonCache = ConcurrentHashMap<String, List<AnimeSeasonEntry>>()

    suspend fun resolveIds(source: String, id: String, contentTypeHint: String? = null): ResolvedIds? {
        val cacheKey = if (contentTypeHint != null) "$source:$id:$contentTypeHint" else "$source:$id"
        idsCache[cacheKey]?.let { return it }
        if (clientId.isBlank()) return null

        return try {
            val redirect = resolveViaRedirect(source, id, contentTypeHint) ?: return null

            val detailsBody = httpGet("$baseUrl/${redirect.type}/${redirect.simklId}?extended=full&${commonParams()}") ?: return null
            val details = JSONObject(detailsBody)
            val ids = details.optJSONObject("ids")

            ResolvedIds(
                simklId = redirect.simklId,
                type = redirect.type,
                mal = ids?.optString("mal")?.takeIf { it.isNotBlank() },
                anilist = ids?.optString("anilist")?.takeIf { it.isNotBlank() },
                kitsu = ids?.optString("kitsu")?.takeIf { it.isNotBlank() },
                imdb = ids?.optString("imdb")?.takeIf { it.isNotBlank() },
                tvdbSeason = details.optInt("season", -1).takeIf { it > 0 },
                tmdb = ids?.optString("tmdb")?.takeIf { it.isNotBlank() },
                tvdb = ids?.optString("tvdb")?.takeIf { it.isNotBlank() }
            ).also { idsCache[cacheKey] = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "resolveIds $source:$id failed: ${e.message}")
            null
        }
    }

    suspend fun getEpisodeMapping(simklId: Long, type: String = "anime"): List<EpisodeMapping> {
        episodeCache[simklId]?.let { return it }
        if (clientId.isBlank()) return emptyList()

        return try {
            val body = httpGet("$baseUrl/$type/episodes/$simklId?${commonParams()}") ?: return emptyList()
            val episodes = JSONArray(body)
            val mapping = mutableListOf<EpisodeMapping>()
            for (i in 0 until episodes.length()) {
                val ep = episodes.getJSONObject(i)
                val epNum = ep.optInt("episode", -1)
                val tvdb = ep.optJSONObject("tvdb") ?: continue
                val tvdbSeason = tvdb.optInt("season", -1)
                val tvdbEpisode = tvdb.optInt("episode", -1)
                if (epNum > 0 && tvdbSeason > 0 && tvdbEpisode > 0) {
                    mapping.add(EpisodeMapping(epNum, tvdbSeason, tvdbEpisode))
                }
            }
            mapping.also { episodeCache[simklId] = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "getEpisodeMapping $type:$simklId failed: ${e.message}")
            emptyList()
        }
    }

    suspend fun resolveEpisodeTvdb(source: String, id: String, episode: Int): Pair<Int, Int>? {
        val ids = resolveIds(source, id) ?: return null
        val entry = getEpisodeMapping(ids.simklId, ids.type).firstOrNull { it.animeEpisode == episode }
        return entry?.let { it.tvdbSeason to it.tvdbEpisode }
    }

    /**
     * Given an IMDB ID and a TVDB-style season+episode, resolve the anime-specific IDs
     * (MAL, AniList, Kitsu) for the correct season entry.
     */
    suspend fun resolveIdsForImdbEpisode(
        imdbId: String,
        season: Int,
        episode: Int
    ): ResolvedIds? {
        val base = resolveIds("imdb", imdbId) ?: return null
        if (base.type != "anime") return base

        // If the parent entry already owns this season, no sibling lookup needed.
        val baseSeason = base.tvdbSeason
        if (baseSeason != null && baseSeason == season) return base
        if (com.nuvio.tv.ui.iris.IRIS_SIMKL_SEASONS_BY_EPISODE) return irisSeasonEntry(base, season, episode)

        // Fetch the parent with full_anime_seasons to discover per-season entries.
        val seasonSimklId = resolveSeasonSimklId(base.simklId, base.type, season)
        if (seasonSimklId != null && seasonSimklId != base.simklId) {
            val siblingIds = resolveIdsBySimklId(seasonSimklId, base.type)
            if (siblingIds != null) return siblingIds
        }

        return base
    }

    /**
     * Iris : la fiche Simkl de cette saison. Simkl ne donne plus ses saisons en objets (une liste de
     * numeros, le 19/12) : la lecture ci-dessous echouait et toute saison prenait les temps de la
     * premiere. On cherche l'episode dans la fiche de base, puis dans celles qui lui sont liees (les
     * suites) ; leur table d'episodes separe aussi une saison en deux parties. Introuvable = null :
     * pas de bouton plutot que les temps d'un autre episode.
     */
    private suspend fun irisSeasonEntry(base: ResolvedIds, season: Int, episode: Int): ResolvedIds? {
        suspend fun holds(simklId: Long) =
            getEpisodeMapping(simklId, base.type).any { it.tvdbSeason == season && it.tvdbEpisode == episode }
        if (holds(base.simklId)) return base
        for (id in irisRelated(base)) if (holds(id)) return resolveIdsBySimklId(id, base.type)
        // Sans table d'episodes, rien ne contredit la fiche de base.
        return base.takeIf { season == 1 && getEpisodeMapping(base.simklId, base.type).isEmpty() }
    }

    private suspend fun irisRelated(base: ResolvedIds): List<Long> {
        irisRelatedCache[base.simklId]?.let { return it }
        return try {
            val body = httpGet("$baseUrl/${base.type}/${base.simklId}?extended=full&${commonParams()}") ?: return emptyList()
            val relations = JSONObject(body).optJSONArray("relations") ?: JSONArray()
            (0 until relations.length()).mapNotNull { relations.optJSONObject(it) }
                .sortedBy { if (it.optString("relation_type") == "sequel") 0 else 1 }
                .mapNotNull { relation -> relation.optJSONObject("ids")?.optLong("simkl", -1L)?.takeIf { it > 0 } }
                .distinct().take(IRIS_RELATED_MAX)
                .also { irisRelatedCache[base.simklId] = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "irisRelated ${base.simklId} failed: ${e.message}")
            emptyList()
        }
    }

    private suspend fun resolveSeasonSimklId(parentSimklId: Long, type: String, tvdbSeason: Int): Long? {
        val cacheKey = "anime_seasons:$parentSimklId"
        animeSeasonCache[cacheKey]?.let { seasons ->
            return seasons.firstOrNull { it.tvdbSeason == tvdbSeason }?.simklId
        }

        return try {
            val body = httpGet(
                "$baseUrl/$type/$parentSimklId?extended=full_anime_seasons&${commonParams()}"
            ) ?: return null
            val details = JSONObject(body)
            val seasonsArray = details.optJSONArray("mapped_tvdb_seasons") ?: return null

            val seasons = mutableListOf<AnimeSeasonEntry>()
            for (i in 0 until seasonsArray.length()) {
                val entry = seasonsArray.getJSONObject(i)
                val simklId = entry.optLong("simkl_id", -1L).takeIf { it > 0 } ?: continue
                val mappedTvdbSeason = entry.optInt("tvdb_season", -1).takeIf { it > 0 } ?: continue
                seasons.add(AnimeSeasonEntry(simklId, mappedTvdbSeason))
            }
            animeSeasonCache[cacheKey] = seasons
            seasons.firstOrNull { it.tvdbSeason == tvdbSeason }?.simklId
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "resolveSeasonSimklId anime:$parentSimklId season:$tvdbSeason failed: ${e.message}")
            null
        }
    }

    private suspend fun resolveIdsBySimklId(simklId: Long, type: String): ResolvedIds? {
        val cacheKey = "simkl:$simklId"
        idsCache[cacheKey]?.let { return it }

        return try {
            val detailsBody = httpGet("$baseUrl/$type/$simklId?extended=full&${commonParams()}") ?: return null
            val details = JSONObject(detailsBody)
            val ids = details.optJSONObject("ids")

            ResolvedIds(
                simklId = simklId,
                type = type,
                mal = ids?.optString("mal")?.takeIf { it.isNotBlank() },
                anilist = ids?.optString("anilist")?.takeIf { it.isNotBlank() },
                kitsu = ids?.optString("kitsu")?.takeIf { it.isNotBlank() },
                imdb = ids?.optString("imdb")?.takeIf { it.isNotBlank() },
                tvdbSeason = details.optInt("season", -1).takeIf { it > 0 },
                tmdb = ids?.optString("tmdb")?.takeIf { it.isNotBlank() },
                tvdb = ids?.optString("tvdb")?.takeIf { it.isNotBlank() }
            ).also { idsCache[cacheKey] = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "resolveIdsBySimklId $type:$simklId failed: ${e.message}")
            null
        }
    }

    private suspend fun resolveViaRedirect(source: String, id: String, contentTypeHint: String? = null): RedirectResult? {
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val typeParam = when (contentTypeHint?.trim()?.lowercase()) {
                "movie", "film" -> "&type=movie"
                "series", "tv", "show", "tvshow" -> "&type=tv"
                "anime" -> "&type=anime"
                else -> ""
            }
            val url = "$baseUrl/redirect?to=simkl&$source=$id$typeParam&${commonParams()}"
            val noRedirectClient = okHttpClient.newBuilder()
                .followRedirects(false)
                .followSslRedirects(false)
                .build()
            val request = Request.Builder().url(url).get().build()
            val response = noRedirectClient.newCall(request).execute()
            val location = response.header("Location")
            response.close()
            location?.let { parseRedirectLocation(it) }
        }
    }

    @Suppress("BlockingMethodInNonBlockingContext")
    private suspend fun httpGet(url: String): String? {
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val request = Request.Builder().url(url).get().build()
            okHttpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.string() else null
            }
        }
    }

    private fun commonParams() = "client_id=$clientId&app-name=$appName&app-version=$appVersion"
    private val baseUrl get() = simklConfig.baseUrl

    companion object {
        private const val TAG = "SimklIdResolver"
        private const val IRIS_RELATED_MAX = 8
    }
}

private data class AnimeSeasonEntry(val simklId: Long, val tvdbSeason: Int)
