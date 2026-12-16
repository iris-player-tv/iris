package com.nuvio.tv.ui.iris.home

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * CE QUE L'ACCUEIL D'IRIS AFFICHE. Rien d'autre.
 *
 * C'est la couture qui manquait. L'ecran ne connait ni HomeUiState, ni le moteur de rangees
 * d'Arc, ni les donnees de demonstration : il recoit ce modele et le dessine. Deux sources le
 * fabriquent -- IrisHomeDemo (la maquette, pour valider le dessin) et IrisHomeReal (les
 * vraies donnees du compte). MEME ecran, MEMES composants, MEME focus : il ne peut plus y
 * avoir une interface de demonstration fidele et une interface reelle qui derive.
 *
 * Regle : les donnees s'adaptent a l'interface, jamais l'inverse.
 */

/** Le dessin d'une carte. Les tailles sont celles du Design System, en pixels de reference. */
enum class IrisCardKind(val width: Int, val height: Int, val caption: Boolean) {
    /** « Reprendre ma séance » : titre, sous-ligne et barre de progression incrustes. */
    // 340 x 180 : mesure sur l'image de la maquette (326 x 174, soit 1,87). Le jeton disait 192.
    RESUME(340, 180, true),
    /**
     * Vignette enrichie de La Régie : le logo du film, les mentions VFF / classement, les
     * pastilles 4K et Dolby Vision, le genre, la note et l'annee sont DESSINES dans l'image
     * (800 x 450). A 320 de large ils etaient reduits de 2,5 fois, donc illisibles ; a 544,
     * juge « trop trop grand » sur la tele. 416 x 234 : trois cartes et l'amorce d'une quatrieme.
     * C'est la taille du cran « Equilibre » : elle suit le reglage Largeur d'Arc
     * (Disposition -> Carte d'affiche), voir [IrisCardModel.widthOverride].
     */
    LANDSCAPE(416, 234, false),
    /** Meme rangee, mais l'image de La Régie manque pour ce titre : le fond, titre incruste. */
    LANDSCAPE_WIDE_TITLED(416, 234, true),
    /** Vignette paysage sans titre dans l'image : on l'incruste. */
    LANDSCAPE_TITLED(320, 180, true),
    /** Petite carte de recommandation. */
    RECO(220, 124, false),
    POSTER(240, 360, false),
    SQUARE(240, 240, false),
    /** Tuile d'univers, de saga, de plateforme. */
    UNIVERSE(344, 194, false),
    /** « Ce soir, on regarde quoi ? » : une envie (maquette 15). Icone, nom, une ligne. */
    ENVIE(240, 190, true)
}

/** Ce que les boutons du hero proposent pour le titre affiche. */
enum class IrisHeroKind { MOVIE, SERIES, RESUME, FOLDER, NONE }

enum class IrisHeroAction { PLAY, SOURCES, DETAILS }

/** Le hero : tout ce qui est ecrit a gauche, et l'image derriere. */
@Immutable
data class IrisHeroModel(
    val title: String,
    val logo: String? = null,
    val backdrop: String? = null,
    /** Annee, genres, duree : assembles avec des points. */
    val meta: List<String> = emptyList(),
    /** Libelle + « en accent ». Uniquement ce qui est VERIFIE ; jamais devine. */
    val badges: List<Pair<String, Boolean>> = emptyList(),
    /** La ligne enrichie de Catalogue FR (VFF / VFQ, date de dispo...), quand elle existe. */
    val mention: String? = null,
    val synopsis: String = "",
    val kind: IrisHeroKind = IrisHeroKind.NONE,
    /** Pour l'heure de fin estimee. Null = on ne sait pas, donc on n'affiche rien. */
    val runtimeMinutes: Int? = null,
    /** Pour une seance en cours : ce qu'il reste a voir. L'heure de fin part de la. */
    val remainingMinutes: Int? = null,
    /** Au-dessus du logo, en accent : « CE SOIR · SOIRÉE CINÉMA ». */
    val kicker: String? = null,
    /** La raison d'une proposition (« Parce que tu as aimé Dune »), en pastille, avec l'heure de fin. */
    val reason: String? = null
)

