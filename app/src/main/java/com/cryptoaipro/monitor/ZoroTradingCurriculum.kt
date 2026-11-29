package com.cryptoaipro.monitor

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Curated trading-study map for the autonomous research loop.
 *
 * This is a source-backed curriculum index, not a claim that every trading course
 * or strategy in the world has been downloaded. Web retrieval remains untrusted
 * until independently checked; these records never authorize orders or change risk.
 */
internal object ZoroTradingCurriculum {
    private data class Module(
        val id: String,
        val title: String,
        val objective: String,
        val researchQuery: String,
        val sources: List<String>
    )

    private val modules = listOf(
        Module("market_mechanics", "سازوکار بازار و قراردادهای فیوچرز",
            "شناخت قرارداد، مارک‌پرایس، ایندکس، مارجین، لیکوییدیشن و مشخصات نماد",
            "perpetual futures market mechanics mark price index price margin liquidation contract specifications",
            listOf("https://www.cftc.gov/LearnAndProtect/AdvisoriesAndArticles/FuturesMarketBasics/index.htm")),
        Module("technical_analysis", "تحلیل تکنیکال و رفتار قیمت",
            "کندل، روند، حمایت و مقاومت، شکست، بازگشت، میانگین‌ها و اسیلاتورها",
            "technical analysis candlestick chart trend reversal support resistance moving averages oscillators course",
            listOf("https://www.cmegroup.com/education/courses/technical-analysis")),
        Module("trade_management", "مدیریت معامله و ساختار ورود و خروج",
            "تعریف ورود، حدضرر، هدف، نسبت بازده به ریسک و مدیریت معامله باز",
            "trade management entry exit stop loss take profit risk reward futures course",
            listOf("https://www.cmegroup.com/education/courses/trade-and-risk-management")),
        Module("risk_of_ruin", "مدیریت سرمایه و بقا",
            "اندازه موقعیت، افت سرمایه، ریسک نابودی، محدودیت زیان و جلوگیری از بیش‌معامله‌گری",
            "position sizing drawdown risk of ruin overtrading futures risk management",
            listOf("https://www.cmegroup.com/education/courses/trade-and-risk-management",
                "https://www.cftc.gov/LearnAndProtect/EducationCenter/checklistbeforeyoutrade.html")),
        Module("market_microstructure", "عمق بازار و ریزساختار",
            "اسپرد، عمق سفارش، نقدشوندگی، عدم‌تعادل سفارش‌ها و اثر بازار",
            "market microstructure order book depth bid ask spread liquidity market impact futures",
            listOf("https://www.cmegroup.com/education/practice")),
        Module("derivatives_costs", "فاندینگ و هزینه‌های مشتقه",
            "کارمزد، فاندینگ، لغزش، اسلیپیج، مارجین و هزینه واقعی اجرای سفارش",
            "perpetual futures funding rate fees slippage spread execution costs liquidation",
            listOf("https://www.cftc.gov/LearnAndProtect/AdvisoriesAndArticles/FuturesMarketBasics/index.htm")),
        Module("quant_research", "آمار و پژوهش کمی",
            "توزیع بازده، نوسان، هم‌بستگی، آزمون فرضیه، نمونه کافی و عدم قطعیت",
            "quantitative trading research statistical significance return distribution volatility correlation",
            listOf("https://www.cmegroup.com/education/courses/trading-and-analysis")),
        Module("backtest_validation", "بک‌تست و اعتبارسنجی زمانی",
            "جلوگیری از نگاه‌به‌آینده، نشت داده، انتخاب بیش‌ازحد پارامتر و آزمون خارج نمونه",
            "financial time series walk forward validation lookahead bias data leakage overfitting backtesting",
            listOf("https://www.cftc.gov/LearnAndProtect/AdvisoriesAndArticles/fraudadv_tradingsystem.html")),
        Module("execution_quality", "کیفیت اجرا",
            "تفاوت قیمت نظری و پرشدن واقعی، سفارش ناقص، تأخیر، لغزش و نقدشوندگی",
            "futures order execution quality slippage partial fills latency liquidity transaction costs",
            listOf("https://www.cmegroup.com/education/practice")),
        Module("machine_learning", "یادگیری ماشین و کالیبراسیون",
            "مقایسه با خط مبنا، کالیبراسیون احتمال، تشخیص تغییر رژیم و ارزیابی پیش‌رونده",
            "machine learning financial time series calibration Brier score concept drift prequential evaluation",
            listOf("https://www.cmegroup.com/education/courses/trading-and-analysis")),
        Module("behavioral_discipline", "روان‌شناسی و انضباط معامله‌گر",
            "سوگیری تأییدی، انتقام از بازار، ترس از جا ماندن و پایبندی به قواعد",
            "trading psychology behavioral finance loss aversion confirmation bias revenge trading discipline",
            listOf("https://www.cmegroup.com/education/courses/trade-and-risk-management")),
        Module("research_integrity", "اعتبار منابع و سلامت پژوهش",
            "تفکیک شواهد از تبلیغات، ثبت منبع، تاریخ، فرض‌ها و محدودیت نتایج فرضی",
            "how to evaluate trading systems hypothetical performance claims backtest limitations fees",
            listOf("https://www.cftc.gov/LearnAndProtect/AdvisoriesAndArticles/learn_to_trade_without_scam.htm",
                "https://www.cftc.gov/LearnAndProtect/AdvisoriesAndArticles/fraudadv_tradingsystem.html"))
    )

    fun seed(context: Context): Int {
        var inserted = 0
        modules.forEach { module ->
            val payload = JSONObject().apply {
                put("moduleId", module.id)
                put("title", module.title)
                put("objective", module.objective)
                put("researchQuery", module.researchQuery)
                put("sources", JSONArray(module.sources))
                put("trustState", "CURRICULUM_REFERENCE_ONLY_REQUIRES_REVIEW")
                put("ordersAuthorized", false)
            }
            if (ZoroPermanentKnowledgeLibrary.append(
                    context, "curriculum_v1_${module.id}", "curriculum_module", payload, 0L
                )) inserted++
        }
        return inserted
    }

    fun researchQueries(): List<String> = modules.map { it.researchQuery }
}
