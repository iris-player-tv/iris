package com.nuvio.tv.core.iris

/**
 * La progression d'une saga, calculee depuis l'historique ACTIF (celui que l'utilisateur a
 * choisi : Nuvio Sync, Trakt, Simkl…). Logique pure : ni reseau, ni disque, ni Compose.
 *
 * Deux regles qui comptent :
 *  - INCONNU n'est pas ZERO. Un film dont on ne connait pas encore l'identifiant IMDb ne peut
 *    pas etre compare a l'historique (qui parle surtout IMDb). Tant qu'il en reste un, la saga
 *    n'affiche rien plutot qu'un faux « A decouvrir ».
 *  - Les films ANNONCES (sans date, ou date future) ne comptent pas dans « n / N vus » : on
 *    ne peut pas avoir vu un film qui n'est pas sorti. Ils sont comptes a part.
 */
enum class IrisFilmState { SEEN, IN_PROGRESS, TO_SEE, UNKNOWN, ANNOUNCED }

data class IrisSagaFilmRef(
    val tmdbId: Int,
    /** « 2007-05-23 » ; null pour un film annonce sans date. */
    val released: String?,
    /** Duree en minutes quand on la connait. */
    val runtime: Int? = null
)

/** Ce que l'historique dit d'un film en cours : la part vue (0..1) et le temps restant. */
data class IrisFilmProgress(val fraction: Float, val remainingMinutes: Int?)

data class IrisSagaProgress(
    val states: Map<Int, IrisFilmState>,
    val seen: Int,
    /** Les films sortis : la base de « n / N vus ». */
    val released: Int,
    val announced: Int,
    /** Faux tant qu'un film sorti a un etat inconnu. */
    val known: Boolean,
    /** Le film a lancer : celui qu'on a commence, sinon le premier pas vu, dans l'ordre donne. */
    val next: Int?,
    val inProgress: Map<Int, IrisFilmProgress>
) {
    val started: Boolean get() = seen > 0 || inProgress.isNotEmpty()
    val finished: Boolean get() = known && released > 0 && seen >= released
    /** Vraiment zero : tout est connu et rien n'a ete vu ni commence. */
    val untouched: Boolean get() = known && !started
    val fraction: Float get() = if (released == 0) 0f else seen.toFloat() / released
}

object IrisSagaProgressCalc {

    /**
     * @param films les films DANS L'ORDRE CHOISI (sortie, ou ordre de la liste TMDB).
     * @param imdbOf l'identifiant IMDb d'un film : une valeur = connu, "" = TMDB n'en a pas,
     *   null = pas encore demande.
     * @param watched les identifiants marques vus par l'historique (`tt…` et `tmdb:N`).
     * @param progress les films commences, par identifiant (`tt…` ou `tmdb:N`).
     * @param today « 2026-12-15 » : ce qui sort apres est annonce.
     */
    fun compute(
        films: List<IrisSagaFilmRef>,
        imdbOf: (Int) -> String?,
        watched: Set<String>,
        progress: Map<String, IrisFilmProgress>,
        today: String
    ): IrisSagaProgress {
        val states = LinkedHashMap<Int, IrisFilmState>()
        val started = LinkedHashMap<Int, IrisFilmProgress>()
        var seen = 0
        var released = 0
        var announced = 0
        var known = true
        for (film in films) {
            val date = film.released
            if (date.isNullOrBlank() || date > today) {
                announced++
                states[film.tmdbId] = IrisFilmState.ANNOUNCED
                continue
            }
            released++
            val tmdbKey = "tmdb:${film.tmdbId}"
            val imdb = imdbOf(film.tmdbId)
            val ids = listOfNotNull(tmdbKey, imdb?.takeIf { it.isNotBlank() })
            val state = when {
                ids.any { it in watched } -> IrisFilmState.SEEN
                ids.firstNotNullOfOrNull { progress[it] } != null -> {
                    started[film.tmdbId] = ids.firstNotNullOf { progress[it] }
                    IrisFilmState.IN_PROGRESS
                }
                // Sans IMDb connu, l'absence dans l'historique ne prouve rien.
                imdb == null -> IrisFilmState.UNKNOWN
                else -> IrisFilmState.TO_SEE
            }
            if (state == IrisFilmState.SEEN) seen++
            if (state == IrisFilmState.UNKNOWN) known = false
            states[film.tmdbId] = state
        }
        val next = started.keys.firstOrNull()
            ?: films.firstOrNull { states[it.tmdbId] == IrisFilmState.TO_SEE || states[it.tmdbId] == IrisFilmState.UNKNOWN }?.tmdbId
        return IrisSagaProgress(states, seen, released, announced, known, next, started)
    }

    /**
     * Le temps qu'il reste pour finir la saga, en minutes : les films pas vus en entier, et le
     * reste des films commences. Null si une duree manque (on n'affiche pas un chiffre faux).
     */
    fun remainingMinutes(films: List<IrisSagaFilmRef>, p: IrisSagaProgress): Int? {
        var total = 0
        for (film in films) {
            when (p.states[film.tmdbId]) {
                IrisFilmState.SEEN, IrisFilmState.ANNOUNCED, null -> Unit
                IrisFilmState.IN_PROGRESS -> total += p.inProgress[film.tmdbId]?.remainingMinutes
                    ?: film.runtime?.let { (it * (1f - (p.inProgress[film.tmdbId]?.fraction ?: 0f))).toInt() }
                    ?: return null
                else -> total += film.runtime ?: return null
            }
        }
        return total
    }

    /** La duree de toute la saga (films sortis), null si une duree manque. */
    fun totalMinutes(films: List<IrisSagaFilmRef>, today: String): Int? {
        var total = 0
        for (film in films) {
            val date = film.released
            if (date.isNullOrBlank() || date > today) continue
            total += film.runtime ?: return null
        }
        return total
    }
}
