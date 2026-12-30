package com.groovedeck.app

import com.groovedeck.app.stats.SpinLogLogic
import com.groovedeck.app.stats.TopRecordStat
import org.junit.Assert.assertEquals
import org.junit.Test

class SpinLogLogicTest {

    @Test
    fun formatListeningTime_formatsSecondsMinutesAndHoursCleanly() {
        assertEquals("0m", SpinLogLogic.formatListeningTime(0L))
        assertEquals("42s", SpinLogLogic.formatListeningTime(42_500L))
        assertEquals("18m", SpinLogLogic.formatListeningTime(18 * 60_000L))
        assertEquals("2h", SpinLogLogic.formatListeningTime(2 * 3_600_000L))
        assertEquals("3h 25m", SpinLogLogic.formatListeningTime(3 * 3_600_000L + 25 * 60_000L))
    }

    @Test
    fun rankTopRecords_sortsBySpinsThenListenDurationAndLimitsToThree() {
        val items = listOf(
            TopRecordStat("a", "Midnight Velvet", "Wax Collective", spinCount = 2, listenMs = 400_000L),
            TopRecordStat("b", "Random Access Memories", "Daft Punk", spinCount = 5, listenMs = 900_000L),
            TopRecordStat("c", "Kyoto Rain", "Kissa", spinCount = 3, listenMs = 300_000L),
            TopRecordStat("d", "Solaris Dub", "Studio 77", spinCount = 3, listenMs = 750_000L)
        )

        val ranked = SpinLogLogic.rankTopRecords(items, limit = 3)
        assertEquals(listOf("b", "d", "c"), ranked.map { it.albumId })
    }
}
