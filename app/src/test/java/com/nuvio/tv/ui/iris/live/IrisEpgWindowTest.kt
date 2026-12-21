package com.nuvio.tv.ui.iris.live

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** L'appli reste des jours en veille : la fenetre du guide en memoire doit etre refaite. */
class IrisEpgWindowTest {
    private val hour = 60 * 60 * 1000L
    private val cut = 1_000 * hour

    @Test fun aRecentWindowIsKept() = assertTrue(IrisEpg.windowIsGood(cut, cut + 11 * hour))

    @Test fun twoDaysInStandbyMeansANewWindow() = assertFalse(IrisEpg.windowIsGood(cut, cut + 48 * hour))

    @Test fun aClockSetBackMeansANewWindow() = assertFalse(IrisEpg.windowIsGood(cut, cut - hour))
}
