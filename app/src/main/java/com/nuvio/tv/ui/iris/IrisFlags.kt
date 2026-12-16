package com.nuvio.tv.ui.iris

/**
 * Les interrupteurs d'Iris, a regrouper ici au fil des retouches (voir iris-fork/MAINTENANCE.md).
 * Role : le DIAGNOSTIC. Passer un interrupteur a false rend l'ecran d'Arc tel qu'Arc le livre,
 * pour trancher « c'est Iris ou c'est Arc ? ». Ce n'est pas une seconde interface entretenue.
 */
/** La page Recherche d'Iris (maquette 11) a la place de celle d'Arc. */
const val IRIS_SEARCH_ENABLED = true

/**
 * Scout (Arc) : tout ce qu'il ajoute HORS de son ecran -- onglet dans le menu, rangees en tete de
 * l'accueil (Choisi pour toi, Parce que tu as vu, Pepites, rangees de gout, mixes) et la question
 * « Comment c'etait ? » apres un film. Eteint par defaut dans Iris (decide le 15/12 : Scout s'ouvre
 * depuis Recherche, pas d'onglet ; la rangee d'accueil « Ce soir » reste a concevoir). Ce n'est
 * qu'une valeur par defaut : Parametres > Scout les rallume un par un, et ce choix est garde.
 * A true, Scout redevient tel qu'Arc le livre.
 */
const val IRIS_SCOUT_EXTRAS_DEFAULT = false
