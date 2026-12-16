package com.nuvio.tv.core.iris

import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.ui.iris.sources.IrisCacheState
import com.nuvio.tv.ui.iris.sources.IrisSourceLine
import com.nuvio.tv.ui.iris.sources.IrisSourceLines

/**
 * La partie « qualite » de « Mes preferences », appliquee APRES le choix de la langue.
 *
 * Prudente par construction, parce qu'elle passe devant l'ordre d'Arc (cache, addon, qualite) :
 *  - qualite minimale et taille maximale ECARTENT, mais seulement s'il reste au moins une ligne ;
 *    une taille inconnue n'est jamais ecartee ;
 *  - HDR et audio preferes ne font que REMONTER une ligne en tete, et seulement si elle n'est
 *    pas connue hors cache et ne baisse pas la definition de la ligne qu'Arc avait mise en tete.
 *    Sinon l'ordre d'Arc est garde tel quel.
 */
internal object IrisTitleFilter {

    fun apply(streams: List<Stream>, prefs: IrisTitlePrefs): List<Stream> {
        var lines = IrisSourceLines.build(streams)
        if (prefs.minHeight > 0) {
            lines.filter { it.resolution.value >= prefs.minHeight }.takeIf { it.isNotEmpty() }?.let { lines = it }
        }
        if (prefs.maxGb > 0) {
            val limit = prefs.maxGb * 1_000_000_000L
            lines.filter { (it.sizeBytes ?: 0L) <= limit }.takeIf { it.isNotEmpty() }?.let { lines = it }
        }
        if (prefs.hdr != IrisHdrWish.ANY || prefs.audio != IrisAudioWish.ANY) {
            val head = lines.firstOrNull()
            val wanted = lines.firstOrNull { line ->
                matches(line, prefs) && line.cache != IrisCacheState.NOT_CACHED &&
                    (head == null || line.resolution.value >= head.resolution.value)
            }
            if (wanted != null && wanted !== head) lines = listOf(wanted) + lines.filter { it !== wanted }
        }
        return lines.map { it.stream }
    }

    fun matches(line: IrisSourceLine, prefs: IrisTitlePrefs): Boolean {
        val tags = line.tags
        val hdr = when (prefs.hdr) {
            IrisHdrWish.ANY -> true
            IrisHdrWish.ANY_HDR -> tags.any { it == "Dolby Vision" || it.startsWith("HDR") }
            IrisHdrWish.DOLBY_VISION -> "Dolby Vision" in tags
            IrisHdrWish.HDR10 -> tags.any { it == "HDR10" || it == "HDR10+" || it == "HDR" }
            IrisHdrWish.SDR -> tags.none { it == "Dolby Vision" || it.startsWith("HDR") || it == "HLG" }
        }
        val audio = when (prefs.audio) {
            IrisAudioWish.ANY -> true
            IrisAudioWish.SURROUND -> tags.any { it.endsWith(" 5.1") || it.endsWith(" 6.1") || it.endsWith(" 7.1") || it == "Atmos" }
            IrisAudioWish.ATMOS_TRUEHD -> tags.any { it == "Atmos" || it.startsWith("TrueHD") }
            IrisAudioWish.DOLBY_DIGITAL -> tags.any { it.startsWith("DD+") || it.startsWith("DD ") || it == "DD" }
            IrisAudioWish.DTS -> tags.any { it.startsWith("DTS") }
        }
        return hdr && audio
    }
}
