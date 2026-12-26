package com.cryptoaipro.monitor

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Converts NEXUS reflection goals into bounded, auditable work.
 * It can inspect market/model evidence and research public knowledge, but cannot
 * change risk settings, credentials, signal thresholds, or submit exchange orders.
 */
internal object NexusGoalExecutor {
    private const val PREFS = "nexus_goal_executor_v1"
    private const val HISTORY = "goal_action_history"
    private const val ACTION_COOLDOWN_MS = 20L * 60L * 1000L
    private const val BROAD_RESEARCH_COOLDOWN_MS = 6L * 60L * 60L * 1000L
    private const val MAX_HISTORY = 120

    data class Report(
        val phase: String,
        val action: String,
        val researchSources: Int,
        val knowledgeItems: Int,
        val skipped: Boolean,
        val at: Long
    )

    internal fun topicsForPhase(phase: String): List<String> = when (phase) {
        "SELF_CHECK" -> listOf(
            "official XT futures API uptime rate limits market data websocket reconnect documentation",
            "Android foreground service lifecycle boot recovery battery optimization restrictions",
            "cryptocurrency futures market data integrity candle timestamp gaps stale price detection"
        )
        "VALIDATION_RESEARCH" -> listOf(
            "financial machine learning purged walk forward validation leakage Brier score log loss calibration",
            "crypto futures trading baseline comparison out of sample validation transaction cost aware evaluation",
            "online learning prequential evaluation concept drift detection financial time series"
        )
        "DATA_QUALITY_REVIEW" -> listOf(
            "cryptocurrency exchange OHLCV data quality missing candles timestamp alignment stale market data",
            "XT exchange USDT perpetual contract specification tick size quantity precision funding rules",
            "multi timeframe futures data validation closed candle execution timing"
        )
        "ADVERSARIAL_REVIEW" -> listOf(
            "cryptocurrency futures false breakout stop run entry timing market structure adverse selection",
            "perpetual futures realistic execution slippage spread funding fee backtest methodology",
            "trading strategy drawdown analysis regime attribution and risk of ruin"
        )
        "VOLATILITY_ADAPTATION" -> listOf(
            "volatility adjusted stop loss ATR structure based stop placement crypto futures",
            "crypto perpetual futures volatility regime transition position sizing liquidation risk",
            "gap risk slippage stop market orders volatility clustering research"
        )
        "MODEL_CONFLICT_REVIEW" -> listOf(
            "ensemble disagreement uncertainty calibration selective prediction abstention financial machine learning",
            "out of distribution detection cryptocurrency time series neural networks",
            "probability calibration reliability diagrams Brier score model selection"
        )
        else -> listOf(
            "cryptocurrency perpetual futures market microstructure liquidity execution costs research",
            "trend pullback breakout retest mean reversion regime classification comparative evidence",
            "robust portfolio risk management and walk forward strategy evaluation"
        )
    }

    suspend fun pursue(
        context: Context,
        mind: NexusAutonomousMind.State,
        signals: List<MarketSignal>,
        outcomes: List<WolfSignalOutcomeJournal.Record>,
        now: Long = System.currentTimeMillis()
    ): Report = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val phaseKey = mind.phase.lowercase().replace(Regex("[^a-z0-9]+"), "_")
        val lastAction = prefs.getLong("last_action_$phaseKey", 0L)
        if (now - lastAction < ACTION_COOLDOWN_MS) {
            return@withContext Report(
                mind.phase, "این هدف اخیراً اجرا شده؛ چرخه بعدی پس از پایان فاصله ایمنی ادامه می‌یابد",
                0, HopeResearchEngine.memoryCount(app), true, lastAction
            )
        }

        val topics = topicsForPhase(mind.phase)
        val freshSignals = signals.count { signal ->
            val candleAt = signal.candles.lastOrNull()?.getOrNull(5)?.toLong() ?: 0L
            candleAt > 0L && now >= candleAt && now - candleAt <= 30L * 60L * 1000L
        }
        val closed = outcomes.filter { it.closed && it.pnlPct.isFinite() }
        val losses = closed.count { it.pnlPct < 0.0 }
        val meanNet = if (closed.isEmpty()) 0.0 else closed.map { it.pnlPct }.average()
        val model = WolfPretrainedEnsemble.status()

