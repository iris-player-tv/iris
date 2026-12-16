package com.nuvio.tv.core.iris

import android.content.Context
import com.nuvio.tv.domain.model.Stream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** L'ordre dans lequel on veut entendre un titre. OFF = Iris ne s'en mele pas, Arc decide seul. */
enum class IrisLanguageProfile(val order: List<IrisAudioVersion>) {
    /** La VF de France d'abord ; a defaut un autre francais ; la VFQ avant la VOSTFR. */
    FRANCE_FIRST(
        listOf(
            IrisAudioVersion.VFF, IrisAudioVersion.VFF_VFQ, IrisAudioVersion.VFI, IrisAudioVersion.VF,
            IrisAudioVersion.MULTI, IrisAudioVersion.VFQ, IrisAudioVersion.VOSTFR
        )
    ),
    /** La version originale sous-titree d'abord, puis le francais dans le meme ordre. */
    VOSTFR_FIRST(
        listOf(
            IrisAudioVersion.VOSTFR, IrisAudioVersion.VFF, IrisAudioVersion.VFF_VFQ, IrisAudioVersion.VFI,
            IrisAudioVersion.VF, IrisAudioVersion.MULTI, IrisAudioVersion.VFQ
        )
    ),
    OFF(emptyList())
}

/** Le genre du titre en cours : chaque genre a ses propres preferences (maquette 10). */
enum class IrisTitleKind {
    MOVIE, SERIES, ANIME;

    companion object {
        private val ANIME_IDS = listOf("kitsu:", "mal:", "anilist:", "anidb:")

        /** Un animé se reconnait a son identifiant ou au genre « Anime » ; « Animation » seul ne suffit pas (Pixar). */
        fun of(type: String?, id: String?, genres: String?): IrisTitleKind = when {
            id != null && ANIME_IDS.any { id.startsWith(it) } -> ANIME
            genres != null && Regex("\\banim(e|é)\\b", RegexOption.IGNORE_CASE).containsMatchIn(genres) -> ANIME
            type == "series" || type == "tv" -> SERIES
            else -> MOVIE
        }
    }
}

enum class IrisHdrWish { ANY, ANY_HDR, DOLBY_VISION, HDR10, SDR }
enum class IrisAudioWish { ANY, SURROUND, ATMOS_TRUEHD, DOLBY_DIGITAL, DTS }

/**
 * « Mes preferences » (maquette 10), pour UN genre de titre. Valeurs par defaut = Iris ne
 * change rien a ce que fait la preference generale.
 *  - [order] : les versions dans l'ordre voulu (VFF, VFQ, VFI, VOSTFR, MULTI) ; null = la
 *    preference generale. Les versions intermediaires (VFF + VFQ, VF non precisee) se rangent
 *    d'elles-memes, voir [IrisLanguagePreferences.order].
 *  - [minHeight] : 0, 720, 1080 ou 2160 ; les lignes en dessous sont ecartees s'il en reste.
 *  - [hdr], [audio] : preferes, jamais imposes (voir [IrisLanguagePreferences.narrow]).
 *  - [maxGb] : 0 = illimitee.
 */
data class IrisTitlePrefs(
    val order: List<IrisAudioVersion>? = null,
    val minHeight: Int = 0,
    val hdr: IrisHdrWish = IrisHdrWish.ANY,
    val audio: IrisAudioWish = IrisAudioWish.ANY,
    val maxGb: Int = 0
) {
    val isDefault: Boolean get() = this == IrisTitlePrefs()

    /** Seule la langue est reglee : la partie « qualite » n'a rien a faire. */
    val languageOnly: Boolean get() = copy(order = null).isDefault

    fun encode(): String =
        listOf(order?.joinToString(",") { it.name } ?: "", minHeight, hdr.name, audio.name, maxGb).joinToString("|")

    companion object {
        fun decode(raw: String?): IrisTitlePrefs {
            val parts = raw?.split('|') ?: return IrisTitlePrefs()
            return IrisTitlePrefs(
                order = parts.getOrNull(0)?.split(',')
                    ?.mapNotNull { name -> IrisAudioVersion.entries.firstOrNull { it.name == name } }
                    ?.distinct()?.takeIf { it.isNotEmpty() },
                minHeight = parts.getOrNull(1)?.toIntOrNull() ?: 0,
                hdr = IrisHdrWish.entries.firstOrNull { it.name == parts.getOrNull(2) } ?: IrisHdrWish.ANY,
                audio = IrisAudioWish.entries.firstOrNull { it.name == parts.getOrNull(3) } ?: IrisAudioWish.ANY,
                maxGb = parts.getOrNull(4)?.toIntOrNull() ?: 0
            )
        }
    }
}

/**
 * LA PREFERENCE DE LANGUE D'IRIS -- une fonction centrale, pas une option d'affichage.
 *
 * Elle agit a UN seul endroit : avant le choix du lien (AutoPlaySelection.select, le point de
 * passage unique d'Arc). Les candidats sont reduits a la version la mieux placee qui existe,
 * puis Arc choisit comme il l'a toujours fait (mode, regex, cache, qualite, binge group).
 * La fiche, la lecture automatique, l'episode suivant et la liste Cinema disent donc la meme
 * chose, et la preference tient d'un episode a l'autre.
 *
 * Tant que load() n'a pas ete appele (tests unitaires), le profil est OFF : rien ne change.
 */
