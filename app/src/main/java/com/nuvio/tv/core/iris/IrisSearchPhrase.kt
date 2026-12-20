package com.nuvio.tv.core.iris

import java.text.Normalizer
import java.util.Locale

/**
 * Une recherche qui DECRIT un film (« le film du mec dans la cabine telephonique ») plutot qu'un titre.
 * Sur une telle phrase, seule la recherche IA de Catalogue FR repond juste ; les autres addons cherchent
 * les mots dans les titres et renvoient du bruit (Le Diner de cons, Le Serpent : mesure du 19/12).
 *
 * Regle volontairement prudente : au moins 4 mots ET un mot de description (film, mec, histoire, qui,
 * ou...). « Le Seigneur des anneaux » ou « Jujutsu Kaisen » restent des titres.
 */
object IrisSearchPhrase {
    /** Les catalogues de recherche IA de Catalogue FR. */
    val AI_CATALOGS = setOf("recherche-films", "recherche-series")

    private val MARKERS = setOf(
        "film", "films", "serie", "series", "anime", "dessin", "mec", "gars", "type", "meuf", "fille", "femme",
        "homme", "garcon", "histoire", "episode", "scene", "qui", "ou", "quand", "lequel", "laquelle", "parle", "raconte"
    )

    fun isDescription(query: String): Boolean {
        val words = fold(query).split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
        return words.size >= 4 && words.any { it in MARKERS }
    }

    private fun fold(s: String): String =
        Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
}
