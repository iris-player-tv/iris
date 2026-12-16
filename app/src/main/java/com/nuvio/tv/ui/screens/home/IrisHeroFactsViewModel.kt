package com.nuvio.tv.ui.screens.home

import android.content.Context
import androidx.lifecycle.ViewModel
import com.nuvio.tv.core.iris.IrisHeroFacts
import com.nuvio.tv.core.iris.IrisHeroFactsCache
import com.nuvio.tv.core.iris.IrisHeroQuality
import com.nuvio.tv.domain.model.Addon
import com.nuvio.tv.domain.repository.AddonRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Les pastilles du hero : 4K, Dolby Vision, HDR10+, Atmos, VF.
 *
 * ELLES NE BLOQUENT JAMAIS L'AFFICHAGE. Le hero se dessine tout de suite ; les pastilles
 * arrivent apres, ou n'arrivent pas. Un echec ne laisse aucune trace a l'ecran.
 *
 * COMBIEN D'APPELS. Un seul par titre, et seulement une fois que le focus s'est pose : pas
 * pendant un defilement. Le resultat est garde un jour sur le disque, donc un titre deja vu
 * ne redemande rien. C'est exactement la prudence de la regie, qui s'est protegee de la meme
 * facon apres avoir failli faire bloquer son serveur par Torrentio.
 */
@HiltViewModel
class IrisHeroFactsViewModel @Inject constructor(
    private val addonRepository: AddonRepository,
    @ApplicationContext context: Context
) : ViewModel() {

    private val cache = IrisHeroFactsCache(context)

    private companion object {
        const val TORRENTIO_FR = "https://torrentio.strem.fun/language=french"
    }

    /** L'addon qui sert de source. Torrentio d'abord : c'est celui que la regie interroge. */
    private suspend fun source(): Addon? {
        val addons = addonRepository.getInstalledAddons().first().filter { it.enabled }
        return addons.firstOrNull { it.id.contains("torrentio", true) || it.name.contains("torrentio", true) }
            ?: addons.firstOrNull {
                it.resources.any { r -> r.name.equals("stream", true) } &&
                    it.baseUrl.isNotBlank()
            }
    }

    /**
     * Null tant qu'on ne sait pas, et null pour toujours si la source ne repond pas.
     * Jamais d'exception vers l'appelant : pas de pastille vaut mieux qu'une fausse.
     */
    // « fr2 » : la source a change (Torrentio filtre francais), les anciennes entrees ne valent plus.
    private fun cle(videoId: String, type: String) = "fr2-$type-$videoId"

    /** Ce qu'on sait deja, tout de suite et sans attendre : un titre deja vu n'a aucun delai. */
    fun known(videoId: String, type: String): IrisHeroFacts? = cache.enMemoire(cle(videoId, type))

    /** Pareil, disque compris : la relecture d'un petit fichier, pour un titre vu hier. */
    fun cached(videoId: String, type: String): IrisHeroFacts? = cache.lu(cle(videoId, type))

    suspend fun facts(videoId: String, type: String): IrisHeroFacts? {
        val cle = cle(videoId, type)
        cache.lu(cle)?.let { return it }
        // Une serie ne se demande pas sans episode : le premier suffit pour savoir ce qui existe.
        val cible = if (type == "series" && ':' !in videoId) "$videoId:1:1" else videoId
        // LA MEME SOURCE QUE LA REGIE (xnzx07/nuvio-assets, affiches/lib/qualite.js) : Torrentio
        // filtre francais, public, sans cle. Les pastilles du hero et les badges dessines sur les
        // cartes lisent ainsi les memes noms de release, et ne dependent plus des addons
        // installes sur le compte. A defaut de reponse, l'addon du compte, comme avant.
        val noms = (if (videoId.startsWith("tt")) IrisHeroQuality.noms(TORRENTIO_FR, type, cible) else null)
            ?: source()?.let { IrisHeroQuality.noms(it.baseUrl, type, cible) }
            ?: return null
        // Jusqu'a 500 noms a analyser : jamais sur le fil qui dessine l'interface.
        val facts = withContext(Dispatchers.Default) { IrisHeroQuality.lire(noms) }
        cache.ecrire(cle, facts)
        return facts
    }
}