@Immutable
data class IrisCardModel(
    val key: String,
    val title: String,
    val kind: IrisCardKind,
    val hero: IrisHeroModel,
    val image: String? = null,
    val imageExtras: Map<String, String> = emptyMap(),
    val subtitle: String? = null,
    /** Le logo du titre, dessine a la place du titre en texte quand la carte porte une legende. */
    val titleLogo: String? = null,
    val progress: Float? = null,
    val cornerLabel: String? = null,
    val emoji: String? = null,
    /** Biais vertical du cadrage, de -1 (haut) a 1 (bas). */
    val imageBias: Float = 0f,
    val fit: Boolean = false,
    /** Carte d'attente d'une rangee pas encore chargee. */
    val loading: Boolean = false,
    /** La donnee d'origine. L'ecran ne la lit pas : il la rend telle quelle aux actions. */
    val ref: Any? = null,
    /** Taille reglee par l'utilisateur ; sans elle, celle du dessin ([IrisCardKind]). */
    val widthOverride: Int? = null,
    val heightOverride: Int? = null,
    /** Une envie : son icone ; « Toutes mes envies » : les icones des autres. */
    val icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    val icons: List<androidx.compose.ui.graphics.vector.ImageVector> = emptyList(),
    /** Le gif d'une tuile de collection (Plateformes, Studios), joue quand la carte a le focus. */
    val focusGif: String? = null
) {
    val cardWidth: Int get() = widthOverride ?: kind.width
    val cardHeight: Int get() = heightOverride ?: kind.height
}

@Immutable
data class IrisRowModel(
    val key: String,
    val title: String,
    val cards: List<IrisCardModel>,
    val hasMore: Boolean = false,
    val seeAll: Boolean = false,
    val loading: Boolean = false,
    val ref: Any? = null
)

/** Une tuile de « Ton espace ». */
@Immutable
data class IrisSpaceEntry(
    val key: String,
    val icon: ImageVector,
    val name: String,
    val detail: String,
    /** Si la tuile renvoie a une rangee de l'accueil : l'ecran y pose le focus lui-meme. */
    val rowKey: String? = null,
    /** La couleur de l'icone (maquette : une teinte par tuile). Null = l'accent. */
    val tint: androidx.compose.ui.graphics.Color? = null
)

@Immutable
data class IrisHomeModel(
    val rows: List<IrisRowModel> = emptyList(),
    val spaceTitle: String = "",
    val space: List<IrisSpaceEntry> = emptyList(),
    /** Vrai tant que le compte n'a encore rien renvoye. */
    val loading: Boolean = false
)

/** Ce que l'ecran sait demander. Chaque source y branche ce qu'elle veut. */
@Immutable
class IrisHomeActions(
    val onCardClick: (IrisRowModel, IrisCardModel) -> Unit = { _, _ -> },
    val onCardLongClick: (IrisRowModel, IrisCardModel) -> Unit = { _, _ -> },
    /** Le focus vient de se poser sur une carte (immediat, a chaque deplacement). */
    val onCardFocused: (IrisRowModel, Int, IrisCardModel) -> Unit = { _, _, _ -> },
    /** Le focus est reste 400 ms : la carte devient le titre du hero. */
    val onHeroSettled: (IrisRowModel, IrisCardModel) -> Unit = { _, _ -> },
    val onHeroAction: (IrisRowModel, IrisCardModel, IrisHeroAction) -> Unit = { _, _, _ -> },
    /** Le focus approche de la fin d'une rangee qui a une suite. */
    val onRowNearEnd: (IrisRowModel) -> Unit = {},
    /** Une rangee pas encore chargee vient d'entrer a l'ecran. */
    val onRowVisible: (IrisRowModel) -> Unit = {},
    val onSeeAll: (IrisRowModel) -> Unit = {},
    val onSpaceClick: (IrisSpaceEntry) -> Unit = {},
    val onOpenAddons: () -> Unit = {}
)
