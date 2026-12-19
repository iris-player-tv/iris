package com.nuvio.tv.core.iris

import android.util.Log
import com.nuvio.tv.domain.model.Stream

/**
 * La lecture automatique avec la preference de langue, sans cul-de-sac. La preference garde les liens
 * de la meilleure version, puis Arc prend le premier LISIBLE : si cette version n'existe qu'en lien
 * hors cache ou externe, il ne restait rien a lancer et la liste s'ouvrait, alors que d'autres liens
 * marchaient (Les Gardiens de la Galaxie 3, 19/12 : 85 liens, aucun choisi). On passe alors a la
 * version suivante, dans l'ordre de « Mes preferences ».
 */
object IrisAutoPlay {
    fun pick(streams: List<Stream>, narrow: (List<Stream>) -> List<Stream>, select: (List<Stream>) -> Stream?): Stream? {
        var left = streams
        var tries = 0
        while (left.isNotEmpty()) {
            val preferred = narrow(left)
            select(preferred)?.let { chosen ->
                if (tries > 0) log("choisi apres $tries version(s) sans lien lisible")
                return chosen
            }
            tries++
            val dropped = preferred.toHashSet()
            val rest = left.filterNot { it in dropped }
            // Rien de mis de cote : la preference n'y est pour rien, Arc n'a vraiment rien a lancer.
            if (rest.size == left.size) break
            left = rest
        }
        log("aucun lien lisible sur ${streams.size}, $tries essai(s)")
        return null
    }

    private fun log(text: String) {
        runCatching { Log.i(TAG, text) }
    }

    private const val TAG = "IrisAutoPlay"
}
