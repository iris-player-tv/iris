package com.nuvio.tv.core.iris

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IrisVersionReaderTest {
    private fun read(text: String, tracks: Boolean = false) = IrisVersionReader.read(text, tracks)

    @Test
    fun `a France dub needs a proof, a bare FRENCH is only VF`() {
        assertEquals(IrisAudioVersion.VFF, read("AU.BOUT.DE.LA.NUIT.2008.MULTI.VFF.1080p.BluRay.x264-Tonyk"))
        assertEquals(IrisAudioVersion.VFF, read("Film.2010.TRUEFRENCH.1080p.BluRay.x264"))
        assertEquals(IrisAudioVersion.VF, read("Film.2024.MULTi.FRENCH.2160p.WEB-DL"))
        assertEquals(IrisAudioVersion.VF, read("Film 2024 1080p\n🌎 French | English"))
    }

    @Test
    fun `quebec dubs are told apart`() {
        assertEquals(IrisAudioVersion.VFQ, read("Dune.Part.Two.2024.2160p.DV.Atmos.VFQ"))
        assertEquals(IrisAudioVersion.VFQ, read("Film.2023.MULTi.CA.1080p.WEB.H264"))
        assertEquals(IrisAudioVersion.VFF_VFQ, read("Film.2023.MULTi.VF2.1080p.BluRay"))
        assertEquals(IrisAudioVersion.VFF_VFQ, read("Film.2023.VFF.VFQ.1080p"))
        assertEquals(IrisAudioVersion.VFI, read("Film.1999.MULTi.VFI.1080p"))
    }

    @Test
    fun `flags prove a track only when the addon reads the file`() {
        val fr = "🇫🇷"
        val ca = "🇨🇦"
        assertEquals(IrisAudioVersion.VFF, read("Harry Potter (2001).mkv\n$fr 🇬🇧", tracks = true))
        assertEquals(IrisAudioVersion.VFF_VFQ, read("Harry Potter (2001).mkv\n$fr $ca", tracks = true))
        assertEquals(IrisAudioVersion.VF, read("Film.2024.2160p\n$fr", tracks = false))
        assertEquals(IrisAudioVersion.VFQ, read("Film.2024.2160p\n$ca", tracks = true))
    }

    @Test
    fun `a name that says VFQ beats a French flag that is only a language code`() {
        val fr = "🇫🇷"
        val ca = "🇨🇦"
        // Le nom annonce VFQ, les pistes lues sont 🇫🇷 🇨🇦 🇬🇧.
        assertEquals(
            IrisAudioVersion.VFQ,
            read("Film.Exemple.2026.MULTI.VFQ.2160p.UHD.BluRay.Remux-GRP.mkv\n$fr $ca 🇬🇧 ✓", tracks = true)
        )
        // Un VF2 garde ses deux doublages, et un nom sans tag suit toujours les pistes.
        assertEquals(
            IrisAudioVersion.VFF_VFQ,
            read("Film.Exemple.2026.AD.MULTi.VF2.2160p.REMUX-TTK.mkv\n$fr $ca 🇬🇧 ✓", tracks = true)
        )
        assertEquals(
            IrisAudioVersion.VFF,
            read("Film.Exemple.2026.MULTi.VFF.2160p.REMUX-TSC.mkv\n$fr 🇬🇧 ✓", tracks = true)
        )
    }

    @Test
    fun `subtitles are not audio`() {
        assertEquals(IrisAudioVersion.VOSTFR, read("Show.S01E03.1080p\n🌎 Japanese 📝 French"))
        assertEquals(IrisAudioVersion.VOSTFR, read("[Erai-raws] Show - 03 [1080p] VOSTFR"))
        assertEquals(IrisAudioVersion.VF, read("Show.S01E03\n🌎 French 📝 English"))
    }

    @Test
    fun `small capitals, AI dubs and silence`() {
        assertEquals(IrisAudioVersion.VFQ, read("Film 2160p ᴠғǫ"))
        assertEquals(IrisAudioVersion.MULTI, read("Film.2022.MULTi.1080p.BluRay.x265"))
        assertNull(read("Film.2022.MULTI.AI.1080p"))
        assertNull(read("Film.2022.1080p.BluRay.x264-GROUP"))
        assertNull(read(""))
    }
}
