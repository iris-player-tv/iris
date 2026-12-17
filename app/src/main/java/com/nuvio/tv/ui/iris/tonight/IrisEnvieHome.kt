package com.nuvio.tv.ui.iris.tonight

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * LES ENVIES DE L'ACCUEIL, choisies dans Parametres -> General -> « Ce soir » (maquette du 15/12).
 *
 * Sept au plus (six jusqu'au 17/12 : la rangee avait la place d'une de plus), dans l'ordre de la rangee. Les autres restent dans « Toutes mes envies ».
 * Garde sur l'appareil, comme les autres reglages d'Iris : rien n'est envoye au compte.
 */
object IrisEnvieHome {
    const val MAX = 7

    val DEFAULT: List<IrisEnvie> = listOf(
        IrisEnvie.FOR_ME, IrisEnvie.CINEMA, IrisEnvie.SHORT,
        IrisEnvie.EPISODE, IrisEnvie.FEEL_GOOD, IrisEnvie.GEMS, IrisEnvie.SURPRISE
    )

    private const val FILE = "iris_tonight"
    private const val KEY = "home"

    private val _list = MutableStateFlow(DEFAULT)
    val list: StateFlow<List<IrisEnvie>> = _list.asStateFlow()

    @Volatile private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val raw = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null) ?: return
        val parsed = clean(raw.split(',').mapNotNull { IrisEnvie.of(it.trim()) })
        if (parsed.isNotEmpty()) _list.value = parsed
    }

    /** Ecrit tout de suite : la page n'a pas de bouton « Enregistrer ». Jamais vide. */
    fun save(context: Context, envies: List<IrisEnvie>) {
        val next = clean(envies).ifEmpty { return }
        loaded = true
        _list.value = next
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(KEY, next.joinToString(",") { it.code })
            .apply()
    }

    private fun clean(envies: List<IrisEnvie>): List<IrisEnvie> = envies.distinct().take(MAX)
}
