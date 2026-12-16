package com.nuvio.tv.core.iris

import android.content.Context
import android.util.Log
import com.nuvio.tv.core.streams.StreamRankingFacts
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/**
 * Ce qu'un titre a de disponible : 4K, Dolby Vision, HDR10+, Atmos, et la VF.
 *
 * CE QUE CES PASTILLES DISENT, ET CE QU'ELLES NE DISENT PAS. Elles annoncent qu'une release
 * existe quelque part, pas que tes addons vont te la servir. C'est deja la limite des badges
 * dessines sur les cartes par la regie.
 *
 * ELLES DECRIVENT UN SEUL FICHIER REEL. Prendre « il existe une 4K » et « il existe de
 * l'Atmos » dans deux releases differentes afficherait une combinaison qui n'existe pas.
 * On choisit donc UNE release -- la meilleure -- et on montre ses caracteristiques a elle.
 */
data class IrisHeroFacts(
    val uhd: Boolean = false,
    val dolbyVision: Boolean = false,
    val hdr10Plus: Boolean = false,
    val hdr: Boolean = false,
    val atmos: Boolean = false,
    /** Une VF de France, prouvee par TRUEFRENCH, VFF, VFI ou VF2. */
    val vff: Boolean = false
) {
    val isEmpty: Boolean get() = !uhd && !dolbyVision && !hdr10Plus && !hdr && !atmos && !vff
}

object IrisHeroQuality {
    private const val TAG = "IrisHeroQuality"

    // Les motifs de la regie (xnzx07/nuvio-assets, affiches/lib/qualite.js), repris avec leur
    // raison d'etre. Arc, lui, range vff, vfq, truefrench et french sous le meme « fr » : il ne
    // distingue pas la VF de France, d'ou ces trois lignes a nous.
    //
    // Seuls TRUEFRENCH, VFF, VFI, VF2 PROUVENT une VF de France. Un « FRENCH » seul ne suffit
    // plus depuis le 07/11/2026 : SUPPLY, qui ecrit d'habitude « CA » pour la VFQ, a sorti un
    // film en « MULTi.FRENCH » avec une piste fr-CA, donc une VFQ.
    private val VF_FRANCE = Regex("""\b(TRUEFRENCH|VFF|VFI|VF2)\b""", RegexOption.IGNORE_CASE)
    /** « FRENCH.CA », « MULTi.CA » : la version du Canada, une VFQ aussi. */
    private val VFQ = Regex("""\b(VFQ|QU[EÉ]BEC|QU[EÉ]B[EÉ]COIS)\b|\b(FRENCH|MULTI)[ ._-]CA\b""", RegexOption.IGNORE_CASE)
    /** Un tri bon marche avant l'analyse complete : seuls les fichiers en 4K portent des pastilles. */
    private val INDICE_4K = Regex("""2160|4k|uhd""", RegexOption.IGNORE_CASE)
    /** Un doublage fait par une IA n'est pas une VF. */
    private val IA = Regex("""\bMULTI[ ._-]?AI\b""", RegexOption.IGNORE_CASE)

    /** Une VF de France, et pas une VFQ ni un doublage automatique. */
    private fun estVff(nom: String): Boolean =
        VF_FRANCE.containsMatchIn(nom) && !IA.containsMatchIn(nom) &&
            !(VFQ.containsMatchIn(nom) && !VF_FRANCE.containsMatchIn(nom))

    /**
     * Les caracteristiques d'UNE release, choisie parmi [noms].
     *
     * Le choix, dans l'ordre : une VF de France d'abord, puis la 4K, puis le Dolby Vision, puis
     * l'Atmos. Sans aucun fichier en 4K on ne renvoie que la VF : en dessous de la 4K, les
     * pastilles techniques n'apprennent rien -- c'est aussi le choix de la regie.
     */
    fun lire(noms: List<String>): IrisHeroFacts {
        if (noms.isEmpty()) return IrisHeroFacts()
        val vffDispo = noms.any(::estVff)

        data class Candidat(val facts: StreamRankingFacts, val vff: Boolean)
        // L'analyse complete d'un nom coute une trentaine de motifs. Torrentio rend jusqu'a 500
        // noms : on ne l'applique qu'a ceux qui peuvent etre en 4K, les autres ne servent pas.
        val candidats = noms.filter { INDICE_4K.containsMatchIn(it) }.mapNotNull { nom ->
            runCatching { Candidat(StreamRankingFacts.parse(nom), estVff(nom)) }.getOrNull()
        }
            // Une capture de salle ne prouve aucune qualite, meme etiquetee 4K (la regie l'ecarte aussi).
            .filter { it.facts.quality != com.nuvio.tv.core.streams.StreamReleaseQuality.CAM }
        // On ne compare que des fichiers en 4K : eux seuls portent des pastilles.
        val uhd = candidats.filter { it.facts.resolution >= 2160 }
        if (uhd.isEmpty()) return IrisHeroFacts(vff = vffDispo)

        val choisi = uhd.maxByOrNull { c ->
            var points = 0
            if (c.vff) points += 8
            if (c.facts.visual.any { it.equals("DV", true) }) points += 4
            if (c.facts.audio.any { it.equals("Atmos", true) }) points += 2
            if (c.facts.visual.any { it.contains("HDR10", true) }) points += 1
            points
        } ?: return IrisHeroFacts(vff = vffDispo)

        val visuel = choisi.facts.visual
        return IrisHeroFacts(
            uhd = true,
            dolbyVision = visuel.any { it.equals("DV", true) },
            // L'analyseur d'Arc ecrit « HDR10_PLUS ».
            hdr10Plus = visuel.any { it.contains("HDR10", true) && (it.contains("PLUS", true) || it.contains('+')) },
            hdr = visuel.any { it.contains("HDR", true) },
            atmos = choisi.facts.audio.any { it.equals("Atmos", true) },
            // La pastille VF dit « une VF de France existe pour ce titre », pas « ce fichier
            // est en VF » : c'est une question differente de la qualite, et on la garde telle.
            vff = vffDispo
        )
    }

