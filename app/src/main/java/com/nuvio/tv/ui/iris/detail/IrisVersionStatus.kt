package com.nuvio.tv.ui.iris.detail

import androidx.annotation.StringRes
import com.nuvio.tv.R
import com.nuvio.tv.core.iris.IrisAudioVersion
import com.nuvio.tv.core.stream.SourcePrefetchPhase
import com.nuvio.tv.core.stream.SourcePrefetchSignal
import com.nuvio.tv.domain.model.DebridStreamEncode
import com.nuvio.tv.domain.model.DebridStreamResolution
import com.nuvio.tv.domain.model.DebridStreamVisualTag
import com.nuvio.tv.domain.model.StreamDebridCacheState

enum class IrisVersionTone { OK, INFO, WARN }

data class IrisVersionStatus(val tone: IrisVersionTone, @StringRes val text: Int)

/**
 * LES ETATS DEGRADES DE LA FICHE (maquette 03) : une seule ligne sous les pastilles, la plus
 * grave d'abord. Ordre arrete : langue -> hors cache -> decodage logiciel. « Aucune version »
 * n'est pas un barreau de l'echelle, c'est un etat a part.
 *
 * Ce qui n'est PAS ici, faute de donnee : tout delai de telechargement (le debrideur n'en donne pas).
 * On n'affiche que ce que le lien retenu dit reellement.
 */
fun irisVersionStatus(signal: SourcePrefetchSignal?): IrisVersionStatus? {
    signal ?: return null
    when (signal.phase) {
        SourcePrefetchPhase.SEARCHING -> return null
        SourcePrefetchPhase.EMPTY -> return IrisVersionStatus(
            IrisVersionTone.WARN,
            if (signal.noSources) R.string.iris_version_no_source else R.string.iris_version_none
        )
        else -> Unit
    }
    // L'identite d'abord : si le fichier est celui d'un autre film, rien d'autre ne compte.
    if (signal.identitySuspect) return IrisVersionStatus(IrisVersionTone.WARN, R.string.iris_version_identity)
    // Une ALERTE de langue passe devant tout le reste. Une simple information de langue, elle, ne doit
    // pas masquer une alerte de cache ou de decodage : elle n'est affichee qu'a defaut.
    val languageInfo = when (signal.version) {
        IrisAudioVersion.VFF_VFQ -> return IrisVersionStatus(IrisVersionTone.WARN, R.string.iris_version_both_dubs)
        IrisAudioVersion.VFQ -> return IrisVersionStatus(IrisVersionTone.WARN, R.string.iris_version_vfq)
        IrisAudioVersion.VFI -> IrisVersionStatus(IrisVersionTone.INFO, R.string.iris_version_vfi)
        IrisAudioVersion.VF -> IrisVersionStatus(IrisVersionTone.INFO, R.string.iris_version_vf_unknown)
        IrisAudioVersion.MULTI -> IrisVersionStatus(IrisVersionTone.INFO, R.string.iris_version_multi)
        IrisAudioVersion.VOSTFR -> IrisVersionStatus(IrisVersionTone.INFO, R.string.iris_version_vostfr)
        null -> IrisVersionStatus(IrisVersionTone.INFO, R.string.iris_version_unknown)
        IrisAudioVersion.VFF -> null
    }
    if (signal.cacheState == StreamDebridCacheState.NOT_CACHED) {
        return IrisVersionStatus(IrisVersionTone.WARN, R.string.iris_version_not_cached)
    }
    val facts = signal.facts
    // Hi10P = H.264 en 10 bits : aucune puce ne le decode. En 1080p le processeur suit, pas en 4K.
    if (facts != null && facts.encode == DebridStreamEncode.AVC && DebridStreamVisualTag.TEN_BIT in facts.visualTags) {
        return if (facts.resolution == DebridStreamResolution.P2160) {
            IrisVersionStatus(IrisVersionTone.WARN, R.string.iris_version_hi10p_uhd)
        } else {
            languageInfo ?: IrisVersionStatus(IrisVersionTone.INFO, R.string.iris_version_hi10p)
        }
    }
    // Une VFF lue dans les pistes est une certitude ; une VFF ecrite dans un nom de fichier
    // est une declaration. Les deux ne portent ni le meme texte ni la meme couleur.
    return languageInfo ?: if (signal.versionVerified) {
        IrisVersionStatus(IrisVersionTone.OK, R.string.iris_version_vff_verified)
    } else {
        IrisVersionStatus(IrisVersionTone.INFO, R.string.iris_version_vff_declared)
    }
}
