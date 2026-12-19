package com.nuvio.tv.ui.iris.live

import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PosterShape
import org.junit.Assert.assertEquals
import org.junit.Test

class IrisChannelsSpeedTest {
    private fun channel(name: String) = MetaPreview(
        id = name, type = ContentType.TV, rawType = "tv", name = name, poster = null, posterShape = PosterShape.LANDSCAPE,
        background = null, logo = null, description = null, releaseInfo = null, imdbRating = null, genres = emptyList()
    )

    @Test
    fun `keys keep their meaning without regular expressions`() {
        assertEquals("beinsports1", epgKey("beIN SPORTS 1"))
        assertEquals("canalpluscinema", epgKey("Canal+ Cinéma"))
        assertEquals("scienceetvie", epgKey("Science & Vie"))
        assertEquals("lequipe", epgKey("L'Équipe"))
        assertEquals("", epgKey("★"))
    }

    @Test
    fun `the best stream leads and equal ones keep the source order`() {
        val list = buildChannels(listOf("M6", "M6 SD", "M6 HD", "TF1", "M6 FHD", "TF1 FHD (BACKUP)").map(::channel), null)
        assertEquals(listOf("TF1", "M6"), list.map { it.name })
        assertEquals(listOf("M6 FHD", "M6 HD", "M6", "M6 SD"), list[1].variants.map { it.name })
        assertEquals(listOf("TF1", "TF1 FHD (BACKUP)"), list[0].variants.map { it.name })
    }
}
