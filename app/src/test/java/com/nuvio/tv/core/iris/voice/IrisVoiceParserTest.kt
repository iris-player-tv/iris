package com.nuvio.tv.core.iris.voice

import com.nuvio.tv.core.iris.voice.IrisVoiceCommand.Episode
import com.nuvio.tv.core.iris.voice.IrisVoiceCommand.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IrisVoiceParserTest {
    private fun play(phrase: String) = IrisVoiceParser.parse(phrase) as IrisVoiceCommand.Play

    @Test
    fun `next episode phrases`() {
        listOf(
            "lance le prochain épisode de Jujutsu Kaisen",
            "Lance le dernier épisode de Jujutsu Kaisen que je dois regarder",
            "mets-moi la suite de Jujutsu Kaisen",
            "je veux regarder le prochain épisode de la série Jujutsu Kaisen s'il te plaît",
            "lance Jujutsu Kaisen le prochain épisode"
        ).forEach { phrase ->
            assertEquals(phrase, "Jujutsu Kaisen", play(phrase).title)
            assertEquals(phrase, Episode.Next, play(phrase).episode)
            assertEquals(phrase, Kind.SERIES, play(phrase).kind)
        }
        assertEquals(Episode.Latest, play("lance le dernier épisode sorti de One Piece").episode)
        assertEquals("One Piece", play("lance le dernier épisode sorti de One Piece").title)
    }

    @Test
    fun `exact episodes`() {
        assertEquals(Episode.Exact(2, 5), play("lance Jujutsu Kaisen saison 2 épisode 5").episode)
        assertEquals("Jujutsu Kaisen", play("lance Jujutsu Kaisen saison 2 épisode 5").title)
        assertEquals(Episode.Exact(2, 5), play("lance l'épisode cinq de la saison deux de Jujutsu Kaisen").episode)
        assertEquals("Jujutsu Kaisen", play("lance l'épisode cinq de la saison deux de Jujutsu Kaisen").title)
        assertEquals(Episode.Exact(null, 12), play("mets l'épisode 12 de Naruto").episode)
        assertEquals(Episode.Exact(null, 151), play("lance Naruto Shippuden épisode 151").episode)
        assertEquals("Naruto Shippuden", play("lance Naruto Shippuden épisode 151").title)
        assertEquals(Episode.Exact(5, 10), play("lance l'épisode 10 saison cinq de Naruto Shippuden").episode)
        assertEquals("Naruto Shippuden", play("lance Naruto Shippuden l'épisode 10 saison cinq").title)
        assertEquals("Naruto", play("mets l'épisode 12 de Naruto").title)
        assertEquals(Episode.Exact(null, 1), play("lance le premier épisode de Lost").episode)
    }

    @Test
    fun `films, titles alone and titles with numbers`() {
        assertEquals(IrisVoiceCommand.Play("Dune", kind = Kind.MOVIE), play("lance le film Dune"))
        assertEquals("Inception", play("Inception").title)
        assertEquals("Les Évadés", play("regarder Les Évadés").title)
        assertEquals("Ocean's Eleven", play("lance Ocean’s Eleven").title)
        assertEquals("2001 l'odyssée de l'espace", play("lance 2001 l'odyssée de l'espace").title)
        assertEquals("Le Dernier Samouraï", play("lance Le Dernier Samouraï").title)
        assertEquals(Episode.Unspecified, play("lance Le Dernier Samouraï").episode)
    }

    @Test
    fun `the other orders`() {
        assertEquals(IrisVoiceCommand.Resume("Dune"), IrisVoiceParser.parse("reprends Dune"))
        assertTrue(play("mets TF1").channelPossible)
        assertEquals(IrisVoiceCommand.Channel("M6"), IrisVoiceParser.parse("mets la chaîne M6"))
        assertEquals(IrisVoiceCommand.Channel("beIN Sports 1"), IrisVoiceParser.parse("zappe sur beIN Sports 1"))
        assertEquals(IrisVoiceCommand.Person("Zendaya"), IrisVoiceParser.parse("Cherche un film avec Zendaya"))
        assertEquals(IrisVoiceCommand.Search("comédie romantique"), IrisVoiceParser.parse("cherche comédie romantique"))
        assertEquals(IrisVoiceCommand.Open("Breaking Bad"), IrisVoiceParser.parse("ouvre la fiche de Breaking Bad"))
        assertNull(IrisVoiceParser.parse("  "))
        assertNull(IrisVoiceParser.parse("lance le prochain épisode"))
    }

    @Test
    fun `misheard titles still match, others do not`() {
        assertTrue(IrisVoiceMatch.score("Jujutsu Kais, Zen", "Jujutsu Kaisen") >= IrisVoiceMatch.SURE)
        assertTrue(IrisVoiceMatch.score("jujitsu kaïzen", "Jujutsu Kaisen") >= IrisVoiceMatch.POSSIBLE)
        assertEquals(1f, IrisVoiceMatch.score("les evades", "Les Évadés"), 0f)
        assertTrue(IrisVoiceMatch.score("Dune", "June") < IrisVoiceMatch.SURE)
        assertTrue(IrisVoiceMatch.score("Naruto", "One Piece") < IrisVoiceMatch.POSSIBLE)
        assertTrue(IrisVoiceMatch.extends("Dune", "Dune : Deuxième partie"))
        assertTrue(!IrisVoiceMatch.extends("Dune", "Dunes"))
    }
}
