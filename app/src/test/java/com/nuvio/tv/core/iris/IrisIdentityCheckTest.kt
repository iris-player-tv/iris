package com.nuvio.tv.core.iris

import com.nuvio.tv.core.usenet.UsenetSearchRequest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IrisIdentityCheckTest {
    private val lionKing = UsenetSearchRequest(
        title = "The Lion King",
        otherTitles = listOf("Le Roi Lion", "Der König der Löwen", "El rey león"),
        year = 1994
    )

    @Test
    fun `the movie under its French name is the movie`() {
        assertFalse(IrisIdentityCheck.isAnotherMovie(lionKing, "Le.Roi.Lion.1994.MULTi.VFF.2160p.UHD.BluRay.x265-GROUP"))
        assertFalse(IrisIdentityCheck.isAnotherMovie(lionKing, "The.Lion.King.1994.1080p.BluRay.x264-GROUP"))
    }

    @Test
    fun `another movie is called out`() {
        assertTrue(IrisIdentityCheck.isAnotherMovie(lionKing, "Mufasa.The.Lion.King.2024.MULTi.1080p.WEB.H264-GROUP"))
        assertTrue(IrisIdentityCheck.isAnotherMovie(lionKing, "Tulip.Fever.2017.FRENCH.1080p.BluRay.x264-GROUP"))
    }

    @Test
    fun `unknown is never suspect`() {
        assertFalse(IrisIdentityCheck.isAnotherMovie(null, "Mufasa.The.Lion.King.2024.1080p"))
        assertFalse(IrisIdentityCheck.isAnotherMovie(lionKing, null))
        assertFalse(IrisIdentityCheck.isAnotherMovie(lionKing, ""))
    }

    private val mentalistS2E5 = IrisIdentityTarget(season = 2, episode = 5)

    @Test
    fun `an episode file is judged by its season and number`() {
        assertFalse(mentalistS2E5.isSuspect("The.Mentalist.S02E05.MULTi.1080p.WEB.x264-GROUP"))
        assertFalse(mentalistS2E5.isSuspect("The Mentalist 2x05 VFF 720p"))
        assertTrue(mentalistS2E5.isSuspect("The.Mentalist.S02E06.MULTi.1080p.WEB.x264-GROUP"))
        assertTrue(mentalistS2E5.isSuspect("The.Mentalist.S03E05.MULTi.1080p.WEB.x264-GROUP"))
    }

    @Test
    fun `a season pack passes only for its own season`() {
        assertFalse(mentalistS2E5.isSuspect("The.Mentalist.S02.MULTi.1080p.WEB.x264-GROUP"))
        assertFalse(mentalistS2E5.isSuspect("The.Mentalist.S01-S07.MULTi.1080p.WEB.x264-GROUP"))
        assertTrue(mentalistS2E5.isSuspect("The.Mentalist.S04.MULTi.1080p.WEB.x264-GROUP"))
    }

    @Test
    fun `a name without numbering is never suspect`() {
        assertFalse(mentalistS2E5.isSuspect("The.Mentalist.Integrale.MULTi.1080p"))
        assertFalse(mentalistS2E5.isSuspect(null))
        assertFalse(mentalistS2E5.isSuspect(""))
    }

    @Test
    fun `a movie target judges by the movie names`() {
        val target = IrisIdentityTarget(movie = lionKing)
        assertFalse(target.isSuspect("Le.Roi.Lion.1994.MULTi.VFF.2160p.UHD.BluRay.x265-GROUP"))
        assertFalse(IrisIdentityTarget().isSuspect("Mufasa.The.Lion.King.2024.1080p.WEB.x264-GROUP"))
    }
}
