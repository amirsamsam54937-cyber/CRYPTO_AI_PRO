package com.cryptoaipro.monitor

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Market-sense layer built only from observable OHLCV candles.
 * Liquidity clusters are estimates of likely stop locations, never exchange-reported orders.
 */
internal object TenaxisMarketSenseEngine {
    data class LiquidityCluster(
        val side: String,
        val price: Double,
        val low: Double,
        val high: Double,
        val touches: Int,
        val strength: Int,
        val distancePct: Double,
        val sizeClass: String
    )

    data class Report(
        val available: Boolean,
        val fearIndex: Int,
        val greedIndex: Int,
        val state: String,
        val buyerPressure: Int,
        val sellerPressure: Int,
        val volatilityState: String,
        val absorption: String,
        val sweep: String,
        val liquidationCascade: String,
        val compression: String,
        val clusters: List<LiquidityCluster>,
        val roundLevels: List<Double>,
        val interpretation: String,
        val caveats: List<String>
    )

    fun analyze(input: List<DoubleArray>): Report {
        val bars = input.filter(::valid).sortedBy { it[5] }.distinctBy { it[5].toLong() }.takeLast(240)
        if (bars.size < 30) return empty("برای ادراک بازار حداقل ۳۰ کندل معتبر لازم است")
        val last = bars.last()
        val close = last[3]
        val ranges = bars.drop(1).mapIndexed { i, b ->
            max(b[1] - b[2], max(abs(b[1] - bars[i][3]), abs(b[2] - bars[i][3])))
        }
        val atr = ranges.takeLast(14).average().coerceAtLeast(close * 0.0001)
        val atrPct = atr / close * 100.0
        val recent = bars.takeLast(24)
        val prior = bars.takeLast(48).dropLast(24)
        val avgVol = bars.takeLast(40).map { it[4] }.average().coerceAtLeast(1e-12)
        val recentVol = recent.map { it[4] }.average()
        val rvol = recentVol / avgVol
        val downVol = recent.filter { it[3] < it[0] }.sumOf { it[4] }
        val upVol = recent.filter { it[3] > it[0] }.sumOf { it[4] }
        val totalDirectionalVol = (downVol + upVol).coerceAtLeast(1e-12)
        val sellShare = downVol / totalDirectionalVol
        val buyShare = upVol / totalDirectionalVol
        val momentum = ((close / bars[bars.lastIndex - 12][3]) - 1.0) * 100.0
        val highWindow = bars.takeLast(40).maxOf { it[1] }
        val lowWindow = bars.takeLast(40).minOf { it[2] }
        val drawdown = ((highWindow - close) / highWindow.coerceAtLeast(1e-12) * 100.0).coerceIn(0.0, 100.0)
        val rangePosition = ((close - lowWindow) / (highWindow - lowWindow).coerceAtLeast(1e-12)).coerceIn(0.0, 1.0)
        val lastRange = (last[1] - last[2]).coerceAtLeast(1e-12)
        val bodyRatio = abs(last[3] - last[0]) / lastRange
        val upperWick = (last[1] - max(last[0], last[3])) / lastRange
        val lowerWick = (min(last[0], last[3]) - last[2]) / lastRange
        val volStress = (atrPct / 3.0).coerceIn(0.0, 1.0)
        val bearishMomentum = ((-momentum + 1.0) / 8.0).coerceIn(0.0, 1.0)
        val bullishMomentum = ((momentum + 1.0) / 8.0).coerceIn(0.0, 1.0)
        val fear = (100.0 * (
            0.25 * bearishMomentum +
            0.22 * (drawdown / 12.0).coerceIn(0.0, 1.0) +
            0.20 * volStress +
            0.20 * sellShare +
            0.13 * (1.0 - rangePosition)
        )).toInt().coerceIn(0, 100)
        val greed = (100.0 * (
            0.25 * bullishMomentum +
            0.20 * rangePosition +
            0.20 * buyShare +
            0.20 * (rvol / 2.5).coerceIn(0.0, 1.0) +
            0.15 * (1.0 - volStress)
        )).toInt().coerceIn(0, 100)
        val pressure = (50.0 + (buyShare - sellShare) * 50.0).toInt().coerceIn(0, 100)
        val sellerPressure = 100 - pressure

        val avgRange40 = bars.takeLast(40).map { it[1] - it[2] }.average().coerceAtLeast(1e-12)
        val avgRange8 = bars.takeLast(8).map { it[1] - it[2] }.average()
        val compression = avgRange8 / avgRange40 < 0.66
        val expansion = lastRange > atr * 1.8 && rvol > 1.6
        val volatilityState = when {
            atrPct >= 4.0 -> "نوسان بحرانی"
            expansion -> "انبساط نوسان و کندل ضربه‌ای"
            compression -> "فشردگی؛ احتمال حرکت بزرگ بدون جهت قطعی"
            atrPct >= 1.8 -> "نوسان بالا"
            else -> "نوسان متعادل"
        }
        val absorption = when {
            rvol >= 1.5 && bodyRatio <= 0.28 && lowerWick >= 0.52 -> "جذب احتمالی فروش در کف؛ نیازمند تأیید کندل بعد"
            rvol >= 1.5 && bodyRatio <= 0.28 && upperWick >= 0.52 -> "جذب احتمالی خرید در سقف؛ احتمال توزیع"
            else -> "جذب حجمی معتبر مشاهده نشد"
        }
        val recentBars = bars.takeLast(4)
        val priorHigh = bars.dropLast(4).takeLast(24).maxOf { it[1] }
        val priorLow = bars.dropLast(4).takeLast(24).minOf { it[2] }
        val sweep = when {
            recentBars.any { it[1] > priorHigh + atr * 0.08 && it[3] < priorHigh } ->
                "شکار نقدینگی بالای سقف و بازگشت زیر سطح"
            recentBars.any { it[2] < priorLow - atr * 0.08 && it[3] > priorLow } ->
                "شکار نقدینگی زیر کف و بازگشت بالای سطح"
            else -> "شکار نقدینگی تأییدشده در ۴ کندل اخیر دیده نشد"
        }
        val cascade = when {
            expansion && last[3] < last[0] && (last[3] - last[2]) / lastRange < 0.22 ->
                "فشار فروش آبشاری محتمل؛ پروکسی کندلی، نه داده واقعی لیکوییدیشن"
            expansion && last[3] > last[0] && (last[1] - last[3]) / lastRange < 0.22 ->
                "فشار خرید آبشاری محتمل؛ پروکسی کندلی، نه داده واقعی لیکوییدیشن"
            else -> "آبشار لیکوییدیشن از OHLCV قابل تأیید نیست"
        }

        val clusters = mutableListOf<LiquidityCluster>()
        val tolerance = max(atr * 0.18, close * 0.0004)
        fun collect(side: String, highs: Boolean) {
            val pivots = (2 until bars.lastIndex - 2).mapNotNull { i ->
                val p = if (highs) bars[i][1] else bars[i][2]
                val isPivot = if (highs) (i - 2..i + 2).all { j -> j == i || p >= bars[j][1] }
                    else (i - 2..i + 2).all { j -> j == i || p <= bars[j][2] }
                if (isPivot) i to p else null
            }
            val groups = mutableListOf<MutableList<Pair<Int, Double>>>()
            pivots.sortedBy { it.second }.forEach { pivot ->
                val group = groups.firstOrNull { abs(it.map { p -> p.second }.average() - pivot.second) <= tolerance }
                if (group == null) groups += mutableListOf(pivot) else group += pivot
            }
            groups.filter { it.size >= 2 }.forEach { group ->
                val level = group.map { it.second }.average()
                val distance = abs(level - close) / close * 100.0
                if (distance > 8.0) return@forEach
                val strength = (group.size * 19 + (100 - (bars.lastIndex - group.maxOf { it.first }).coerceAtMost(100)) / 5)
                    .coerceIn(1, 100)
                clusters += LiquidityCluster(
                    side, level, group.minOf { it.second } - tolerance / 2,
                    group.maxOf { it.second } + tolerance / 2, group.size, strength, distance,
                    when { group.size >= 4 || strength >= 78 -> "بزرگ"; group.size >= 3 || strength >= 55 -> "متوسط"; else -> "کوچک" }
                )
            }
        }
        collect("بالای سقف‌ها • Buy-side", true)
        collect("زیر کف‌ها • Sell-side", false)
        val roundStep = 10.0.pow(floor(ln(close) / ln(10.0)) - 1.0)
        val roundLevels = (-3..3).map { (kotlin.math.round(close / roundStep).toLong() + it) * roundStep }
            .filter { it > 0.0 && abs(it - close) / close <= 0.012 }.distinct()

        val state = when {
            fear >= 75 -> "ترس شدید"
            fear >= 58 -> "ترس غالب"
            greed >= 75 -> "طمع شدید"
            greed >= 58 -> "طمع غالب"
            compression -> "انتظار و فشردگی"
            else -> "متعادل / نامطمئن"
        }
        val interpretation = when {
            fear >= 70 && pressure < 40 -> "ریسک فروش هیجانی بالاست؛ ورود شتاب‌زده ممنوع، منتظر تثبیت و بازپس‌گیری سطح."
            greed >= 70 && pressure > 60 -> "مومنتوم و فشار خرید بالاست؛ از تعقیب قیمت پس از کندل کشیده پرهیز شود."
            compression -> "بازار فشرده است؛ جهت شکست هنوز معلوم نیست و سفارش پیش‌دستانه ریسک بالایی دارد."
            clusters.any { it.sizeClass == "بزرگ" && it.distancePct < 1.0 } ->
                "استخر نقدینگی پرقدرت نزدیک قیمت قرار دارد؛ واکنش و بسته‌شدن کندل بعدی تعیین‌کننده است."
            else -> "شواهد ترکیبی‌اند؛ سناریوها باید با بسته‌شدن کندل و تایم‌فریم بالاتر تأیید شوند."
        }
        return Report(true, fear, greed, state, pressure, sellerPressure, volatilityState,
            absorption, sweep, cascade, if (compression) "دامنه در حال فشرده‌شدن" else "فشردگی غیرعادی مشاهده نشد",
            clusters.sortedByDescending { it.strength }.take(12), roundLevels, interpretation,
            listOf(
                "ترس/طمع شاخص رفتاری محاسباتی از OHLCV است، نه احساس واقعی بازار یا شاخص رسمی Fear & Greed.",
                "نقدینگی بزرگ/کوچک از تکرار سقف و کف و نزدیکی خوشه تخمین زده می‌شود؛ سفارش‌های پنهان قابل مشاهده نیستند.",
                "لیکوییدیشن واقعی فقط با داده معتبر لیکوییدیشن/اوردر‌بوک صرافی قابل اندازه‌گیری است؛ آبشار بالا صرفاً پروکسی کندلی است.",
                "حجم کندل، حجم معاملات تجمیعی است و به‌تنهایی حجم خرید و فروش تهاجمی را تفکیک نمی‌کند."
            ))
    }

    private fun valid(c: DoubleArray): Boolean = c.size >= 6 && c.take(6).all { it.isFinite() } &&
        c[0] > 0.0 && c[1] >= max(c[0], c[3]) && c[2] <= min(c[0], c[3]) &&
        c[2] > 0.0 && c[3] > 0.0 && c[4] >= 0.0 && c[5] > 0.0

    private fun empty(reason: String) = Report(false, 50, 50, "داده ناکافی", 50, 50,
        "نامشخص", "نامشخص", "نامشخص", "نامشخص", "نامشخص",
        emptyList(), emptyList(), reason, listOf(reason))
}
