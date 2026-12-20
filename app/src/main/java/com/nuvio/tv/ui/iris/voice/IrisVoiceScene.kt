package com.nuvio.tv.ui.iris.voice

import android.util.Log
import com.nuvio.tv.core.scout.ask.AskService
import com.nuvio.tv.domain.model.Video
import javax.inject.Inject
import org.json.JSONObject

/**
 * « L'episode ou Gon se transforme dans Hunter x Hunter » : l'episode DECRIT, retrouve en deux questions a
 * l'IA du profil (la cle de Scout, Gemini chez le proprietaire).
 *
 * 1. Quelle serie, et quel episode a son avis (numero par saison ET numero absolu, les sources ne comptent
 *    pas pareil : Naruto Shippuden S5 = 89 a 112 selon TMDB).
 * 2. Les vrais episodes autour de ce numero, lus dans la fiche (titre et resume) : laquelle colle a la
 *    phrase ? « Aucun » est une reponse valable. L'IA invente volontiers un numero : sans cette seconde
 *    question, on lancerait le mauvais episode.
 *
 * Ce qui part : la phrase dite, puis les titres et resumes des episodes candidats. Rien d'autre.
 * Les deux questions passent par le format de reponse impose par Scout (rowName / titles) : on y range
 * nos champs plutot que de toucher a ce format.
 */
class IrisVoiceScene @Inject constructor(private val ask: dagger.Lazy<AskService>) {

    data class Guess(val series: String, val year: Int?, val season: Int?, val episode: Int?, val absolute: Int?)

    fun available(): Boolean = runCatching { ask.get().irisHasKey() }.getOrDefault(false)

    suspend fun guess(description: String): Guess? {
        val text = ask.get().irisFreeText(GUESS_SYSTEM, "Description: $description") ?: return null
        return parseGuess(text).also { Log.i(TAG, "piste : $it") }
    }

    /** L'episode retenu parmi les vrais, ou null si aucun ne colle. */
    suspend fun confirm(description: String, series: String, videos: List<Video>, guess: Guess): Video? {
        val candidates = candidates(videos, guess)
        if (candidates.isEmpty()) return null
        val lines = candidates.mapIndexed { i, v ->
            val number = "S${v.season}E${v.episode}"
            val overview = v.overview?.replace(Regex("\\s+"), " ")
                ?.take(OVERVIEW_MAX).orEmpty()
            "${i + 1}. $number « ${v.title} » $overview".trim()
        }
        val user = "Series: $series\nDescription: $description\nEpisodes:\n" + lines.joinToString("\n")
        val text = ask.get().irisFreeText(CONFIRM_SYSTEM, user) ?: return null
        val pick = parseNumber(text) ?: return null
        Log.i(TAG, "verification : ligne $pick sur ${candidates.size}")
        return candidates.getOrNull(pick - 1)
    }

    internal companion object {
        const val TAG = "IrisVoice"
        // ~15 episodes autour du numero devine, resumes complets : petite demande (cle gratuite) et l'IA lit
        // tout le resume (le 20/12, 150 episodes a 110 caracteres l'ont fait tomber 9 episodes a cote).
        private const val WINDOW = 7
        private const val CANDIDATES_MAX = 30
        private const val OVERVIEW_MAX = 700

        private const val GUESS_SYSTEM =
            "You identify ONE episode of a TV series or anime from a viewer's description (often in French). " +
                "Answer only with the required JSON. Put the series in titles[0]: title = its usual international " +
                "or original title, year = the year it first aired (the right version when there are remakes), " +
                "type = series, reason = the scene in a few words. Put the episode in rowName exactly as " +
                "S<season>E<episode>/A<absolute episode number>, for example S3E31/A131; use 0 for an unknown part. " +
                "If you do not know the series, return titles as an empty list and rowName as an empty string. " +
                "includeSeen = false."

        private const val CONFIRM_SYSTEM =
            "A viewer describes one episode of a series. You get a numbered list of real episodes with their " +
                "titles and summaries. Answer only with the required JSON: rowName = the number of the line that " +
                "matches the description, or 0 if none clearly matches. titles = an empty list. includeSeen = false."

        /** Les episodes autour des deux numeros proposes (par saison et absolu), saison 0 exclue. */
        fun candidates(videos: List<Video>, guess: Guess): List<Video> {
            val ordered = videos.filter { (it.season ?: 0) > 0 && it.episode != null }
                .sortedWith(compareBy({ it.season }, { it.episode }))
            if (ordered.isEmpty()) return emptyList()
            // Les sources ne numerotent pas pareil (saisons coupees ou non) : on centre a la fois sur S/E et
            // sur le numero absolu ; les fenetres qui se recouvrent ne comptent qu'une fois.
            val centers = buildList {
                if (guess.season != null && guess.episode != null) {
                    ordered.indexOfFirst { it.season == guess.season && it.episode == guess.episode }.takeIf { it >= 0 }?.let(::add)
                }
                guess.absolute?.let { a ->
                    ordered.indexOfFirst { it.episode == a }.takeIf { it >= 0 }?.let(::add)
                    (a - 1).takeIf { it in ordered.indices }?.let(::add)
                }
                if (guess.episode != null) {
                    ordered.indexOfFirst { it.episode == guess.episode && (guess.season == null || it.season == guess.season) }
                        .takeIf { it >= 0 }?.let(::add)
                }
            }.distinct()
            return centers.flatMap { c -> (c - WINDOW..c + WINDOW).filter { it in ordered.indices } }
                .distinct().sorted().take(CANDIDATES_MAX).map { ordered[it] }
        }

        fun parseGuess(text: String): Guess? = runCatching {
            val root = JSONObject(text.substring(text.indexOf('{'), text.lastIndexOf('}') + 1))
            val first = root.optJSONArray("titles")?.optJSONObject(0) ?: return null
            val series = first.optString("title").trim().ifEmpty { return null }
            val year = first.optInt("year", 0).takeIf { it in 1900..2100 }
            val m = Regex("""S(\d+)E(\d+)(?:/A(\d+))?""", RegexOption.IGNORE_CASE).find(root.optString("rowName"))
            fun num(i: Int) = m?.groupValues?.getOrNull(i)?.toIntOrNull()?.takeIf { it > 0 }
            Guess(series, year, num(1), num(2), num(3))
        }.getOrNull()

        fun parseNumber(text: String): Int? = runCatching {
            val root = JSONObject(text.substring(text.indexOf('{'), text.lastIndexOf('}') + 1))
            Regex("""\d+""").find(root.optString("rowName"))?.value?.toIntOrNull()?.takeIf { it > 0 }
        }.getOrNull()
    }
}
