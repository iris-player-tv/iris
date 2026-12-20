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

    @Test fun sceneIsRecognised() {
        val c = IrisVoiceParser.parse("l'épisode où Gon se transforme dans Hunter x Hunter")
        assertTrue(c is IrisVoiceCommand.Scene)
        val d = IrisVoiceParser.parse("cherche l'épisode où Gon se transforme dans Hunter x Hunter")
        assertEquals("l'épisode où Gon se transforme dans Hunter x Hunter", (d as IrisVoiceCommand.Scene).description)
        assertTrue(IrisVoiceParser.parse("l'épisode gun se transforme dans Hunter x Hunter") is IrisVoiceCommand.Scene)
        assertTrue(IrisVoiceParser.parse("lance l'épisode 3 de Solo Leveling") !is IrisVoiceCommand.Scene)
        assertTrue(IrisVoiceParser.parse("le prochain épisode de Jujutsu Kaisen") !is IrisVoiceCommand.Scene)
        assertTrue(IrisVoiceParser.parse("l'épisode suivant de Naruto") !is IrisVoiceCommand.Scene)
        assertTrue(IrisVoiceParser.parse("Solo Leveling saison 2 épisode 13") !is IrisVoiceCommand.Scene)
        assertTrue(IrisVoiceParser.parse("le dernier épisode sorti de One Piece") !is IrisVoiceCommand.Scene)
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
}
