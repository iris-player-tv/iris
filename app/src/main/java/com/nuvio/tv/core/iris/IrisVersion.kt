package com.nuvio.tv.core.iris

import com.nuvio.tv.domain.model.Stream

/**
 * Ce qu'on va ENTENDRE. C'est le principe central d'Iris : le savoir avant de lancer.
 *
 * Arc range vff, vfq, truefrench et french sous le meme « fr ». Iris les separe, parce que
 * deux pistes etiquetees `fre` dans un meme fichier ne se distinguent par aucun reglage de
 * langue : le lecteur prend la premiere.
 *
 * NIVEAU DE PREUVE. Tout vient du TEXTE du lien (nom de release, description de l'addon).
 * C'est une information declaree, pas verifiee -- sauf pour Lumio, qui lit les vraies pistes
 * du fichier et les ecrit en drapeaux. `null` veut dire « non precisee », jamais « VO ».
 */
enum class IrisAudioVersion(val label: String) {
    /** VF de France. */
    VFF("VFF"),
    /** Les deux doublages dans le meme fichier : le lecteur prendra le premier, a verifier. */
    VFF_VFQ("VFF + VFQ"),
    /** Version francophone internationale : doublee au Quebec, accent neutralise. */
    VFI("VFI"),
    /** Du francais, sans qu'on sache lequel. Ne JAMAIS l'afficher comme une VFF. */
    VF("VF"),
    /** Plusieurs pistes, francais probable mais pas ecrit. */
    MULTI("MULTI"),
    VFQ("VFQ"),
    VOSTFR("VOSTFR");

    /** Une piste francaise est annoncee (quelle qu'elle soit). */
    val isFrenchAudio: Boolean get() = this != VOSTFR && this != MULTI
}

object IrisVersionReader {
    // Les motifs de la regie (xnzx07/nuvio-assets, affiches/lib/qualite.js), avec leurs raisons.
    // Un « FRENCH » seul ne prouve pas une VF de France : SUPPLY a sorti un « MULTi.FRENCH »
    // avec une piste fr-CA.
    private val VFF = Regex("""\b(TRUEFRENCH|VFF)\b""", RegexOption.IGNORE_CASE)
    private val VF2 = Regex("""\bVF2\b""", RegexOption.IGNORE_CASE)
    private val VFI = Regex("""\bVFI\b""", RegexOption.IGNORE_CASE)
    private val VFQ = Regex("""\b(VFQ|QU[EÉ]BEC|QU[EÉ]B[EÉ]COIS)\b|\b(FRENCH|MULTI)[ ._-]CA\b""", RegexOption.IGNORE_CASE)
    private val FRENCH = Regex("""\b(FRENCH|FRAN[CÇ]AIS|VF|FR|FRE|FRA)\b""", RegexOption.IGNORE_CASE)
    private val MULTI = Regex("""\bMULTI\b(?![ ._-]?SUBS?\b)""", RegexOption.IGNORE_CASE)
    private val VOSTFR = Regex("""\b(VOSTFR|SUBFRENCH|STFR)\b""", RegexOption.IGNORE_CASE)
    /** Un doublage fait par une IA n'est pas une VF. */
    private val IA = Regex("""\bMULTI[ ._-]?AI\b""", RegexOption.IGNORE_CASE)

    private const val FLAG_FR = "🇫🇷"
    private const val FLAG_CA = "🇨🇦"
    /** Le formateur gdrive d'AIOStreams ecrit les sous-titres apres ce signe. */
    private const val SUBS_MARK = "📝"

    // Certains formateurs ecrivent en petites capitales : « ᴠғǫ », « ᴍᴜʟᴛɪ ».
    private val SMALL_CAPS = mapOf(
        'ᴀ' to 'A', 'ʙ' to 'B', 'ᴄ' to 'C', 'ᴅ' to 'D', 'ᴇ' to 'E', 'ғ' to 'F', 'ɢ' to 'G',
        'ʜ' to 'H', 'ɪ' to 'I', 'ᴊ' to 'J', 'ᴋ' to 'K', 'ʟ' to 'L', 'ᴍ' to 'M', 'ɴ' to 'N',
        'ᴏ' to 'O', 'ᴘ' to 'P', 'ǫ' to 'Q', 'ʀ' to 'R', 'ꜱ' to 'S', 'ᴛ' to 'T', 'ᴜ' to 'U', 'ᴠ' to 'V',
        'ᴡ' to 'W', 'ʏ' to 'Y', 'ᴢ' to 'Z'
    )

