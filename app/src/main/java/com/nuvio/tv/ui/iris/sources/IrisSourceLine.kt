package com.nuvio.tv.ui.iris.sources

import androidx.compose.runtime.Immutable
import com.nuvio.tv.core.debrid.DirectDebridStreamFilter
import com.nuvio.tv.core.debrid.StreamTextSizeParser
import com.nuvio.tv.core.iris.IrisAudioVersion
import com.nuvio.tv.core.iris.IrisLanguagePreferences
import com.nuvio.tv.core.iris.IrisVersionReader
import com.nuvio.tv.domain.model.DebridStreamAudioChannel
import com.nuvio.tv.domain.model.DebridStreamAudioTag
import com.nuvio.tv.domain.model.DebridStreamEncode
import com.nuvio.tv.domain.model.DebridStreamPreferences
import com.nuvio.tv.domain.model.DebridStreamQuality
import com.nuvio.tv.domain.model.DebridStreamResolution
import com.nuvio.tv.domain.model.DebridStreamVisualTag
import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.model.StreamDebridCacheState
import com.nuvio.tv.ui.screens.player.debridStoreOf
import java.util.Locale

/** En cache, pas en cache, ou la source ne le dit pas. « Inconnu » n'est jamais affiche comme un oui. */
enum class IrisCacheState { CACHED, NOT_CACHED, UNKNOWN }

/**
 * UNE LIGNE DE LA PAGE DES SOURCES : ce que le lien dit de lui-meme, deja lu.
 *
 * Rien n'est invente. La version vient d'IrisVersionReader, les caracteristiques techniques de
 * l'analyseur d'Arc (celui qui trie deja ses listes), la taille et le debrideur de ses lecteurs.
 * Une information que la source ne donne pas reste absente : pas de pastille, pas de texte.
 */
@Immutable
data class IrisSourceLine(
    val stream: Stream,
    /** La cle stable d'Arc, occurrence comprise : deux liens identiques restent deux lignes. */
    val key: String,
    val version: IrisAudioVersion?,
    /** La langue a ete lue dans les pistes du fichier (Lumio), pas dans son nom. */
    val verified: Boolean,
    val resolution: DebridStreamResolution,
    /** Les pastilles techniques, dans l'ordre de la maquette : image, source, codec, son. */
    val tags: List<String>,
    val sizeBytes: Long?,
    val decimalSize: Boolean,
    val cache: IrisCacheState,
    val debrid: String?,
    /** Le nom du fichier servi, quand la source le donne. */
    val release: String?,
    /** Iris : le nom designe un autre titre (autre film, autre episode). Jamais lance tout seul. */
    val suspect: Boolean = false
)

object IrisSourceLines {
    private val PREFERENCES = DebridStreamPreferences()

    fun build(streams: List<Stream>, identity: com.nuvio.tv.core.iris.IrisIdentityTarget? = null): List<IrisSourceLine> {
        val seen = HashMap<String, Int>()
        return streams.map { stream ->
            val base = stream.stableKey(0)
            val occurrence = seen[base] ?: 0
            seen[base] = occurrence + 1
            of(stream, if (occurrence == 0) base else stream.stableKey(occurrence)).let { line ->
                if (identity?.isSuspect(line.release) == true) line.copy(suspect = true) else line
            }
        }
    }

    fun of(stream: Stream, key: String): IrisSourceLine {
        val facts = runCatching { DirectDebridStreamFilter.factsFor(stream, PREFERENCES) }.getOrNull()
        val size = StreamTextSizeParser.effectiveSizeBytes(stream)
        return IrisSourceLine(
            stream = stream,
            key = key,
            version = IrisVersionReader.of(stream),
            verified = IrisVersionReader.isVerified(stream),
            resolution = facts?.resolution ?: DebridStreamResolution.UNKNOWN,
            tags = if (facts == null) emptyList() else tagsOf(facts),
            sizeBytes = size,
            decimalSize = size != null && StreamTextSizeParser.writesDecimalSize(stream, size),
            cache = cacheOf(stream),
            debrid = debridStoreOf(stream.name, stream.description),
            release = IrisVersionReader.releaseNameOf(stream)
        )
    }

    fun resolutionLabel(resolution: DebridStreamResolution): String? = when (resolution) {
        DebridStreamResolution.UNKNOWN -> null
        DebridStreamResolution.P2160 -> "4K"
        else -> resolution.label
    }

    private fun tagsOf(facts: DirectDebridStreamFilter.StreamFacts): List<String> = buildList {
        resolutionLabel(facts.resolution)?.let(::add)
        val visual = facts.visualTags
        if (visual.any { it == DebridStreamVisualTag.DV || it == DebridStreamVisualTag.HDR_DV || it == DebridStreamVisualTag.DV_ONLY }) {
            add("Dolby Vision")
        }
        when {
            DebridStreamVisualTag.HDR10_PLUS in visual -> add("HDR10+")
            DebridStreamVisualTag.HDR10 in visual -> add("HDR10")
            visual.any { it == DebridStreamVisualTag.HDR || it == DebridStreamVisualTag.HDR_ONLY || it == DebridStreamVisualTag.HDR_DV } -> add("HDR")
            DebridStreamVisualTag.HLG in visual -> add("HLG")
        }
        if (DebridStreamVisualTag.IMAX in visual) add("IMAX")
        when (facts.quality) {
            DebridStreamQuality.UNKNOWN -> Unit
            DebridStreamQuality.BLURAY_REMUX -> add("REMUX")
            else -> add(facts.quality.label)
        }
        if (facts.encode != DebridStreamEncode.UNKNOWN) add(facts.encode.label)
        if (DebridStreamVisualTag.TEN_BIT in visual) add("10 bits")
        val audio = facts.audioTags.filter { it != DebridStreamAudioTag.UNKNOWN }
        val channels = facts.audioChannels.firstOrNull { it != DebridStreamAudioChannel.UNKNOWN }?.label
        // Atmos est une couche posee sur une piste (TrueHD ou DD+) : la piste d'abord, Atmos a part.
        val main = audio.firstOrNull { it != DebridStreamAudioTag.ATMOS } ?: audio.firstOrNull()
        if (main != null) add(if (channels != null) "${main.label} $channels" else main.label)
        if (main != null && main != DebridStreamAudioTag.ATMOS && DebridStreamAudioTag.ATMOS in audio) add("Atmos")
    }