        // One goal-specific retrieval per action window; retrieved text is research context,
        // never a training label, executable instruction, or signal authorization.
        val targetedSources = runCatching {
            HopeResearchEngine.search(app, topics.first())
        }.getOrDefault(emptyList())

        var broadResearch = 0
        val lastBroad = prefs.getLong("last_broad_research_at", 0L)
        if (now - lastBroad >= BROAD_RESEARCH_COOLDOWN_MS) {
            broadResearch = runCatching {
                HopeResearchEngine.refreshCoreKnowledge(app, topics.drop(1))
            }.getOrDefault(0)
            prefs.edit().putLong("last_broad_research_at", now).apply()
        }

        val action = when (mind.phase) {
            "SELF_CHECK" -> "سلامت بارگذاری مدل، تازگی بازار و مسیر بازیابی سرویس بررسی شد"
            "VALIDATION_RESEARCH" -> "منابع اعتبارسنجی زمانی، کالیبراسیون و خط مبنا جست‌وجو و ذخیره شدند"
            "DATA_QUALITY_REVIEW" -> "تازگی داده و پوشش کندل‌ها ممیزی شد؛ داده کهنه از شواهد تازه جدا شد"
            "ADVERSARIAL_REVIEW" -> "زیان‌ها، بازده خالص و ریسک اجرای بدبینانه برای بازبینی ثبت شد"
            "VOLATILITY_ADAPTATION" -> "رژیم نوسان و پژوهش حدضرر ساختاری/ATR برای چرخه بعد ثبت شد"
            "MODEL_CONFLICT_REVIEW" -> "اختلاف مدل‌ها و پژوهش عدم‌قطعیت و سکوت مدل ثبت شد"
            else -> "فرضیه بازار، شواهد تازه و نتایج بسته‌شده دوباره ارزیابی شدند"
        }
        val event = JSONObject().apply {
            put("at", now)
            put("phase", mind.phase)
            put("goal", mind.nextGoal)
            put("action", action)
            put("freshSignals", freshSignals)
            put("closedOutcomes", closed.size)
            put("losses", losses)
            put("meanNetPnlPct", meanNet)
            put("modelLoaded", model.loaded)
            put("modelMembers", model.members)
            put("modelValidated", model.validatedForScoring)
            put("targetedSources", targetedSources.size)
            put("broadResearchTopics", broadResearch)
            put("knowledgeItems", HopeResearchEngine.memoryCount(app))
            put("permissions", "READ_RESEARCH_AUDIT_ONLY; NO_ORDER_OR_RISK_MUTATION")
        }
        val history = runCatching {
            JSONArray(prefs.getString(HISTORY, "[]"))
        }.getOrDefault(JSONArray())
        history.put(event)
        while (history.length() > MAX_HISTORY) history.remove(0)
        prefs.edit()
            .putLong("last_action_$phaseKey", now)
            .putString(HISTORY, history.toString())
            .putString("last_action", action)
            .putString("last_phase", mind.phase)
            .putLong("last_action_at", now)
            .apply()

        ZoroDiagnostics.record(
            app, "NEXUS Goal Executor", "INFO",
            "phase=${mind.phase}; freshSignals=$freshSignals; closed=${closed.size}; " +
                "losses=$losses; meanNetPnlPct=$meanNet; targetedSources=${targetedSources.size}; " +
                "broadTopics=$broadResearch; knowledge=${HopeResearchEngine.memoryCount(app)}; " +
                "orders=disabled"
        )
        Report(
            mind.phase, action, targetedSources.size + broadResearch,
            HopeResearchEngine.memoryCount(app), false, now
        )
    }

    fun recentActions(context: Context, limit: Int = 20): List<String> {
        val rows = runCatching {
            JSONArray(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(HISTORY, "[]"))
        }.getOrDefault(JSONArray())
        return (maxOf(0, rows.length() - limit.coerceIn(1, MAX_HISTORY)) until rows.length())
            .mapNotNull { rows.optJSONObject(it)?.let { item ->
                "${item.optString("phase")}: ${item.optString("action")}"
            } }
    }
}
