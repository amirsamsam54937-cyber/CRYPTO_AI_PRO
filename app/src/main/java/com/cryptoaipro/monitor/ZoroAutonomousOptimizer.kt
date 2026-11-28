package com.cryptoaipro.monitor

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Autonomous strategy tournament v1.
 *
 * Runs the deterministic historical replay on a bounded cadence, evaluates each strategy
 * independently on chronological holdout data, stores every tournament in the permanent
 * knowledge library, and may nominate a PAPER-only champion. It never changes neural weights
 * and has no order-execution API.
 */
internal object ZoroAutonomousOptimizer {
    private const val PREFS = "zoro_autonomous_optimizer"
    private const val LAST_RUN = "last_completed_at"
    private const val CHAMPION = "paper_champion"
    private const val COOLDOWN_MS = 6L * 60L * 60L * 1000L
    private const val MAX_SYMBOLS = 8

    data class Report(
        val completedAt: Long,
        val skipped: Boolean,
        val reason: String,
        val champion: String?,
        val eligibleStrategies: Int,
        val evaluatedStrategies: Int,
        val tradeCount: Int
    )

    suspend fun maybeRun(context: Context, signals: List<MarketSignal>): Report {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val previous = prefs.getLong(LAST_RUN, 0L)
        if (now - previous < COOLDOWN_MS) {
            return Report(now, true, "cooldown", prefs.getString(CHAMPION, null), 0, 0, 0)
        }

        val symbols = signals.asSequence()
            .map { it.symbol.trim().uppercase() }
            .filter { it.matches(Regex("[A-Z0-9_]{3,30}")) }
            .distinct().take(MAX_SYMBOLS).toList()
        if (symbols.isEmpty()) return Report(now, true, "no_valid_symbols", null, 0, 0, 0)

        // Mark a lease before expensive network work so concurrent scan cycles cannot launch
        // duplicate tournaments. A failed run can be retried after a short cooldown.
        val lease = now
        prefs.edit().putLong("run_lease_at", lease).apply()
        val snapshot = try {
            ZoroStrategyReplayEngine.run(app, symbols)
        } catch (error: Exception) {
            prefs.edit().putLong("run_lease_at", 0L).apply()
            throw error
        }

        val completed = System.currentTimeMillis()
        val strategyRows = JSONArray()
        snapshot.results.toSortedMap().forEach { (id, result) ->
            strategyRows.put(JSONObject().apply {
                put("strategy", id)
                put("trainTrades", result.trainTrades)
                put("testTrades", result.testTrades)
                put("eligibleForPaperForwardTest", result.eligibleForPaperForwardTest)
                put("train", metricsJson(result.train))
                put("test", metricsJson(result.test))
                put("reasons", JSONArray(result.reasons))
                put("rankScore", ZoroStrategyLab.rank(result))
            })
        }
        val eligible = snapshot.results.filterValues { it.eligibleForPaperForwardTest }
        val championEntry = eligible.maxByOrNull { ZoroStrategyLab.rank(it.value) }
        val champion = championEntry?.key
        val previousChampion = prefs.getString(CHAMPION, null)
        val digestSource = snapshot.symbols.sorted().joinToString("|") + "|" +
            snapshot.completedAt + "|" + strategyRows.toString()
        val id = "strategy-tournament-" + sha256(digestSource).take(32)
        val payload = JSONObject().apply {
            put("id", id)
            put("kind", "autonomous_strategy_tournament")
            put("completedAt", completed)
            put("symbols", JSONArray(snapshot.symbols))
            put("candleCount", snapshot.candleCount)
            put("tradeCount", snapshot.tradeCount)
            put("costModel", JSONObject().apply {
                put("feePerSidePct", XtExecutionCostModel.DEFAULT_PAPER_TAKER_FEE * 100.0)
                put("slippagePerSidePct", 0.05)
                put("fundingPctPer8h", XtExecutionCostModel.DEFAULT_FUNDING_RESERVE_PER_8H * 100.0)
                put("fundingCalculation", "holding_duration_hours / 8 * fundingPctPer8h")
                put("costAssumption", "conservative_historical_replay_estimate")
            })
            put("split", "chronological_70_30")
            put("selectionData", "training_70_percent")
            put("finalEvaluationData", "holdout_30_percent")
            put("paperChampion", champion ?: JSONObject.NULL)
            put("previousPaperChampion", previousChampion ?: JSONObject.NULL)
            put("strategies", strategyRows)
            put("errors", JSONArray(snapshot.errors))
            put("liveExecutionAuthorized", false)
            put("modelWeightsModified", false)
        }
        ZoroPermanentKnowledgeLibrary.append(app, id, "strategy_tournament", payload, completed)

        // Promotion only changes the research/paper champion. It cannot arm or modify live trading.
        val editor = prefs.edit()
            .putLong(LAST_RUN, completed)
            .putLong("run_lease_at", 0L)
            .putString("last_tournament_id", id)
            .putInt("last_evaluated_strategies", snapshot.results.size)
            .putInt("last_eligible_strategies", eligible.size)
            .putInt("last_trade_count", snapshot.tradeCount)
        if (champion != null) editor.putString(CHAMPION, champion)
        editor.apply()

        return Report(completed, false, "completed", champion, eligible.size,
            snapshot.results.size, snapshot.tradeCount)
    }

    private fun metricsJson(m: ZoroStrategyLab.Metrics) = JSONObject().apply {
        put("trades", m.tradeCount)
        put("winRatePct", m.winRatePct)
        put("profitFactor", if (m.profitFactor.isFinite()) m.profitFactor else JSONObject.NULL)
        put("expectancyNetPct", m.expectancyPct)
        put("totalNetReturnPct", m.totalNetReturnPct)
        put("maxDrawdownPct", m.maxDrawdownPct)
        put("averageWinPct", m.averageWinPct)
        put("averageLossPct", m.averageLossPct)
        put("samplePass", m.samplePass)
        put("reasons", JSONArray(m.reasons))
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}