    /**
     * Le cache, dans l'ordre de confiance : la verification d'Arc aupres du debrideur, puis ce
     * que l'addon ecrit sur sa ligne (l'eclair et le sablier d'AIOStreams et de Lumio).
     */
    private fun cacheOf(stream: Stream): IrisCacheState {
        when (stream.debridCacheStatus?.state) {
            StreamDebridCacheState.CACHED -> return IrisCacheState.CACHED
            StreamDebridCacheState.NOT_CACHED -> return IrisCacheState.NOT_CACHED
            else -> Unit
        }
        if (stream.isDirectDebrid()) return IrisCacheState.CACHED
        val label = stream.name.orEmpty() + "\n" + stream.description.orEmpty().lineSequence().firstOrNull().orEmpty()
        return when {
            label.contains('⚡') -> IrisCacheState.CACHED
            label.contains('⏳') -> IrisCacheState.NOT_CACHED
            else -> IrisCacheState.UNKNOWN
        }
    }

    /** « 90,2 » et l'unite a part : le texte autour appartient aux ressources. */
    fun sizeNumber(line: IrisSourceLine): Pair<String, Boolean>? {
        val bytes = line.sizeBytes?.takeIf { it > 0L } ?: return null
        val unit = if (line.decimalSize) 1000.0 else 1024.0
        val gb = bytes / (unit * unit * unit)
        return if (gb >= 1.0) {
            String.format(Locale.getDefault(), if (gb >= 100.0) "%.0f" else "%.1f", gb) to true
        } else {
            String.format(Locale.getDefault(), "%.0f", bytes / (unit * unit)) to false
        }
    }

    /** Le debit moyen du fichier, en Mb/s : sa taille rapportee a la duree du titre. */
    fun megabitsPerSecond(line: IrisSourceLine, runtimeMinutes: Int?): Int? {
        val bytes = line.sizeBytes?.takeIf { it > 0L } ?: return null
        val minutes = runtimeMinutes?.takeIf { it > 0 } ?: return null
        val mbps = bytes * 8.0 / (minutes * 60.0) / 1_000_000.0
        return mbps.toInt().takeIf { it >= 1 }
    }

    fun versionRank(version: IrisAudioVersion?): Int = IrisLanguagePreferences.rank(version)

    /** Combien de lignes par version, dans l'ordre de la preference de langue. */
    fun versionCounts(lines: List<IrisSourceLine>): List<Pair<IrisAudioVersion?, Int>> =
        lines.groupingBy { it.version }.eachCount().entries
            .sortedBy { versionRank(it.key) }.map { it.key to it.value }

    /** Combien de lignes par resolution, de la plus haute a la plus basse, « inconnue » en dernier. */
    fun resolutionCounts(lines: List<IrisSourceLine>): List<Pair<DebridStreamResolution, Int>> =
        lines.groupingBy { it.resolution }.eachCount().entries
            .sortedByDescending { it.key.value }.map { it.key to it.value }
}

/**
 * CINEMA : une ligne par version. La ligne montree est la PREMIERE de sa version dans l'ordre
 * d'Arc (cache, langue, resolution, qualite), qui n'est pas refait ici.
 */
@Immutable
data class IrisCinemaRow(val version: IrisAudioVersion?, val line: IrisSourceLine, val count: Int, val key: String)

fun irisCinemaRows(lines: List<IrisSourceLine>): List<IrisCinemaRow> {
    val best = LinkedHashMap<IrisAudioVersion?, IrisSourceLine>()
    val counts = HashMap<IrisAudioVersion?, Int>()
    lines.forEach { line ->
        val current = best[line.version]
        // La ligne d'une version est la premiere qui ne designe pas un autre titre.
        if (current == null || current.suspect && !line.suspect) best[line.version] = line
        counts[line.version] = (counts[line.version] ?: 0) + 1
    }
    // Aucune source ne dit sa langue : regrouper ne montrerait qu'une ligne. On les montre toutes.
    if (best.keys.all { it == null }) return lines.map { IrisCinemaRow(null, it, 1, it.key) }
    return best.entries.sortedBy { IrisSourceLines.versionRank(it.key) }
        // La cle est la VERSION, pas le lien : la ligne reste en place (et garde le focus) quand
        // un addon plus lent apporte un meilleur fichier pour la meme version.
        .map { IrisCinemaRow(it.key, it.value, counts[it.key] ?: 1, "version:" + (it.key?.name ?: "?")) }
}
