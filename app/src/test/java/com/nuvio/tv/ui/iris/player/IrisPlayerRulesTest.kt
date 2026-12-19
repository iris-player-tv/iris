package com.nuvio.tv.ui.iris.player

import com.nuvio.tv.domain.model.Subtitle
import com.nuvio.tv.ui.screens.player.irisAskedLength
import com.nuvio.tv.ui.screens.player.irisSkipKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IrisPlayerRulesTest {
    private val names = mapOf("fr" to "Français", "fra" to "Français", "fr-FR" to "Français (France)", "en" to "Anglais")
    private fun sub(lang: String, n: Int) = Subtitle(id = "$n", url = "u$n", lang = lang, addonName = "Addon", addonLogo = null)
    private fun tucked(inside: List<String?>, internet: List<Subtitle>) = irisSubtitlesTuckedAway(inside, internet) { names[it] ?: it }

    @Test
    fun `internet subtitles step aside only when the video has the language`() {
        val french = listOf(sub("fra", 1), sub("fra", 2))
        assertTrue(tucked(listOf("en", "fr"), french))
        assertTrue(tucked(listOf("fr-FR"), french))
        assertFalse(tucked(listOf("en", null), french))
        assertFalse(tucked(emptyList(), french))
        assertFalse(tucked(listOf("fr"), french.take(1)))
    }

    @Test
    fun `the asked length is read back from the key`() {
        assertEquals(1420, irisAskedLength(irisSkipKey("tt1:2:13", 1420)))
        assertEquals(-1, irisAskedLength(irisSkipKey("mal:5:1", -1)))
        assertNull(irisAskedLength("movie:tt1:tt1"))
        assertNull(irisAskedLength(null))
    }
}
