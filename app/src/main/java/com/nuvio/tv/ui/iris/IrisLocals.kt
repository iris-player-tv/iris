package com.nuvio.tv.ui.iris

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Ouvrir un titre depuis Iris : la fiche, la lecture directe (play), ou le choix de version
 * (play + manual). C'est la route Detail d'Arc, avec les drapeaux qu'elle accepte deja :
 * aucune mecanique de lecture nouvelle.
 */
fun interface IrisHeroOpen {
    operator fun invoke(itemId: String, itemType: String, play: Boolean, manual: Boolean)
}

val LocalIrisHeroActions = staticCompositionLocalOf<IrisHeroOpen?> { null }

/** Aller a une destination de l'application (une route de Screen) depuis un ecran d'Iris. */
val LocalIrisNavigate = staticCompositionLocalOf<(String) -> Unit> { {} }

/** L'accueil d'Iris remplace le rendu Modern d'Arc. A false, Arc reprend la main tel quel. */
const val IRIS_HOME_ENABLED = true
