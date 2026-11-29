package com.cryptoaipro.monitor

import org.junit.Assert.assertEquals
import org.junit.Test

class BinanceKlineFilterTest {
    @Test
    fun excludesOnlyKlinesThatHaveNotClosedYet() {
        val nowMs = 2_000L
        val closeTimes = listOf(999L, 1_999L, 2_000L, 3_000L)

        assertEquals(listOf(0, 1), completedBinanceKlineIndices(closeTimes, nowMs))
    }

    @Test
    fun retainsAllRowsWhenTheExchangeReturnsOnlyClosedKlines() {
        val closeTimes = listOf(999L, 1_999L, 2_999L)

        assertEquals(listOf(0, 1, 2), completedBinanceKlineIndices(closeTimes, 3_000L))
    }

    @Test
    fun returnsNoRowsWhenEveryKlineIsStillOpen() {
        val closeTimes = listOf(2_000L, 3_000L)

        assertEquals(emptyList<Int>(), completedBinanceKlineIndices(closeTimes, 2_000L))
    }

    @Test
    fun acceptsAlignedCandlesAndOneMissingInterval() {
        val intervalMs = 900_000L
        val timestamps = listOf(900_000L, 1_800_000L, 3_600_000L, 4_500_000L)

        assertEquals(true, hasValidCandleTimestampSequence(timestamps, intervalMs))
    }

    @Test
    fun rejectsOpenTimesNotAlignedToTheRequestedInterval() {
        val intervalMs = 900_000L
        val timestamps = listOf(900_000L, 1_800_001L, 2_700_000L)

        assertEquals(false, hasValidCandleTimestampSequence(timestamps, intervalMs))
    }

    @Test
    fun rejectsDuplicateOrOutOfOrderOpenTimes() {
        val intervalMs = 900_000L

        assertEquals(false, hasValidCandleTimestampSequence(listOf(900_000L, 900_000L, 2_700_000L), intervalMs))
        assertEquals(false, hasValidCandleTimestampSequence(listOf(1_800_000L, 900_000L, 2_700_000L), intervalMs))
    }

    @Test
    fun rejectsGapsLargerThanOneMissingCandle() {
        val intervalMs = 900_000L
        val timestamps = listOf(900_000L, 1_800_000L, 4_500_000L)

        assertEquals(false, hasValidCandleTimestampSequence(timestamps, intervalMs))
    }

    @Test
    fun rejectsNonPositiveInterval() {
        assertEquals(false, hasValidCandleTimestampSequence(listOf(900_000L, 1_800_000L), 0L))
    }

}
