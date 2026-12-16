package com.nuvio.tv.ui.iris

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * La barre du haut sur la fiche (maquette 02). La barre vit au-dessus de toutes les pages ; la
 * fiche seule sait quand elle generait : pendant une bande-annonce en plein ecran, et une fois
 * qu'on est descendu sous le hero (les rangees passeraient dessous). Elle l'ecrit ici.
 */
object IrisDetailChrome {
    var navAllowed by mutableStateOf(true)

    /**
     * La page des sources d'Iris est a l'ecran (maquettes 09 et 10). Elle seule l'allume : la
     * recherche automatique, le code parental et les questions qui la precedent n'ont pas de barre.
     */
    var sourcesNav by mutableStateOf(false)
}
