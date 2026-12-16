package com.nuvio.tv.core.iris

import android.content.Context
import com.nuvio.tv.core.network.NetworkResult
import com.nuvio.tv.domain.repository.StreamRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/** Un titre sans source qu'on veut voir revenir : de quoi relancer la meme recherche que la fiche. */
data class IrisWatchedTitle(
    val videoId: String,
    val type: String,
    val season: Int?,
    val episode: Int?,
    val name: String,
    val addedAt: Long
) {
    internal fun encode(): String = JSONObject()
        .put("v", videoId).put("t", type).put("n", name).put("a", addedAt)
        .apply { season?.let { put("s", it) }; episode?.let { put("e", it) } }
        .toString()

    internal companion object {
        fun decode(raw: String): IrisWatchedTitle? = runCatching {
            val o = JSONObject(raw)
            IrisWatchedTitle(
                videoId = o.getString("v"),
                type = o.getString("t"),
                season = if (o.has("s")) o.getInt("s") else null,
                episode = if (o.has("e")) o.getInt("e") else null,
                name = o.optString("n"),
                addedAt = o.optLong("a")
            )
        }.getOrNull()
    }
}

/**
 * « ME PREVENIR QUAND DISPONIBLE » (maquette 03, etat « Aucune source disponible »).
 *
 * Pas de travail en tache de fond : la box ne cherche rien tant qu'IRIS est ferme. A chaque
 * lancement, une fois, les titres guettes sont recherches comme la fiche le fait ; ceux qui ont
 * enfin un lien sont annonces, puis retires de la liste. Un titre guette depuis plus de
 * [MAX_AGE_MS] est oublie, et la liste ne depasse pas [MAX_TITLES].
 */
@Singleton
class IrisSourceWatch @Inject constructor(
    @ApplicationContext private val context: Context,
    private val streamRepository: StreamRepository
) {
    @Volatile private var checked = false

    /** Les titres dont une source vient d'apparaitre, lus une fois par l'accueil. */
    private val found = MutableStateFlow<List<IrisWatchedTitle>>(emptyList())
    val arrivals: StateFlow<List<IrisWatchedTitle>> = found

    fun consumeArrivals() {
        found.value = emptyList()
    }

    /** Une fois par lancement : chaque titre guette est recherche, un a la fois. */
    suspend fun checkOnce() {
        if (checked) return
        checked = true
        val now = System.currentTimeMillis()
        val titles = load(context).filter { now - it.addedAt < MAX_AGE_MS }
        save(context, titles)
        val arrived = titles.filter { hasSource(it) }
        if (arrived.isEmpty()) return
        val left = load(context).filterNot { t -> arrived.any { it.videoId == t.videoId } }
        save(context, left)
        found.value = arrived
    }

    private suspend fun hasSource(title: IrisWatchedTitle): Boolean = try {
        withTimeoutOrNull(SEARCH_TIMEOUT_MS) {
            streamRepository.getStreamsForPrefetch(title.type, title.videoId, title.season, title.episode)
                .first { result -> result is NetworkResult.Success && result.data.any { it.streams.isNotEmpty() } }
            true
        } ?: false
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // La recherche s'est terminee sans rien (flux fini) ou a echoue : toujours rien.
        false
    }

    companion object {
        private const val FILE = "iris_source_watch"
        private const val KEY = "titles"
        private const val MAX_TITLES = 30
        private const val MAX_AGE_MS = 180L * 24 * 60 * 60 * 1000
        private const val SEARCH_TIMEOUT_MS = 25_000L

        private val watchedIds = MutableStateFlow<Set<String>?>(null)

        /** Les identifiants guettes, pour l'etat du bouton de la fiche. */
        fun watched(context: Context): StateFlow<Set<String>?> {
            if (watchedIds.value == null) watchedIds.value = load(context).map { it.videoId }.toSet()
            return watchedIds
        }

        fun toggle(context: Context, title: IrisWatchedTitle) {
            val current = load(context)
            val next = if (current.any { it.videoId == title.videoId }) {
                current.filterNot { it.videoId == title.videoId }
            } else {
                (current + title).takeLast(MAX_TITLES)
            }
            save(context, next)
        }

        private fun load(context: Context): List<IrisWatchedTitle> =
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getStringSet(KEY, emptySet()).orEmpty()
                .mapNotNull(IrisWatchedTitle::decode)
                .sortedBy { it.addedAt }

        private fun save(context: Context, titles: List<IrisWatchedTitle>) {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putStringSet(KEY, titles.map { it.encode() }.toSet()).apply()
            watchedIds.value = titles.map { it.videoId }.toSet()
        }
    }
}
