package com.nuvio.tv.ui.iris.voice

import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * La commande vocale, cote touches et passages de relais. Le bouton micro est a l'Assistant Google :
 * on prend ceux que l'appli n'utilisait pas hors du lecteur. Dans le lecteur, ils gardent leur role.
 */
object IrisVoice {
    private val KEYS = setOf(KeyEvent.KEYCODE_BOOKMARK, KeyEvent.KEYCODE_GUIDE, KeyEvent.KEYCODE_PROG_BLUE)

    private val _requests = MutableStateFlow(0)
    /** Un de plus a chaque demande d'ecoute ; 0 = aucune depuis le lancement. */
    val requests: StateFlow<Int> = _requests.asStateFlow()
    private var held = false

    fun isKey(keyCode: Int): Boolean = keyCode in KEYS

    /** Une touche vue par l'activite, hors lecteur. Vrai = c'est l'ecoute, la touche s'arrete la. */
    fun takesKey(event: KeyEvent): Boolean {
        if (!isKey(event.keyCode)) return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            held = true
            listen()
            return true
        }
        // Le relachement d'un appui commence dans le lecteur n'est pas a nous.
        val ours = held
        if (event.action == KeyEvent.ACTION_UP) held = false
        return ours
    }

    fun listen() {
        _requests.value += 1
    }

    /** La recherche a ouvrir deja remplie, lue par la page Recherche. */
    val pendingSearch = MutableStateFlow<String?>(null)

    /**
     * Une phrase TAPEE dans la Recherche qui decrit un episode : le panneau de la commande vocale la traite
     * comme si on l'avait dite, et montre l'episode trouve avec la meme carte.
     */
    val typed = MutableStateFlow<String?>(null)

    /** La chaine a lancer (identifiant de carte), lue par le Live des qu'il a sa liste. */
    val pendingChannel = MutableStateFlow<String?>(null)
}
