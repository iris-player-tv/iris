package com.nuvio.tv.ui.iris.player

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

/*
 * Les deux seuls points ou le lecteur d'Arc consulte Iris. Ils ne changent rien quand Iris ne
 * les renseigne pas : la barre garde son dessin, la touche Retour sa chaine habituelle.
 */

/**
 * Le dessin de la barre de progression d'Arc sous Iris : epaisseur, or, curseur. Le comportement
 * (avance, glisse, chapitres, tampon) reste celui d'Arc ; seule la peinture change.
 */
internal class IrisProgressStyle(
    val playedBrush: Brush,
    val track: Dp,
    val trackFocused: Dp,
    val marker: Dp,
    val markerFocused: Dp,
    val markerColor: Color
)

internal val LocalIrisProgressStyle = staticCompositionLocalOf<IrisProgressStyle?> { null }

/**
 * La touche Retour est captee a la racine du lecteur, avant tout enfant. Quand un menu Iris ou la
 * rangee des chapitres est ouvert, il pose ici de quoi se fermer ; Arc l'appelle en premier.
 */
internal object IrisPlayerBack {
    var handler: (() -> Boolean)? = null
}