    /**
     * Les noms de flux d'un titre, demandes a l'addon dont [baseUrl] est la racine.
     * Null quand l'addon ne repond pas ou met trop de temps : pas de pastille plutot qu'une
     * pastille fausse.
     */
    suspend fun noms(baseUrl: String, type: String, videoId: String, timeoutMs: Long = 6000): List<String>? =
        withTimeoutOrNull(timeoutMs) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val url = URL("${baseUrl.trimEnd('/')}/stream/$type/$videoId.json")
                    val co = (url.openConnection() as HttpURLConnection).apply {
                        connectTimeout = 4000
                        readTimeout = 5000
                        setRequestProperty("Accept", "application/json")
                    }
                    // PAS de disconnect() quand tout va bien : le flux lu jusqu'au bout puis ferme
                    // rend la connexion au reservoir, et le titre suivant ne refait pas la poignee
                    // de main TLS (plusieurs centaines de millisecondes sur une box).
                    var propre = false
                    try {
                        if (co.responseCode != 200) return@runCatching null
                        val corps = co.inputStream.bufferedReader().use { it.readText() }
                        propre = true
                        val flux = JSONObject(corps).optJSONArray("streams") ?: return@runCatching emptyList()
                        (0 until flux.length()).mapNotNull { i ->
                            val s = flux.optJSONObject(i) ?: return@mapNotNull null
                            // Torrentio met le nom du fichier dans title ; d'autres dans behaviorHints.
                            listOfNotNull(
                                s.optString("title").takeIf { it.isNotBlank() },
                                s.optJSONObject("behaviorHints")?.optString("filename")?.takeIf { it.isNotBlank() }
                            ).joinToString(" ").takeIf { it.isNotBlank() }
                        }
                    } finally {
                        if (!propre) co.disconnect()
                    }
                }.onFailure { Log.d(TAG, "flux illisibles : ${it.message}") }.getOrNull()
            }
        }
}

/**
 * Le cache des caracteristiques, garde un jour sur le disque.
 *
 * Un titre deja vu ne redemande rien. Les entrees vivent dans le cache de l'application :
 * Android peut les effacer quand il manque de place, et c'est tres bien -- elles se
 * recalculent.
 */
class IrisHeroFactsCache(context: Context) {
    private val dossier = File(context.cacheDir, "iris-hero-facts").apply { mkdirs() }
    private val memoire = LinkedHashMap<String, IrisHeroFacts>(32, 0.75f, true)

    private fun fichier(cle: String) = File(dossier, cle.replace(Regex("[^A-Za-z0-9_.-]"), "_"))

    /** La memoire seule, sans toucher au disque : lisible pendant le dessin. */
    fun enMemoire(cle: String): IrisHeroFacts? = memoire[cle]

    fun lu(cle: String): IrisHeroFacts? {
        memoire[cle]?.let { return it }
        val f = fichier(cle)
        if (!f.exists() || System.currentTimeMillis() - f.lastModified() > UN_JOUR) return null
        return runCatching {
            val o = JSONObject(f.readText())
            IrisHeroFacts(
                uhd = o.optBoolean("uhd"), dolbyVision = o.optBoolean("dv"),
                hdr10Plus = o.optBoolean("hdr10p"), hdr = o.optBoolean("hdr"),
                atmos = o.optBoolean("atmos"), vff = o.optBoolean("vff")
            ).also { memoire[cle] = it }
        }.getOrNull()
    }

    fun ecrire(cle: String, facts: IrisHeroFacts) {
        memoire[cle] = facts
        while (memoire.size > 64) memoire.remove(memoire.keys.first())
        runCatching {
            fichier(cle).writeText(
                JSONObject().put("uhd", facts.uhd).put("dv", facts.dolbyVision)
                    .put("hdr10p", facts.hdr10Plus).put("hdr", facts.hdr)
                    .put("atmos", facts.atmos).put("vff", facts.vff).toString()
            )
        }
    }

    private companion object {
        const val UN_JOUR = 24L * 60 * 60 * 1000
    }
}
