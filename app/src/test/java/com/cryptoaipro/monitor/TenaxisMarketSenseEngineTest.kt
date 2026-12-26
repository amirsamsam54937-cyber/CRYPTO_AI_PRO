package com.cryptoaipro.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TenaxisMarketSenseEngineTest {
    private fun series(crash: Boolean): List<DoubleArray> = (0 until 120).map { i ->
        val trend = if (crash && i > 90) -(i - 90) * 0.42 else i * 0.025
        val base = 100.0 + trend + kotlin.math.sin(i * 0.55) * 0.22
        val open = base + if (crash && i > 90) 0.12 else -0.035
        val close = base + if (crash && i > 90) -0.20 else 0.035
        val range = if (crash && i > 90) 0.55 else 0.12
        doubleArrayOf(open, maxOf(open, close) + range, minOf(open, close) - range,
            close, if (crash && i > 90) 2600.0 else 900.0 + (i % 5) * 30.0, (i + 1) * 60_000.0)
    }

    @Test fun insufficientHistoryFailsClosed() {
        val result = TenaxisMarketSenseEngine.analyze(emptyList())
        assertFalse(result.available)
        assertTrue(result.caveats.isNotEmpty())
    }

    @Test fun reportContainsIndependentFearGreedAndLiquidityDiagnostics() {
        val result = TenaxisMarketSenseEngine.analyze(series(false))
        assertTrue(result.available)
        assertTrue(result.fearIndex in 0..100)
        assertTrue(result.greedIndex in 0..100)
        assertTrue(result.buyerPressure + result.sellerPressure == 100)
        assertTrue(result.volatilityState.isNotBlank())
        assertTrue(result.caveats.size >= 3)
    }

    @Test fun selloffRaisesFearRelativeToQuietRisingMarket() {
        val calm = TenaxisMarketSenseEngine.analyze(series(false))
        val panic = TenaxisMarketSenseEngine.analyze(series(true))
        assertTrue("panic fear=${panic.fearIndex}, calm fear=${calm.fearIndex}",
            panic.fearIndex > calm.fearIndex)
    }

    @Test fun malformedRowsDoNotPoisonAnalysis() {
        val mixed = series(false) + listOf(doubleArrayOf(Double.NaN, 0.0, 0.0, 0.0, 0.0, 99999999.0))
        assertTrue(TenaxisMarketSenseEngine.analyze(mixed).available)
        assertEquals(100, TenaxisMarketSenseEngine.analyze(series(false)).buyerPressure +
            TenaxisMarketSenseEngine.analyze(series(false)).sellerPressure)
    }
}
