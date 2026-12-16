package com.nuvio.tv.ui.iris.universes

/**
 * L'ordre de l'histoire, quand il n'est pas celui des sorties. TMDB ne le donne pas : ces
 * tables sont ecrites a la main, en identifiants TMDB de films (verifies un par un contre le
 * titre renvoye par TMDB le 16/12/2026).
 *
 * Une table s'applique a toute saga qui contient au moins deux de ses films, collection TMDB
 * ou liste : seuls les films presents sont reordonnes, ceux que la table ne connait pas (un
 * film annonce depuis) restent a la fin, dans l'ordre de sortie. Une saga dont l'ordre de
 * sortie est deja celui de l'histoire n'a pas de bascule.
 */
internal object IrisChronology {

    /** Le Marvel Cinematic Universe, dans l'ordre de la chronologie officielle de Disney+. */
    val MCU = listOf(
        1771, 299537, 1726, 10138, 1724, 10195, 24428, 76338, 68721, 100402, 118340, 283995,
        99861, 102899, 271110, 497698, 284054, 315635, 284052, 284053, 363088, 299536, 299534,
        566525, 524434, 429617, 634649, 453395, 616037, 505642, 640146, 447365, 609681, 533535,
        822119, 986056, 617126
    )

    private val TABLES: List<List<Int>> = listOf(
        MCU,
        // Star Wars : I, II, III, Solo, Rogue One, IV, V, VI, VII, VIII, IX.
        listOf(1893, 1894, 1895, 348350, 330459, 11, 1891, 1892, 140607, 181808, 181812),
        // Indiana Jones : le Temple maudit (1935) avant l'Arche perdue (1936).
        listOf(87, 85, 89, 217, 335977),
        // X-Men : la prelogie (1962-1992) avant la trilogie de 2000.
        listOf(49538, 127585, 246655, 320288, 36657, 36658, 36668),
        // Kingsman : The King's Man (1914) d'abord.
        listOf(476669, 207703, 343668),
        // American Nightmare : Les origines d'abord.
        listOf(442249, 158015, 238636, 316727, 602223),
        // Annabelle : La Creation du Mal d'abord.
        listOf(396422, 250546, 521029),
        // Predator : Prey (1719) d'abord ; Badlands, dans le futur, a la fin.
        listOf(766507, 106, 169, 34851, 346910, 1242898),
        // La Verite si je mens ! : Les Debuts d'abord.
        listOf(589980, 39385, 31359, 86868),
        // Fast & Furious : Tokyo Drift apres le 6.
        listOf(9799, 584, 13804, 51497, 82992, 9615, 168259, 337339, 385128, 385687),
        // Saw : Saw X entre le I et le II.
        listOf(176, 951491, 215, 214, 663, 11917, 22804, 41439, 298250, 602734),
        // Insidious : le 3 et La Derniere Cle avant le 1.
        listOf(280092, 406563, 49018, 91586, 614479),
        // Hannibal Lecter : Dragon rouge avant Le Silence des agneaux.
        listOf(1248, 9533, 274, 9740),
        // Underworld : Le Soulevement des lycans d'abord.
        listOf(12437, 277, 834, 52520, 346672),
        // Mad Max : Furiosa avant Fury Road.
        listOf(9659, 8810, 9355, 786892, 76341),
        // Ouija : Les Origines d'abord.
        listOf(335796, 242512)
    )

    /** Les films dans l'ordre de sortie (les annonces sans date a la fin). */
    private fun byRelease(films: List<IrisSagaFilm>): List<IrisSagaFilm> =
        films.sortedWith(compareBy<IrisSagaFilm> { it.released == null }.thenBy { it.released })

    /** Les films dans l'ordre de l'histoire, ou null si aucune table ne change rien. */
    fun reorder(films: List<IrisSagaFilm>): List<IrisSagaFilm>? {
        val ids = films.map { it.tmdbId }.toSet()
        val table = TABLES.firstOrNull { t -> t.count { it in ids } >= 2 } ?: return null
        val rank = table.withIndex().associate { (i, id) -> id to i }
        val release = byRelease(films)
        val (known, rest) = release.partition { it.tmdbId in rank }
        val chrono = known.sortedBy { rank.getValue(it.tmdbId) } + rest
        return chrono.takeIf { it.map { f -> f.tmdbId } != release.map { f -> f.tmdbId } }
    }

    fun available(info: IrisSagaInfo): Boolean = reorder(info.films) != null
}
