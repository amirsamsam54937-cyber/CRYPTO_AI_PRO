package com.cryptoaipro.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LiveCandleTimestampValidationTest {
    @Test
    fun acceptsPositiveIntegralMillisecondTimestampNotLaterThanNow() {
        assertEquals(1_735_689_600_000L, exactPositiveTimestampMs(1_735_689_600_000.0, 1_735_689_600_001L))
    }

    @Test
    fun rejectsFutureTimestampInsteadOfPersistingIt() {
        assertEquals(null, exactPositiveTimestampMs(1_735_689_600_001.0, 1_735_689_600_000L))
    }

    @Test
    fun rejectsFractionalTimestampInsteadOfTruncatingIt() {
        assertEquals(null, exactPositiveTimestampMs(1_735_689_600_000.5, 1_735_689_600_001L))
    }

    @Test
    fun rejectsNonPositiveAndNonFiniteTimestamps() {
        assertEquals(null, exactPositiveTimestampMs(0.0, 1_735_689_600_001L))
        assertEquals(null, exactPositiveTimestampMs(-1.0, 1_735_689_600_001L))
        assertEquals(null, exactPositiveTimestampMs(Double.NaN, 1_735_689_600_001L))
        assertEquals(null, exactPositiveTimestampMs(Double.POSITIVE_INFINITY, 1_735_689_600_001L))
    }

    @Test
    fun rejectsValuesOutsideSafeLongRange() {
        assertEquals(null, exactPositiveTimestampMs(Long.MAX_VALUE.toDouble(), Long.MAX_VALUE))
    }

    @Test
    fun rejectsTimestampWhenCurrentTimeIsInvalid() {
        assertEquals(null, exactPositiveTimestampMs(1_735_689_600_000.0, 0L))
        assertEquals(null, exactPositiveTimestampMs(1_735_689_600_000.0, -1L))
    }
}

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
    fun excludesNonPositiveCloseTimestamps() {
        val closeTimes = listOf(-1L, 0L, 999L, 1_999L)

        assertEquals(listOf(2, 3), completedBinanceKlineIndices(closeTimes, 2_000L))
    }

    @Test
    fun returnsNoRowsWhenCurrentTimeIsNotPositive() {
        val closeTimes = listOf(999L, 1_999L)

        assertEquals(emptyList<Int>(), completedBinanceKlineIndices(closeTimes, 0L))
        assertEquals(emptyList<Int>(), completedBinanceKlineIndices(closeTimes, -1L))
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

class XtCandleValidationTest {
    private val intervalMs = 900_000L

    private fun candle(openTimeMs: Long) =
        doubleArrayOf(100.0, 105.0, 95.0, 101.0, 10.0, openTimeMs.toDouble())

    @Test
    fun acceptsAlignedAscendingCandlesAndOneMissingInterval() {
        val times = listOf(900_000L, 1_800_000L, 3_600_000L, 4_500_000L)
        val result = validateXtCandleSeries(times.map(::candle), intervalMs, 5_400_000L)
        assertEquals(times, result.map { it[5].toLong() })
    }

    @Test
    fun normalizesStrictlyDescendingXtResponses() {
        val times = listOf(4_500_000L, 3_600_000L, 1_800_000L, 900_000L)
        val result = validateXtCandleSeries(times.map(::candle), intervalMs, 5_400_000L)
        assertEquals(listOf(900_000L, 1_800_000L, 3_600_000L, 4_500_000L), result.map { it[5].toLong() })
    }

    @Test
    fun rejectsDuplicateTimestampsInsteadOfSilentlyDroppingRows() {
        val times = listOf(900_000L, 1_800_000L, 1_800_000L, 2_700_000L)
        assertThrows(IllegalArgumentException::class.java) {
            validateXtCandleSeries(times.map(::candle), intervalMs, 3_600_000L)
        }
    }

    @Test
    fun rejectsMixedTimestampOrderingInsteadOfSortingIt() {
        val times = listOf(1_800_000L, 900_000L, 2_700_000L)
        assertThrows(IllegalArgumentException::class.java) {
            validateXtCandleSeries(times.map(::candle), intervalMs, 3_600_000L)
        }
    }

    @Test
    fun rejectsMisalignedAndFractionalTimestamps() {
        val misaligned = listOf(900_000L, 1_800_001L, 2_700_000L)
        assertThrows(IllegalArgumentException::class.java) {
            validateXtCandleSeries(misaligned.map(::candle), intervalMs, 3_600_000L)
        }
        val fractional = listOf(candle(900_000L), candle(1_800_000L), candle(2_700_000L).also { it[5] += 0.5 })
        assertThrows(IllegalArgumentException::class.java) {
            validateXtCandleSeries(fractional, intervalMs, 3_600_000L)
        }
    }

    @Test
    fun rejectsGapsLargerThanOneMissingCandle() {
        val times = listOf(900_000L, 1_800_000L, 4_500_000L)
        assertThrows(IllegalArgumentException::class.java) {
            validateXtCandleSeries(times.map(::candle), intervalMs, 5_400_000L)
        }
    }

    @Test
    fun excludesAnUnclosedCandleAtTheCurrentIntervalBoundary() {
        val times = listOf(900_000L, 1_800_000L, 2_700_000L, 3_600_000L)
        val result = validateXtCandleSeries(times.map(::candle), intervalMs, 4_499_999L)
        assertEquals(listOf(900_000L, 1_800_000L, 2_700_000L), result.map { it[5].toLong() })
    }

    @Test
    fun rejectsCloseAboveReportedHigh() {
        val malformed = listOf(candle(900_000L), candle(1_800_000L).also { it[3] = 106.0 })
        assertThrows(IllegalArgumentException::class.java) {
            validateXtCandleSeries(malformed, intervalMs, 2_700_000L)
        }
    }

    @Test
    fun rejectsNonPositiveLowAndClosePrices() {
        val malformed = listOf(candle(900_000L), candle(1_800_000L).also {
            it[2] = -5.0
            it[3] = -2.0
        })
        assertThrows(IllegalArgumentException::class.java) {
            validateXtCandleSeries(malformed, intervalMs, 2_700_000L)
        }
    }

    @Test
    fun rejectsInvalidOhlcAndIntervals() {
        val malformed = listOf(candle(900_000L), candle(1_800_000L).also { it[1] = 90.0 })
        assertThrows(IllegalArgumentException::class.java) {
            validateXtCandleSeries(malformed, intervalMs, 2_700_000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            validateXtCandleSeries(listOf(candle(900_000L), candle(1_800_000L)), 0L, 2_700_000L)
        }
    }
}