object IrisLanguagePreferences {
    private const val FILE = "iris_language"
    private const val KEY_PROFILE = "profile"

    private const val KEY_KIND = "kind."

    private val state = MutableStateFlow(IrisLanguageProfile.OFF)
    val profile: StateFlow<IrisLanguageProfile> = state

    private val kinds = MutableStateFlow(IrisTitleKind.entries.associateWith { IrisTitlePrefs() })
    /** Les preferences des trois genres, lues par le panneau « Mes preferences ». */
    val titlePrefs: StateFlow<Map<IrisTitleKind, IrisTitlePrefs>> = kinds

    /**
     * Le genre du titre dont on cherche les sources. Pose par l'ecran des sources a son ouverture :
     * la lecture automatique, l'episode suivant et la liste suivent ce genre-la.
     */
    @Volatile var kind: IrisTitleKind = IrisTitleKind.MOVIE

    fun load(context: Context) {
        val stored = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val saved = stored.getString(KEY_PROFILE, null)
        state.value = IrisLanguageProfile.entries.firstOrNull { it.name == saved } ?: IrisLanguageProfile.FRANCE_FIRST
        kinds.value = IrisTitleKind.entries.associateWith { IrisTitlePrefs.decode(stored.getString(KEY_KIND + it.name, null)) }
    }

    fun setTitlePrefs(context: Context, kind: IrisTitleKind, prefs: IrisTitlePrefs) {
        kinds.value = kinds.value + (kind to prefs)
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY_KIND + kind.name, prefs.encode()).apply()
    }

    fun prefsFor(kind: IrisTitleKind = this.kind): IrisTitlePrefs = kinds.value[kind] ?: IrisTitlePrefs()

    /**
     * L'ordre des versions pour un genre : sa langue preferee d'abord, puis l'ordre general.
     * Vide = Iris ne s'en mele pas (preference generale coupee et rien de choisi pour ce genre).
     */
    fun order(kind: IrisTitleKind = this.kind): List<IrisAudioVersion> {
        val chosen = prefsFor(kind).order ?: return state.value.order
        return expand(chosen)
    }

    /** Les cinq versions qu'on range a la main, dans l'ordre de la preference generale. */
    val MAIN: List<IrisAudioVersion> = listOf(
        IrisAudioVersion.VFF, IrisAudioVersion.VFQ, IrisAudioVersion.VFI, IrisAudioVersion.VOSTFR, IrisAudioVersion.MULTI
    )

    /** L'ordre a montrer pour un genre : le sien, sinon celui de la preference generale. */
    fun mainOrder(prefs: IrisTitlePrefs): List<IrisAudioVersion> {
        val source = prefs.order ?: state.value.order.ifEmpty { IrisLanguageProfile.FRANCE_FIRST.order }
        val ranked = source.filter { it in MAIN }.distinct()
        return ranked + MAIN.filter { it !in ranked }
    }

    /**
     * L'ordre range a la main, complete : le fichier VFF + VFQ vient juste apres celle des deux
     * qui passe en premier, la VF non precisee juste apres la VFI.
     */
    fun expand(chosen: List<IrisAudioVersion>): List<IrisAudioVersion> {
        val main = chosen.filter { it in MAIN }.distinct().let { it + MAIN.filter { v -> v !in it } }
        val firstDub = main.firstOrNull { it == IrisAudioVersion.VFF || it == IrisAudioVersion.VFQ }
        return buildList {
            main.forEach { version ->
                add(version)
                if (version == firstDub) add(IrisAudioVersion.VFF_VFQ)
                if (version == IrisAudioVersion.VFI) add(IrisAudioVersion.VF)
            }
        }
    }

    /** Iris a-t-il quelque chose a dire sur le choix du lien, pour le genre en cours ? */
    fun active(): Boolean = order().isNotEmpty() || !prefsFor().isDefault

    fun set(context: Context, profile: IrisLanguageProfile) {
        state.value = profile
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY_PROFILE, profile.name).apply()
    }

    /** Le rang d'une version : 0 = la preferee. Une version inconnue ou hors profil vient apres. */
    fun rank(version: IrisAudioVersion?, profile: IrisLanguageProfile? = null): Int {
        val order = (profile?.order ?: order()).ifEmpty { IrisAudioVersion.entries }
        val index = if (version == null) -1 else order.indexOf(version)
        return if (index >= 0) index else order.size
    }

    /** La meilleure version presente parmi [versions], ou null si aucune n'est identifiee. */
    fun best(versions: Collection<IrisAudioVersion?>, profile: IrisLanguageProfile? = null): IrisAudioVersion? {
        val order = profile?.order ?: order()
        if (order.isEmpty()) return null
        return versions.filterNotNull().filter { it in order }.minByOrNull { order.indexOf(it) }
    }

    /**
     * Les liens de la version preferee, dans leur ordre d'origine. Quand aucune source ne dit
     * sa langue, ou quand le profil est OFF, la liste revient telle quelle : on ne devine pas.
     */
    fun narrow(streams: List<Stream>): List<Stream> {
        if (streams.size < 2) return streams
        var kept = streams
        if (order().isNotEmpty()) {
            val versions = kept.map { IrisVersionReader.of(it) }
            best(versions)?.let { wanted -> kept = kept.filterIndexed { index, _ -> versions[index] == wanted } }
        }
        val prefs = prefsFor()
        if (prefs.languageOnly || kept.size < 2) return kept
        return IrisTitleFilter.apply(kept, prefs)
    }
}
