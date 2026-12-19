package com.nuvio.tv.ui.iris

/**
 * Les interrupteurs d'Iris, a regrouper ici au fil des retouches (notes de maintenance hors depot).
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

/**
 * Miniatures de navigation : Arc ne fabrique celles d'un film 4K PENDANT la lecture que dans un
 * processus 64 bits. Une box 4 Go livree avec un Android 32 bits (cas courant chez Amlogic) etait
 * donc toujours traitee en « petite box » : miniatures 4K seulement en pause, presque jamais vues.
 * A true, un processus 32 bits sur une box de la classe 4 Go passe le premier critere ; tous les
 * autres garde-fous d'Arc (memoire libre, tas Java, swap) restent. Essai du 17/12 : a false si la
 * lecture des REMUX en souffre. Echappatoire sans build : Miniatures de navigation = « Jusqu'a 1080p ».
 */
const val IRIS_THUMBS_STRONG_32BIT_4GB = true
