package com.nuvio.tv.core.iris

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IrisLanguagePreferencesTest {
    @Test
    fun `france first puts a Quebec dub before subtitles but after any other French`() {
        val p = IrisLanguageProfile.FRANCE_FIRST
        assertEquals(0, IrisLanguagePreferences.rank(IrisAudioVersion.VFF, p))
        assertTrue(IrisLanguagePreferences.rank(IrisAudioVersion.VF, p) < IrisLanguagePreferences.rank(IrisAudioVersion.VFQ, p))
        assertTrue(IrisLanguagePreferences.rank(IrisAudioVersion.VFQ, p) < IrisLanguagePreferences.rank(IrisAudioVersion.VOSTFR, p))
        assertTrue(IrisLanguagePreferences.rank(IrisAudioVersion.VOSTFR, p) < IrisLanguagePreferences.rank(null, p))
    }

    @Test
    fun `the best version is the best one that exists`() {
        val p = IrisLanguageProfile.FRANCE_FIRST
        assertEquals(IrisAudioVersion.VFQ, IrisLanguagePreferences.best(listOf(null, IrisAudioVersion.VOSTFR, IrisAudioVersion.VFQ), p))
        assertEquals(IrisAudioVersion.VOSTFR, IrisLanguagePreferences.best(listOf(IrisAudioVersion.VFF, IrisAudioVersion.VOSTFR), IrisLanguageProfile.VOSTFR_FIRST))
        assertNull(IrisLanguagePreferences.best(listOf(null, null), p))
        assertNull(IrisLanguagePreferences.best(listOf(IrisAudioVersion.VFF), IrisLanguageProfile.OFF))
    }
}
