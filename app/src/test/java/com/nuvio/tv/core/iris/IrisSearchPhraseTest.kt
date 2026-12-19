package com.nuvio.tv.core.iris

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IrisSearchPhraseTest {
    @Test fun descriptions() {
        assertTrue(IrisSearchPhrase.isDescription("le film du mec dans la cabine téléphonique"))
        assertTrue(IrisSearchPhrase.isDescription("du mec bloqué dans une cabine téléphonique"))
        assertTrue(IrisSearchPhrase.isDescription("le film où un mec revit la même journée"))
        assertTrue(IrisSearchPhrase.isDescription("la série qui parle de chimie et de drogue"))
    }

    @Test fun titles() {
        assertFalse(IrisSearchPhrase.isDescription("Jujutsu Kaisen"))
        assertFalse(IrisSearchPhrase.isDescription("Le Seigneur des anneaux : la communauté de l'anneau"))
        assertFalse(IrisSearchPhrase.isDescription("Spider-Man: Brand New Day"))
        assertFalse(IrisSearchPhrase.isDescription("Le Dîner de cons"))
        assertFalse(IrisSearchPhrase.isDescription("film"))
    }
}