    private fun plain(text: String): String =
        // Le soulignement compte comme une lettre pour \b : « Film_VFF_1080p » ne matcherait pas.
        buildString(text.length) { text.forEach { append(if (it == '_') ' ' else SMALL_CAPS[it] ?: it) } }

    /**
     * @param flagsAreTracks les drapeaux decrivent les pistes REELLES du fichier (Lumio).
     *   Ailleurs un drapeau francais n'est que la traduction du mot « French » : il ne prouve
     *   pas une VF de France.
     */
    fun read(text: String?, flagsAreTracks: Boolean = false): IrisAudioVersion? {
        if (text.isNullOrBlank()) return null
        val audio = StringBuilder()
        val subs = StringBuilder()
        plain(text).lineSequence().forEach { line ->
            val cut = line.indexOf(SUBS_MARK)
            if (cut < 0) audio.append(line).append('\n')
            else {
                audio.append(line, 0, cut).append('\n')
                subs.append(line, cut, line.length).append('\n')
            }
        }
        val a = audio.toString()
        val s = subs.toString()

        val flagFr = a.contains(FLAG_FR)
        val flagCa = a.contains(FLAG_CA)
        val ia = IA.containsMatchIn(a)
        // Un nom qui annonce une VFQ, et rien qui prouve une VF de France : le drapeau 🇫🇷 de
        // Lumio n'est alors que le code « fre » de la piste quebecoise, pas une seconde VF.
        // Exemple : « Film.2026.MULTI.VFQ.2160p… » annonce 🇫🇷 🇨🇦 ✓ et s'affichait
        // « VFF + VFQ ». Le nom, plus precis que le code de langue, l'emporte.
        val nameSaysVfqOnly = VFQ.containsMatchIn(a) && !VFF.containsMatchIn(a) &&
            !VF2.containsMatchIn(a) && !VFI.containsMatchIn(a)
        val trackFr = flagsAreTracks && flagFr && !nameSaysVfqOnly
        val vffProof = VFF.containsMatchIn(a) || (trackFr && !flagCa)
        val vfqProof = VFQ.containsMatchIn(a) || flagCa
        val french = !ia && (FRENCH.containsMatchIn(a) || flagFr)
        return when {
            VF2.containsMatchIn(a) || (vffProof && vfqProof) || (trackFr && flagCa) ->
                IrisAudioVersion.VFF_VFQ
            vffProof -> IrisAudioVersion.VFF
            VFI.containsMatchIn(a) -> IrisAudioVersion.VFI
            vfqProof -> IrisAudioVersion.VFQ
            french -> IrisAudioVersion.VF
            VOSTFR.containsMatchIn(a) || FRENCH.containsMatchIn(s) || s.contains(FLAG_FR) ->
                IrisAudioVersion.VOSTFR
            !ia && MULTI.containsMatchIn(a) -> IrisAudioVersion.MULTI
            else -> null
        }
    }

    /** Le nom du fichier servi, quand la source le donne : c'est lui qu'on confronte au titre. */
    fun releaseNameOf(stream: Stream): String? =
        stream.behaviorHints?.filename?.takeIf { it.isNotBlank() }
            ?: sequenceOf(stream.title, stream.description)
                .mapNotNull { it?.lineSequence()?.firstOrNull { line -> line.isNotBlank() }?.trim() }
                // Une vraie release porte une resolution ou une annee ; un libelle d'addon, non.
                .firstOrNull { RELEASE_LIKE.containsMatchIn(it) }

    private val RELEASE_LIKE = Regex("""\b(19|20)\d{2}\b.*\b(480|576|720|1080|2160)p\b|\.(mkv|mp4|avi)$""", RegexOption.IGNORE_CASE)

    private fun textOf(stream: Stream): String =
        listOfNotNull(stream.name, stream.title, stream.description, stream.behaviorHints?.filename)
            .joinToString("\n")

    /**
     * VERIFIEE ou DECLAREE ? Verifiee = l'addon a lu les pistes du fichier. Aujourd'hui seul
     * Lumio le fait, et il le dit par une coche sur la ligne ; sans elle, ses drapeaux viennent
     * du nom de release comme partout ailleurs. Tout le reste est DECLARE par un nom de fichier.
     */
    fun isVerified(stream: Stream): Boolean =
        stream.addonName.contains("lumio", ignoreCase = true) &&
            textOf(stream).any { it == '\u2713' || it == '\u2714' || it == '\u2705' }

    fun of(stream: Stream): IrisAudioVersion? = read(textOf(stream), flagsAreTracks = isVerified(stream))
}
