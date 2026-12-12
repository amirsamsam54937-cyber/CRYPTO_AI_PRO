package com.cryptoaipro.monitor

import android.os.Bundle
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.os.Build
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import java.time.ZoneId
import java.time.ZonedDateTime
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// TENAXIS Obsidian Aurora design system: deep graphite, mineral surfaces, arctic-mint signals and restrained copper.
private val Navy = Color(0xFF080D0F)
private val Panel = Color(0xFF121B1E)
private val Muted = Color(0xFF91A2A5)
val Green = Color(0xFF43E0B8)
private val Red = Color(0xFFFF6B70)
private val Blue = Color(0xFFC5F5EA)
private val Purple = Color(0xFFE0A66B)
private val Gold = Color(0xFFFFC979)

data class MarketSignal(
    val symbol: String, val price: Double, val change: Double, val volume: Double,
    val direction: String, val score: Int, val rsi: Double, val confidence: Int,
    val reason: String, val entry: Double, val stop: Double, val tp1: Double, val tp2: Double, val tp3: Double, val leverage: Int, val atr: Double,
    val technical: TechnicalSnapshot,
    val candles: List<DoubleArray> = emptyList(),
    val consensus: WolfConsensus? = null,
    val neuralScore: Int = 50,
    val timeframeCoverage: String = "15m / 1h / 4h",
    val timeframeAnalysis: List<ZoroTimeframeAnalysisEngine.Frame> = emptyList(),
    val timeframeCandles: Map<String, List<DoubleArray>> = emptyMap(),
    val scenarioCandles: List<DoubleArray> = emptyList(),
    val neuralDirection: String = "NEUTRAL",
    val neuralModelSource: String = "در انتظار مدل",
    val technicalDirection: String = "NEUTRAL",
    val tradeTimeframe: String = "در انتظار انتخاب",
    val signalTier: String = "بدون رتبه",
    val agreementStatus: String = "در انتظار تطبیق",
    // Dedicated 1h snapshot: the pretrained model was trained on 1h candles.
    val neuralTechnical: TechnicalSnapshot? = null,
    val neuralRsi: Double? = null,
    val neuralCandles: List<DoubleArray> = emptyList(),
    val neuralMemberVotes: List<String> = emptyList(),
    val neuralMemberProbabilities: List<Double> = emptyList(),
    val neuralUncertainty: WolfEnsembleUncertainty.Summary = WolfEnsembleUncertainty.analyze(emptyList()),
    val neuralOutOfDistribution: Boolean = true,
    val neuralInputDistance: Double = Double.POSITIVE_INFINITY,
    val neuralDecisionThreshold: Double = 1.01,
    val deepNeuralSuccessProbability: Double? = null,
    val deepNeuralReviewedSamples: Int = 0,
    // Internal XT microstructure features; deliberately not rendered in any UI or notification.
    val hiddenFlowScore: Int = 0,
    val hiddenFlowFresh: Boolean = false,
    // Scenario evidence scores for 1h/4h/6h/24h; never a calibrated win probability.
    val multiHorizonOutlook: ZoroMultiHorizonEngine.Outlook? = null,
    // Full OHLCV chart interpretation: indicators, patterns, structure and liquidity concepts.
    val advancedTechnical: ZoroAdvancedTechnicalEngine.Report? = null,
    // Human-style chart reading from OHLCV structure/auction/volume context; not image vision.
    val humanChartReadout: ZoroHumanMarketReader.Readout? = null,
    val scenarioForecast: HopeScenarioForecast? = null,
    val cognitiveRiskMultiplier: Double = 1.0
)

data class TechnicalSnapshot(
    val ema9: Double, val ema20: Double, val ema50: Double, val ema100: Double, val ema200: Double,
    val adx: Double, val bollingerWidthPct: Double, val bollingerPosition: Double,
    val relativeVolume: Double, val vwap: Double, val stochasticRsi: Double,
    val atrPercent: Double, val regime: String,
    val candlePattern: String, val marketStructure: String,
    val support: Double, val resistance: Double,
    val cci: Double = 0.0,
    val rocPercent: Double = 0.0,
    val mfi: Double = 50.0,
    val obvTrend: Double = 0.0,
    val supertrendDirection: String = "خنثی",
    val liquiditySweep: String = "مشاهده نشد",
    val fairValueGap: String = "مشاهده نشد",
    val rsiDivergence: String = "مشاهده نشد",
    val macdLine: Double = 0.0,
    val macdSignalLine: Double = 0.0,
    val buySideLiquidity: Double = 0.0,
    val sellSideLiquidity: Double = 0.0,
    val liquidityRead: String = "نقشه نقدینگی در انتظار داده",
    val liquidityStrength: Int = 0
)

internal fun applyWolfNeuralScoring(context: Context, signals: List<MarketSignal>): List<MarketSignal> {
    // The ten-expert model reads completed 1h OHLCV candles plus chart-derived technical features.
    // The neural ensemble owns direction; until strict holdout validation passes it remains research-only and all live entries are blocked.
    val pretrainedStatus = WolfPretrainedEnsemble.initialize(context)
    // Member-level outcomes are tracked for diagnostics; weights stay equal until separately calibrated.
    return signals.map { signal ->
        // Never fabricate a LONG side when a technical candidate is neutral.
        // The pretrained ensemble can read the chart independently without changing the source signal.
        val candidate = signal
        if (!candidate.price.isFinite() || candidate.price <= 0.0) signal.copy(neuralScore = 50, neuralDirection = "NEUTRAL",
            neuralModelSource = if (pretrainedStatus.validatedForScoring) "۱۰ مدل • چارت ۱ساعته OHLCV + اندیکاتورها • افق ۶ساعت • معتبر" else "۱۰ مدل • در انتظار اعتبارسنجی")
        else {
            // Always expose all ten chart-conditioned specialist outputs. Unvalidated outputs
            // are advisory-only and have zero directional-score influence until strict validation.
            val research = WolfPretrainedEnsemble.predictResearch(candidate)
            val decisionThreshold = research?.decisionThreshold ?: pretrainedStatus.decisionThreshold
            val uncertainty = WolfEnsembleUncertainty.analyze(research?.memberProbabilities.orEmpty(), decisionThreshold)
            val memberVotes = research?.let { prediction ->
                prediction.memberProbabilities.mapIndexed { index, p ->
                    val side = when {
                        prediction.decisionThreshold <= 1.0 && p >= prediction.decisionThreshold -> "LONG_BIAS"
                        prediction.decisionThreshold <= 1.0 && p <= 1.0 - prediction.decisionThreshold -> "SHORT_BIAS"
                        else -> "NEUTRAL"
                    }
                    val label = when (side) { "LONG_BIAS" -> "LONG"; "SHORT_BIAS" -> "SHORT"; else -> "خنثی" }
                    "شبکه ${index + 1}: $label ${(maxOf(p,1.0-p)*100.0).toInt()}٪"
                }
            }.orEmpty()
            if (!pretrainedStatus.validatedForScoring) {
                // The ensemble is not permitted to originate a trade direction. However, when
                // all ten experts are present, in-distribution and coherent, their independent
                // 1h/6h context now participates in the live signal's quality score with a
                // deliberately small +/-2 point research cap. This is not a win probability.
                val rawProbability = research?.upProbability
                val rawDirectionScore = rawProbability?.let { (it * 100.0).toInt().coerceIn(1, 99) } ?: 50
                val rawPredictedSide = when {
                    rawDirectionScore > 50 -> "LONG_BIAS"
                    rawDirectionScore < 50 -> "SHORT_BIAS"
                    else -> "NEUTRAL"
                }
                val usablePanel = research != null && !research.outOfDistribution &&
                    research.memberProbabilities.size == 10 && !uncertainty.highDisagreement &&
                    (signal.direction == "LONG_BIAS" || signal.direction == "SHORT_BIAS")
                val influence = if (usablePanel) NeuralSignalAlignment.researchInfluence(
                    technicalDirection = signal.direction,
                    memberProbabilities = research!!.memberProbabilities,
                    outOfDistribution = research.outOfDistribution,
                    highDisagreement = uncertainty.highDisagreement
                ) else NeuralSignalAlignment.ResearchInfluence(
                    0, false, 0, 0, "پنل عصبی قابل استفاده نیست"
                )
                val neuralDelta = influence.scoreDelta
                val neuralNote = " | دخالت مستقیم شورای عصبی ۱۰مدلی: " + influence.explanation +
                    " (همسو " + influence.alignedVotes + "/۱۰، مخالف " + influence.opposedVotes + "/۱۰)"
                signal.copy(
                    direction = if (influence.veto) "NEUTRAL" else signal.direction,
                    confidence = (signal.confidence + neuralDelta).coerceIn(0, if (influence.veto) 49 else 95),
                    score = if (influence.veto) 0 else (signal.score + neuralDelta).coerceIn(0, 100),
                    reason = signal.reason + neuralNote,
                    neuralScore = rawDirectionScore,
                    neuralDirection = research?.predictedDirection ?: rawPredictedSide,
                    neuralModelSource = "۱۰ شبکه عصبی • چارت ۱ساعته و افق ۶ساعت • اثر محدود پژوهشی تا اعتبارسنجی",
                    neuralMemberVotes = memberVotes,
                    neuralMemberProbabilities = research?.memberProbabilities.orEmpty(),
                    neuralUncertainty = uncertainty,
                    neuralOutOfDistribution = research?.outOfDistribution ?: true,
                    neuralInputDistance = research?.inputDistance ?: Double.POSITIVE_INFINITY,
                    neuralDecisionThreshold = decisionThreshold
                )
            } else {
                val probability = research?.upProbability
                if (probability == null) {
                    signal.copy(
                        neuralScore = 50,
                        neuralDirection = "NEUTRAL",
                        neuralModelSource = "مدل معتبر در دسترس نیست",
                        neuralMemberVotes = memberVotes,
                        neuralMemberProbabilities = research?.memberProbabilities.orEmpty(),
                        neuralUncertainty = uncertainty,
                        neuralOutOfDistribution = research?.outOfDistribution ?: true,
                        neuralInputDistance = research?.inputDistance ?: Double.POSITIVE_INFINITY,
                        neuralDecisionThreshold = decisionThreshold
                    )
                } else {
                    // This model is trained on 1h inputs with a 6h forecast horizon,
                    // while the live paper signals are evaluated on a 15m window.
                    // Keep its ten specialist opinions visible as higher-timeframe context;
                    // never blend a mismatched horizon into 15m signal confidence.
                    val directionalScore = (probability * 100.0).toInt().coerceIn(1, 99)
                    val predictedSide = NeuralSignalAlignment.predictedDirection(probability, decisionThreshold)
                    signal.copy(
                        neuralScore = directionalScore,
                        neuralDirection = predictedSide,
                        neuralModelSource = "۱۰ شبکه عصبی • تحلیل کندل‌های بسته ۱ساعته و اندیکاتورهای چارت • افق ۶ساعت • معتبر",
                        neuralMemberVotes = memberVotes,
                        neuralMemberProbabilities = research?.memberProbabilities.orEmpty(),
                        neuralUncertainty = uncertainty,
                        neuralOutOfDistribution = research?.outOfDistribution ?: true,
                        neuralInputDistance = research?.inputDistance ?: Double.POSITIVE_INFINITY,
                        neuralDecisionThreshold = decisionThreshold
                    )
                }
            }
        }
    }.map { signal ->
        // Independent scenario analysis followed by a skeptical adversarial review.
        WolfSignalQualityEngine.apply(WolfForecastEngine.apply(WolfRegimeRiskEngine.apply(WolfTimeSeriesEngine.apply(WolfMathematicsEngine.apply(WolfAdversarialReviewEngine.apply(WolfQuantumScenarioEngine.apply(signal)))))))
    }.map { rawReviewed ->
        // Apply only a small, fresh, signed XT order-flow adjustment. Raw order-book/trade
        // observations remain private to the model and never appear in UI or notifications.
        val dnnPrefs = context.getSharedPreferences("wolf_signal_outcomes", Context.MODE_PRIVATE)
        val dnnSamples = WolfDeepNeuralNetwork.reviewedSamples(dnnPrefs)
        val dnnLongProbability = runCatching {
            WolfDeepNeuralNetwork.predict(dnnPrefs, rawReviewed.copy(direction = "LONG_BIAS"), context)
        }.getOrNull()
        val dnnShortProbability = runCatching {
            WolfDeepNeuralNetwork.predict(dnnPrefs, rawReviewed.copy(direction = "SHORT_BIAS"), context)
        }.getOrNull()
        val dnnProbability = when (rawReviewed.neuralDirection) {
            "LONG_BIAS" -> dnnLongProbability
            "SHORT_BIAS" -> dnnShortProbability
            else -> null
        }
        val withMemoryModel = rawReviewed.copy(
            deepNeuralSuccessProbability = dnnProbability,
            deepNeuralReviewedSamples = dnnSamples
        )
        // Flow/news/sentiment are neural inputs, never deterministic directional score injection.
        val reviewed = withMemoryModel
        // Only the validated neural specialist ensemble may originate LONG/SHORT.
        // Technical features remain context and risk inputs, never a competing direction.
        val tech = reviewed.technicalDirection
        val neural = reviewed.neuralDirection
        val bothDirectional = (tech == "LONG_BIAS" || tech == "SHORT_BIAS") &&
            (neural == "LONG_BIAS" || neural == "SHORT_BIAS")
        val neuralStrength = maxOf(reviewed.neuralScore, 100 - reviewed.neuralScore)
        val neuralValidated = WolfPretrainedEnsemble.status().validatedForScoring
        // Independent chart authority is used when the neural ensemble is unvalidated.
        // The chart reader and weighted XT timeframe panel nominate direction; the neural
        // ensemble remains visible as research-only context until it passes holdout tests.
        val humanChart = ZoroHumanMarketReader.analyze(reviewed.candles)
        val timeframeFrames = reviewed.timeframeAnalysis.filter { it.available }
        val timeframeScore = ZoroTimeframeAnalysisEngine.consensusScore(timeframeFrames)
        val combinedChartScore = if (timeframeFrames.size >= 3)
            (humanChart.score * 0.55 + timeframeScore * 0.45).toInt().coerceIn(-100, 100)
        else humanChart.score
        val chartSide = when {
            humanChart.available && combinedChartScore >= 25 -> "LONG_BIAS"
            humanChart.available && combinedChartScore <= -25 -> "SHORT_BIAS"
            else -> "NEUTRAL"
        }
        val neuralSide = reviewed.neuralDirection
        val selectedSide = if (neuralValidated) neuralSide else chartSide
        val humanChartConflict = humanChart.blocks(selectedSide)
        val neuralEntry = reviewed.price.takeIf { it.isFinite() && it > 0.0 } ?: reviewed.entry
        val atrPercentForRisk = reviewed.technical.atrPercent.takeIf { it.isFinite() }?.coerceIn(0.1, 8.0) ?: 1.0
        val neuralRiskDistance = (neuralEntry * (atrPercentForRisk / 100.0) * 1.2)
            .coerceAtLeast(neuralEntry * 0.0025)
        val neuralGeometry = when (selectedSide) {
            "LONG_BIAS" -> reviewed.copy(
                direction = selectedSide, entry = neuralEntry,
                stop = neuralEntry - neuralRiskDistance,
                tp1 = neuralEntry + neuralRiskDistance * 1.8,
                tp2 = neuralEntry + neuralRiskDistance * 2.4,
                tp3 = neuralEntry + neuralRiskDistance * 3.0
            )
            "SHORT_BIAS" -> reviewed.copy(
                direction = selectedSide, entry = neuralEntry,
                stop = neuralEntry + neuralRiskDistance,
                tp1 = neuralEntry - neuralRiskDistance * 1.8,
                tp2 = neuralEntry - neuralRiskDistance * 2.4,
                tp3 = neuralEntry - neuralRiskDistance * 3.0
            )
            else -> reviewed
        }
        val commander = if (neuralValidated) HopeCommander.decide(neuralGeometry, true) else {
            val independentDirection = if (timeframeFrames.size >= 4) chartSide else "NEUTRAL"
            val evidenceConfidence = (50.0 + kotlin.math.abs(combinedChartScore) * 0.45)
                .toInt().coerceIn(50, 85)
            HopeCommander.Decision(
                direction = independentDirection,
                score = if (independentDirection == "NEUTRAL") 0 else evidenceConfidence,
                confidence = evidenceConfidence,
                neuralInfluence = 0,
                status = if (independentDirection == "NEUTRAL") "ABSTAIN_CHART_CONFLICT" else "INDEPENDENT_CHART_AUTHORITY",
                explanation = if (independentDirection == "NEUTRAL")
                    "مغز مستقل: جهت چارت یا پوشش حداقل چهار تایم‌فریم کافی نیست؛ WAIT"
                else "مغز مستقل: ساختار قیمت و اجماع وزنی " + timeframeFrames.size + " تایم‌فریم جهت " + independentDirection + " را انتخاب کردند؛ رأی عصبی اعتبارسنجی‌نشده فقط نمایشی است"
            )
        }        // Publish a technically valid 5m scalp candidate from 56/100 so the user can
        // inspect the Commander's decision instead of seeing every sub-62 setup capped
        // at 49. This threshold only publishes a candidate; actual XT order authorization
        // is performed independently by XtLiveTradingEngine after LIVE, account, freshness,
        // fee-aware sizing, position, TP/SL and portfolio risk gates all pass.
        val publishThreshold = if (reviewed.tradeTimeframe.startsWith("5m")) 56 else 62
        val commanderQualified = commander.direction != "NEUTRAL" && commander.confidence >= publishThreshold
        val neuralAgreement = neuralValidated && bothDirectional && tech == neural && neuralStrength >= 55 &&
            !reviewed.neuralUncertainty.highDisagreement
        val independentChartQualified = !neuralValidated && timeframeFrames.size >= 4 &&
            humanChart.available && chartSide != "NEUTRAL" && kotlin.math.abs(combinedChartScore) >= 25
        val directionalAuthority = if (neuralValidated) neuralAgreement else independentChartQualified
        val tier = when {
            !directionalAuthority || commander.direction == "NEUTRAL" -> "بدون رتبه"
            neuralValidated && commander.confidence >= 82 && neuralStrength >= 70 -> "نوع ۱ • ممتاز"
            neuralValidated && commander.confidence >= 72 && neuralStrength >= 62 -> "نوع ۲ • تأییدشده"
            neuralValidated -> "نوع ۳ • فرمانده عصبی اعتبارسنجی‌شده"
            else -> "نوع ۳ • اجماع مستقل چارت"
        }
        val promoted = commanderQualified && directionalAuthority && tier != "بدون رتبه" &&
            humanChart.available && !humanChartConflict && kotlin.math.abs(combinedChartScore) >= 25
        val finalSignal = neuralGeometry.copy(
            direction = if (promoted) commander.direction else "NEUTRAL",
            score = if (promoted) commander.score else 0,
            confidence = if (promoted) commander.confidence else minOf(commander.confidence, 49),
            signalTier = if (promoted) tier else "بدون رتبه",
            agreementStatus = if (promoted) commander.explanation else when {
                commander.status == "ABSTAIN_NEURAL_CONFLICT" -> commander.explanation
                !neuralValidated -> "مدل عصبی اعتبارسنجی نشده و در جهت دخالت ندارد؛ مغز مستقل چارت/تایم‌فریم‌ها هنوز به آستانه سیگنال نرسیده است"
                tech != neural -> "شبکه عصبی و فیلتر ساختار بازار همسو نیستند؛ ورود متوقف شد"
                !humanChart.available -> "تاریخچه کافی برای خوانش مستقل چارت وجود ندارد؛ ورود متوقف شد"
                humanChartConflict -> "خوانش مستقل چارت با جهت شبکه عصبی تعارض قوی دارد؛ ورود متوقف شد"
                else -> commander.explanation
            },
            multiHorizonOutlook = ZoroMultiHorizonEngine.analyze(reviewed),
            advancedTechnical = ZoroAdvancedTechnicalEngine.analyze(reviewed.candles, reviewed.price, reviewed.neuralCandles),
            humanChartReadout = humanChart
        )
        val thought = NexusCognitiveEngine.think(finalSignal, neuralValidated, context)
        val cognitiveSignal = finalSignal.copy(
            direction = if (promoted && thought.allowed) finalSignal.direction else "NEUTRAL",
            score = if (promoted && thought.allowed) finalSignal.score else 0,
            confidence = if (promoted && thought.allowed) finalSignal.confidence else minOf(finalSignal.confidence, 45),
            cognitiveRiskMultiplier = thought.riskMultiplier,
            agreementStatus = finalSignal.agreementStatus + " • TENAXIS " + thought.phase +
                " • اجماع " + thought.neuralAgreement + "/10 • RR خالص " +
                String.format(java.util.Locale.US, "%.2f", thought.netRewardRisk) +
                " • هزینه تخمینی " + String.format(java.util.Locale.US, "%.3f", thought.estimatedRoundTripCostPct) + "%"
        )
        ZoroCognitiveMemory.observe(context, cognitiveSignal)
        val adaptiveLeverage = AdaptiveLeverageEngine.recommend(
            AdaptiveLeverageEngine.Input(
                direction = cognitiveSignal.direction,
                confidence = (cognitiveSignal.confidence * cognitiveSignal.cognitiveRiskMultiplier)
                    .toInt().coerceIn(0, 100),
                consensusStrength = commander.confidence,
                neuralStrength = neuralStrength,
                neuralValidated = neuralValidated,
                neuralDisagreement = reviewed.neuralUncertainty.highDisagreement,
                outOfDistribution = reviewed.neuralOutOfDistribution,
                entry = cognitiveSignal.entry,
                stop = cognitiveSignal.stop,
                tp1 = cognitiveSignal.tp1,
                atrPercent = cognitiveSignal.technical.atrPercent,
                venueMaxLeverage = null,
                simulation = true,
                simulationMaxLeverage = 50
            )
        )
        cognitiveSignal.copy(leverage = adaptiveLeverage.leverage)
    }.sortedWith(compareByDescending<MarketSignal> {
        if (it.direction == "NEUTRAL") it.score.toDouble() else it.confidence.toDouble()
    }.thenByDescending { it.volume })
}
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WolfCrashReporter.install(applicationContext)
        setContent { CryptoMonitorScreen() }
    }
}

