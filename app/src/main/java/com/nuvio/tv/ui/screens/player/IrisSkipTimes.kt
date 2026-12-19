package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.data.repository.SkipIntroRepository
import com.nuvio.tv.ui.iris.IRIS_SKIP_TIMES_BY_LENGTH
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Les temps du generique pour CE fichier. AniSkip garde plusieurs versions d'un episode et melange
 * leurs temps quand on ne dit pas la duree (Solo Leveling S2E12 : generique « 0 a 89 s » tire d'une
 * version de 1384 s, sur un fichier de 1420 s). On donne donc la duree du fichier, et on redemande
 * quand elle arrive ou change de source.
 */
internal fun PlayerRuntimeController.irisEpisodeLengthSec(): Int {
    if (!IRIS_SKIP_TIMES_BY_LENGTH) return 0
    val timeline = _playbackTimeline.value
    if (timeline.isLive || timeline.duration <= 0L) return SkipIntroRepository.LENGTH_UNKNOWN
    return (timeline.duration / 1000.0).roundToInt()
}

/** Appele a chaque avancee de la lecture ; ne fait rien tant que la duree demandee est la bonne. */
internal fun PlayerRuntimeController.irisRefreshSkipTimes() {
    if (!IRIS_SKIP_TIMES_BY_LENGTH || !skipIntroEnabled) return
    val asked = irisAskedLength(skipIntroFetchedKey) ?: return
    val length = irisEpisodeLengthSec()
    if (length <= 0 || abs(length - asked) <= LENGTH_SLACK_SEC) return
    fetchSkipIntervals(contentId, currentSeason, currentEpisode)
}

/** La duree ecrite dans la cle de la derniere demande ; null pour un film, qui n'en a pas. */
internal fun irisAskedLength(key: String?): Int? =
    key?.substringAfter(LENGTH_MARK, "")?.toIntOrNull()

internal fun irisSkipKey(key: String, length: Int): String = "$key$LENGTH_MARK$length"

private const val LENGTH_MARK = ":len="
/** La duree bouge d'une seconde ou deux au demarrage : pas de quoi redemander. */
private const val LENGTH_SLACK_SEC = 2
