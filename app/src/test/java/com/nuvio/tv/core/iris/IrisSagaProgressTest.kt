package com.nuvio.tv.core.iris

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IrisSagaProgressTest {
    private val today = "2026-12-15"
    private val pirates = listOf(
        IrisSagaFilmRef(22, "2003-07-09", 143),
        IrisSagaFilmRef(58, "2006-07-06", 150),
        IrisSagaFilmRef(285, "2007-05-23", 168),
        IrisSagaFilmRef(1865, "2011-05-14", 136),
        IrisSagaFilmRef(166426, "2017-05-23", 129),
        IrisSagaFilmRef(999999, null, null)
    )
    private val imdb = mapOf(22 to "tt0325980", 58 to "tt0383574", 285 to "tt0449088", 1865 to "tt1298650", 166426 to "tt1790809")

    @Test
    fun `seen films count, the started one is next, the announced one is apart`() {
        val p = IrisSagaProgressCalc.compute(
            pirates, { imdb[it] },
            watched = setOf("tt0325980", "tmdb:58"),
            progress = mapOf("tt0449088" to IrisFilmProgress(0.6f, 67)),
            today = today
        )
        assertEquals(2, p.seen)
        assertEquals(5, p.released)
        assertEquals(1, p.announced)
        assertTrue(p.known)
        assertEquals(285, p.next)
        assertEquals(IrisFilmState.IN_PROGRESS, p.states[285])
        assertEquals(IrisFilmState.ANNOUNCED, p.states[999999])
        // 67 restantes + 136 + 129
        assertEquals(332, IrisSagaProgressCalc.remainingMinutes(pirates, p))
        assertEquals(726, IrisSagaProgressCalc.totalMinutes(pirates, today))
    }

    @Test
    fun `an unknown IMDb id is not a zero`() {
        val p = IrisSagaProgressCalc.compute(pirates, { if (it == 1865) null else imdb[it] }, emptySet(), emptyMap(), today)
        assertFalse(p.known)
        assertFalse(p.untouched)
        val zero = IrisSagaProgressCalc.compute(pirates, { imdb[it] }, emptySet(), emptyMap(), today)
        assertTrue(zero.untouched)
        assertEquals(22, zero.next)
    }

    @Test
    fun `a title TMDB has no IMDb id for is still known`() {
        val p = IrisSagaProgressCalc.compute(pirates, { if (it == 1865) "" else imdb[it] }, emptySet(), emptyMap(), today)
        assertTrue(p.known)
    }

    @Test
    fun `every released film seen is a finished saga with nothing next`() {
        val all = imdb.values.toSet()
        val p = IrisSagaProgressCalc.compute(pirates, { imdb[it] }, all, emptyMap(), today)
        assertTrue(p.finished)
        assertNull(p.next)
        assertEquals(0, IrisSagaProgressCalc.remainingMinutes(pirates, p))
    }

    @Test
    fun `a missing runtime gives no total rather than a wrong one`() {
        val films = listOf(IrisSagaFilmRef(1, "2001-01-01", 100), IrisSagaFilmRef(2, "2002-01-01", null))
        assertNull(IrisSagaProgressCalc.totalMinutes(films, today))
    }
}