@Composable
fun CryptoMonitorScreen() {
    val context = LocalContext.current
    var rows by remember { mutableStateOf<List<MarketSignal>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var updated by remember { mutableStateOf("هنوز اسکن انجام نشده") }
    var filter by remember { mutableStateOf("همه") }
    var scanProgress by remember { mutableStateOf("آماده اسکن") }
    var scannedCount by remember { mutableIntStateOf(0) }
    var totalContracts by remember { mutableIntStateOf(0) }
    var selectedTab by remember { mutableStateOf("فرمانده") }
    var settingsSection by remember { mutableStateOf("اتصال") }
    var selectedSymbol by remember { mutableStateOf("") }
    var chartInterval by remember { mutableStateOf("15") }
    var voiceTranscript by remember { mutableStateOf("") }
    var voiceReply by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val appSettings = remember(context) {
        context.getSharedPreferences("wolf_app_settings", Context.MODE_PRIVATE)
    }
    var selectedExchange by remember(context) { mutableStateOf("XT") }
    var backgroundMonitoring by remember(context) { mutableStateOf(appSettings.getBoolean("background_monitoring", false)) }
    var scanIntervalMinutes by remember(context) {
        mutableIntStateOf(appSettings.getInt("scan_interval_minutes", 3).coerceIn(1, 10))
    }
    var outcomeSnapshot by remember(context) { mutableStateOf(WolfSignalOutcomeJournal.snapshot(context)) }
    var backtestSnapshot by remember(context) { mutableStateOf(WolfHistoricalBacktestEngine.load(context)) }
    var backtestEnabled by remember(context) { mutableStateOf(appSettings.getBoolean("historical_backtest_enabled", true)) }
    var backtestLoading by remember { mutableStateOf(false) }
    var backtestStatus by remember { mutableStateOf("بک‌تست هنوز اجرا نشده است.") }
    var backtestJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val learningPrefs = remember(context) { context.getSharedPreferences("wolf_learning_memory", Context.MODE_PRIVATE) }
    var learningSamples by remember { mutableIntStateOf(learningPrefs.getInt("samples", 0)) }
    var learningWins by remember { mutableIntStateOf(learningPrefs.getInt("wins", 0)) }
    var learningLosses by remember { mutableIntStateOf(learningPrefs.getInt("losses", 0)) }
    var researchStats by remember { mutableStateOf(WolfMarketDataStore.Stats()) }
    var paperSnapshot by remember { mutableStateOf<HopePaperTradingEngine.Snapshot?>(null) }
    var scenarioScorecard by remember(context) { mutableStateOf<HopeScenarioScorecard?>(null) }
    LaunchedEffect(backgroundMonitoring) {
        while (true) {
            paperSnapshot = withContext(Dispatchers.Default) { HopePaperTradingEngine.snapshot(context) }
            delay(5_000L)
        }
    }
    LaunchedEffect(Unit) {
        paperSnapshot = HopePaperTradingEngine.snapshot(context)
        researchStats = WolfMarketDataStore.importVerifiedSeed(context)
        scenarioScorecard = withContext(Dispatchers.Default) {
            HopeScenarioLab.recordAndEvaluate(context, rows)
        }
    }
    var voiceReady by remember { mutableStateOf(false) }
    var voiceLanguageReady by remember { mutableStateOf(false) }
    val voiceEngine = remember(context) {
        TextToSpeech(context) { status -> voiceReady = status == TextToSpeech.SUCCESS }
    }
    DisposableEffect(voiceEngine) { onDispose { voiceEngine.stop(); voiceEngine.shutdown() } }
    LaunchedEffect(voiceReady) {
        if (voiceReady) {
            val localeResult = voiceEngine.setLanguage(Locale("fa", "IR"))
            voiceLanguageReady = localeResult != TextToSpeech.LANG_MISSING_DATA &&
                localeResult != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }
    LaunchedEffect(voiceReply, voiceReady) {
        if (voiceReady && voiceReply.isNotBlank()) {
            voiceEngine.speak(voiceReply, TextToSpeech.QUEUE_FLUSH, null, "nexus-voice-reply")
        }
    }
    // Announce each newly confirmed signal once, after a complete scan.
    LaunchedEffect(rows, loading, voiceReady, voiceLanguageReady) {
        if (!loading && voiceReady && voiceLanguageReady && appSettings.getBoolean("voice_signal_announcements", true)) {
            val signal = rows.firstOrNull {
                (it.direction == "LONG_BIAS" || it.direction == "SHORT_BIAS") &&
                    it.signalTier != "بدون رتبه" && it.confidence >= 60
            }
            if (signal != null) {
                val candleTime = signal.candles.lastOrNull()?.getOrNull(5)?.toLong() ?: 0L
                val marker = signal.symbol + "|" + signal.tradeTimeframe + "|" + signal.direction + "|" + candleTime
                val spoken = appSettings.getString("last_voice_signal_marker", "")
                if (candleTime > 0L && marker != spoken) {
                    val side = if (signal.direction == "LONG_BIAS") "لانگ" else "شورت"
                    val message = "سیگنال جدید تأیید شد. " + signal.symbol + ". جهت " + side +
                        ". تایم فریم " + signal.tradeTimeframe + ". قیمت ورود " + formatPrice(signal.entry) +
                        ". حد ضرر " + formatPrice(signal.stop) + ". هدف اول " + formatPrice(signal.tp1) +
                        "، هدف دوم " + formatPrice(signal.tp2) + "، هدف سوم " + formatPrice(signal.tp3) +
                        ". درجه سیگنال " + signal.signalTier + ". اطمینان " + signal.confidence +
                        " درصد. لطفاً شرایط بازار و ریسک را بررسی کن."
                    val result = voiceEngine.speak(message, TextToSpeech.QUEUE_ADD, null, "nexus-signal-" + signal.symbol + "-" + candleTime)
                    if (result == TextToSpeech.SUCCESS) {
                        appSettings.edit().putString("last_voice_signal_marker", marker).apply()
                    }
                }
            }
        }
    }
    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
        if (spoken.isNotBlank()) {
            voiceTranscript = spoken
            val current = rows.firstOrNull { it.symbol == selectedSymbol } ?: rows.firstOrNull()
            voiceReply = if (current == null) "هنوز داده زنده‌ای برای تحلیل ندارم؛ ابتدا اسکن بازار را اجرا کن."
            else if (spoken.contains("استاپ") || spoken.contains("حد ضرر")) "حد ضرر مرجع " + formatPrice(current.stop) + " و ورود مرجع " + formatPrice(current.entry) + " است."
            else if (spoken.contains("الگو") || spoken.contains("کندل") || spoken.contains("چارت")) "الگوی کندلی: " + current.technical.candlePattern + "؛ ساختار: " + current.technical.marketStructure
            else if (spoken.contains("لانگ") || spoken.contains("خرید")) "وضعیت خرید: " + if (current.direction == "LONG_BIAS") "تمایل صعودی با اطمینان " + current.confidence + " درصد" else "سیگنال خرید تأیید نشده است"
            else if (spoken.contains("شورت") || spoken.contains("فروش")) "وضعیت فروش: " + if (current.direction == "SHORT_BIAS") "تمایل نزولی با اطمینان " + current.confidence + " درصد" else "سیگنال فروش تأیید نشده است"
            else "قیمت " + formatPrice(current.price) + "، RSI " + String.format(Locale.US, "%.1f", current.rsi) + "، ADX " + String.format(Locale.US, "%.1f", current.technical.adx) + ". " + current.reason
        }
    }
    val microphonePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "سوالت را درباره بازار بپرس")
            }
            speechLauncher.launch(speechIntent)
        } else voiceReply = "برای گفت‌وگوی صوتی، اجازه میکروفون را فعال کن."
    }


    suspend fun performScan() {
        // Prevent overlapping manual and scheduled scans from racing over shared UI state.
        if (loading) return
        loading = true
        error = null
        ZoroDiagnostics.record(context, "اسکن", "INFO", "شروع اسکن زنده؛ صرافی=" + selectedExchange)
        try {
            val progress: suspend (List<MarketSignal>, Int, Int, Int) -> Unit = { partial, completed, total, failed ->
                val reviewedPartial = withContext(Dispatchers.Default) {
                    val reviewed = ZoroSignalIntelligence.enrich(
                        applyWolfNeuralScoring(context, WolfFlowNewsRepository.enrichSignals(context, partial))
                    )
                    WolfStrategicBrain.enrich(context, reviewed, WolfSignalOutcomeJournal.snapshot(context))
                }
                withContext(Dispatchers.Main) {
                    rows = reviewedPartial
                    scannedCount = completed
                    totalContracts = total
                    scanProgress = "بررسی $completed از $total قرارداد • خطاهای داده: $failed"
                    if (selectedSymbol.isBlank() || rows.none { it.symbol == selectedSymbol }) selectedSymbol = rows.firstOrNull()?.symbol.orEmpty()
                }
            }
            appSettings.edit().putString("market_exchange", selectedExchange).apply()
            val scanned = XtFuturesMonitor.scan(progress)
            researchStats = WolfMarketDataStore.recordLiveScan(context, selectedExchange, scanned)
            val scoredRows = ZoroSignalIntelligence.enrich(
                applyWolfNeuralScoring(context, WolfFlowNewsRepository.enrichSignals(context, scanned))
            )
            val publishedCount = scoredRows.count { it.direction == "LONG_BIAS" || it.direction == "SHORT_BIAS" }
            val blockedCount = scoredRows.size - publishedCount
            val blockReasons = scoredRows.filter { it.direction == "NEUTRAL" }
                .groupingBy { it.agreementStatus }.eachCount().entries.sortedByDescending { it.value }
                .take(5).joinToString(" || ") { it.key + " (" + it.value + ")" }
            val neuralStatus = WolfPretrainedEnsemble.status()
            ZoroDiagnostics.record(context, "اسکن", "INFO", "داده تحلیل‌شده=${scanned.size}؛ منتشرشده=${publishedCount}؛ متوقف‌شده=${blockedCount}")
            ZoroDiagnostics.record(context, "شبکه عصبی", if (neuralStatus.validatedForScoring) "INFO" else "WARN", "معتبر=${neuralStatus.validatedForScoring}؛ اعضا=${neuralStatus.members}/10؛ corpus=${neuralStatus.corpusRows}")
            if (blockReasons.isNotBlank()) ZoroDiagnostics.record(context, "فیلتر سیگنال", "WARN", blockReasons)
            rows = withContext(Dispatchers.Default) {
                val scenarioReviewed = HopeScenarioLab.applySignalImpact(scoredRows)
                WolfStrategicBrain.enrich(context, scenarioReviewed, WolfSignalOutcomeJournal.snapshot(context))
            }
            scannedCount = totalContracts
            scanProgress = "پایان اسکن • " + scanned.size + " نتیجه از " + totalContracts + " قرارداد"
            scope.launch { runCatching { WolfFlowNewsRepository.refreshForEngine(context, scanned, selectedExchange) } }
            outcomeSnapshot = WolfSignalOutcomeJournal.processScan(context, rows)
            // Teach the chart curriculum from each newly closed candle window. Duplicate
            // candle timestamps are ignored by the durable journal, so repeated scans do not
            // inflate the learning corpus with identical observations.
            rows.forEach { signal ->
                val chartBars = signal.timeframeCandles["15m"]?.takeIf { it.size >= 80 } ?: signal.candles
                WolfChartLearningMemory.study(signal.symbol, "15m", chartBars)?.let {
                    WolfChartLearningMemory.remember(context, it)
                }
            }
            WolfNeuralForecastJournal.processScan(context, rows)
            paperSnapshot = withContext(Dispatchers.Default) {
                HopePaperTradingEngine.processScan(context, rows)
            }
            scenarioScorecard = withContext(Dispatchers.Default) {
                HopeScenarioLab.recordAndEvaluate(context, rows)
            }
            val memoryStats = WolfLearningMemory.processScan(context, rows, outcomeSnapshot.records)
            learningSamples = memoryStats.samples
            learningWins = memoryStats.wins
            learningLosses = memoryStats.losses
            val brainSignals = rows.toList()
            val brainOutcomes = outcomeSnapshot.records.toList()
            scope.launch { runCatching { HopeLivingBrain.runCycle(context, brainSignals, memoryStats, brainOutcomes) } }
            updated = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
            if (selectedSymbol.isBlank() || rows.none { it.symbol == selectedSymbol }) {
                selectedSymbol = rows.firstOrNull()?.symbol.orEmpty()
            }
        } catch (e: Exception) {
            ZoroDiagnostics.record(context, "اسکن", "ERROR", e.javaClass.simpleName + ": " + (e.message ?: "خطای نامشخص"))
            val rawMessage = e.message ?: "خطا در دریافت اطلاعات بازار"
            error = when {
                rawMessage.contains("Unable to resolve host", ignoreCase = true) ||
                    rawMessage.contains("UnknownHostException", ignoreCase = true) ||
                    rawMessage.contains("fapi.xt.com", ignoreCase = true) && rawMessage.contains("resolve", ignoreCase = true) ->
                    "DNS گوشی نتوانست میزبان رسمی XT (fapi.xt.com) را پیدا کند؛ این خطا پیش از احراز هویت API رخ می‌دهد. اینترنت را عوض کن (Wi‑Fi/داده همراه)، Private DNS اندروید را روی Automatic بگذار یا موقتاً خاموش کن، سپس «تلاش مجدد» را بزن. کلید API را دوباره وارد نکن؛ این خطا از کلید نیست."
                rawMessage.contains("<html", ignoreCase = true) ||
                    rawMessage.contains("<!doctype", ignoreCase = true) ||
                    rawMessage.contains("<head", ignoreCase = true) ->
                    "پاسخ وب به‌جای داده بازار دریافت شد؛ احتمالاً WAF یا محدودیت دسترسی صرافی است. HTML خام حذف شد. در صورت تداوم خطای XT، منبع XT را انتخاب کن."
                else -> rawMessage.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim().take(240)
            }
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        if (backgroundMonitoring) {
            val serviceIntent = Intent(context, HopeHunterMonitorService::class.java).apply {
                action = HopeHunterMonitorService.ACTION_START
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(serviceIntent)
                else context.startService(serviceIntent)
            }
        }
    }

    LaunchedEffect(scanIntervalMinutes, selectedExchange) {
        while (isActive) {
            performScan()
            // HTTP 451 is an explicit regional-eligibility denial, not a transient outage.
            // Stop automatic polling instead of repeatedly hitting a blocked endpoint.
            if (error?.contains("HTTP 451") == true) {
                scanProgress = "اسکن خودکار XT متوقف شد؛ دسترسی به داده‌های عمومی XT برقرار نیست"
                break
            }
            delay(scanIntervalMinutes.toLong() * 60_000L)
        }
    }

    val shown = when (filter) {
        "صعودی" -> rows.filter { it.direction == "LONG_BIAS" }
        "نزولی" -> rows.filter { it.direction == "SHORT_BIAS" }
        else -> rows
    }
    val signalRows = rows.filter { it.direction == "LONG_BIAS" || it.direction == "SHORT_BIAS" }
    val selectedSignal = signalRows.firstOrNull { it.symbol == selectedSymbol } ?: signalRows.firstOrNull()

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Gold, secondary = Green, background = Navy, surface = Panel,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(
            containerColor = Navy,
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF0B1215), contentColor = Color(0xFFE8F2F1)) {
                    listOf("فرمانده", "بازار", "قدرت سیگنال", "دفترچه", "تنظیمات").forEach { entry ->
                        NavigationBarItem(
                            selected = selectedTab == entry,
                            onClick = { selectedTab = entry },
                            icon = { Icon(imageVector = when (entry) { "خانه" -> Icons.Outlined.Home; "بازار" -> Icons.Outlined.ShowChart; "قدرت سیگنال" -> Icons.Outlined.Insights; "فرمانده" -> Icons.Outlined.Psychology; "جریان بازار" -> Icons.Outlined.Timeline; "دفترچه" -> Icons.Outlined.MenuBook; "عیب‌یابی" -> Icons.Outlined.Insights; "هوش مصنوعی" -> Icons.Outlined.Psychology; else -> Icons.Outlined.Settings }, contentDescription = entry, modifier = Modifier.size(19.dp)) },
                            label = { Text(entry, fontSize = 9.sp, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Gold,
                                selectedTextColor = Gold,
                                indicatorColor = Color(0xFF173B37),
                                unselectedIconColor = Muted,
                                unselectedTextColor = Muted
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(Modifier.fillMaxSize().padding(innerPadding)) {
                Box(Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color(0xFF080D0F), Color(0xFF0B1417), Color(0xFF070B0D)))
                ))
                Column(Modifier.fillMaxSize()) {
                if (selectedTab !in setOf("خانه", "فرمانده")) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (selectedTab != "خانه") TextButton(onClick = { selectedTab = "خانه" }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("‹ بازگشت", color = Blue, fontSize = 11.sp) }
                        Text("✦", color = Green, fontSize = 29.sp, fontWeight = FontWeight.Black,
                            modifier = Modifier.width(44.dp), textAlign = TextAlign.Center)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("TENAXIS", color = Color(0xFFE8F4F1), fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 1.8.sp)
                            Text("OBSIDIAN  /  INTELLIGENCE TERMINAL", color = Green, fontSize = 8.sp, letterSpacing = 1.25.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("TENAXIS", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Surface(color = Color(0xFF10201F),
                                shape = RoundedCornerShape(20.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.38f))) {
                                Text(if (loading) "● در حال اسکن" else "● $selectedExchange",
                                    color = Gold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), fontSize = 9.sp)
                            }
                        }
                    }
                }

                when (selectedTab) {
                    "فرمانده" -> {
                        HopeCommanderScreen(
                            signals = rows,
                            onOpenMarket = { selectedTab = "بازار" },
                            onOpenChart = { selectedTab = "قدرت سیگنال" },
                            onOpenJournal = { selectedTab = "دفترچه" },
                            onOpenSettings = { selectedTab = "تنظیمات" },
                            backgroundMonitoring = backgroundMonitoring,
                            paperSnapshot = paperSnapshot,
                            scenarioScorecard = scenarioScorecard,
                            activeOutcomeRecords = outcomeSnapshot.records.filter { !it.closed },
                            isLoading = loading,
                            onRescan = { scope.launch { performScan() } },
                            onToggleBackground = {
                                val enabled = !backgroundMonitoring
                                if (!enabled && XtLiveTradingEngine.hasManagedSymbols(context)) {
                                    scanProgress = "پایش پس‌زمینه تا زمان بسته‌شدن پوزیشن‌های ثبت‌شده توسط TENAXIS متوقف نمی‌شود."
                                } else {
                                    val serviceIntent = Intent(context, HopeHunterMonitorService::class.java)
                                    if (enabled) {
                                        if (Build.VERSION.SDK_INT >= 33 &&
                                            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                            (context as? ComponentActivity)?.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 501)
                                        }
                                        serviceIntent.action = HopeHunterMonitorService.ACTION_START
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(serviceIntent)
                                        else context.startService(serviceIntent)
                                    } else {
                                        serviceIntent.action = HopeHunterMonitorService.ACTION_STOP
                                        context.startService(serviceIntent)
                                    }
                                    backgroundMonitoring = enabled
                                    appSettings.edit().putBoolean("background_monitoring", enabled).apply()
                                }
                            }
                        )
                    }
                    "خانه" -> {
                        HopeCommanderScreen(
                            signals = rows,
                            onOpenMarket = { selectedTab = "بازار" },
                            onOpenChart = { selectedTab = "قدرت سیگنال" },
                            onOpenJournal = { selectedTab = "دفترچه" },
                            onOpenSettings = { selectedTab = "تنظیمات" },
                            backgroundMonitoring = backgroundMonitoring,
                            paperSnapshot = paperSnapshot,
                            scenarioScorecard = scenarioScorecard,
                            activeOutcomeRecords = outcomeSnapshot.records.filter { !it.closed },
                            isLoading = loading,
                            onRescan = { scope.launch { performScan() } },
                            onToggleBackground = {
                                val enabled = !backgroundMonitoring
                                if (!enabled && XtLiveTradingEngine.hasManagedSymbols(context)) {
                                    scanProgress = "پایش پس‌زمینه تا زمان بسته‌شدن پوزیشن‌های ثبت‌شده توسط TENAXIS متوقف نمی‌شود."
                                } else {
                                    val serviceIntent = Intent(context, HopeHunterMonitorService::class.java)
                                    if (enabled) {
                                        if (Build.VERSION.SDK_INT >= 33 &&
                                            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                            (context as? ComponentActivity)?.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 501)
                                        }
                                        serviceIntent.action = HopeHunterMonitorService.ACTION_START
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(serviceIntent)
                                        else context.startService(serviceIntent)
                                    } else {
                                        serviceIntent.action = HopeHunterMonitorService.ACTION_STOP
                                        context.startService(serviceIntent)
                                    }
                                    backgroundMonitoring = enabled
                                    appSettings.edit().putBoolean("background_monitoring", enabled).apply()
                                }
                            }
                        )
                    }

                    "بازار" -> {
                        // One scroll owner for the complete market workspace. The previous
                        // fixed Column left the chart/timeframe controls outside the LazyColumn,
                        // so vertical gestures on the chart could not move the page.
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp),
                            contentPadding = PaddingValues(top = 2.dp, bottom = 18.dp)
                        ) {
                            item {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text("$selectedExchange • قراردادهای دائمی USDT", color = Blue, fontSize = 10.sp, modifier = Modifier.weight(1f))
                                    Text(rows.size.toString() + " نتیجه", color = Muted, fontSize = 10.sp)
                                }
                                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Blue)
                                Text(scanProgress, color = Muted, fontSize = 10.sp)
                            }
                            selectedSignal?.let { liveSignal ->
                                item {
                                    LiveMarketChartPanel(liveSignal) {
                                        selectedSymbol = liveSignal.symbol
                                        selectedTab = "قدرت سیگنال"
                                    }
                                }
                                item {
                                    Text("تایم‌فریم نمودار آنلاین", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        listOf("5" to "۵د", "15" to "۱۵د", "60" to "۱س", "240" to "۴س", "D" to "۱روز").forEach { (interval, label) ->
                                            FilterChip(
                                                selected = chartInterval == interval,
                                                onClick = { chartInterval = interval },
                                                label = { Text(label, fontSize = 9.sp) }
                                            )
                                        }
                                    }
                                }
                                item { ZoroNativeSignalChart(liveSignal, chartInterval) }
                            }
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    listOf("همه", "صعودی", "نزولی").forEach { option ->
                                        FilterChip(selected = filter == option, onClick = { filter = option }, label = { Text(option) })
                                    }
                                    Spacer(Modifier.weight(1f))
                                    TextButton(onClick = { scope.launch { performScan() } }, enabled = !loading) { Text("اسکن مجدد", color = Blue) }
                                }
                                error?.let { Text(it, color = Red, fontSize = 11.sp) }
                                if (loading && rows.isEmpty()) {
                                    Box(Modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = Blue)
                                    }
                                }
                            }
                            items(shown, key = { it.symbol }) { signal ->
                                SignalCard(signal, onSelect = { selectedSymbol = signal.symbol })
                            }
                        }
                    }

                    "قدرت سیگنال" -> {
                        SignalStrengthScreen(signals = rows, loading = loading, progress = scanProgress,
                            researchStats = researchStats,
                            onSelect = { symbol -> selectedSymbol = symbol },
                            onOpenJournal = { selectedTab = "دفترچه" },
                            onRescan = { scope.launch { performScan() } })
                    }

                    "عیب‌یابی" -> {
                        ZoroDiagnosticsScreen(context)
                    }

                    "دفترچه" -> {
                        SignalJournalScreen(
                            outcomeSnapshot, backtestSnapshot, backtestEnabled, backtestLoading, backtestStatus,
                            onToggleBacktest = { enabled ->
                                backtestEnabled = enabled
                                appSettings.edit().putBoolean("historical_backtest_enabled", enabled).apply()
                                if (!enabled) {
                                    backtestJob?.cancel()
                                    backtestJob = null
                                    backtestLoading = false
                                    backtestStatus = "بک‌تست غیرفعال شد."
                                } else backtestStatus = "بک‌تست فعال است؛ فقط با فشردن دکمه اجرا می‌شود."
                            },
                            onRunBacktest = {
                                if (!backtestEnabled) backtestStatus = "ابتدا بک‌تست را فعال کن."
                                
                                else if (rows.isEmpty()) backtestStatus = "ابتدا اسکن بازار را اجرا کن."
                                else if (backtestJob?.isActive != true) {
                                    backtestJob = scope.launch {
                                        backtestLoading = true
                                        backtestStatus = "در حال انتخاب بازه تاریخی تازه و دریافت تاریخچه چندتایم‌فریمی..."
                                        try {
                                            backtestSnapshot = WolfHistoricalBacktestEngine.run(
                                                context, rows.sortedByDescending { it.confidence }.take(8).map { it.symbol }
                                            )
                                            backtestStatus = "پایان آزمایش • ${backtestSnapshot.samples} نقطه • ${backtestSnapshot.durationMs / 1000} ثانیه"
                                        } catch (e: kotlinx.coroutines.CancellationException) {
                                            backtestStatus = "بک‌تست متوقف شد."
                                            throw e
                                        } catch (e: Exception) {
                                            backtestStatus = "بک‌تست کامل نشد: " + (e.message ?: e.javaClass.simpleName)
                                        } finally {
                                            backtestLoading = false
                                            backtestJob = null
                                        }
                                    }
                                }
                            },
                            onStopBacktest = {
                                backtestJob?.cancel()
                                backtestJob = null
                                backtestLoading = false
                                backtestStatus = "درخواست توقف ارسال شد."
                            }
                        )
                    }

                                        else -> {
                        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("مرکز کنترل TENAXIS", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Black)
                            Text("تنظیمات در سه فضای مستقل؛ اتصال و اجرای معامله، هوش و یادگیری، و پایش سیستم.",
                                color = Muted, fontSize = 11.sp, lineHeight = 17.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("اتصال", "هوش", "سیستم").forEach { section ->
                                    FilterChip(selected = settingsSection == section,
                                        onClick = { settingsSection = section },
                                        label = { Text(section, fontSize = 11.sp) })
                                }
                            }
                            when (settingsSection) {
                                "اتصال" -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    OutlinedButton(onClick = { selectedTab = "عیب‌یابی" }, modifier = Modifier.fillMaxWidth()) {
                                        Text("گزارش خطا و عیب‌یابی اتصال", color = Blue)
                                    }
                                    XtConnectionAndExecutionScreen(context, rows) {
                                        backgroundMonitoring = true
                                        appSettings.edit().putBoolean("background_monitoring", true).apply()
                                    }
                                    XtLiveManualExecutionPanel(context, rows)
                                }
                                "هوش" -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    HopeAnimatedBrainBanner()
                                    HopeLivingBrainPanel(context) { scanIntervalMinutes = it }
                                    ZoroLivingTraderBrainPanel(context)
                                    ZoroTraderResearchPanel(context, rows.map { it.symbol })
                                    ZoroTraderEvidenceCapturePanel(context)
                                }
                                else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Surface(color = Panel, shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text("پایش زنده بازار", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                                    Text(if (backgroundMonitoring) "سرویس پس‌زمینه فعال است" else "سرویس پس‌زمینه متوقف است",
                                                        color = if (backgroundMonitoring) Green else Muted, fontSize = 11.sp)
                                                }
                                                Switch(checked = backgroundMonitoring, onCheckedChange = { enabled ->
                                                    if (!enabled && XtLiveTradingEngine.hasManagedSymbols(context)) {
                                                        scanProgress = "پایش پس‌زمینه تا زمان بسته‌شدن پوزیشن‌های ثبت‌شده توسط TENAXIS متوقف نمی‌شود."
                                                    } else {
                                                        val serviceIntent = Intent(context, HopeHunterMonitorService::class.java)
                                                        if (enabled) {
                                                            if (Build.VERSION.SDK_INT >= 33 &&
                                                                context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                                                (context as? ComponentActivity)?.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 501)
                                                            }
                                                            serviceIntent.action = HopeHunterMonitorService.ACTION_START
                                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(serviceIntent)
                                                            else context.startService(serviceIntent)
                                                        } else {
                                                            serviceIntent.action = HopeHunterMonitorService.ACTION_STOP
                                                            context.startService(serviceIntent)
                                                        }
                                                        backgroundMonitoring = enabled
                                                        appSettings.edit().putBoolean("background_monitoring", enabled).apply()
                                                    }
                                                })
                                            }
                                            Text("پایش پس‌زمینه داده‌های بازار و معاملات ثبت‌شده را بررسی می‌کند. اجرای پیوسته به اینترنت، مجوز اعلان و تنظیمات باتری گوشی وابسته است.",
                                                color = Muted, fontSize = 11.sp, lineHeight = 17.sp)
                                        }
                                    }
                                    Surface(color = Panel, shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text("تنظیمات اسکن", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                            Text("فاصله مکث پس از پایان هر دور اسکن", color = Muted, fontSize = 11.sp)
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                listOf(1, 3, 5, 10).forEach { minutes ->
                                                    FilterChip(selected = scanIntervalMinutes == minutes,
                                                        onClick = {
                                                            scanIntervalMinutes = minutes
                                                            appSettings.edit().putInt("scan_interval_minutes", minutes).apply()
                                                        }, label = { Text("$minutes دقیقه", fontSize = 10.sp) })
                                                }
                                            }
                                            Text("زمان خود اسکن و محدودیت نرخ API به این فاصله اضافه می‌شود.",
                                                color = Muted, fontSize = 10.sp)
                                            Text("بازار: XT USDT-M Futures • تایم‌فریم‌ها: ۵د، ۱۵د، ۱س، ۴س و زمینه روزانه",
                                                color = Blue, fontSize = 11.sp)
                                            Text("سازنده: amir arsalan samsami", color = Gold, fontSize = 11.sp)
                                        }
                                    }
                                    Text("برای پایداری بیشتر در گوشی سامسونگ: تنظیمات ← برنامه‌ها ← TENAXIS ← باتری ← بدون محدودیت. این تنظیم تضمین اجرای ۲۴ ساعته نیست.",
                                        color = Muted, fontSize = 10.sp, lineHeight = 16.sp)
                                }
                            }
                        }
                    }
                }
            }
            }
        }


    }
}

