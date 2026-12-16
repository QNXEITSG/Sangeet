package com.anmol.echofy.features.lyrics

import com.anmol.echofy.services.audio.Track
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsModuleTest {

    @Test
    fun `LrcParser parses synced and word-level LRC accurately`() {
        val raw = """
            [00:01.50] <00:01.50> Hello <00:02.00> world
            [00:05.00] Second line
        """.trimIndent()
        val parsed = LrcParser.parse(raw, source = "test")
        assertEquals(LyricsKind.SYNCED, parsed.kind)
        assertEquals(2, parsed.lines.size)
        assertEquals(1_500L, parsed.lines[0].startMs)
        assertEquals(2, parsed.lines[0].words.size)
        assertEquals("Hello world", parsed.lines[0].text)
        assertEquals(5_000L, parsed.lines[0].endMs)
    }

    @Test
    fun `LrcParser falls back to PLAIN on malformed text`() {
        val raw = "Just plain lyrics\nWithout timestamps"
        val parsed = LrcParser.parse(raw)
        assertEquals(LyricsKind.PLAIN, parsed.kind)
        assertEquals(2, parsed.lines.size)
    }

    @Test
    fun `LyricsStore handles track change, pause freeze, and seek jump`() = runBlocking {
        val store = LyricsStore()
        val track = Track(id = "t1", title = "Snow", artists = listOf("Vidya"))
        store.onTrackChanged(track, isOnline = true)

        assertTrue(store.state.value.lyrics.kind == LyricsKind.SYNCED)
        assertEquals(-1, store.state.value.activeLineIndex)

        // Playing tick advances active line
        store.onPositionTick(positionMs = 6_000L, isPlaying = true)
        assertEquals(1, store.state.value.activeLineIndex)

        // Paused tick freezes active line
        store.onPositionTick(positionMs = 19_000L, isPlaying = false)
        assertEquals(1, store.state.value.activeLineIndex)

        // Seek updates active line immediately
        store.onSeek(positionMs = 19_000L)
        assertEquals(3, store.state.value.activeLineIndex)

        // Track change resets active line
        store.onTrackChanged(null, isOnline = true)
        assertEquals(-1, store.state.value.activeLineIndex)
        assertEquals(LyricsKind.NONE, store.state.value.lyrics.kind)
    }
}
