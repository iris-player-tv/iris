package com.nuvio.tv.core.iris.voice

import com.nuvio.tv.domain.model.Video
import com.nuvio.tv.domain.model.WatchProgress

/** L'episode vise par la phrase. [progress] : il est commence, on le reprend. */
sealed interface IrisVoiceEpisodePick {
    data class Found(val video: Video, val progress: WatchProgress? = null) : IrisVoiceEpisodePick
    /** Tout ce qui est sorti est vu ; [next] = le prochain annonce, s'il y en a un. */
    data class CaughtUp(val next: Video?) : IrisVoiceEpisodePick
    data object Missing : IrisVoiceEpisodePick
}

/**
 * Le prochain episode a voir, avec la regle de la fiche d'Arc : l'episode le plus avance (ou le
 * dernier regarde, selon le reglage), repris s'il est commence, sinon le premier non vu apres lui.
 * [episodes] : tous ; [aired] : ceux qui sont sortis. Sans les episodes speciaux, sauf s'il n'y a qu'eux.
 */
object IrisVoiceEpisodePicker {
    private val ORDER = compareBy<Video>({ it.season }, { it.episode })

    fun pick(
        wanted: IrisVoiceCommand.Episode,
        episodes: List<Video>,
        aired: List<Video>,
        progress: Map<Pair<Int, Int>, WatchProgress>,
        watched: Set<Pair<Int, Int>>,
        furthest: Boolean
    ): IrisVoiceEpisodePick {
        val all = episodes.filter { it.season != null && it.episode != null }.sortedWith(ORDER)
        val out = aired.filter { it.season != null && it.episode != null }.sortedWith(ORDER)
        if (wanted is IrisVoiceCommand.Episode.Exact) {
            return exact(wanted, all, latest(progress, watched, furthest)?.first)?.let { found(it, progress) }
                ?: IrisVoiceEpisodePick.Missing
        }
        if (out.isEmpty()) return if (all.isEmpty()) IrisVoiceEpisodePick.Missing else IrisVoiceEpisodePick.CaughtUp(all.first())
        if (wanted == IrisVoiceCommand.Episode.Latest) return found(out.last(), progress)

        val last = latest(progress, watched, furthest) ?: return found(out.first(), progress)
        progress[last]?.takeIf { it.isInProgress() }?.let { started ->
            all.firstOrNull { it.key() == last }?.let { return IrisVoiceEpisodePick.Found(it, started) }
        }
        fun seen(key: Pair<Int, Int>) = key in watched || progress[key]?.isCompleted() == true
        fun after(v: Video) = compareValuesBy(v.key(), last, { it.first }, { it.second }) > 0
        val next = out.firstOrNull { after(it) && (!furthest || !seen(it.key())) }
        if (next != null) return found(next, progress)
        return IrisVoiceEpisodePick.CaughtUp(all.firstOrNull { after(it) && it !in out })
    }

    /**
     * Les addons numerotent de deux facons : chaque saison repart a 1, ou les numeros se suivent d'une
     * saison a l'autre (Naruto Shippuden, saison 5 = 89 a 112 sur TMDB). Les deux facons de dire
     * marchent avec les deux : « saison 5 episode 10 » et « episode 151 ».
     */
    private fun exact(wanted: IrisVoiceCommand.Episode.Exact, all: List<Video>, current: Int?): Video? {
        val regular = all.filter { (it.season ?: 0) > 0 }
        val season = wanted.season
        if (season != null) {
            val inSeason = all.filter { it.season == season }
            return inSeason.firstOrNull { it.episode == wanted.episode }
                ?: inSeason.takeIf { (it.firstOrNull()?.episode ?: 0) > 1 }?.getOrNull(wanted.episode - 1)
        }
        // Sans saison : celle en cours d'abord, sinon la premiere qui a ce numero, sinon le rang dans la serie.
        return regular.firstOrNull { it.season == current && it.episode == wanted.episode }
            ?: regular.firstOrNull { it.episode == wanted.episode }
            ?: regular.getOrNull(wanted.episode - 1)
    }

    private fun Video.key(): Pair<Int, Int> = (season ?: 0) to (episode ?: 0)

    private fun found(video: Video, progress: Map<Pair<Int, Int>, WatchProgress>) =
        IrisVoiceEpisodePick.Found(video, progress[video.key()]?.takeIf { it.isInProgress() })

    private fun latest(
        progress: Map<Pair<Int, Int>, WatchProgress>,
        watched: Set<Pair<Int, Int>>,
        furthest: Boolean
    ): Pair<Int, Int>? {
        val touched = progress.filter { (key, p) -> key.first > 0 && (p.isCompleted() || p.isInProgress()) }
        val order = compareBy<Pair<Int, Int>>({ it.first }, { it.second })
        val marks = watched.filter { it.first > 0 }
        if (furthest) return (touched.keys + marks).maxWithOrNull(order)
        return touched.maxWithOrNull(compareBy<Map.Entry<Pair<Int, Int>, WatchProgress>> { it.value.lastWatched }
            .thenBy { it.key.first }.thenBy { it.key.second })?.key ?: marks.maxWithOrNull(order)
    }
}