@Composable
private fun HopeAnimatedBrainBanner() {
    val transition = rememberInfiniteTransition(label = "hope-brain-pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.35f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "brain-glow"
    )
    Surface(
        color = Color(0xFF090A09), shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("هسته عصبی", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
            Canvas(Modifier.fillMaxWidth().height(142.dp)) {
                val points = listOf(
                    0.18f to 0.48f, 0.27f to 0.25f, 0.38f to 0.18f, 0.48f to 0.30f,
                    0.52f to 0.30f, 0.62f to 0.18f, 0.73f to 0.25f, 0.82f to 0.48f,
                    0.70f to 0.68f, 0.61f to 0.82f, 0.50f to 0.72f, 0.39f to 0.82f,
                    0.30f to 0.68f, 0.43f to 0.48f, 0.57f to 0.48f, 0.50f to 0.56f
                )
                val links = listOf(
                    0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 5, 5 to 6, 6 to 7,
                    7 to 8, 8 to 9, 9 to 10, 10 to 11, 11 to 12, 12 to 0,
                    1 to 13, 3 to 13, 4 to 14, 6 to 14, 13 to 15, 14 to 15,
                    0 to 13, 7 to 14, 2 to 13, 5 to 14, 10 to 13, 10 to 14
                )
                fun point(index: Int) = Offset(points[index].first * size.width, points[index].second * size.height)
                links.forEachIndexed { index, pair ->
                    val alpha = (0.18f + pulse * (0.42f + (index % 4) * 0.08f)).coerceIn(0f, 0.95f)
                    drawLine(Gold.copy(alpha = alpha), point(pair.first), point(pair.second), 1.4f)
                }
                points.forEachIndexed { index, p ->
                    val radius = if (index == 15) 5.5f else 2.8f + pulse * (index % 3) * 0.55f
                    drawCircle(if (index % 3 == 0) Color(0xFF70DCC8) else Gold,
                        radius, Offset(p.first * size.width, p.second * size.height),
                        alpha = (0.45f + pulse * 0.5f).coerceIn(0f, 1f))
                }
                drawCircle(Gold.copy(alpha = 0.10f + pulse * 0.10f), size.minDimension * 0.34f,
                    Offset(size.width * 0.5f, size.height * 0.5f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2f))
            }
            Text("مغز هوشمند در حال پایش • تحلیل، پیش‌بینی و ارزیابی", color = Muted, fontSize = 10.sp)
        }
    }
}

private fun iranDateTime(timestamp: Long): String {
    val formatter = SimpleDateFormat("yyyy/MM/dd  HH:mm:ss", Locale.US)
    formatter.timeZone = java.util.TimeZone.getTimeZone("Asia/Tehran")
    return formatter.format(Date(timestamp)) + "  (ایران)"
}

@Composable
internal fun ActiveCommandSignals(
    records: List<WolfSignalOutcomeJournal.Record>,
    onOpenJournal: () -> Unit
) {
    Surface(color = Color(0xFF102033), shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.38f)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("سیگنال‌های فعال فرماندهی", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(records.size.toString() + " فعال", color = Gold, fontSize = 10.sp)
            }
            Text("سیگنال با برخورد به اولین حد سود یا حد ضرر فوراً به دفترچه منتقل می‌شود؛ اگر هیچ‌کدام رخ ندهد تا پایان اعتبار ۱۵ دقیقه‌ای فعال می‌ماند.", color = Muted, fontSize = 9.sp, lineHeight = 14.sp)
            if (records.isEmpty()) {
                Text("در حال حاضر سیگنال معتبر فعالی وجود ندارد؛ با دور بعدی اسکن دوباره بررسی می‌شود.", color = Muted, fontSize = 10.sp)
            } else {
                records.take(8).forEach { record ->
                    val tint = if (record.side == "LONG_BIAS") Green else Red
                    Surface(color = Panel, shape = RoundedCornerShape(11.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(record.symbol, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Text(if (record.side == "LONG_BIAS") "LONG" else "SHORT", color = tint, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                Text(" • " + record.timeframe, color = Muted, fontSize = 9.sp)
                            }
                            Text("ورود سیگنال: " + iranDateTime(record.created), color = Blue, fontSize = 9.sp)
                            Text("اعتبار تا: " + iranDateTime(record.expiresAt), color = Muted, fontSize = 9.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                SmallStat("ورود", formatPrice(record.entry), Blue)
                                SmallStat("حد ضرر", formatPrice(record.stop), Red)
                                SmallStat("TP1", formatPrice(record.tp1), Green)
                            }
                            Text("قدرت تحلیلی: " + record.confidence + "% • وضعیت: " + WolfSignalOutcomeJournal.statusLabel(record.status), color = Muted, fontSize = 9.sp)
                        }
                    }
                }
            }
            TextButton(onClick = onOpenJournal, modifier = Modifier.align(Alignment.End)) { Text("مشاهده دفترچه کامل ←", color = Blue) }
        }
    }
}

@Composable
private fun SignalStrengthScreen(
    signals: List<MarketSignal>, loading: Boolean, progress: String,
    researchStats: WolfMarketDataStore.Stats,
    onSelect: (String) -> Unit, onOpenJournal: () -> Unit, onRescan: () -> Unit
) {
    var strengthFilter by remember { mutableStateOf("همه") }
    val directional = signals.filter { it.direction == "LONG_BIAS" || it.direction == "SHORT_BIAS" }
    val visible = when (strengthFilter) {
        "صعودی" -> directional.filter { it.direction == "LONG_BIAS" }
        "نزولی" -> directional.filter { it.direction == "SHORT_BIAS" }
        "قوی" -> directional.filter { it.confidence >= 75 }
        else -> signals
    }.sortedWith(compareByDescending<MarketSignal> { it.confidence }.thenByDescending { it.score })
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp), contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Surface(color = Panel, shape = RoundedCornerShape(17.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.45f)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("مرکز هوشمندی سیگنال", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("رتبه‌بندی زنده فرصت‌ها بر اساس هم‌جهتی تایم‌فریم‌ها، قدرت روند، حجم، ساختار بازار و امتیاز مدل عصبی", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                    if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Gold)
                    Text(progress, color = Muted, fontSize = 9.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        MetricCard("کل نمادها", signals.size.toString(), Modifier.weight(1f))
                        MetricCard("LONG", directional.count { it.direction == "LONG_BIAS" }.toString(), Modifier.weight(1f), Green)
                        MetricCard("SHORT", directional.count { it.direction == "SHORT_BIAS" }.toString(), Modifier.weight(1f), Red)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Button(onClick = onRescan, enabled = !loading, modifier = Modifier.weight(1f)) { Text("اسکن بازار") }
                        OutlinedButton(onClick = onOpenJournal, modifier = Modifier.weight(1f)) { Text("دفترچه سیگنال‌ها") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("همه", "صعودی", "نزولی", "قوی").forEach { option ->
                            FilterChip(selected = strengthFilter == option, onClick = { strengthFilter = option }, label = { Text(option, fontSize = 10.sp) })
                        }
                    }
                    Text("سیگنال قوی: قدرت ۷۵٪ به بالا؛ این امتیاز تضمین سود یا احتمال قطعی موفقیت نیست.", color = Gold, fontSize = 9.sp)
                    val model = WolfPretrainedEnsemble.status()
                    Text(
                        "مغز داده: ${if (researchStats.imported) researchStats.corpusRows.toString() + " ردیف واقعی در پایگاه محلی" else "پایگاه تاریخی آماده نیست؛ " + researchStats.corpusRows + " ردیف موجود"} • کندل زنده ذخیره‌شده: ${researchStats.liveCandles} • سوابق تحلیل: ${researchStats.signalSnapshots}",
                        color = Muted, fontSize = 9.sp, lineHeight = 14.sp
                    )
                    Text(
                        "شبکه عصبی: ${if (model.loaded) model.members.toString() + " مدل بارگذاری‌شده" else "مدل بارگذاری نشده"} • نمونه آموزش: ${model.samples} • ${if (model.loaded) "رأی پژوهشی مستقل در کارت‌ها قابل مشاهده است" else "رأی مدل در دسترس نیست"} • اثر بر رتبه‌بندی اصلی: ${if (model.validatedForScoring) "مجاز" else "غیرفعال تا اعتبارسنجی"}",
                        color = if (model.validatedForScoring) Green else Gold, fontSize = 9.sp, lineHeight = 14.sp
                    )
                    researchStats.error?.let { Text("وضعیت پایگاه داده: $it", color = Red, fontSize = 9.sp) }
                }
            }
        }
        if (visible.isEmpty()) item { Text(if (loading) "در حال دریافت داده‌های بازار..." else "در این فیلتر هنوز سیگنالی وجود ندارد. اسکن بازار را اجرا کن.", color = Muted, fontSize = 11.sp) }
        else items(visible, key = { it.symbol }) { signal -> SignalCard(signal, onSelect = { onSelect(signal.symbol) }) }
        item { Text("ابزارها: فیلتر LONG/SHORT، اجماع چندتحلیلی، تحلیل چندتایم‌فریمی، نظر مستقل شبکه عصبی، اهداف پلکانی TP1/TP2/TP3، حد ضرر تطبیقی، اهرم پیشنهادی و ژورنال نتایج.", color = Muted, fontSize = 9.sp, lineHeight = 14.sp) }
    }
}

