package com.nuvio.tv.core.iris.voice

import com.nuvio.tv.core.iris.voice.IrisVoiceCommand.Episode
import com.nuvio.tv.domain.model.Video
import com.nuvio.tv.domain.model.WatchProgress
import org.junit.Assert.assertEquals
import org.junit.Test

class IrisVoiceEpisodeTest {
    private fun ep(s: Int, e: Int) = Video(id = "x:$s:$e", title = "S${s}E$e", released = null, thumbnail = null, season = s, episode = e, overview = null)
    private fun seen(s: Int, e: Int, percent: Float, at: Long) = (s to e) to WatchProgress(
        contentId = "x", contentType = "series", name = "X", poster = null, backdrop = null, logo = null, videoId = "x:$s:$e",
        season = s, episode = e, episodeTitle = null, position = 1L, duration = 100L, lastWatched = at, progressPercent = percent
    )

    private val all = listOf(ep(0, 1), ep(1, 1), ep(1, 2), ep(2, 1), ep(2, 2), ep(2, 3))
    private val aired = all.filter { it.season != 0 && it.id != "x:2:3" }

    private fun pick(
        wanted: Episode, progress: Map<Pair<Int, Int>, WatchProgress> = emptyMap(),
        watched: Set<Pair<Int, Int>> = emptySet(), furthest: Boolean = true
    ) = IrisVoiceEpisodePicker.pick(wanted, all, aired, progress, watched, furthest)

    private fun id(p: IrisVoiceEpisodePick) = (p as IrisVoiceEpisodePick.Found).video.id

    @Test
    fun `next episode follows the history`() {
        assertEquals("x:1:1", id(pick(Episode.Next)))
        assertEquals("x:2:1", id(pick(Episode.Next, mapOf(seen(1, 2, 100f, 5)))))
        assertEquals("x:2:1", id(pick(Episode.Next, watched = setOf(1 to 1, 1 to 2))))
        val started = pick(Episode.Next, mapOf(seen(1, 1, 100f, 1), seen(1, 2, 40f, 2))) as IrisVoiceEpisodePick.Found
        assertEquals("x:1:2", started.video.id)
        assertEquals(40f, started.progress?.progressPercent)
    }

    @Test
    fun `last watched rather than furthest when the setting says so`() {
        val rewatch = mapOf(seen(2, 1, 100f, 1), seen(1, 1, 100f, 9))
        assertEquals("x:2:2", id(pick(Episode.Next, rewatch)))
        assertEquals("x:1:2", id(pick(Episode.Next, rewatch, furthest = false)))
    }

    @Test
    fun `caught up, latest and exact`() {
        assertEquals(IrisVoiceEpisodePick.CaughtUp(ep(2, 3)), pick(Episode.Next, watched = setOf(2 to 2)))
        assertEquals("x:2:2", id(pick(Episode.Latest)))
        assertEquals("x:2:1", id(pick(Episode.Exact(2, 1))))
        assertEquals("x:2:1", id(pick(Episode.Exact(null, 1), watched = setOf(2 to 1))))
        assertEquals("x:1:1", id(pick(Episode.Exact(null, 1))))
        assertEquals(IrisVoiceEpisodePick.Missing, pick(Episode.Exact(4, 1)))
    }

    @Test
    fun `numbers that restart each season or run through the series`() {
        fun exact(videos: List<Video>, season: Int?, episode: Int) = IrisVoiceEpisodePicker.pick(
            Episode.Exact(season, episode), videos, videos, emptyMap(), emptySet(), true
        )
        // Naruto Shippuden : 32, 21, 18, 17, 24, 31 et 8 episodes.
        val sizes = listOf(32, 21, 18, 17, 24, 31, 8)
        val restarting = sizes.flatMapIndexed { i, n -> (1..n).map { ep(i + 1, it) } } + ep(0, 1)
        var count = 0
        val running = sizes.flatMapIndexed { i, n -> (1..n).map { ep(i + 1, ++count) } } + ep(0, 1)
        assertEquals("x:7:8", id(exact(restarting, null, 151)))
        assertEquals("x:7:151", id(exact(running, null, 151)))
        assertEquals("x:5:10", id(exact(restarting, 5, 10)))
        assertEquals("x:5:98", id(exact(running, 5, 10)))
        assertEquals(IrisVoiceEpisodePick.Missing, exact(restarting, 5, 30))
        assertEquals(IrisVoiceEpisodePick.Missing, exact(restarting, null, 900))
    }
}
