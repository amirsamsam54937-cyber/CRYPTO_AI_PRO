package com.cryptoaipro.monitor

import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL
import kotlin.math.abs

/**
 * Validate XT kline rows before analysis. The API may return oldest-first or newest-first;
 * only a strictly monotonic sequence is normalized. Duplicates and malformed gaps fail closed.
 */
internal fun validateXtCandleSeries(
    candles: List<DoubleArray>,
    intervalMs: Long,
    nowMs: Long
): List<DoubleArray> {
    require(intervalMs > 0L && intervalMs <= Long.MAX_VALUE / 2L) { "بازه زمانی XT نامعتبر است" }
    require(nowMs > 0L && candles.size >= 2) { "داده کندل XT برای اعتبارسنجی کافی نیست" }
    require(candles.all { candle ->
        candle.size >= 6 && candle.take(6).all(Double::isFinite) &&
            candle[0] > 0.0 && candle[1] > 0.0 && candle[2] > 0.0 && candle[3] > 0.0 &&
            candle[1] >= maxOf(candle[0], candle[3]) &&
            candle[2] <= minOf(candle[0], candle[3]) && candle[1] >= candle[2] &&
            candle[4] >= 0.0 && candle[5] > 0.0 &&
            candle[5] < Long.MAX_VALUE.toDouble() &&
            candle[5] == candle[5].toLong().toDouble()
    }) { "ساختار OHLCV یا زمان کندل XT معتبر نیست" }

    val originalTimes = candles.map { it[5].toLong() }
    val ascending = originalTimes.zipWithNext().all { (a, b) -> b > a }
    val descending = originalTimes.zipWithNext().all { (a, b) -> b < a }
    require(ascending || descending) { "کندل‌های XT دارای زمان تکراری یا ترتیب نامنظم هستند" }

    val ordered = if (descending) candles.asReversed() else candles
    val orderedTimes = if (descending) originalTimes.asReversed() else originalTimes
    require(hasValidCandleTimestampSequence(orderedTimes, intervalMs)) {
        "زمان کندل‌های XT با بازه درخواستی هم‌تراز نیست یا بیش از یک کندل گم شده است"
    }

    val closed = ordered.filter { candle ->
        val closeBoundary = runCatching { Math.addExact(candle[5].toLong(), intervalMs) }.getOrNull()
        closeBoundary != null && closeBoundary <= nowMs
    }
    require(closed.size >= 2) { "کندل بسته‌شده کافی برای اعتبارسنجی XT وجود ندارد" }
    val closedTimes = closed.map { it[5].toLong() }
    require(hasValidCandleTimestampSequence(closedTimes, intervalMs)) {
        "توالی زمانی کندل‌های بسته‌شده XT معتبر نیست"
    }
    val lastCloseBoundary = Math.addExact(closedTimes.last(), intervalMs)
    require(nowMs - lastCloseBoundary <= intervalMs * 2L) { "داده کندل XT قدیمی است" }
    return closed
}

/** Read-only XT USDT-M public futures scanner; never calls account or order endpoints. */
internal object XtFuturesMonitor {
    private const val BASE = "https://fapi.xt.com"
    private val gate = Semaphore(5)

