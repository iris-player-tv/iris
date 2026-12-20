package com.nuvio.tv.core.iris

import com.nuvio.tv.core.iris.voice.IrisVoiceCommand
import com.nuvio.tv.core.iris.voice.IrisVoiceParser
import com.nuvio.tv.domain.model.Video
import com.nuvio.tv.ui.iris.voice.IrisVoiceScene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IrisVoiceSceneTest {
    private fun ep(s: Int, e: Int) = Video(id = "x:$s:$e", title = "E$e", released = null, thumbnail = null, season = s, episode = e, overview = null)

    // Le bouton Bleu ne devine plus d'episode : seule la Recherche (bouton dedie) demande a l'IA.
    @Test fun voiceNeverAsksForAScene() {
        assertTrue(IrisVoiceParser.parse("l'épisode où Gon se transforme dans Hunter x Hunter") !is IrisVoiceCommand.Scene)
        assertTrue(IrisVoiceParser.parse("cherche l'épisode où Gon se transforme") !is IrisVoiceCommand.Scene)
    }

    @Test fun guessIsRead() {
        val g = IrisVoiceScene.parseGuess("""{"rowName":"S1E131/A131","includeSeen":false,"titles":[{"title":"Hunter x Hunter","year":2011,"type":"series","reason":"Gon"}]}""")!!
        assertEquals("Hunter x Hunter", g.series); assertEquals(2011, g.year); assertEquals(1, g.season); assertEquals(131, g.episode); assertEquals(131, g.absolute)
        assertNull(IrisVoiceScene.parseGuess("""{"rowName":"","includeSeen":false,"titles":[]}"""))
        assertEquals(7, IrisVoiceScene.parseNumber("""{"rowName":"7","includeSeen":false,"titles":[]}"""))
        assertNull(IrisVoiceScene.parseNumber("""{"rowName":"0","includeSeen":false,"titles":[]}"""))
    }

    @Test fun candidatesSurroundBothNumbers() {
        // Une serie rangee en 3 saisons de 50 : le numero absolu 131 tombe en S3E31.
        val videos = (1..3).flatMap { s -> (1..50).map { ep(s, it) } } + ep(0, 1)
        val c = IrisVoiceScene.candidates(videos, IrisVoiceScene.Guess("HxH", 2011, 1, 131, 131))
        assertTrue(c.any { it.season == 3 && it.episode == 31 })
        assertTrue(c.none { it.season == 0 })
    }

    // Hunter x Hunter 2011 chez Cinemeta/AIOMetadata : 58 + 92 episodes, l'episode 131 est S2E73.
    @Test fun aboutFifteenAroundTheGuess() {
        val videos = (1..58).map { ep(1, it) } + (1..92).map { ep(2, it) }
        val exact = IrisVoiceScene.candidates(videos, IrisVoiceScene.Guess("HxH", 2011, 2, 73, 131))
        assertTrue(exact.size <= 15)
        assertTrue(exact.any { it.season == 2 && it.episode == 73 })
        // Devine 6 episodes trop tot (125) : le bon reste dans la liste.
        val near = IrisVoiceScene.candidates(videos, IrisVoiceScene.Guess("HxH", 2011, null, null, 125))
        assertTrue(near.any { it.season == 2 && it.episode == 73 })
    }
}