@Composable
private fun SignalJournalScreen(
    snapshot: WolfSignalOutcomeJournal.Snapshot,
    backtest: WolfHistoricalBacktestEngine.Snapshot,
    backtestEnabled: Boolean,
    backtestLoading: Boolean,
    backtestStatus: String,
    onToggleBacktest: (Boolean) -> Unit,
    onRunBacktest: () -> Unit,
    onStopBacktest: () -> Unit
) {
    var filter by remember { mutableStateOf("همه") }
    val visible = when (filter) {
        "باز" -> snapshot.records.filter { !it.closed }
        "بسته" -> snapshot.records.filter { it.closed }
        else -> snapshot.records
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 14.dp),
        contentPadding = PaddingValues(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            val modelStatus = WolfPretrainedEnsemble.status()
            Surface(
                color = Color(0xFF0E0C08),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.72f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("آزمایشگاه عملکرد", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                    Text("مرکز گزارش و ارزیابی عملکرد", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Black)
                    Text("آمار زیر از سوابق ثبت‌شده روی همین دستگاه و آخرین اجرای بک‌تست خوانده می‌شود؛ هیچ داده نمایشی یا سود فرضی به‌عنوان نتیجه واقعی درج نمی‌شود.", color = Muted, fontSize = 10.sp, lineHeight = 16.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SmallStat("کل سوابق", snapshot.total.toString(), Gold)
                        SmallStat("نرخ برد", String.format(Locale.US, "%.1f%%", snapshot.winRate), Green)
                        SmallStat("بازده ثبت‌شده", String.format(Locale.US, "%+.2f%%", snapshot.totalPnlPct), if (snapshot.totalPnlPct >= 0) Green else Red)
                    }
                    Divider(color = Gold.copy(alpha = 0.24f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("وضعیت شبکه عصبی", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(
                                if (modelStatus.validatedForScoring) "اعتبارسنجی زمانی تأیید شده؛ رأی مدل مجاز است."
                                else "مدل بارگذاری‌شده تا عبور از اعتبارسنجی زمانی فقط پژوهشی است و در صدور سیگنال زنده دخالت ندارد.",
                                color = if (modelStatus.validatedForScoring) Green else Gold,
                                fontSize = 9.sp, lineHeight = 14.sp
                            )
                            Text("مدل‌های بارگذاری‌شده: ${modelStatus.members} از ۱۰  •  نمونه‌های آموزش گزارش‌شده: ${modelStatus.samples}", color = Muted, fontSize = 9.sp)
                        }
                        Surface(
                            color = if (modelStatus.validatedForScoring) Color(0xFF12351F) else Color(0xFF382A0B),
                            shape = RoundedCornerShape(30.dp)
                        ) {
                            Text(
                                if (modelStatus.validatedForScoring) "معتبر" else "پژوهشی",
                                color = if (modelStatus.validatedForScoring) Green else Gold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                fontSize = 10.sp, fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
        item {
            Surface(
                color = Color(0xFF15120B), shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("آزمایشگاه بک‌تست تاریخی", color = Gold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("تایم‌فریم را موتور تحلیل انتخاب می‌کند. شبکه عصبی مستقل از شرط تأیید سیگنال زنده در داده تاریخی ارزیابی می‌شود؛ تا زمان عبور از اعتبارسنجی، نتیجه آن فقط پژوهشی است و اجازه صدور سیگنال زنده ندارد. نمونه‌گیری زمانی به‌صورت یکنواخت و قابل تکرار انجام می‌شود.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (backtestEnabled) "بک‌تست فعال" else "بک‌تست خاموش", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("فقط با لمس دکمه اجرا می‌شود؛ خاموش‌کردن، اجرا را متوقف می‌کند.", color = Muted, fontSize = 9.sp)
                        }
                        Switch(checked = backtestEnabled, onCheckedChange = onToggleBacktest)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onRunBacktest, enabled = backtestEnabled && !backtestLoading,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black)
                        ) { Text(if (backtestLoading) "در حال آزمایش..." else "اجرای بک‌تست") }
                        OutlinedButton(onClick = onStopBacktest, enabled = backtestLoading) {
                            Text("توقف", color = Red)
                        }
                    }
                    Text(backtestStatus, color = if (backtestLoading) Gold else Muted, fontSize = 10.sp, lineHeight = 15.sp)
                    if (backtest.completedAt > 0L) {
                        Divider(color = Gold.copy(alpha = 0.22f))
                        Text("آخرین نتیجه • ${WolfHistoricalBacktestEngine.formatTime(backtest.completedAt)} • مدت: ${backtest.durationMs / 1000} ثانیه", color = Color.White, fontSize = 10.sp)
                        Text("نمادها: ${backtest.symbols.joinToString("، ")} • نقاط ارزیابی: ${backtest.samples} • توافق: ${backtest.agreements} • اختلاف: ${backtest.disagreements}", color = Muted, fontSize = 9.sp)
                        Text("مقایسه جداگانه دو موتور و روش توافقی", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        val winner = when {
                            backtest.technical.trades < 30 || backtest.neural.trades < 30 -> "نمونه معاملات برای انتخاب برنده کافی نیست؛ حداقل ۳۰ معامله برای هر موتور لازم است."
                            backtest.technical.netReturnPct > backtest.neural.netReturnPct -> "در این نمونه: سیستم تکنیکال بازده بیشتری داشت"
                            backtest.neural.netReturnPct > backtest.technical.netReturnPct -> "در این نمونه: شبکه عصبی بازده بیشتری داشت"
                            else -> "بازده دو موتور در این نمونه برابر بود"
                        }
                        Text(winner, color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        BacktestStrategyRow("سیستم تحلیل تکنیکال", backtest.technical)
                        BacktestStrategyRow("شبکه عصبی", backtest.neural)
                        BacktestStrategyRow("فقط سیگنال‌های مورد توافق", backtest.agreement)
                        Text("بازه کندل‌های دریافت‌شده: ${if (backtest.sampleWindowStart > 0L) WolfHistoricalBacktestEngine.formatTime(backtest.sampleWindowStart) else "—"} تا ${if (backtest.sampleWindowEnd > 0L) WolfHistoricalBacktestEngine.formatTime(backtest.sampleWindowEnd) else "—"}", color = Muted, fontSize = 9.sp)
                        if (backtest.errors.isNotEmpty()) Text("خطاهای دریافت: ${backtest.errors.joinToString(" | ")}", color = Red, fontSize = 9.sp)
                    }
                    Text("بک‌تست پژوهشی است، نه تضمین سود. نمونه‌ها در طول زمان پخش شده‌اند و مقایسه سه روش فقط وقتی معتبر تلقی می‌شود که هر موتور دست‌کم ۳۰ معامله داشته باشد. هر موتور با سرمایه اولیه ۱۰ USDT و ترکیب سود/زیان روی ۱۰٪ موجودی به‌عنوان مارجین هر معامله شبیه‌سازی می‌شود. ورود و خروج بازار با کارمزد Taker استاندارد XT در سطح VIP 0 (هر سمت ۰٫۰۶٪، رفت‌وبرگشت ۰٫۱۲٪ ارزش اسمی)، لغزش فرضی ۰٫۰۲٪ در هر سمت و فاندینگ تخمینی ۰٫۰۱٪ به‌ازای هر ۸ ساعت لحاظ شده است؛ نرخ واقعی فاندینگ و سطح VIP حساب متغیر است و باید جداگانه با داده تاریخی دقیق جایگزین شود. شبکه عصبی در این بخش مستقل ارزیابی می‌شود، اما تا عبور از اعتبارسنجی زمانی همچنان از سیگنال زنده کنار گذاشته می‌ماند.", color = Muted, fontSize = 9.sp, lineHeight = 14.sp)
                }
            }
        }
        item {
            Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("دفترچه سوابق سیگنال‌ها", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("زمان ورود و خروج با ساعت ایران ثبت می‌شود. برخورد به حد سود/ضرر یا پایان اعتبار ۱۵ دقیقه‌ای، سیگنال را به دفترچه منتقل می‌کند و سوابق قابل مشاهده می‌مانند. اطلاعات فقط روی همین گوشی نگهداری می‌شود.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SmallStat("کل سیگنال‌ها", snapshot.total.toString(), Blue)
                        SmallStat("باز", snapshot.active.toString(), Gold)
                        SmallStat("TP1", snapshot.tp1.toString(), Green)
                        SmallStat("SL", snapshot.stopped.toString(), Red)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SmallStat("نرخ برد", String.format(Locale.US, "%.1f%%", snapshot.winRate), Green)
                        SmallStat("بازده تخمینی کل", String.format(Locale.US, "%+.2f%%", snapshot.totalPnlPct), if (snapshot.totalPnlPct >= 0) Green else Red)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SmallStat("میانگین برد", String.format(Locale.US, "%+.2f%%", snapshot.averageWinPct), Green)
                        SmallStat("میانگین باخت", String.format(Locale.US, "%+.2f%%", snapshot.averageLossPct), Red)
                    }
                    snapshot.bestRecord?.let { best ->
                        Text("بیشترین بازده: " + best.symbol + " • " + (if (best.side == "LONG_BIAS") "LONG" else "SHORT") +
                            " • " + String.format(Locale.US, "%+.2f%%", best.pnlPct), color = Green, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf("همه", "باز", "بسته").forEach { option ->
                            FilterChip(selected = filter == option, onClick = { filter = option }, label = { Text(option) })
                        }
                    }
                    Text("نمایش " + visible.size + " مورد از حداکثر ۵۰۰۰ رکورد اخیر", color = Muted, fontSize = 9.sp)
                }
            }
        }
        if (visible.isEmpty()) {
            item { Text("هنوز سیگنال جهت‌داری ثبت نشده است. با ادامه اسکن خودکار، سیگنال‌ها اینجا ذخیره می‌شوند.", color = Muted, fontSize = 11.sp) }
        } else {
            items(visible, key = { it.created.toString() + "_" + it.symbol }) { record ->
                val tint = if (record.side == "LONG_BIAS") Green else Red
                val date = iranDateTime(record.created)
                Surface(color = Panel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(record.symbol, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                            Text(if (record.side == "LONG_BIAS") "LONG" else "SHORT", color = tint, fontWeight = FontWeight.Black, fontSize = 16.sp)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(date, color = Muted, fontSize = 9.sp)
                            Text(WolfSignalOutcomeJournal.statusLabel(record.status), color = when(record.status) {
                                "TP1" -> Green
                                "SL" -> Red
                                "EXPIRED" -> Muted
                                else -> Gold
                            }, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SmallStat("ورود", formatPrice(record.entry), Blue)
                            SmallStat("حد ضرر", formatPrice(record.stop), Red)
                            SmallStat("TP1", formatPrice(record.tp1), Green)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SmallStat("قدرت سیگنال", record.confidence.toString() + "%", tint)
                            SmallStat("تایم‌فریم", record.timeframe, Blue)
                        }
                        Text("امتیاز: " + record.score + " • احتمال صعود مدل: " + record.neuralScore + "% • اهرم پیشنهادی: " + record.leverage + "x • تغییر ۲۴ساعت: " + String.format(Locale.US, "%.2f%%", record.change), color = Muted, fontSize = 9.sp)
                        if (record.closed) {
                            Text("قیمت خروج: " + formatPrice(record.exitPrice) + " • بازده تخمینی با اهرم: " +
                                String.format(Locale.US, "%+.2f%%", record.pnlPct), color = if (record.pnlPct >= 0) Green else Red,
                                fontWeight = FontWeight.Bold, fontSize = 10.sp)
                            Text("زمان بسته‌شدن: " + iranDateTime(record.closedAt), color = Muted, fontSize = 9.sp)
                        }
                        if (record.reason.isNotBlank()) Text(record.reason, color = Muted, fontSize = 9.sp, maxLines = 3)
                    }
                }
            }
        }
        item { Text("سود/ضرر بر اساس قیمت عمومی و اهرم پیشنهادی به‌صورت تخمینی محاسبه می‌شود؛ کارمزد، فاندینگ، لغزش قیمت و اجرای سفارش واقعی لحاظ نشده‌اند. مدل کوچک داخلی پس از بسته‌شدن سیگنال‌ها به‌طور خودکار از نتایج برچسب‌دار یاد می‌گیرد.", color = Muted, fontSize = 9.sp, lineHeight = 14.sp) }
    }
}

@Composable
private fun BacktestStrategyRow(title: String, stats: WolfHistoricalBacktestEngine.StrategyStats) {
    Surface(color = Color(0xFF0D0D0D), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("معامله: ${stats.trades}", color = Muted, fontSize = 9.sp)
                Text("برد: ${stats.wins}", color = Green, fontSize = 9.sp)
                Text("باخت: ${stats.losses}", color = Red, fontSize = 9.sp)
                Text("نرخ برد: ${String.format(Locale.US, "%.1f", stats.winRate)}٪", color = Color.White, fontSize = 9.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("موجودی نهایی از ۱۰$: ${String.format(Locale.US, "%.4f", stats.endingBalanceUsdt)} USDT", color = if (stats.endingBalanceUsdt >= 10.0) Green else Red, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("بازده: ${String.format(Locale.US, "%+.2f", stats.netReturnPct)}٪", color = if (stats.netReturnPct >= 0) Green else Red, fontSize = 9.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("کارمزد پرداختی: ${String.format(Locale.US, "%.4f", stats.feesPaidUsdt)} USDT", color = Gold, fontSize = 9.sp)
                Text("فاندینگ تخمینی: ${String.format(Locale.US, "%.4f", stats.estimatedFundingUsdt)} USDT", color = Muted, fontSize = 9.sp)
                Text("PF: ${String.format(Locale.US, "%.2f", stats.profitFactor)}", color = Muted, fontSize = 9.sp)
            }
            Text("افت سرمایه: ${String.format(Locale.US, "%.1f", stats.maxDrawdownPct)}٪", color = Red, fontSize = 9.sp)
        }
    }
}

@Composable
private fun MetricCard(title: String, value: String, modifier: Modifier, valueColor: Color = Color.White) {
    Surface(modifier = modifier, color = Panel, shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.padding(10.dp)) {
            Text(value, color = valueColor, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text(title, color = Muted, fontSize = 9.sp, lineHeight = 12.sp)
        }
    }
}

@Composable
private fun SignalCard(item: MarketSignal, onSelect: () -> Unit = {}) {
    var expanded by remember(item.symbol) { mutableStateOf(false) }
    val structureAudit = remember(item.symbol, item.candles) { WolfMarketStructureAudit.analyze(item.candles) }
    val tint = when (item.direction) {
        "LONG_BIAS" -> Green
        "SHORT_BIAS" -> Red
        else -> Muted
    }
    val label = when (item.direction) {
        "LONG_BIAS" -> "LONG"
        "SHORT_BIAS" -> "SHORT"
        else -> "NO TRADE"
    }
    Surface(color = Color(0xFF121212), shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF5A4729)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item.symbol, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = onSelect, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                    Text("جزئیات", color = Blue, fontSize = 10.sp)
                }
                Surface(color = tint.copy(alpha = .15f), shape = RoundedCornerShape(20.dp)) {
                    Text(label, color = tint, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("تحلیل چندتایم‌فریمی: " + item.timeframeCoverage + "  |  تایم‌فریم پیشنهادی معامله: " + item.tradeTimeframe + "  |  " + item.signalTier, color = Blue, fontSize = 10.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SmallStat("قیمت", formatPrice(item.price))
                SmallStat("تغییر ۲۴ساعت", String.format(Locale.US, "%.2f%%", item.change), if (item.change >= 0) Green else Red)
                SmallStat("RSI", String.format(Locale.US, "%.1f", item.rsi))
                SmallStat("امتیاز خام", item.score.toString())
                SmallStat("احتمال صعود مدل (P↑)", item.neuralScore.toString() + "/100")
            }
            val neuralValidated = WolfPretrainedEnsemble.status().validatedForScoring
            val neuralTint = when (item.neuralDirection) {
                "LONG_BIAS" -> Green
                "SHORT_BIAS" -> Red
                else -> Gold
            }
            val neuralOpinion = when {
                item.neuralDirection == "LONG_BIAS" -> "نظر مستقل شبکه: صعودی • LONG"
                item.neuralDirection == "SHORT_BIAS" -> "نظر مستقل شبکه: نزولی • SHORT"
                else -> "نظر مستقل شبکه: خنثی • بدون جهت"
            }
            val neuralStrength = maxOf(item.neuralScore, 100 - item.neuralScore)
            Surface(
                color = Color(0xFF17130A),
                shape = RoundedCornerShape(13.dp),
                border = androidx.compose.foundation.BorderStroke(1.4.dp, Gold.copy(alpha = 0.62f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("نظر مستقل شبکه عصبی", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                        Surface(
                            color = if (neuralValidated) Color(0xFF12351F) else Color(0xFF382A0B),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text(
                                if (neuralValidated) "اعتبارسنجی‌شده" else "رأی فعال • پژوهشی",
                                color = if (neuralValidated) Green else Gold,
                                fontSize = 9.sp,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("پیش‌بینی مدل", color = Muted, fontSize = 9.sp)
                            Text(neuralOpinion, color = neuralTint, fontSize = 16.sp, fontWeight = FontWeight.Black)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(if (neuralValidated && item.neuralDirection != "NEUTRAL") "قدرت جهت مدل" else "قدرت جهت مدل", color = Muted, fontSize = 9.sp)
                            Text(
                                if (item.neuralDirection != "NEUTRAL") "$neuralStrength٪ خام" else "خنثی",
                                color = neuralTint, fontSize = 15.sp, fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        "منبع: " + item.neuralModelSource +
                            (if (neuralValidated && item.neuralDirection != "NEUTRAL") " • احتمال صعود مدل (P↑): ${item.neuralScore}/100" else ""),
                        color = Muted, fontSize = 9.sp
                    )
                    Text(
                        if (item.neuralOutOfDistribution)
                            "هشدار تعمیم: ورودی خارج از توزیع آموزش یا آمار نامعتبر • فاصله استاندارد: " +
                                (if (item.neuralInputDistance.isFinite()) String.format(Locale.US, "%.2fσ", item.neuralInputDistance) else "ناموجود") +
                                " • تصمیم اجرایی: توقف"
                        else
                            "ممیزی دامنه ورودی: در محدوده آماری آموزش • فاصله استاندارد: ${String.format(Locale.US, "%.2fσ", item.neuralInputDistance)}",
                        color = if (item.neuralOutOfDistribution) Red else Green,
                        fontSize = 9.sp, lineHeight = 13.sp
                    )
                    Text(
                        if (item.deepNeuralSuccessProbability != null)
                            "شبکه زمینه‌ای ۱۳ ویژگی (خبر، احساسات، فاندینگ، جریان/دفتر سفارش و تکنیکال): احتمال موفقیت سمت عصبی ${String.format(Locale.US, "%.1f", item.deepNeuralSuccessProbability * 100.0)}٪ • سوابق یادگیری ${item.deepNeuralReviewedSamples}"
                        else
                            "شبکه چنددامنه ۳۶ ویژگی در حال یادگیری از نتایج ثبت‌شده است • سوابق ${item.deepNeuralReviewedSamples}",
                        color = Gold, fontSize = 9.sp, lineHeight = 13.sp
                    )
                    if (item.neuralMemberVotes.isNotEmpty()) {
                        val uncertainty = item.neuralUncertainty
                        Text(
                            "ممیزی توافق شبکه‌ها: ${uncertainty.upVotes} صعودی / ${uncertainty.downVotes} نزولی / ${uncertainty.neutralVotes} خنثی • توافق جهت‌دار ${String.format(Locale.US, "%.0f", uncertainty.agreementRatio * 100.0)}٪",
                            color = if (uncertainty.highDisagreement) Gold else Muted, fontSize = 9.sp
                        )
                        Text(
                            "پراکندگی ${String.format(Locale.US, "%.3f", uncertainty.standardDeviation)} • آنتروپی ${String.format(Locale.US, "%.0f", uncertainty.normalizedEntropy * 100.0)}٪ • ${uncertainty.assessment}",
                            color = if (uncertainty.highDisagreement) Gold else Muted, fontSize = 9.sp
                        )
                        Text("خروجی خام ده شبکه عصبی (امتیاز داخلی، نه احتمال برد):", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(item.neuralMemberVotes.joinToString("  •  "), color = Muted, fontSize = 8.sp, lineHeight = 13.sp)
                    }
                    Divider(color = Gold.copy(alpha = 0.22f))
                    Text(
                        "جهت تحلیل تکنیکال (فقط داده زمینه‌ای): " + (if (item.technicalDirection == "LONG_BIAS") "صعودی LONG" else if (item.technicalDirection == "SHORT_BIAS") "نزولی SHORT" else "خنثی"),
                        color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        "تصمیم فرمانده عصبی: " + item.agreementStatus,
                        color = if (item.agreementStatus.contains("توافق") || item.agreementStatus.contains("تأیید مستقل")) Green else Gold,
                        fontSize = 9.sp, lineHeight = 14.sp
                    )
                    if (!neuralValidated) {
                        Text(
                            "رأی این مدل هنوز پژوهشی است و به‌تنهایی مجوز معامله نمی‌دهد. تصمیم سیستم جداگانه نمایش داده شده و سفارش فقط با عبور از کنترل‌های ریسک و تأیید لازم امکان‌پذیر است.",
                            color = Gold, fontSize = 9.sp, lineHeight = 14.sp
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("قدرت سیگنال", color = Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                Text(String.format(Locale.US, "%d%%", item.confidence), color = tint, fontSize = 16.sp, fontWeight = FontWeight.Black)
            }
            LinearProgressIndicator(
                progress = { item.confidence / 100f },
                modifier = Modifier.fillMaxWidth().height(5.dp),
                color = tint, trackColor = Color(0xFF3A3020)
            )
            if (item.direction != "NEUTRAL") {
                Spacer(Modifier.height(8.dp))
                Surface(color = Color(0xFF1B1710), shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF355848)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("ENTRY: " + formatPrice(item.entry) + "   |   SMART LEVERAGE: " + item.leverage + "x", color = Blue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SmallStat("حد ضرر", formatPrice(item.stop), Red)
                            SmallStat("TP1 • 1R", formatPrice(item.tp1), Green)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SmallStat("TP2 • 2R", formatPrice(item.tp2), Green)
                            SmallStat("TP3 • 3R / ساختاری", formatPrice(item.tp3), Gold)
                        }
                        val riskDistance = abs(item.entry - item.stop)
                        val riskPct = if (item.entry > 0.0) riskDistance / item.entry * 100.0 else 0.0
                        val rr1 = if (riskDistance > 0.0) abs(item.tp1 - item.entry) / riskDistance else 0.0
                        val rr2 = if (riskDistance > 0.0) abs(item.tp2 - item.entry) / riskDistance else 0.0
                        val rr3 = if (riskDistance > 0.0) abs(item.tp3 - item.entry) / riskDistance else 0.0
                        Divider(color = Gold.copy(alpha = 0.22f))
                        Text(
                            "ممیزی ریسک معامله • فاصله استاپ ${String.format(Locale.US, "%.2f", riskPct)}٪ از ورود",
                            color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SmallStat("بازده/ریسک TP1", String.format(Locale.US, "%.2fR", rr1), Green)
                            SmallStat("TP2", String.format(Locale.US, "%.2fR", rr2), Green)
                            SmallStat("TP3", String.format(Locale.US, "%.2fR", rr3), Gold)
                        }
                        Text(
                            "این نسبت‌ها از قیمت‌های واقعی همین سیگنال محاسبه شده‌اند؛ کارمزد، فاندینگ، لغزش و اندازه قرارداد در آن‌ها لحاظ نشده و سود خالص محسوب نمی‌شوند.",
                            color = Muted, fontSize = 9.sp, lineHeight = 13.sp
                        )
                        Text("سه پله هدف بر اساس فاصله ریسک: ۱R، ۲R و ۳R؛ هدف سوم در صورت وجود مانع ساختاری معتبر نزدیک، با آن تطبیق داده می‌شود. برخورد قیمت تضمین‌شده نیست.", color = Muted, fontSize = 9.sp)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(item.reason, color = Muted, fontSize = 10.sp)
            TextButton(onClick = { expanded = !expanded }, contentPadding = PaddingValues(0.dp)) {
                Text(if (expanded) "بستن جزئیات تحلیل ▲" else "مشاهده شاخص‌های پیشرفته ▼", color = Blue, fontSize = 10.sp)
            }
            if (expanded) {
                Surface(color = Color(0xFF19150B), shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.22f)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("چارت حرفه‌ای و نقشه تحلیل HOPE", color = Gold, fontWeight = FontWeight.Black, fontSize = 13.sp)
                        SignalLevelsChart(item)
                        Text("جزئیات تحلیل تکنیکال • تایم‌فریم منتخب " + item.tradeTimeframe, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SmallStat("EMA 9", formatPrice(item.technical.ema9))
                            SmallStat("EMA 20", formatPrice(item.technical.ema20))
                            SmallStat("EMA 50", formatPrice(item.technical.ema50))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SmallStat("EMA 100", formatPrice(item.technical.ema100))
                            SmallStat("EMA 200", formatPrice(item.technical.ema200))
                            SmallStat("VWAP", formatPrice(item.technical.vwap))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SmallStat("ADX", String.format(Locale.US, "%.1f", item.technical.adx))
                            SmallStat("Stoch RSI", String.format(Locale.US, "%.1f", item.technical.stochasticRsi))
                            SmallStat("ATR ٪", String.format(Locale.US, "%.2f", item.technical.atrPercent))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SmallStat("قدرت حجم", String.format(Locale.US, "%.2fx", item.technical.relativeVolume))
                            SmallStat("عرض باند", String.format(Locale.US, "%.2f%%", item.technical.bollingerWidthPct))
                            SmallStat("موقعیت باند", String.format(Locale.US, "%.2f", item.technical.bollingerPosition))
                        }
                        Text("الگوی شمعی: " + item.technical.candlePattern, color = Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SmallStat("حمایت ساختاری", formatPrice(item.technical.support), Green)
                            SmallStat("مقاومت ساختاری", formatPrice(item.technical.resistance), Red)
                        }
                        Text("ساختار بازار: " + item.technical.marketStructure + " • رژیم: " + item.technical.regime, color = Muted, fontSize = 9.sp)
                        Text("ممیزی ساختار Gen24: " + structureAudit.event, color = if (structureAudit.bias == "صعودی") Green else if (structureAudit.bias == "نزولی") Red else Gold, fontSize = 9.sp, lineHeight = 14.sp)
                        if (structureAudit.available) {
                            Text("سوگیری پیوت: ${structureAudit.bias} • سقف تأییدشده: ${formatPrice(structureAudit.lastSwingHigh)} • کف تأییدشده: ${formatPrice(structureAudit.lastSwingLow)}", color = Muted, fontSize = 8.sp, lineHeight = 12.sp)
                            Text("جاروب نقدینگی: " + structureAudit.liquiditySweep, color = Muted, fontSize = 8.sp, lineHeight = 12.sp)
                        } else {
                            Text(structureAudit.explanation, color = Muted, fontSize = 8.sp, lineHeight = 12.sp)
                        }
                        Divider(color = Gold.copy(alpha = 0.25f))
                        Text("نقشه استخرهای نقدینگی • Liquidity Pools", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        Text(item.technical.liquidityRead, color = Color.White, fontSize = 9.sp, lineHeight = 14.sp)
                        Text("وضعیت جاروب: " + item.technical.liquiditySweep, color = if (item.technical.liquiditySweep.contains("احتمال برگشت")) Gold else Muted, fontSize = 9.sp, lineHeight = 14.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SmallStat("نقدینگی خرید", formatPrice(item.technical.buySideLiquidity), Green)
                            SmallStat("نقدینگی فروش", formatPrice(item.technical.sellSideLiquidity), Red)
                        }
                        Text("قدرت خوشه سطوح: ${item.technical.liquidityStrength}/10 • برآورد از پیوت‌ها و سقف/کف ۹۶ کندل؛ نه داده قطعی لیکوییدیشن صرافی",
                            color = Muted, fontSize = 8.sp, lineHeight = 12.sp)
                        TraderChartReadoutPanel(item)
                        HumanMarketReaderPanel(item.humanChartReadout)
                        Text("تحلیل خودکار چارت و ساختار قیمت توسط موتور داخلی انجام شده است؛ نمایش نمودار خام غیرفعال است.", color = Gold, fontSize = 9.sp, lineHeight = 14.sp)
                        Text("الگوها احتمالی‌اند؛ هیچ الگویی جهت قیمت را تضمین نمی‌کند.", color = Muted, fontSize = 9.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun TraderChartReadoutPanel(signal: MarketSignal) {
    val report = signal.advancedTechnical
    val readout = remember(signal.symbol, signal.price, signal.direction, report) {
        report?.let {
            ZoroTraderChartReadout.analyze(
                report = it,
                price = signal.price,
                support = signal.technical.support,
                resistance = signal.technical.resistance,
                relativeVolume = signal.technical.relativeVolume,
                signalDirection = signal.direction
            )
        }
    }
    Surface(
        color = Color(0xFF101719),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Blue.copy(alpha = 0.38f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("گزارش تحلیل‌گر چارت • سناریو و استدلال", color = Blue, fontSize = 12.sp, fontWeight = FontWeight.Black)
            if (readout == null || !readout.available) {
                Text("داده کافی برای تحلیل ساختار بازار وجود ندارد؛ تا تکمیل تاریخچه از صدور برداشت قطعی خودداری کن.",
                    color = Gold, fontSize = 10.sp, lineHeight = 15.sp)
            } else {
                Text(readout.marketSummary, color = Color.White, fontSize = 10.sp, lineHeight = 15.sp)
                Divider(color = Blue.copy(alpha = 0.2f))
                Text("ساختار و رفتار قیمت", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(readout.structureStory, color = Muted, fontSize = 9.sp, lineHeight = 14.sp)
                Text("سناریوی صعودی", color = Green, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(readout.bullishScenario, color = Color.White, fontSize = 9.sp, lineHeight = 14.sp)
                Text("سناریوی نزولی", color = Red, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(readout.bearishScenario, color = Color.White, fontSize = 9.sp, lineHeight = 14.sp)
                Divider(color = Blue.copy(alpha = 0.2f))
                Text("ارزیابی سیگنال فعلی", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(readout.activeSignalAssessment, color = if (signal.direction == "NEUTRAL") Gold else Color.White,
                    fontSize = 9.sp, lineHeight = 14.sp)
                Text("هم‌گرایی شواهد", color = Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                readout.confluences.forEach { Text("• $it", color = Muted, fontSize = 8.sp, lineHeight = 12.sp) }
                Text("الگوهای شناسایی‌شده", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(readout.patterns.joinToString(" • "), color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
                if (readout.cautions.isNotEmpty()) {
                    Text("ریسک‌ها و موارد احتیاط", color = Red, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    readout.cautions.forEach { Text("• $it", color = Muted, fontSize = 8.sp, lineHeight = 12.sp) }
                }
                Text("سناریوها شرطی‌اند؛ شکست سطح باید با بسته‌شدن کندل و حجم تأیید شود. این گزارش به‌تنهایی مجوز معامله نیست.",
                    color = Gold, fontSize = 8.sp, lineHeight = 12.sp)
            }
        }
    }
}

@Composable
private fun HumanMarketReaderPanel(readout: ZoroHumanMarketReader.Readout?) {
    Surface(
        color = Color(0xFF111714),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.32f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("مغز خوانش رفتار بازار • Price Action & Auction", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Black)
            if (readout == null || !readout.available) {
                Text(readout?.warnings?.joinToString(" • ") ?: "تاریخچه کافی برای خوانش مستقل چارت وجود ندارد.",
                    color = Muted, fontSize = 9.sp, lineHeight = 14.sp)
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("شاخص شواهد چارت: " + readout.score + "/100", color = if (readout.score >= 25) Green else if (readout.score <= -25) Red else Gold,
                        fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(readout.phase, color = Gold, fontSize = 9.sp)
                }
                Text("ساختار بازار: " + readout.structure, color = Color.White, fontSize = 9.sp)
                Text("حراج و ارزش: " + readout.auction, color = Muted, fontSize = 9.sp, lineHeight = 14.sp)
                Text("رفتار حجم: " + readout.flow, color = Muted, fontSize = 9.sp, lineHeight = 14.sp)
                if (readout.poc != null && readout.valueLow != null && readout.valueHigh != null) {
                    Text("Volume Profile تقریبی • POC " + formatPrice(readout.poc) +
                        " • Value Area " + formatPrice(readout.valueLow) + " — " + formatPrice(readout.valueHigh),
                        color = Blue, fontSize = 8.sp)
                }
                Text("الگوهای پرایس‌اکشن", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text(readout.patterns.joinToString(" • ").ifBlank { "الگوی واضحی تأیید نشد" },
                    color = Muted, fontSize = 8.sp, lineHeight = 13.sp)
                Text("سناریوی صعودی: " + readout.bullishScenario, color = Green, fontSize = 8.sp, lineHeight = 13.sp)
                Text("سناریوی نزولی: " + readout.bearishScenario, color = Red, fontSize = 8.sp, lineHeight = 13.sp)
                readout.evidence.forEach { Text("• " + it, color = Muted, fontSize = 8.sp, lineHeight = 12.sp) }
                readout.warnings.forEach { Text("احتیاط: " + it, color = Gold, fontSize = 8.sp, lineHeight = 12.sp) }
                Text("دلتا از OHLCV تخمین زده می‌شود؛ برای دلتا و لیکوییدیشن واقعی باید داده اختصاصی معاملات/صرافی موجود باشد.",
                    color = Gold, fontSize = 8.sp, lineHeight = 12.sp)
            }
        }
    }
}

@Composable
private fun LiveMarketChartPanel(
    signal: MarketSignal,
    onOpenAnalysis: () -> Unit
) {
    val candles = signal.candles.filter { it.size >= 5 && it.take(5).all(Double::isFinite) }.takeLast(64)
    val swingHigh = candles.mapIndexedNotNull { i, c ->
        if (i in 2 until candles.size - 2 && (i - 2..i + 2).all { candles[it][1] <= c[1] }) c[1] else null
    }.maxOrNull() ?: signal.technical.resistance
    val swingLow = candles.mapIndexedNotNull { i, c ->
        if (i in 2 until candles.size - 2 && (i - 2..i + 2).all { candles[it][2] >= c[2] }) c[2] else null
    }.minOrNull() ?: signal.technical.support
    val lastTime = candles.lastOrNull()?.getOrNull(5)?.toLong() ?: 0L
    Surface(
        color = Color(0xFF0C0B09),
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.48f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("چارت زنده تحلیل HOPE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(signal.symbol + " • کندل‌های واقعی XT • تایم‌فریم ۱۵ دقیقه", color = Gold, fontSize = 9.sp)
                }
                Surface(color = Color(0xFF17251C), shape = RoundedCornerShape(20.dp)) {
                    Text("● داده بازار", color = Green, fontSize = 9.sp, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                }
            }
            if (candles.size < 10) {
                Text("برای رسم نمودار داخلی هنوز کندل کافی دریافت نشده است.", color = Muted, fontSize = 10.sp)
            } else {
                val prices = candles.flatMap { listOf(it[1], it[2]) } +
                    listOf(signal.technical.support, signal.technical.resistance, signal.price)
                val low = prices.filter { it > 0.0 && it.isFinite() }.minOrNull() ?: candles.minOf { it[2] }
                val high = prices.filter { it > 0.0 && it.isFinite() }.maxOrNull() ?: candles.maxOf { it[1] }
                val pad = (high - low).coerceAtLeast(signal.price * 0.001) * 0.08
                val floor = low - pad
                val ceiling = high + pad
                val span = (ceiling - floor).coerceAtLeast(1e-12)
                Canvas(Modifier.fillMaxWidth().height(218.dp)) {
                    val left = 5f
                    val right = size.width - 5f
                    val top = 7f
                    val bottom = size.height - 7f
                    fun y(v: Double) = bottom - (((v - floor) / span).toFloat() * (bottom - top))
                    repeat(5) { i ->
                        val yy = top + (bottom - top) * i / 4f
                        drawLine(Color(0xFF29251C), Offset(left, yy), Offset(right, yy), 1f)
                    }
                    val step = (right - left) / candles.size
                    val bodyWidth = (step * 0.62f).coerceIn(2f, 9f)
                    candles.forEachIndexed { i, c ->
                        val x = left + step * (i + 0.5f)
                        val tint = if (c[3] >= c[0]) Green else Red
                        drawLine(tint.copy(alpha = 0.9f), Offset(x, y(c[1])), Offset(x, y(c[2])), 1.2f)
                        val topBody = minOf(y(c[0]), y(c[3]))
                        val bottomBody = maxOf(y(c[0]), y(c[3]))
                        drawRect(tint, Offset(x - bodyWidth / 2f, topBody),
                            androidx.compose.ui.geometry.Size(bodyWidth, (bottomBody - topBody).coerceAtLeast(2f)))
                    }
                    fun level(v: Double, tint: Color, stroke: Float, dashed: Boolean = false) {
                        if (v.isFinite() && v > floor && v < ceiling) {
                            val yy = y(v)
                            if (dashed) {
                                val dash = 9f
                                var x = left
                                while (x < right) {
                                    drawLine(tint, Offset(x, yy), Offset(minOf(x + dash, right), yy), stroke)
                                    x += dash * 1.7f
                                }
                            } else drawLine(tint, Offset(left, yy), Offset(right, yy), stroke)
                        }
                    }
                    level(signal.technical.resistance, Red.copy(alpha = 0.9f), 1.4f, true)
                    level(signal.technical.support, Green.copy(alpha = 0.9f), 1.4f, true)
                    level(signal.technical.ema20, Gold.copy(alpha = 0.9f), 1.2f)
                    level(signal.price, Color.White, 1.8f)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SmallStat("سقف محلی", formatPrice(swingHigh), Red)
                    SmallStat("قیمت فعلی", formatPrice(signal.price), Color.White)
                    SmallStat("کف محلی", formatPrice(swingLow), Green)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SmallStat("مقاومت", formatPrice(signal.technical.resistance), Red)
                    SmallStat("EMA20", formatPrice(signal.technical.ema20), Gold)
                    SmallStat("حمایت", formatPrice(signal.technical.support), Green)
                }
                if (lastTime > 0L) Text("آخرین کندل بسته‌شده: " + iranDateTime(lastTime), color = Muted, fontSize = 8.sp)
            }
            Text("نمودار با داده کندلی XT رسم می‌شود و با هر دور اسکن تازه می‌شود؛ سطوح سقف/کف و حمایت/مقاومت خروجی تحلیل داخلی برنامه‌اند.", color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
            TextButton(onClick = onOpenAnalysis, modifier = Modifier.align(Alignment.End)) {
                Text("جزئیات تحلیل این نماد ←", color = Gold, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun CandleChart(candles: List<DoubleArray>) {
    val visible = candles.takeLast(54)
    if (visible.isEmpty()) return
    Canvas(Modifier.fillMaxWidth().height(154.dp)) {
        val high = visible.maxOf { it[1] }
        val low = visible.minOf { it[2] }
        val span = (high - low).coerceAtLeast(1e-12)
        val step = size.width / visible.size
        val bodyWidth = (step * 0.58f).coerceAtLeast(2f)
        repeat(4) { n ->
            val y = size.height * n / 3f
            drawLine(Color(0xFF26364E), Offset(0f, y), Offset(size.width, y), 1f)
        }
        visible.forEachIndexed { index, candle ->
            val x = step * index + step / 2f
            fun y(price: Double) = size.height - ((price - low) / span * (size.height - 8f) + 4f).toFloat()
            val tint = if (candle[3] >= candle[0]) Green else Red
            drawLine(tint, Offset(x, y(candle[1])), Offset(x, y(candle[2])), 1.4f)
            val top = minOf(y(candle[0]), y(candle[3]))
            val bottom = maxOf(y(candle[0]), y(candle[3]))
            drawRect(tint, Offset(x - bodyWidth / 2f, top), androidx.compose.ui.geometry.Size(bodyWidth, (bottom - top).coerceAtLeast(2f)))
        }
    }
}

 @Composable
private fun SignalOutcomePanel(snapshot: WolfSignalOutcomeJournal.Snapshot) {
    Surface(color = Panel, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("کارنامه سیگنال‌های برنامه (شبیه‌سازی، بدون سفارش واقعی)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SmallStat("کل", snapshot.total.toString())
                SmallStat("باز", snapshot.active.toString(), Blue)
                SmallStat("TP1", snapshot.tp1.toString(), Green)
                SmallStat("SL", snapshot.stopped.toString(), Red)
            }
            Text("آخرین نتایج", color = Muted, fontSize = 10.sp)
            if (snapshot.recent.isEmpty()) Text("هنوز نتیجه‌ای ثبت نشده؛ پس از سیگنال و دریافت کندل‌های بعدی، وضعیت به‌روزرسانی می‌شود.", color = Muted, fontSize = 10.sp)
            snapshot.recent.forEach { line -> Text(line, color = Color.White, fontSize = 10.sp) }
            Text("سیگنال با اولین برخورد قیمت به TP یا SL فوراً از مرکز فرماندهی به دفترچه منتقل می‌شود؛ در غیر این صورت تا پایان ۱۵ دقیقه فعال می‌ماند. خروجی‌ها بر اساس قیمت عمومی و اسکن دوره‌ای تخمین زده می‌شوند.", color = Muted, fontSize = 9.sp)
        }
    }
}

@Composable
private fun SignalLevelsChart(signal: MarketSignal) {
    val timeframeOptions = listOf("1m", "5m", "15m", "30m", "1h", "4h", "1d", "1w")
        .filter { it in signal.timeframeCandles }
    var selectedTimeframe by remember(signal.symbol) {
        mutableStateOf(if ("5m" in timeframeOptions) "5m" else timeframeOptions.firstOrNull() ?: "5m")
    }
    val sourceCandles = signal.timeframeCandles[selectedTimeframe] ?: signal.candles
    val candles = sourceCandles.filter { it.size >= 6 && it.take(6).all(Double::isFinite) }.takeLast(120)
    data class Pivot(val index: Int, val price: Double, val isHigh: Boolean)
    val pivots = buildList {
        for (i in 2 until candles.size - 2) {
            val c = candles[i]
            if ((i - 2..i + 2).all { candles[it][1] <= c[1] }) add(Pivot(i, c[1], true))
            if ((i - 2..i + 2).all { candles[it][2] >= c[2] }) add(Pivot(i, c[2], false))
        }
    }
    val recentHigh = pivots.filter { it.isHigh }.takeLast(3)
    val recentLow = pivots.filter { !it.isHigh }.takeLast(3)
    data class Gap(val from: Int, val to: Int, val low: Double, val high: Double, val bullish: Boolean)
    val gaps = buildList {
        for (i in 2 until candles.size) {
            val olderHigh = candles[i - 2][1]
            val olderLow = candles[i - 2][2]
            val currentLow = candles[i][2]
            val currentHigh = candles[i][1]
            if (currentLow > olderHigh && (currentLow - olderHigh) / signal.price.coerceAtLeast(1e-12) > 0.0003)
                add(Gap(i - 2, i, olderHigh, currentLow, true))
            if (currentHigh < olderLow && (olderLow - currentHigh) / signal.price.coerceAtLeast(1e-12) > 0.0003)
                add(Gap(i - 2, i, currentHigh, olderLow, false))
        }
    }.takeLast(5)
    val marketReader = remember(signal.symbol, selectedTimeframe, candles.lastOrNull()?.getOrNull(5)) {
        ZoroHumanMarketReader.analyze(candles)
    }
    val advancedReport = remember(signal.symbol, selectedTimeframe, candles.lastOrNull()?.getOrNull(5), signal.price) {
        ZoroAdvancedTechnicalEngine.analyze(candles, signal.price)
    }
    val advancedLevels = advancedReport.levels
    val chartSupport = advancedLevels.firstOrNull { it.name.contains("حمایت") }?.price ?: signal.technical.support
    val chartResistance = advancedLevels.firstOrNull { it.name.contains("مقاومت") }?.price ?: signal.technical.resistance
    val chartPatterns = (marketReader.patterns + advancedReport.candlePatterns + advancedReport.chartPatterns).distinct().take(6)
    val liquiditySnapshot = remember(signal.symbol, selectedTimeframe, candles.lastOrNull()?.getOrNull(5), signal.price) {
        val rows = candles.mapNotNull { row ->
            if (row.size < 6) null else runCatching {
                ZoroLiquidityMapEngine.Candle(
                    time = row[5].toLong(), open = row[0], high = row[1], low = row[2],
                    close = row[3], volume = row[4]
                )
            }.getOrNull()
        }
        ZoroLiquidityMapEngine.analyze(rows)
    }
    val marketSense = remember(signal.symbol, selectedTimeframe, candles.lastOrNull()?.getOrNull(5)) {
        TenaxisMarketSenseEngine.analyze(candles)
    }
    val prices = (candles.flatMap { listOf(it[1], it[2]) } + listOf(
        signal.entry, signal.stop, signal.tp1, signal.tp2, signal.tp3, signal.price,
        marketReader.poc ?: Double.NaN, marketReader.valueLow ?: Double.NaN,
        marketReader.valueHigh ?: Double.NaN
    ) + advancedLevels.map { it.price } +
        marketSense.clusters.map { it.price } + marketSense.roundLevels).filter { it.isFinite() && it > 0.0 }
    val rawLow = prices.minOrNull() ?: signal.price * 0.98
    val rawHigh = prices.maxOrNull() ?: signal.price * 1.02
    val pad = (rawHigh - rawLow).coerceAtLeast(signal.price * 0.001) * 0.1
    val low = rawLow - pad
    val high = rawHigh + pad
    val span = (high - low).coerceAtLeast(signal.price * 0.001)
    val lastClose = candles.lastOrNull()?.getOrNull(3) ?: signal.price
    val brokenHigh = recentHigh.lastOrNull()?.takeIf { lastClose > it.price }
    val brokenLow = recentLow.lastOrNull()?.takeIf { lastClose < it.price }
    val structureText = when {
        brokenHigh != null -> "BOS صعودی احتمالی"
        brokenLow != null -> "BOS نزولی احتمالی"
        marketReader.structure.isNotBlank() -> marketReader.structure
        else -> "ساختار در حال ارزیابی"
    }
    Surface(
        color = Color(0xFF0B0A08),
        shape = RoundedCornerShape(17.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("تحلیل خودکار روی چارت • " + selectedTimeframe, color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
                    Text(signal.symbol + " • تحلیل و ترسیم خودکار ساختار و سناریو", color = Gold, fontSize = 9.sp)
                }
                Text("HOPE AI", color = Green, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            if (timeframeOptions.isNotEmpty()) {
                timeframeOptions.chunked(4).forEach { group ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        group.forEach { frame ->
                            TextButton(onClick = { selectedTimeframe = frame }, modifier = Modifier.weight(1f)) {
                                Text(frame, color = if (selectedTimeframe == frame) Gold else Muted,
                                    fontSize = 9.sp, fontWeight = if (selectedTimeframe == frame) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                        repeat(4 - group.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            if (candles.size < 10) {
                Text("کندل کافی برای تحلیل ساختار و علامت‌گذاری خودکار دریافت نشده است.", color = Muted, fontSize = 10.sp)
            } else Canvas(Modifier.fillMaxWidth().height(258.dp)) {
                val left = 8f
                val right = size.width - 8f
                val top = 8f
                val bottom = size.height - 8f
                fun y(p: Double) = bottom - (((p - low) / span).toFloat() * (bottom - top))
                fun x(i: Int) = left + (i + 0.5f) / candles.size * (right - left)
                repeat(6) { n ->
                    val yy = top + (bottom - top) * n / 5f
                    drawLine(Color(0xFF28241B), Offset(left, yy), Offset(right, yy), 1f)
                }
                val step = (right - left) / candles.size
                candles.forEachIndexed { i, c ->
                    val xx = x(i)
                    val tint = if (c[3] >= c[0]) Green else Red
                    drawLine(tint, Offset(xx, y(c[1])), Offset(xx, y(c[2])), 1.2f)
                    val bodyTop = minOf(y(c[0]), y(c[3]))
                    val bodyBottom = maxOf(y(c[0]), y(c[3]))
                    drawRect(tint, Offset(xx - (step * 0.62f).coerceAtLeast(2f) / 2f, bodyTop),
                        androidx.compose.ui.geometry.Size((step * 0.62f).coerceAtLeast(2f), (bodyBottom - bodyTop).coerceAtLeast(2f)))
                }
                // Automatically detected fair-value gaps: shaded zones, not user-drawn objects.
                gaps.forEach { gap ->
                    val tint = if (gap.bullish) Green else Red
                    val l = x(gap.from)
                    val r = x(gap.to).coerceAtLeast(l + 3f)
                    drawRect(tint.copy(alpha = 0.13f), topLeft = Offset(l, y(gap.high)), size = androidx.compose.ui.geometry.Size((r - l).coerceAtLeast(1f), (y(gap.low) - y(gap.high)).coerceAtLeast(1f)))
                    drawLine(tint.copy(alpha = 0.7f), Offset(l, y(gap.high)), Offset(r, y(gap.high)), 1f)
                    drawLine(tint.copy(alpha = 0.7f), Offset(l, y(gap.low)), Offset(r, y(gap.low)), 1f)
                }
                // Automatic swing-high / swing-low markers.
                pivots.takeLast(14).forEach { p ->
                    val xx = x(p.index)
                    val yy = y(p.price)
                    val tint = if (p.isHigh) Red else Green
                    drawCircle(tint, 3.2f, Offset(xx, yy))
                    val endX = (xx + 18f).coerceAtMost(right)
                    drawLine(tint.copy(alpha = 0.65f), Offset(xx, yy), Offset(endX, yy), 1f)
                }
                // The chart engine projects the last two confirmed swing pivots as dynamic trendlines.
                fun trendline(points: List<Pivot>, tint: Color) {
                    if (points.size >= 2) {
                        val a = points[points.lastIndex - 1]
                        val b = points.last()
                        if (b.index > a.index) {
                            val slope = (b.price - a.price) / (b.index - a.index).toDouble()
                            val projectedAtLast = b.price + slope * (candles.lastIndex - b.index)
                            drawLine(tint.copy(alpha = 0.72f), Offset(x(a.index), y(a.price)),
                                Offset(x(candles.lastIndex), y(projectedAtLast)), 1.5f)
                        }
                    }
                }
                trendline(recentHigh, Red)
                trendline(recentLow, Green)
                fun level(price: Double, color: Color, width: Float = 1.5f, dashed: Boolean = false) {
                    if (price.isFinite() && price > low && price < high) {
                        val yy = y(price)
                        if (dashed) {
                            var xx = left
                            while (xx < right) {
                                drawLine(color, Offset(xx, yy), Offset(minOf(xx + 8f, right), yy), width)
                                xx += 13f
                            }
                        } else drawLine(color, Offset(left, yy), Offset(right, yy), width)
                    }
                }
                // Overlay the engine's named structural levels and inferred liquidity pools.
                advancedLevels.forEach { candidate ->
                    val name = candidate.name.lowercase()
                    val tint = when {
                        name.contains("resistance") || name.contains("supply") || name.contains("مقاومت") -> Red
                        name.contains("support") || name.contains("demand") || name.contains("حمایت") -> Green
                        else -> Gold.copy(alpha = 0.75f)
                    }
                    level(candidate.price, tint, 1.0f, true)
                }
                liquiditySnapshot.pools.take(8).forEach { pool ->
                    val tint = if (pool.side == ZoroLiquidityMapEngine.Side.BUY_SIDE) Red else Green
                    level(pool.price, tint.copy(alpha = 0.8f), 1.2f, true)
                }
                marketSense.clusters.take(10).forEach { cluster ->
                    val tint = if (cluster.side.startsWith("بالای")) Red else Green
                    val major = cluster.sizeClass == "بزرگ"
                    level(cluster.price, tint.copy(alpha = if (major) 0.95f else 0.58f),
                        if (major) 2.0f else 1.0f, true)
                }
                marketSense.roundLevels.forEach { level(it, Color(0xFFB6A16B).copy(alpha = 0.45f), 0.8f, true) }
                if (selectedTimeframe == "5m") {
                    level(signal.technical.ema20, Gold, 1.4f)
                    level(signal.technical.vwap, Color(0xFF69B8E8), 1.3f, true)
                }
                level(marketReader.poc ?: Double.NaN, Gold, 1.8f)
                level(marketReader.valueLow ?: Double.NaN, Blue.copy(alpha = 0.7f), 1.0f, true)
                level(marketReader.valueHigh ?: Double.NaN, Blue.copy(alpha = 0.7f), 1.0f, true)
                if (signal.direction != "NEUTRAL") {
                    level(signal.entry, Blue, 2f)
                    level(signal.stop, Red, 2f, true)
                    level(signal.tp1, Green, 2f)
                    level(signal.tp2, Green.copy(alpha = 0.75f), 1.7f, true)
                    level(signal.tp3, Green.copy(alpha = 0.55f), 1.4f, true)
                }
                level(signal.price, Color.White, 1.8f)
                val broken = brokenHigh ?: brokenLow
                if (broken != null) {
                    val yy = y(broken.price)
                    drawLine(Gold, Offset(left, yy), Offset(right, yy), 2f)
                    drawCircle(Gold, 4f, Offset(x(broken.index), yy))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SmallStat("سقف محلی", formatPrice(recentHigh.lastOrNull()?.price ?: chartResistance), Red)
                SmallStat("قیمت", formatPrice(signal.price), Color.White)
                SmallStat("کف محلی", formatPrice(recentLow.lastOrNull()?.price ?: chartSupport), Green)
            }
            Text("ساختار: $structureText • رژیم: " + advancedReport.regime, color = Gold, fontSize = 9.sp)
            Text("نقاط قرمز/سبز: سقف و کف خودکار • نواحی سایه‌دار: FVG شناسایی‌شده • خطوط: سطوح محاسبه‌شده", color = Muted, fontSize = 8.sp)
            if (marketReader.available) Text("خط طلایی: POC • خطوط فیروزه‌ای: Value Area • فاز: " + marketReader.phase, color = Blue, fontSize = 8.sp)
            if (chartPatterns.isNotEmpty()) Text("الگوهای چارت: " + chartPatterns.joinToString(" • "), color = Gold, fontSize = 8.sp, lineHeight = 12.sp)
            if (advancedReport.smartMoney.isNotBlank()) Text("ساختار پول هوشمند: " + advancedReport.smartMoney, color = Blue, fontSize = 8.sp, lineHeight = 12.sp)
            Text("سناریوی صعودی: " + marketReader.bullishScenario, color = Green, fontSize = 8.sp, lineHeight = 12.sp)
            Text("سناریوی نزولی: " + marketReader.bearishScenario, color = Red, fontSize = 8.sp, lineHeight = 12.sp)
            if (liquiditySnapshot.pools.isNotEmpty()) Text("خطوط نقدینگی: خوشه‌های احتمالی حدضرر بالای سقف‌ها و زیر کف‌ها • " + liquiditySnapshot.summary, color = Gold, fontSize = 8.sp, lineHeight = 12.sp)
            if (marketSense.available) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SmallStat("ترس محاسباتی", "${marketSense.fearIndex}/100", if (marketSense.fearIndex >= 60) Red else Muted)
                    SmallStat("طمع محاسباتی", "${marketSense.greedIndex}/100", if (marketSense.greedIndex >= 60) Green else Muted)
                    SmallStat("حالت بازار", marketSense.state, Gold)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SmallStat("فشار خریدار", "${marketSense.buyerPressure}%", Green)
                    SmallStat("فشار فروشنده", "${marketSense.sellerPressure}%", Red)
                    SmallStat("استخرها", marketSense.clusters.size.toString(), Blue)
                }
                Text("حسگر نوسان: ${marketSense.volatilityState} • ${marketSense.compression}", color = Gold, fontSize = 8.sp)
                Text("جذب سفارش احتمالی: ${marketSense.absorption}", color = Blue, fontSize = 8.sp, lineHeight = 12.sp)
                Text("شکار نقدینگی: ${marketSense.sweep}", color = Gold, fontSize = 8.sp, lineHeight = 12.sp)
                Text("آبشار اهرمی: ${marketSense.liquidationCascade}", color = Red, fontSize = 8.sp, lineHeight = 12.sp)
                Text(marketSense.interpretation, color = Color.White, fontSize = 9.sp, lineHeight = 13.sp)
                marketSense.clusters.take(5).forEach { cluster ->
                    Text("${cluster.sizeClass} • ${cluster.side} • ${formatPrice(cluster.price)} • قدرت ${cluster.strength}/100 • ${String.format(java.util.Locale.US, "%.2f", cluster.distancePct)}٪ فاصله",
                        color = if (cluster.side.startsWith("بالای")) Red else Green, fontSize = 8.sp)
                }
                Text("خطوط طلایی کم‌رنگ: سطوح روانی قیمت؛ خطوط قرمز/سبز ضخیم‌تر: خوشه‌های بزرگ‌تر نقدینگی تخمینی.", color = Muted, fontSize = 8.sp)
            }
            Text("حمایت/مقاومت، EMA20، VWAP، ورود، حد ضرر و اهداف از تحلیل داخلی نمایش داده می‌شوند. برچسب BOS فقط در صورت عبور قیمت بسته‌شدن از آخرین پیوت نمایش داده می‌شود. خطوط روند از پیوت‌های تأییدشده ترسیم می‌شوند.", color = Muted, fontSize = 8.sp, lineHeight = 12.sp)
            if (signal.timeframeAnalysis.isNotEmpty()) {
                Text("خوانش مستقل همه تایم‌فریم‌های XT • وزن بیشتر برای تایم‌فریم‌های بالاتر", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                signal.timeframeAnalysis.chunked(4).forEach { group ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        group.forEach { frame ->
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(frame.timeframe, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(if (frame.available) frame.direction else "داده ناکافی",
                                    color = when (frame.direction) { "LONG" -> Green; "SHORT" -> Red; else -> Muted },
                                    fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                Text(if (frame.available) "امتیاز " + frame.score else "—",
                                    color = Muted, fontSize = 7.sp)
                            }
                        }
                        repeat(4 - group.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Text("فاز و ساختار هر بازه جداگانه بررسی می‌شود؛ تعارض تایم‌فریم‌ها در داوری مغز مرکزی لحاظ می‌شود، نه اینکه میانگین ساده گرفته شود.",
                    color = Muted, fontSize = 8.sp, lineHeight = 12.sp)
            }
        }
    }
}

@Composable
private fun PriceLevelRow(label: String, price: Double, tint: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = tint, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        Text(formatPrice(price), color = Color.White, fontSize = 10.sp)
    }
}

@Composable
private fun ZoroNativeSignalChart(signal: MarketSignal, interval: String) {
    var showEma by remember { mutableStateOf(true) }
    var showBands by remember { mutableStateOf(true) }
    var showLevels by remember { mutableStateOf(true) }
    var showVolume by remember { mutableStateOf(true) }
    val timeframeKey = when (interval) {
        "5" -> "5m"; "15" -> "15m"; "60" -> "1h"; "240" -> "4h"; "D" -> "1d"
        else -> signal.tradeTimeframe.substringBefore(" ").lowercase()
    }
    val candles = signal.timeframeCandles[timeframeKey]
        ?: signal.timeframeCandles[timeframeKey.replace("m", "")]
        ?: signal.candles
    val valid = candles.filter { candle ->
        candle.size >= 6 && candle.take(6).all { it.isFinite() } &&
            candle[1] >= candle[2] && candle[1] >= maxOf(candle[0], candle[3]) &&
            candle[2] <= minOf(candle[0], candle[3]) && candle[4] >= 0.0
    }.takeLast(120)
    fun ema(period: Int): List<Double> {
        if (valid.isEmpty()) return emptyList()
        val alpha = 2.0 / (period + 1.0)
        val out = ArrayList<Double>(valid.size)
        var value = valid.first()[3]
        valid.forEachIndexed { index, candle ->
            value = if (index == 0) candle[3] else candle[3] * alpha + value * (1.0 - alpha)
            out.add(value)
        }
        return out
    }
    val ema20 = ema(20)
    val ema50 = ema(50)
    val closes = valid.map { it[3] }
    val bbMid = closes.mapIndexed { index, _ ->
        val from = maxOf(0, index - 19)
        val window = closes.subList(from, index + 1)
        window.average()
    }
    val bbUpper = bbMid.mapIndexed { index, mid ->
        val from = maxOf(0, index - 19)
        val window = closes.subList(from, index + 1)
        mid + 2.0 * kotlin.math.sqrt(window.map { (it - mid) * (it - mid) }.average())
    }
    val bbLower = bbMid.mapIndexed { index, mid ->
        val from = maxOf(0, index - 19)
        val window = closes.subList(from, index + 1)
        mid - 2.0 * kotlin.math.sqrt(window.map { (it - mid) * (it - mid) }.average())
    }
    val patternRead = detectHarmonicPattern(valid)
    val emaBias = if (ema20.lastOrNull() != null && ema50.lastOrNull() != null) {
        if (ema20.last() >= ema50.last()) "EMA20 بالای EMA50 • تمایل صعودی" else "EMA20 زیر EMA50 • تمایل نزولی"
    } else "داده کافی برای EMA نیست"
    Surface(
        color = Color(0xFF0D0D0D), shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.38f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(signal.symbol, color = Color(0xFFF4E7C8), fontSize = 15.sp, fontWeight = FontWeight.Black)
                    Text("نمودار اختصاصی TENAXIS • $timeframeKey", color = Muted, fontSize = 9.sp)
                }
                Text(if (signal.direction == "LONG_BIAS") "صعودی" else "نزولی",
                    color = if (signal.direction == "LONG_BIAS") Green else Red, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(selected = showEma, onClick = { showEma = !showEma }, label = { Text("EMA 20/50") })
                FilterChip(selected = showBands, onClick = { showBands = !showBands }, label = { Text("Bollinger") })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(selected = showLevels, onClick = { showLevels = !showLevels }, label = { Text("ورود و اهداف") })
                FilterChip(selected = showVolume, onClick = { showVolume = !showVolume }, label = { Text("حجم") })
            }
            if (valid.size >= 3) {
                val levelPrices = if (showLevels) listOf(signal.tp3, signal.entry, signal.stop) else emptyList()
                val high = maxOf(valid.maxOf { it[1] }, (levelPrices + bbUpper).filter { it.isFinite() }.maxOrNull() ?: valid.maxOf { it[1] })
                val low = minOf(valid.minOf { it[2] }, (levelPrices + bbLower).filter { it.isFinite() }.minOrNull() ?: valid.minOf { it[2] })
                val span = (high - low).coerceAtLeast(kotlin.math.abs(high) * 1e-8).coerceAtLeast(1e-10)
                Canvas(Modifier.fillMaxWidth().height(330.dp)) {
                    val left = 4f; val right = size.width - 76f
                    val top = 12f; val volumeHeight = if (showVolume) 44f else 0f
                    val bottom = size.height - volumeHeight - 12f
                    val plotWidth = (right - left).coerceAtLeast(1f)
                    val plotHeight = (bottom - top).coerceAtLeast(1f)
                    fun y(price: Double): Float = bottom - ((price - low) / span).toFloat() * plotHeight
                    repeat(5) { index ->
                        val yy = top + plotHeight * index / 4f
                        drawLine(Color(0xFF29251D), Offset(left, yy), Offset(right, yy), 1f)
                    }
                    val step = plotWidth / valid.size
                    val bodyWidth = (step * 0.62f).coerceIn(2f, 11f)
                    valid.forEachIndexed { index, candle ->
                        val x = left + step * (index + 0.5f)
                        val tint = if (candle[3] >= candle[0]) Green else Red
                        drawLine(tint, Offset(x, y(candle[1])), Offset(x, y(candle[2])), 1.25f)
                        val bodyTop = minOf(y(candle[0]), y(candle[3]))
                        val bodyBottom = maxOf(y(candle[0]), y(candle[3]))
                        drawRect(tint, Offset(x - bodyWidth / 2f, bodyTop),
                            androidx.compose.ui.geometry.Size(bodyWidth, (bodyBottom - bodyTop).coerceAtLeast(2f)))
                        if (showVolume) {
                            val maxVolume = valid.maxOf { it[4] }.coerceAtLeast(1e-12)
                            val barHeight = (candle[4] / maxVolume).toFloat() * volumeHeight
                            drawRect(tint.copy(alpha = 0.42f),
                                Offset(x - bodyWidth / 2f, size.height - 5f - barHeight),
                                androidx.compose.ui.geometry.Size(bodyWidth, barHeight))
                        }
                    }
                    fun drawSeries(values: List<Double>, color: Color, width: Float) {
                        for (index in 1 until values.size) {
                            drawLine(color, Offset(left + step * (index - 0.5f), y(values[index - 1])),
                                Offset(left + step * (index + 0.5f), y(values[index])), width)
                        }
                    }
                    if (showEma) { drawSeries(ema20, Gold, 2f); drawSeries(ema50, Color(0xFF4FC3F7), 1.8f) }
                    if (showBands) { drawSeries(bbUpper, Color(0xFFB58CE6), 1.2f); drawSeries(bbLower, Color(0xFFB58CE6), 1.2f) }
                    if (showLevels) {
                        listOf(signal.entry to Gold, signal.stop to Red, signal.tp1 to Green,
                            signal.tp2 to Green.copy(alpha = 0.72f), signal.tp3 to Green.copy(alpha = 0.48f))
                            .forEach { (price, color) ->
                                if (price.isFinite() && price in low..high) {
                                    val yy = y(price)
                                    drawLine(color, Offset(left, yy), Offset(right, yy), 1.25f,
                                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(7f, 5f)))
                                }
                            }
                    }
                }
                val lastRsi = signal.rsi
                val lastMacd = signal.technical.macdLine
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("خوانش ابزارهای نمودار", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(emaBias, color = if (ema20.last() >= ema50.last()) Green else Red, fontSize = 10.sp)
                    Text("RSI: ${"%.1f".format(java.util.Locale.US, lastRsi)} • MACD: ${"%.5f".format(java.util.Locale.US, lastMacd)}",
                        color = Muted, fontSize = 10.sp)
                    Text("باند بولینگر بالا: ${formatPrice(bbUpper.last())}  |  پایین: ${formatPrice(bbLower.last())}",
                        color = Muted, fontSize = 9.sp)
                    Text("الگوی هارمونیک: $patternRead", color = Gold, fontSize = 10.sp)
                    Text("ساختار بازار: ${signal.technical.marketStructure} • الگوی کندلی: ${signal.technical.candlePattern}",
                        color = Muted, fontSize = 9.sp)
                    Text("Supertrend: ${signal.technical.supertrendDirection} • واگرایی RSI: ${signal.technical.rsiDivergence}",
                        color = Muted, fontSize = 9.sp)
                    Text("نقدینگی: ${signal.technical.liquidityRead} • FVG: ${signal.technical.fairValueGap}",
                        color = Muted, fontSize = 9.sp)
                    Text("ADX: ${"%.1f".format(java.util.Locale.US, signal.technical.adx)} • RVOL: ${"%.2f".format(java.util.Locale.US, signal.technical.relativeVolume)}x • ATR: ${"%.2f".format(java.util.Locale.US, signal.technical.atrPercent)}%",
                        color = Muted, fontSize = 9.sp)
                    Text("ورود: ${formatPrice(signal.entry)}  •  حدضرر: ${formatPrice(signal.stop)}",
                        color = Muted, fontSize = 10.sp)
                    Text("TP1: ${formatPrice(signal.tp1)}  •  TP2: ${formatPrice(signal.tp2)}  •  TP3: ${formatPrice(signal.tp3)}",
                        color = Green, fontSize = 10.sp)
                }
            } else {
                Text("کندل کافی برای این تایم‌فریم دریافت نشده است؛ نمودار با داده ساختگی پر نمی‌شود.", color = Muted, fontSize = 10.sp)
            }
            Text("ابزارهای داخلی: کندل OHLCV، EMA20/50، Bollinger، RSI، MACD، حجم و الگوی هارمونیک؛ خروجی‌ها تحلیلی‌اند و تضمین سیگنال نیستند.",
                color = Muted, fontSize = 9.sp, lineHeight = 14.sp)
        }
    }
}

private fun detectHarmonicPattern(candles: List<DoubleArray>): String {
    if (candles.size < 35) return "داده کافی برای تشخیص هارمونیک نیست"
    val pivots = mutableListOf<Pair<Int, Double>>()
    val start = maxOf(2, candles.size - 100)
    for (i in start until candles.size - 2) {
        val high = candles[i][1]
        val low = candles[i][2]
        val isHigh = (i - 2..i + 2).all { candles[it][1] <= high }
        val isLow = (i - 2..i + 2).all { candles[it][2] >= low }
        if (isHigh) pivots.add(i to high) else if (isLow) pivots.add(i to low)
    }
    val clean = pivots.fold(mutableListOf<Pair<Int, Double>>()) { acc, p ->
        if (acc.isEmpty() || kotlin.math.abs(acc.last().second - p.second) / p.second.coerceAtLeast(1e-12) > 0.002) acc.add(p)
        else if (p.second > acc.last().second || p.second < acc.last().second) acc[acc.lastIndex] = p
        acc
    }
    if (clean.size < 5) return "الگوی هارمونیک تأیید نشد"
    val p = clean.takeLast(5).map { it.second }
    val xa = kotlin.math.abs(p[1] - p[0])
    val ab = kotlin.math.abs(p[2] - p[1])
    val bc = kotlin.math.abs(p[3] - p[2])
    val cd = kotlin.math.abs(p[4] - p[3])
    if (xa <= 0.0 || ab <= 0.0 || bc <= 0.0) return "الگوی هارمونیک تأیید نشد"
    val rAB = ab / xa
    val rBC = bc / ab
    val rCD = cd / bc
    val rAD = kotlin.math.abs(p[4] - p[0]) / xa
    fun near(v: Double, target: Double, tolerance: Double = 0.12) = kotlin.math.abs(v - target) <= tolerance
    val side = if (p[4] < p[3]) "صعودی" else "نزولی"
    return when {
        near(rAB, 0.618, 0.10) && rBC in 0.382..0.886 && rCD in 1.272..1.618 && near(rAD, 0.786, 0.10) -> "گارتلی " + side + " • ناحیه احتمالی تکمیل"
        rAB in 0.382..0.50 && rBC in 0.382..0.886 && rCD in 1.618..2.618 && near(rAD, 0.886, 0.12) -> "بت " + side + " • ناحیه احتمالی تکمیل"
        near(rAB, 0.786, 0.10) && rBC in 0.382..0.886 && rCD in 1.50..2.20 && near(rAD, 1.27, 0.16) -> "باترفلای " + side + " • ناحیه احتمالی تکمیل"
        rAB in 0.382..0.618 && rBC in 0.382..0.886 && rCD in 2.24..3.618 && near(rAD, 1.618, 0.18) -> "خرچنگ " + side + " • ناحیه احتمالی تکمیل"
        else -> "الگوی هارمونیک تأیید نشد"
    }
}

@Composable
private fun MarketSessionsPanel() {
    val utc = ZonedDateTime.now(ZoneId.of("UTC"))
    fun session(zone: String, start: Int, end: Int): Pair<String, Boolean> {
        val local = utc.withZoneSameInstant(ZoneId.of(zone))
        return String.format(Locale.US, "%02d:%02d", local.hour, local.minute) to (local.hour in start until end)
    }
    val asia = session("Asia/Tokyo", 9, 18)
    val london = session("Europe/London", 8, 17)
    val ny = session("America/New_York", 8, 17)
    Surface(color = Color(0xFF100D07), shape = RoundedCornerShape(15.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.28f)), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(11.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("آسیا" to asia, "لندن" to london, "نیویورک" to ny).forEach { (name, data) ->
                Column {
                    Text(name, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(data.first, color = Blue, fontSize = 12.sp)
                    Text(if (data.second) "باز" else "بسته", color = if (data.second) Green else Muted, fontSize = 9.sp)
                }
            }
            Column {
                Text("هم‌پوشانی", color = Color.White, fontSize = 10.sp)
                Text(if (london.second && ny.second) "لندن + NY" else "—", color = if (london.second && ny.second) Green else Muted, fontSize = 10.sp)
                Text("ساعات محلی", color = Muted, fontSize = 9.sp)
            }
        }
    }
}

@Composable
private fun SmallStat(label: String, value: String, color: Color = Color.White) {
    Column {
        Text(label, color = Muted, fontSize = 9.sp)
        Text(value, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun formatPrice(value: Double): String = when {
    value >= 1000 -> DecimalFormat("#,##0.00").format(value)
    value >= 1 -> DecimalFormat("0.000").format(value)
    else -> DecimalFormat("0.000000").format(value)
}


/** Shared technical-analysis engine for XT USDT perpetual futures candles. */

internal object MarketAnalysisEngine {
    internal fun analyzeWithCandles(symbol: String, price: Double, change: Double, volume: Double,
                                    short: List<DoubleArray>, confirm: List<DoubleArray>,
                                    trend: List<DoubleArray>, micro: List<DoubleArray>? = null,
                                    macro: List<DoubleArray>? = null,
                                    marketContext: MacroMarketContext? = null,
                                    primaryLabel: String = "15m", confirmLabel: String = "1h",
                                    trendLabel: String = "4h", microLabel: String = "5m",
                                    macroLabel: String = "1D",
                                    neuralFrame: List<DoubleArray>? = null,
                                    timeframeFrames: Map<String, List<DoubleArray>> = emptyMap()): MarketSignal {
        val a = indicators(short)
        val b = indicators(confirm)
        val c = indicators(trend)
        val microStats = micro?.let { indicators(it) }
        val macroStats = macro?.let { indicators(it) }
        val neuralStats = neuralFrame?.let { indicators(it) }
        val frames = buildList {
            microStats?.let { add(it.technical) }
            add(a.technical); add(b.technical); add(c.technical)
            macroStats?.let { add(it.technical) }
        }
        val sessionLiquidityBoost = if (marketContext?.fresh == true && marketContext.sessionOverlap &&
            (microStats?.technical?.relativeVolume ?: 0.0) >= 1.25) {
            val microDirection = microStats?.first ?: 0
            if (microDirection > 0) 2 else if (microDirection < 0) -2 else 0
        } else 0
        val macroBias = if (marketContext?.fresh == true) marketContext.biasScore else 0
        val score = (a.first + b.first + c.first + (microStats?.first ?: 0) * 0.35 +
            (macroStats?.first ?: 0) * 1.10 + macroBias * 0.65 + sessionLiquidityBoost).toInt()
        val wolf = WolfConsensusEngine.analyze(frames, price)
        val atrValue = atr(short).coerceAtLeast(price * 0.0001)
        val stretched = abs(price - a.technical.ema20) > atrValue * 2.2
        val extremeVolatility = a.technical.atrPercent > 10.0
        val fourHourConflict = (wolf.direction == "LONG_BIAS" && c.technical.marketStructure.contains("LH/LL")) ||
            (wolf.direction == "SHORT_BIAS" && c.technical.marketStructure.contains("HH/HL"))
        val dailyConflict = macroStats != null && (
            (wolf.direction == "LONG_BIAS" && (macroStats.technical.ema20 < macroStats.technical.ema50 ||
                macroStats.technical.marketStructure.contains("LH/LL"))) ||
            (wolf.direction == "SHORT_BIAS" && (macroStats.technical.ema20 > macroStats.technical.ema50 ||
                macroStats.technical.marketStructure.contains("HH/HL")))
        )
        val macroConflict = marketContext?.fresh == true && (
            (wolf.direction == "LONG_BIAS" && marketContext.biasScore <= -8) ||
            (wolf.direction == "SHORT_BIAS" && marketContext.biasScore >= 8)
        )
        val filtered = stretched || extremeVolatility || fourHourConflict || dailyConflict ||
            (macroConflict && wolf.strengthIndex < 72)
        val direction = if (filtered) "NEUTRAL" else wolf.direction
        val confidence = (if (filtered) wolf.strengthIndex * 0.65 else wolf.strengthIndex -
            if (macroConflict) 9 else 0).toInt().coerceIn(0, 100)
        val isLong = direction == "LONG_BIAS"
        val isShort = direction == "SHORT_BIAS"
        val atrBase = maxOf(atrValue * 1.5, price * 0.002)
        val structuralDistance = when {
            isLong -> price - a.technical.support + atrValue * 0.20
            isShort -> a.technical.resistance - price + atrValue * 0.20
            else -> atrBase
        }
        val stopDistance = if ((isLong || isShort) && structuralDistance in (atrValue * 0.8)..(atrValue * 2.5))
            maxOf(atrBase, structuralDistance).coerceAtMost(atrValue * 2.5)
        else atrBase
        val stop = when { isLong -> price - stopDistance; isShort -> price + stopDistance; else -> price }
        // Scalping uses a closer first target. The live XT executor independently
        // subtracts the contract's taker fees and estimated slippage on both legs and
        // rejects TP1 unless its estimated net return remains positive.
        // Wider timeframes retain the original 2R / 3R / 4R target ladder.
        val scalpMode = primaryLabel == "5m"
        val tp1Multiple = if (scalpMode) 0.80 else 2.0
        val tp2Multiple = if (scalpMode) 1.50 else 3.0
        val tp3Multiple = if (scalpMode) 2.25 else 4.0
        val tp1 = when { isLong -> price + stopDistance * tp1Multiple; isShort -> price - stopDistance * tp1Multiple; else -> price }
        val tp2 = when { isLong -> price + stopDistance * tp2Multiple; isShort -> price - stopDistance * tp2Multiple; else -> price }
        val rawTp3 = when { isLong -> price + stopDistance * tp3Multiple; isShort -> price - stopDistance * tp3Multiple; else -> price }
        val structuralTp3 = when {
            isLong && a.technical.resistance > tp2 && a.technical.resistance < rawTp3 -> a.technical.resistance
            isShort && a.technical.support < tp2 && a.technical.support > rawTp3 -> a.technical.support
            else -> rawTp3
        }
        val tp3 = structuralTp3
        val stopPct = stopDistance / price * 100.0
        val leverageDecision = AdaptiveLeverageEngine.recommend(
            AdaptiveLeverageEngine.Input(
                direction = direction,
                confidence = confidence,
                consensusStrength = wolf.strengthIndex,
                neuralStrength = 0,
                neuralValidated = false,
                neuralDisagreement = false,
                outOfDistribution = true,
                entry = price,
                stop = stop,
                tp1 = tp1,
                atrPercent = a.technical.atrPercent,
                venueMaxLeverage = null,
                simulation = true,
                simulationMaxLeverage = 50
            )
        )
        val leverage = leverageDecision.leverage
        val agentSummary = wolf.votes.joinToString("، ") { it.name + ":" + it.direction }
        val filterNote = when {
            stretched -> " | فیلتر: قیمت بیش از حد از EMA20 فاصله گرفته؛ تعقیب نکن"
            extremeVolatility -> " | فیلتر: نوسان ۱۵دقیقه‌ای بسیار شدید"
            fourHourConflict -> " | فیلتر: ساختار ۴ساعته مخالف جهت است"
            dailyConflict -> " | فیلتر: روند روزانه با جهت سیگنال تعارض دارد"
            macroConflict && wolf.strengthIndex < 72 -> " | فیلتر: جهت شاخص‌های کلان بازار با سیگنال همسو نیست"
            else -> ""
        }
        return MarketSignal(
            symbol, price, change, volume, direction, score, a.third, confidence,
            "اجماع متخصصان " + wolf.agreement + "% | قدرت اجماع (نه احتمال برد): " + wolf.strengthIndex +
                "% | ۱۰ تحلیلگر: " + agentSummary + " | ۱۵د: " + a.second + " | ۱س: " + b.second +
                " | ۴س: " + c.second +
                (microStats?.let { " | ۵د: " + it.second } ?: "") +
                (macroStats?.let { " | ۱روز: " + it.second } ?: "") +
                (marketContext?.let { " | " + it.conciseSummary() } ?: " | نمای کلان بازار فعلاً در دسترس نیست") +
                filterNote + " | اهرم تطبیقی: " + leverageDecision.reason,
            price, stop, tp1, tp2, tp3, leverage, atrValue, a.technical, short.takeLast(80), wolf,
            timeframeCoverage = listOf("1m", "5m", "15m", "30m", "1h", "4h", "1d", "1w").filter { it in timeframeFrames }.joinToString(" / "),
            technicalDirection = direction,
            tradeTimeframe = when {
                direction == "NEUTRAL" -> "بدون معامله"
                primaryLabel == "5m" -> "5m • اسکالپ"
                wolf.direction == "LONG_BIAS" && c.first >= b.first && c.first >= a.first -> trendLabel
                wolf.direction == "SHORT_BIAS" && c.first <= b.first && c.first <= a.first -> trendLabel
                wolf.direction == "LONG_BIAS" && b.first >= a.first -> confirmLabel
                wolf.direction == "SHORT_BIAS" && b.first <= a.first -> confirmLabel
                else -> primaryLabel
            },
            neuralTechnical = neuralStats?.technical ?: b.technical,
            neuralRsi = neuralStats?.third ?: b.third,
            neuralCandles = (neuralFrame ?: confirm).takeLast(80),
            timeframeAnalysis = ZoroTimeframeAnalysisEngine.analyze(timeframeFrames),
            timeframeCandles = timeframeFrames.mapValues { it.value.takeLast(120) },
            scenarioCandles = timeframeFrames["15m"].orEmpty().takeLast(240)
        )
    }

    internal fun analyzeHistoricalWindow(
        symbol: String, short15m: List<DoubleArray>, confirm1h: List<DoubleArray>,
        trend4h: List<DoubleArray>, micro5m: List<DoubleArray>, price: Double
    ): MarketSignal {
        val change = if (short15m.size >= 2 && short15m[short15m.lastIndex - 1][3] != 0.0)
            (short15m.last()[3] / short15m[short15m.lastIndex - 1][3] - 1.0) * 100.0 else 0.0
        return analyzeWithCandles(symbol, price, change, micro5m.last()[4],
            short15m, confirm1h, trend4h, micro5m, null)
    }

    private fun atr(data: List<DoubleArray>, period: Int = 14): Double {
        if (data.size < period + 1) return data.last()[3] * 0.01
        val ranges = (1 until data.size).map { i ->
            val high = data[i][1]; val low = data[i][2]; val prevClose = data[i-1][3]
            maxOf(high-low, abs(high-prevClose), abs(low-prevClose))
        }
        return ranges.takeLast(period).average()
    }
    // Each candle stores open, high, low, close, base volume, open timestamp; indicators use indexes 0..4.
    private fun indicators(data: List<DoubleArray>): Quad {
        val closes = data.map { it[3] }
        if (closes.size < 210) throw IllegalStateException("برای محاسبه معتبر EMA200 حداقل ۲۱۰ کندل بسته‌شده لازم است")
        val e9 = ema(closes, 9)
        val e20 = ema(closes, 20)
        val e50 = ema(closes, 50)
        val e100 = ema(closes, 100)
        val e200 = ema(closes, 200)
        val rsiValue = rsi(closes, 14)
        val macdValues = macdSeries(closes)
        var score = 0
        val reasons = mutableListOf<String>()
        if (e20 > e50) { score++; reasons.add("EMA مثبت") } else { score--; reasons.add("EMA منفی") }
        if (macdValues.first > macdValues.second) { score++; reasons.add("MACD مثبت") } else { score--; reasons.add("MACD منفی") }
        if (rsiValue >= 55) { score++; reasons.add("RSI قوی") }
        else if (rsiValue <= 45) { score--; reasons.add("RSI ضعیف") }
        else reasons.add("RSI خنثی")
        if (e20 > e50 && e50 > e100 && e100 > e200) reasons.add("چیدمان صعودی EMA")
        else if (e20 < e50 && e50 < e100 && e100 < e200) reasons.add("چیدمان نزولی EMA")
        val adx = calculateAdx(data)
        val lastClose = closes.last()
        val bbWindow = closes.takeLast(20)
        val bbMean = bbWindow.average()
        val bbStd = kotlin.math.sqrt(bbWindow.map { (it - bbMean) * (it - bbMean) }.average())
        val bbUpper = bbMean + 2.0 * bbStd
        val bbLower = bbMean - 2.0 * bbStd
        val bbWidth = if (bbMean != 0.0) (bbUpper - bbLower) / bbMean * 100.0 else 0.0
        val bbPosition = if (bbUpper != bbLower) ((lastClose - bbLower) / (bbUpper - bbLower)).coerceIn(-0.5, 1.5) else 0.5
        val volumeWindow = data.takeLast(21).dropLast(1).map { it[4] }
        val averageVolume = volumeWindow.average().coerceAtLeast(1e-12)
        val relativeVolume = data.last()[4] / averageVolume
        val vwapWindow = data.takeLast(24)
        val volumeSum = vwapWindow.sumOf { it[4] }.coerceAtLeast(1e-12)
        val vwap = vwapWindow.sumOf { ((it[1] + it[2] + it[3]) / 3.0) * it[4] } / volumeSum
        val rsiValues = rsiSeries(closes, 14).takeLast(14)
        val rsiMin = rsiValues.minOrNull() ?: rsiValue
        val rsiMax = rsiValues.maxOrNull() ?: rsiValue
        val stochRsi = if (rsiMax > rsiMin) ((rsiValue - rsiMin) / (rsiMax - rsiMin) * 100.0).coerceIn(0.0, 100.0) else 50.0
        val atrPct = if (lastClose > 0) atr(data) / lastClose * 100.0 else 0.0
        val regime = when {
            adx >= 25.0 -> "رونددار"
            bbWidth < 2.0 -> "فشردگی نوسان"
            else -> "رنج"
        }
        val pattern = detectCandlePattern(data)
        val recent = data.takeLast(60)
        val support = recent.minOf { it[2] }
        val resistance = recent.maxOf { it[1] }
        val structure = detectMarketStructure(data)

        // Additional price/volume evidence: CCI, ROC, MFI, OBV, Supertrend,
        // liquidity sweep, three-candle imbalance and RSI divergence.
        val typical = data.map { (it[1] + it[2] + it[3]) / 3.0 }
        val cciWindow = typical.takeLast(20)
        val cciMean = cciWindow.average()
        val meanDeviation = cciWindow.map { abs(it - cciMean) }.average().coerceAtLeast(1e-12)
        val cci = (typical.last() - cciMean) / (0.015 * meanDeviation)
        val roc = if (closes.size > 12 && closes[closes.lastIndex - 12] > 0.0)
            (lastClose / closes[closes.lastIndex - 12] - 1.0) * 100.0 else 0.0
        var positiveFlow = 0.0
        var negativeFlow = 0.0
        for (i in (data.size - 14).coerceAtLeast(1) until data.size) {
            val moneyFlow = typical[i] * data[i][4]
            if (typical[i] > typical[i - 1]) positiveFlow += moneyFlow
            else if (typical[i] < typical[i - 1]) negativeFlow += moneyFlow
        }
        val mfi = if (negativeFlow <= 1e-12) 100.0 else 100.0 - 100.0 / (1.0 + positiveFlow / negativeFlow)
        var obv = 0.0
        var obvAbsVolume = 0.0
        for (i in (data.size - 21).coerceAtLeast(1) until data.size) {
            val signed = when { closes[i] > closes[i - 1] -> data[i][4]; closes[i] < closes[i - 1] -> -data[i][4]; else -> 0.0 }
            obv += signed
            obvAbsVolume += data[i][4]
        }
        val obvTrend = if (obvAbsVolume > 0.0) (obv / obvAbsVolume).coerceIn(-1.0, 1.0) else 0.0
        // Standardized ATR-based Supertrend band state, iterated candle by candle.
        val trSeries = (1 until data.size).map { i ->
            maxOf(data[i][1] - data[i][2], abs(data[i][1] - data[i - 1][3]), abs(data[i][2] - data[i - 1][3]))
        }
        var finalUpper = 0.0
        var finalLower = 0.0
        var supertrendBull = true
        for (i in 10 until data.size) {
            val atrIndex = i - 1
            val atrValue = trSeries.subList((atrIndex - 9).coerceAtLeast(0), atrIndex + 1).average()
                .coerceAtLeast(lastClose * 1e-8)
            val basicUpper = (data[i][1] + data[i][2]) / 2.0 + 3.0 * atrValue
            val basicLower = (data[i][1] + data[i][2]) / 2.0 - 3.0 * atrValue
            val previousClose = data[i - 1][3]
            finalUpper = if (i == 10 || basicUpper < finalUpper || previousClose > finalUpper) basicUpper else finalUpper
            finalLower = if (i == 10 || basicLower > finalLower || previousClose < finalLower) basicLower else finalLower
            supertrendBull = when {
                supertrendBull && data[i][3] < finalLower -> false
                !supertrendBull && data[i][3] > finalUpper -> true
                else -> supertrendBull
            }
        }
        val supertrendDirection = when {
            supertrendBull && lastClose > finalLower -> "صعودی"
            !supertrendBull && lastClose < finalUpper -> "نزولی"
            else -> "خنثی"
        }
        val liquidityMap = buildLiquidityMap(data, atr(data).coerceAtLeast(lastClose * 0.0001))
        val liquiditySweep = liquidityMap.sweepLabel
        val fairValueGap = when {
            data.size >= 3 && data.last()[2] > data[data.lastIndex - 2][1] ->
                "عدم‌تعادل صعودی سه‌کندلی"
            data.size >= 3 && data.last()[1] < data[data.lastIndex - 2][2] ->
                "عدم‌تعادل نزولی سه‌کندلی"
            else -> "گپ ارزش منصفانه تازه مشاهده نشد"
        }
        val rsiTrail = rsiSeries(closes, 14)
        val rsiDivergence = if (rsiTrail.size >= 28) {
            val recentPrice = closes.takeLast(14).average()
            val previousPrice = closes.takeLast(28).dropLast(14).average()
            val recentRsi = rsiTrail.takeLast(14).average()
            val previousRsi = rsiTrail.takeLast(28).dropLast(14).average()
            when {
                recentPrice < previousPrice && recentRsi > previousRsi + 3.0 -> "واگرایی مثبت احتمالی RSI"
                recentPrice > previousPrice && recentRsi < previousRsi - 3.0 -> "واگرایی منفی احتمالی RSI"
                else -> "واگرایی RSI تأیید نشد"
            }
        } else "داده واگرایی ناکافی"

        if (cci > 100.0) { score++; reasons.add("CCI مومنتوم مثبت") }
        else if (cci < -100.0) { score--; reasons.add("CCI مومنتوم منفی") }
        if (roc > 0.5) { score++; reasons.add("ROC مثبت") }
        else if (roc < -0.5) { score--; reasons.add("ROC منفی") }
        if (mfi > 60.0) { score++; reasons.add("جریان پول MFI مثبت") }
        else if (mfi < 40.0) { score--; reasons.add("جریان پول MFI منفی") }
        if (obvTrend > 0.15) { score++; reasons.add("OBV انباشت حجم") }
        else if (obvTrend < -0.15) { score--; reasons.add("OBV توزیع حجم") }
        if (supertrendDirection == "صعودی") { score++; reasons.add("Supertrend صعودی") }
        else if (supertrendDirection == "نزولی") { score--; reasons.add("Supertrend نزولی") }
        if (liquiditySweep.contains("برگشت نزولی")) { score--; reasons.add("sweep سقف نقدینگی") }
        else if (liquiditySweep.contains("برگشت صعودی")) { score++; reasons.add("sweep کف نقدینگی") }
        if (rsiDivergence.contains("مثبت")) reasons.add("هشدار واگرایی مثبت RSI")
        else if (rsiDivergence.contains("منفی")) reasons.add("هشدار واگرایی منفی RSI")

        // Ten independent technical sub-models vote on each timeframe.
        if (lastClose > vwap * 1.001) { score++; reasons.add("قیمت بالای VWAP") }
        else if (lastClose < vwap * 0.999) { score--; reasons.add("قیمت زیر VWAP") }
        if (bbPosition >= 0.62) { score++; reasons.add("مومنتوم باند صعودی") }
        else if (bbPosition <= 0.38) { score--; reasons.add("مومنتوم باند نزولی") }
        if (relativeVolume >= 1.20) {
            if (data.last()[3] >= data.last()[0]) { score++; reasons.add("حجم تأییدی خریدار") }
            else { score--; reasons.add("حجم تأییدی فروشنده") }
        }
        if (adx >= 20.0) {
            if (e20 > e50) { score++; reasons.add("قدرت روند صعودی ADX") }
            else if (e20 < e50) { score--; reasons.add("قدرت روند نزولی ADX") }
        }
        when {
            structure.contains("HH/HL") -> { score++; reasons.add("ساختار صعودی بازار") }
            structure.contains("LH/LL") -> { score--; reasons.add("ساختار نزولی بازار") }
        }
        when {
            pattern.contains("صعودی") || pattern.contains("چکش") -> { score++; reasons.add("الگوی کندلی صعودی") }
            pattern.contains("نزولی") || pattern.contains("ثاقب") -> { score--; reasons.add("الگوی کندلی نزولی") }
        }
        if (stochRsi >= 60.0 && stochRsi <= 90.0) { score++; reasons.add("Stoch RSI صعودی") }
        else if (stochRsi <= 40.0 && stochRsi >= 10.0) { score--; reasons.add("Stoch RSI نزولی") }
        val technical = TechnicalSnapshot(
            e9, e20, e50, e100, e200, adx, bbWidth, bbPosition, relativeVolume, vwap,
            stochRsi, atrPct, regime, pattern, structure, support, resistance,
            cci, roc, mfi, obvTrend, supertrendDirection, liquiditySweep, fairValueGap, rsiDivergence,
            macdValues.first, macdValues.second,
            liquidityMap.buySide, liquidityMap.sellSide, liquidityMap.readout, liquidityMap.strength
        )
        return Quad(score, reasons.joinToString("، "), rsiValue, technical)
    }

    private data class LiquidityMap(val buySide: Double, val sellSide: Double, val readout: String, val sweepLabel: String, val strength: Int)

    /** Estimates visible price-action liquidity pools; not an exchange liquidation feed. */
    private fun buildLiquidityMap(data: List<DoubleArray>, atrValue: Double): LiquidityMap {
        val close = data.last()[3]
        if (data.size < 30 || close <= 0.0) return LiquidityMap(0.0, 0.0, "برای نقشه نقدینگی کندل کافی نیست", "جاروب نقدینگی تأیید نشد", 0)
        val start = (data.size - 180).coerceAtLeast(0)
        val volumeBase = data.takeLast(40).map { it[4] }.average().coerceAtLeast(1e-12)
        val highs = mutableListOf<Pair<Double, Double>>()
        val lows = mutableListOf<Pair<Double, Double>>()
        for (i in maxOf(start + 2, 2) until data.size - 2) {
            val candle = data[i]
            val weight = (candle[4] / volumeBase).coerceIn(0.5, 3.0)
            if ((i - 2..i + 2).all { data[it][1] <= candle[1] }) highs.add(candle[1] to weight)
            if ((i - 2..i + 2).all { data[it][2] >= candle[2] }) lows.add(candle[2] to weight)
        }
        val range = data.takeLast(96)
        highs.add(range.maxOf { it[1] } to 1.0)
        lows.add(range.minOf { it[2] } to 1.0)
        val tolerance = maxOf(atrValue * 0.16, close * 0.0006)
        fun clusters(levels: List<Pair<Double, Double>>, above: Boolean): List<Pair<Double, Int>> {
            val sorted = levels.filter { if (above) it.first > close + tolerance * 0.25 else it.first < close - tolerance * 0.25 }.sortedBy { it.first }
            val groups = mutableListOf<MutableList<Pair<Double, Double>>>()
            for (level in sorted) {
                val last = groups.lastOrNull()
                val center = last?.map { it.first }?.average()
                if (last != null && center != null && abs(level.first - center) <= tolerance) last.add(level) else groups.add(mutableListOf(level))
            }
            return groups.map { group ->
                val weight = group.sumOf { it.second }.coerceAtLeast(1e-12)
                (group.sumOf { it.first * it.second } / weight) to (group.size + (weight / group.size).toInt().coerceAtMost(2))
            }.filter { it.second >= 2 || abs(it.first - (if (above) range.maxOf { x -> x[1] } else range.minOf { x -> x[2] })) <= tolerance }
        }
        val upperClusters = clusters(highs, true)
        val lowerClusters = clusters(lows, false)
        val upperPair = upperClusters.minByOrNull { it.first - close } ?: (range.maxOf { it[1] } to 1)
        val lowerPair = lowerClusters.maxByOrNull { close - it.first } ?: (range.minOf { it[2] } to 1)
        val upper = upperPair.first
        val lower = lowerPair.first
        val last = data.last()
        val sweptBuy = last[1] > upper + atrValue * 0.03 && last[3] < upper && last[3] < last[0]
        val sweptSell = last[2] < lower - atrValue * 0.03 && last[3] > lower && last[3] > last[0]
        val sweep = when {
            sweptBuy -> "جمع‌آوری نقدینگی بالای سقف • بازپس‌گیری سطح و احتمال برگشت نزولی"
            sweptSell -> "جمع‌آوری نقدینگی زیر کف • بازپس‌گیری سطح و احتمال برگشت صعودی"
            else -> "جاروب و بازپس‌گیری معتبرِ استخر نقدینگی هنوز تأیید نشده"
        }
        val upPct = (upper / close - 1.0) * 100.0
        val downPct = (close / lower - 1.0) * 100.0
        val readout = "استخر خرید بالای قیمت: " + formatPrice(upper) + " (" + String.format(Locale.US, "%.2f", upPct) + "٪ فاصله، قدرت " + upperPair.second + ") • " +
            "استخر فروش زیر قیمت: " + formatPrice(lower) + " (" + String.format(Locale.US, "%.2f", downPct) + "٪ فاصله، قدرت " + lowerPair.second + ")"
        return LiquidityMap(upper, lower, readout, sweep, (upperPair.second + lowerPair.second).coerceAtMost(10))
    }
    private fun detectCandlePattern(data: List<DoubleArray>): String {
        if (data.size < 3) return "الگوی مشخصی نیست"
        val a = data[data.size - 3]
        val b = data[data.size - 2]
        val c = data.last()
        fun body(x: DoubleArray) = abs(x[3] - x[0])
        fun range(x: DoubleArray) = (x[1] - x[2]).coerceAtLeast(1e-12)
        val upper = c[1] - maxOf(c[0], c[3])
        val lower = minOf(c[0], c[3]) - c[2]
        if (body(c) / range(c) < 0.08) return "دوجی • بی‌تصمیمی"
        if (c[3] > c[0] && lower > body(c) * 2.2 && upper < body(c) * 0.8) return "چکش صعودی"
        if (c[3] < c[0] && upper > body(c) * 2.2 && lower < body(c) * 0.8) return "ستاره ثاقب نزولی"
        if (b[3] < b[0] && c[3] > c[0] && c[0] <= b[3] && c[3] >= b[0]) return "پوشای صعودی"
        if (b[3] > b[0] && c[3] < c[0] && c[0] >= b[3] && c[3] <= b[0]) return "پوشای نزولی"
        if (a[3] < a[0] && body(b) < body(a) * 0.55 && c[3] > c[0] && c[3] > (a[0] + a[3]) / 2.0) return "ستاره صبحگاهی صعودی"
        if (a[3] > a[0] && body(b) < body(a) * 0.55 && c[3] < c[0] && c[3] < (a[0] + a[3]) / 2.0) return "ستاره شامگاهی نزولی"
        if (b[3] > b[0] && c[3] < c[0] && c[0] > b[0] && c[3] < (b[0] + b[3]) / 2.0) return "ابر سیاه نزولی"
        if (b[3] < b[0] && c[3] > c[0] && c[0] < b[0] && c[3] > (b[0] + b[3]) / 2.0) return "خط نفوذی صعودی"
        if (b[3] > b[0] && c[3] < c[0] && c[0] < b[3] && c[3] > b[0]) return "هارامی نزولی"
        if (b[3] < b[0] && c[3] > c[0] && c[0] > b[3] && c[3] < b[0]) return "هارامی صعودی"
        if (abs(b[1] - c[1]) / b[1].coerceAtLeast(1e-12) < 0.0015) return "سقف دوقلو کندلی احتمالی"
        if (abs(b[2] - c[2]) / b[2].coerceAtLeast(1e-12) < 0.0015) return "کف دوقلو کندلی احتمالی"
        return "الگوی پرقدرتی تأیید نشد"
    }

    private fun detectMarketStructure(data: List<DoubleArray>): String {
        if (data.size < 30) return "داده ناکافی"
        val start = (data.size - 120).coerceAtLeast(0)
        val highs = mutableListOf<Pair<Int, Double>>()
        val lows = mutableListOf<Pair<Int, Double>>()
        for (i in maxOf(2, start) until data.size - 2) {
            val high = data[i][1]
            val low = data[i][2]
            if ((i - 2..i + 2).all { data[it][1] <= high }) highs.add(i to high)
            if ((i - 2..i + 2).all { data[it][2] >= low }) lows.add(i to low)
        }
        if (highs.size < 2 || lows.size < 2) return "در حال شکل‌گیری ساختار"
        val lastHighs = highs.takeLast(3).map { it.second }
        val lastLows = lows.takeLast(3).map { it.second }
        val higherHighs = lastHighs.size >= 2 && lastHighs.zipWithNext().all { it.second > it.first }
        val higherLows = lastLows.size >= 2 && lastLows.zipWithNext().all { it.second > it.first }
        val lowerHighs = lastHighs.size >= 2 && lastHighs.zipWithNext().all { it.second < it.first }
        val lowerLows = lastLows.size >= 2 && lastLows.zipWithNext().all { it.second < it.first }
        val bullishTrend = higherHighs && higherLows
        val bearishTrend = lowerHighs && lowerLows
        val close = data.last()[3]
        val brokenHigh = close > highs.last().second && data.lastIndex - highs.last().first >= 1
        val brokenLow = close < lows.last().second && data.lastIndex - lows.last().first >= 1
        return when {
            brokenHigh && bearishTrend -> "CHOCH صعودی • تغییر کاراکتر پس از LH/LL"
            brokenLow && bullishTrend -> "CHOCH نزولی • تغییر کاراکتر پس از HH/HL"
            brokenHigh -> "BOS صعودی • شکست سقف ساختاری" + if (bullishTrend) " • HH/HL" else ""
            brokenLow -> "BOS نزولی • شکست کف ساختاری" + if (bearishTrend) " • LH/LL" else ""
            bullishTrend -> "ساختار صعودی • HH/HL"
            bearishTrend -> "ساختار نزولی • LH/LL"
            else -> "رنج / ساختار ترکیبی"
        }
    }

    private fun calculateAdx(data: List<DoubleArray>, period: Int = 14): Double {
        if (data.size < period * 2 + 1) return 0.0
        val trueRanges = mutableListOf<Double>()
        val plusMoves = mutableListOf<Double>()
        val minusMoves = mutableListOf<Double>()
        for (i in 1 until data.size) {
            val upMove = data[i][1] - data[i - 1][1]
            val downMove = data[i - 1][2] - data[i][2]
            plusMoves.add(if (upMove > downMove && upMove > 0.0) upMove else 0.0)
            minusMoves.add(if (downMove > upMove && downMove > 0.0) downMove else 0.0)
            trueRanges.add(maxOf(
                data[i][1] - data[i][2],
                abs(data[i][1] - data[i - 1][3]),
                abs(data[i][2] - data[i - 1][3])
            ))
        }
        var smoothTr = trueRanges.take(period).sum()
        var smoothPlus = plusMoves.take(period).sum()
        var smoothMinus = minusMoves.take(period).sum()
        val dxValues = mutableListOf<Double>()
        for (i in period until trueRanges.size) {
            if (i > period) {
                smoothTr = smoothTr - smoothTr / period + trueRanges[i]
                smoothPlus = smoothPlus - smoothPlus / period + plusMoves[i]
                smoothMinus = smoothMinus - smoothMinus / period + minusMoves[i]
            }
            val safeTr = smoothTr.coerceAtLeast(1e-12)
            val plusDi = 100.0 * smoothPlus / safeTr
            val minusDi = 100.0 * smoothMinus / safeTr
            val denominator = (plusDi + minusDi).coerceAtLeast(1e-12)
            dxValues.add(abs(plusDi - minusDi) / denominator * 100.0)
        }
        if (dxValues.size < period) return dxValues.lastOrNull() ?: 0.0
        var adx = dxValues.take(period).average()
        for (i in period until dxValues.size) {
            adx = (adx * (period - 1) + dxValues[i]) / period
        }
        return adx.takeIf { it.isFinite() } ?: 0.0
    }

    private fun rsiSeries(values: List<Double>, period: Int): List<Double> {
        if (values.size <= period) return listOf(rsi(values, period))
        return (period until values.size).map { end ->
            rsi(values.subList(0, end + 1), period)
        }
    }

    private data class Quad(val first: Int, val second: String, val third: Double, val technical: TechnicalSnapshot)

    private fun ema(values: List<Double>, period: Int): Double {
        val alpha = 2.0 / (period + 1)
        var result = values.first()
        values.drop(1).forEach { result = alpha * it + (1 - alpha) * result }
        return result
    }

    private fun rsi(values: List<Double>, period: Int): Double {
        var gain = 0.0
        var loss = 0.0
        for (i in 1..period) {
            val diff = values[i] - values[i - 1]
            if (diff >= 0) gain += diff else loss -= diff
        }
        gain /= period
        loss /= period
        for (i in period + 1 until values.size) {
            val diff = values[i] - values[i - 1]
            gain = (gain * (period - 1) + maxOf(diff, 0.0)) / period
            loss = (loss * (period - 1) + maxOf(-diff, 0.0)) / period
        }
        return if (loss == 0.0) 100.0 else 100 - 100 / (1 + gain / loss)
    }

    private fun macdSeries(values: List<Double>): Pair<Double, Double> {
        val fast = mutableListOf<Double>()
        val slow = mutableListOf<Double>()
        val af = 2.0 / 13
        val aslow = 2.0 / 27
        var f = values.first()
        var s = values.first()
        values.forEachIndexed { i, v ->
            if (i > 0) {
                f = af * v + (1 - af) * f
                s = aslow * v + (1 - aslow) * s
            }
            fast.add(f)
            slow.add(s)
        }
        val macd = fast.zip(slow) { x, y -> x - y }
        return macd.last() to ema(macd, 9)
    }
}

@Composable
private fun HopeHunterHeroArt(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF050505), Color(0xFF241B0B), Color(0xFF080808)),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
        )
        drawCircle(
            color = Color(0xFFFFC52E).copy(alpha = 0.16f),
            radius = size.minDimension * 0.42f,
            center = Offset(size.width * 0.82f, size.height * 0.48f)
        )
        drawCircle(
            color = Color(0xFFFFD45A).copy(alpha = 0.20f),
            radius = size.minDimension * 0.27f,
            center = Offset(size.width * 0.82f, size.height * 0.48f)
        )
        val path = Path().apply {
            moveTo(size.width * 0.58f, size.height * 0.78f)
            lineTo(size.width * 0.70f, size.height * 0.30f)
            lineTo(size.width * 0.82f, size.height * 0.65f)
            lineTo(size.width * 0.93f, size.height * 0.28f)
            lineTo(size.width, size.height * 0.76f)
        }
        drawPath(path, color = Color(0xFFFFD45A).copy(alpha = 0.62f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2f))
    }
}