package com.nuvio.tv.core.iris

import com.nuvio.tv.domain.model.Stream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IrisAutoPlayTest {
    private fun link(name: String) = Stream(
        name = name, title = null, description = null, url = null, ytId = null, infoHash = null, fileIdx = null,
        externalUrl = null, behaviorHints = null, addonName = "A", addonLogo = null
    )

    private val order = listOf("VFF", "VFQ", "VO")
    private val narrow = { links: List<Stream> ->
        order.firstOrNull { v -> links.any { it.name!!.startsWith(v) } }
            ?.let { v -> links.filter { it.name!!.startsWith(v) } } ?: links
    }
    private val select = { links: List<Stream> -> links.firstOrNull { it.name!!.endsWith("pret") } }

    @Test
    fun `a preferred version with no playable link gives way to the next one`() {
        val links = listOf(link("VO pret"), link("VFF attente"), link("VFQ attente"), link("VFQ pret"))
        assertEquals("VFQ pret", IrisAutoPlay.pick(links, narrow, select)?.name)
    }

    @Test
    fun `the preferred version still wins and nothing playable stays nothing`() {
        assertEquals("VFF pret", IrisAutoPlay.pick(listOf(link("VO pret"), link("VFF pret")), narrow, select)?.name)
        assertNull(IrisAutoPlay.pick(listOf(link("VFF attente"), link("inconnu")), narrow, select))
        assertNull(IrisAutoPlay.pick(emptyList(), narrow, select))
    }
}
