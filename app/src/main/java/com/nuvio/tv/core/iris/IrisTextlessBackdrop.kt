package com.nuvio.tv.core.iris

import com.nuvio.tv.data.remote.api.TmdbImage

/**
 * L'image de fond d'un film SANS titre dessine dedans. IRIS pose son propre logo sur les cartes :
 * une image localisee (celle que prend Arc) porte deja le titre, qui apparaissait alors en double.
 * TMDB marque ces images sans langue. On garde l'image principale du film si elle en fait partie
 * (celle d'Univers), sinon la premiere sans texte ; null = aucune, l'appelant prend son repli.
 */
fun irisTextlessBackdrop(images: List<TmdbImage>, primaryPath: String?): String? {
    val textless = images.filter { it.iso6391.isNullOrBlank() }.mapNotNull { it.filePath?.takeIf(String::isNotBlank) }
    return primaryPath?.takeIf { it in textless } ?: textless.firstOrNull()
}