    private fun get(path: String): String {
        val c = URL(BASE + path).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "GET"; c.connectTimeout = 9000; c.readTimeout = 12000
            c.setRequestProperty("User-Agent", "AmirArsalanTraderWolf/2.17")
            c.setRequestProperty("Accept", "application/json")
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            val code = c.responseCode
            val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException(
                when (code) {
                    429 -> "XT محدودیت نرخ درخواست داده است؛ چند لحظه بعد دوباره تلاش کن."
                    403, 451 -> "دسترسی XT از شبکه فعلی رد شد؛ محدودیت منطقه‌ای را دور نمی‌زنیم."
                    else -> "XT HTTP $code: ${body.take(180)}"
                })
            return body
        } finally { c.disconnect() }
    }

    private fun extractRows(raw: String): JSONArray {
        if (raw.trim().startsWith("[")) return JSONArray(raw)
        var node = JSONObject(raw)
        repeat(5) {
            val next = sequenceOf("result", "data", "items", "list", "rows")
                .mapNotNull { node.opt(it) }.firstOrNull { it is JSONArray || it is JSONObject }
            when (next) {
                is JSONArray -> return next
                is JSONObject -> node = next
                else -> return JSONArray()
            }
        }
        return JSONArray()
    }

    private fun parseCandle(row: Any?): DoubleArray? = runCatching {
        when (row) {
            is JSONArray -> {
                require(row.length() >= 6)
                val ts = row.getDouble(0)
                doubleArrayOf(row.getDouble(1), row.getDouble(2), row.getDouble(3), row.getDouble(4),
                    row.getDouble(5), if (ts < 10_000_000_000.0) ts * 1000.0 else ts)
            }
            is JSONObject -> {
                fun num(vararg keys: String): Double {
                    for (key in keys) {
                        val v = row.opt(key)
                        val n = when (v) { is Number -> v.toDouble(); is String -> v.toDoubleOrNull(); else -> null }
                        if (n != null) return n
                    }
                    error("Missing XT candle field: ${keys.joinToString("/")}")
                }
                val ts = num("time", "timestamp", "ts", "t", "openTime")
                doubleArrayOf(num("open", "o"), num("high", "h"), num("low", "l"),
                    num("close", "c"), num("volume", "vol", "v"),
                    if (ts < 10_000_000_000.0) ts * 1000.0 else ts)
            }
            else -> null
        }
    }.getOrNull()

    private suspend fun candles(symbol: String, interval: String): List<DoubleArray> = gate.withPermit {
        withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(symbol, "UTF-8")
            val raw = get("/future/market/v1/public/q/kline?symbol=$encoded&interval=$interval&limit=500")
            val rows = extractRows(raw)
            val parsed = (0 until rows.length()).map { index ->
                parseCandle(rows.opt(index)) ?: error("XT کندل نامعتبر در ردیف $index برای $symbol برگرداند")
            }
            val ms = when (interval) { "15m" -> 900000L; "1h" -> 3600000L; "4h" -> 14400000L; else -> error("Unsupported XT timeframe") }
            val nowMs = System.currentTimeMillis()
            val closed = validateXtCandleSeries(parsed, ms, nowMs)
            require(closed.size >= 210) { "XT برای $symbol کندل بسته‌شده کافی برنگرداند (${closed.size})" }
            closed
        }
    }

    suspend fun scan(onProgress: suspend (List<MarketSignal>, Int, Int, Int) -> Unit = { _,_,_,_ -> }): List<MarketSignal> =
        withContext(Dispatchers.IO) {
            val contracts = extractRows(get("/future/market/v1/public/cg/contracts"))
            val universe = (0 until contracts.length()).mapNotNull { contracts.optJSONObject(it) }
                .filter { c -> c.optString("product_type").equals("PERPETUAL", true) &&
                    (c.optString("target_currency").equals("USDT", true) ||
                     c.optString("ticker_id").endsWith("-USDT", true) ||
                     c.optString("symbol").endsWith("_usdt", true)) }
                .mapNotNull { c ->
                    val symbol = c.optString("symbol").lowercase()
                    val price = c.optString("last_price").toDoubleOrNull() ?: c.optDouble("last_price")
                    val volume = c.optString("target_volume").toDoubleOrNull() ?: c.optDouble("target_volume")
                    val display = c.optString("ticker_id").ifBlank { c.optString("symbol").uppercase().replace("_","-") }
                    if (symbol.isBlank() || price <= 0 || volume <= 0) null else Triple(symbol, display, c)
                }.distinctBy { it.first }
                .sortedByDescending { it.third.optString("target_volume").toDoubleOrNull() ?: it.third.optDouble("target_volume") }
            require(universe.isNotEmpty()) { "از فهرست قراردادهای XT هیچ قرارداد دائمی USDT قابل تشخیصی دریافت نشد." }
            val results = mutableListOf<MarketSignal>()
            var completed = 0; var failed = 0
            for (batch in universe.chunked(8)) {
                val outcomes = coroutineScope {
                    batch.map { item -> async {
                        runCatching {
                            val c = item.third
                            val price = c.optString("last_price").toDoubleOrNull() ?: c.optDouble("last_price")
                            val open = c.optString("open").toDoubleOrNull() ?: c.optDouble("open", price)
                            val change = if (open > 0) (price/open-1)*100 else c.optDouble("price_change_percent")
                            val volume = c.optString("target_volume").toDoubleOrNull() ?: c.optDouble("target_volume")
                            val f = coroutineScope {
                                val a = async { candles(item.first,"15m") }
                                val b = async { candles(item.first,"1h") }
                                val d = async { candles(item.first,"4h") }
                                Triple(a.await(),b.await(),d.await())
                            }
                            BinanceMonitor.analyzeWithCandles(item.second,price,change,volume,f.first,f.second,f.third)
                        }
                    } }.awaitAll()
                }
                outcomes.forEach { it.onSuccess { s -> results.add(s) }.onFailure { failed++ } }
                completed += batch.size
                onProgress(results.sortedByDescending { abs(it.score) },completed,universe.size,failed)
            }
            if (results.isEmpty()) throw IllegalStateException("اسکن XT هیچ کندل معتبر دریافت نکرد؛ تعداد نمادهای ناموفق: $failed")
            results.sortedByDescending { abs(it.score) }.also { onProgress(it,completed,universe.size,failed) }
        }
}
