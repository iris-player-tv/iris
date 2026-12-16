package com.nuvio.tv.domain.model

enum class LandscapePosterScope {
    OFF,
    HOME_ONLY,
    EVERYWHERE;

    val onHome: Boolean get() = this != OFF
    val onAllScreens: Boolean get() = this == EVERYWHERE

    companion object {
        /**
         * Iris : l'accueil est dessine en cartes paysage. Sans rien d'enregistre, c'est donc
         * HOME_ONLY ; un interrupteur explicitement coupe reste coupe.
         */
        fun resolve(stored: String?, legacyEnabled: Boolean?): LandscapePosterScope {
            if (legacyEnabled == false) return OFF
            val choice = entries.firstOrNull { it.name == stored }
            if (legacyEnabled == null) return choice ?: HOME_ONLY
            return choice?.takeIf { it.onHome } ?: HOME_ONLY
        }
    }
}
