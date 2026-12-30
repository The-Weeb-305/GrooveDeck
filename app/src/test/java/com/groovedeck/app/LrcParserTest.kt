package com.groovedeck.app

import com.groovedeck.app.lyrics.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun parseSyncedLrc_parsesTimestampsAndSkipsMetadataTags() {
        val raw = """
            [ar:Daft Punk]
            [ti:Something About Us]
            [00:08.50] It might not be the right time
            [00:12.750] I might not be the right one
            [00:17.05] But there's something about us I want to say
        """.trimIndent()

        val parsed = LrcParser.parseSyncedLrc(raw, "something-about-us")
        assertNotNull(parsed)
        parsed!!
        assertTrue(parsed.isSynced)
        assertEquals(3, parsed.lines.size)
        assertEquals(8_500L, parsed.lines[0].timeMs)
        assertEquals("It might not be the right time", parsed.lines[0].text)
        assertEquals(12_750L, parsed.lines[1].timeMs)
        assertEquals(17_050L, parsed.lines[2].timeMs)
    }

    @Test
    fun parseSyncedLrc_expandsAndSortsMultiTimestampChorusLines() {
        val raw = """
            [00:05.00] Verse one
            [00:15.00][00:35.00] Chorus hook
            [00:25.00] Verse two
        """.trimIndent()

        val parsed = LrcParser.parseSyncedLrc(raw, "multi")!!
        assertEquals(4, parsed.lines.size)
        assertEquals(listOf(5_000L, 15_000L, 25_000L, 35_000L), parsed.lines.map { it.timeMs })
        assertEquals("Chorus hook", parsed.lines[1].text)
        assertEquals("Chorus hook", parsed.lines[3].text)
    }

    @Test
    fun activeLineIndex_tracksPlaybackPositionAccurately() {
        val parsed = LrcParser.parseSyncedLrc(
            """
            [00:10.00] Line A
            [00:20.00] Line B
            [00:30.00] Line C
            """.trimIndent()
        )!!

        assertEquals(-1, LrcParser.activeLineIndex(parsed.lines, 4_000L))
        assertEquals(0, LrcParser.activeLineIndex(parsed.lines, 10_500L))
        assertEquals(1, LrcParser.activeLineIndex(parsed.lines, 24_000L))
        assertEquals(2, LrcParser.activeLineIndex(parsed.lines, 45_000L))
    }

    @Test
    fun parsePlainLyrics_returnsUnsyncedLines() {
        val parsed = LrcParser.parsePlainLyrics("First line\n\nSecond line", "plain")
        assertNotNull(parsed)
        parsed!!
        assertFalse(parsed.isSynced)
        assertEquals(2, parsed.lines.size)
        assertEquals(-1L, parsed.lines[0].timeMs)
        assertEquals("Second line", parsed.lines[1].text)
    }
}
