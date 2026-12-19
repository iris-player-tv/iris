package com.nuvio.tv.ui.iris.player

import com.nuvio.tv.domain.model.Subtitle

/**
 * Les sous-titres d'internet quand la video en a deja dans la meme langue : ranges derriere une seule
 * ligne. Ceux de la video sont cales sur le fichier ; les autres ne servent que de secours, et chaque
 * addon redonne souvent les memes (demande du 19/12). Sinon ils restent dans la liste.
 */
internal fun irisSubtitlesTuckedAway(
    embeddedLanguages: List<String?>,
    fromInternet: List<Subtitle>,
    nameOf: (String) -> String = Subtitle::languageCodeToName
): Boolean {
    if (fromInternet.size < 2) return false
    val inside = embeddedLanguages.mapNotNullTo(HashSet()) { code -> code?.takeIf { it.isNotBlank() }?.let { base(nameOf(it)) } }
    return fromInternet.any { base(nameOf(it.lang)) in inside }
}

/** « Français (France) » et « Français » : la meme langue ici. */
private fun base(name: String): String = name.substringBefore('(').trim().lowercase()
