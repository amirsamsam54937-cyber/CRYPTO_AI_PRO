package com.cryptoaipro.monitor

/**
 * Converts an absolute UP/DOWN model probability into agreement with a technical signal.
 * The model's label is future price direction, not probability that the technical signal wins.
 */
internal object NeuralSignalAlignment {
    data class ResearchInfluence(
        val scoreDelta: Int,
        val veto: Boolean,
        val alignedVotes: Int,
        val opposedVotes: Int,
        val explanation: String
    )

    /**
     * Bounded, direct participation for the ten-member research panel.
     * The current 1h/6h model is not validated for trading, so it may modestly
     * strengthen/weaken an existing technical candidate and may veto only an
     * exceptionally strong opposing panel. It can never originate a direction.
     */
    fun researchInfluence(
        technicalDirection: String,
        memberProbabilities: List<Double>,
        outOfDistribution: Boolean,
        highDisagreement: Boolean
    ): ResearchInfluence {
        if (technicalDirection !in setOf("LONG_BIAS", "SHORT_BIAS") ||
            memberProbabilities.size != 10 ||
            memberProbabilities.any { !it.isFinite() || it !in 0.0..1.0 } ||
            outOfDistribution || highDisagreement
        ) return ResearchInfluence(0, false, 0, 0, "پنل عصبی ناقص، نامطمئن یا خارج از توزیع است")

        val isLong = technicalDirection == "LONG_BIAS"
        val aligned = memberProbabilities.count { if (isLong) it >= 0.58 else it <= 0.42 }
        val opposed = memberProbabilities.count { if (isLong) it <= 0.42 else it >= 0.58 }
        val mean = memberProbabilities.average()
        val strongOpposition = if (isLong) mean <= 0.38 else mean >= 0.62

        return when {
            opposed >= 9 && strongOpposition ->
                ResearchInfluence(-4, true, aligned, opposed,
                    "۹ یا ۱۰ متخصص با قدرت بالا مخالف جهت فنی‌اند؛ سیگنال متوقف شد")
            aligned >= 8 ->
                ResearchInfluence(3, false, aligned, opposed,
                    "حداقل ۸ متخصص عصبی با جهت فنی همسو هستند؛ تقویت محدود")
            opposed >= 8 ->
                ResearchInfluence(-3, false, aligned, opposed,
                    "حداقل ۸ متخصص عصبی مخالف جهت فنی‌اند؛ تضعیف محدود")
            aligned >= 7 ->
                ResearchInfluence(1, false, aligned, opposed,
                    "اکثریت نسبی متخصصان عصبی همسو هستند")
            opposed >= 7 ->
                ResearchInfluence(-2, false, aligned, opposed,
                    "اکثریت نسبی متخصصان عصبی مخالف‌اند")
            else -> ResearchInfluence(0, false, aligned, opposed,
                "اجماع عصبی برای اثرگذاری کافی نیست")
        }
    }

    fun influenceWeight(validated: Boolean, memberCount: Int, highDisagreement: Boolean): Double {
        if (memberCount != 10) return 0.0
        return when {
            validated && highDisagreement -> 0.10
            validated -> 0.25
            highDisagreement -> 0.0
            else -> 0.08
        }
    }

    fun experimentalConfidenceAdjustment(
        validated: Boolean,
        alignedVotes: Int,
        opposedVotes: Int,
        neuralStrength: Int
    ): Int {
        if (validated) return when {
            alignedVotes >= 8 && neuralStrength >= 25 -> 4
            opposedVotes >= 7 -> -6
            alignedVotes >= 6 -> 2
            else -> -2
        }
        if (neuralStrength < 55) return 0
        return when {
            alignedVotes >= 8 -> 2
            opposedVotes >= 8 -> -2
            else -> 0
        }
    }

    fun predictedDirection(probabilityUp: Double, decisionThreshold: Double = 0.55): String {
        require(probabilityUp.isFinite() && probabilityUp in 0.0..1.0)
        require(decisionThreshold.isFinite() && decisionThreshold in 0.5..1.01)
        return when {
            decisionThreshold > 1.0 -> "NEUTRAL"
            probabilityUp >= decisionThreshold -> "LONG_BIAS"
            probabilityUp <= 1.0 - decisionThreshold -> "SHORT_BIAS"
            else -> "NEUTRAL"
        }
    }

    fun adjustedConfidence(
        technicalConfidence: Int,
        technicalDirection: String,
        probabilityUp: Double,
        modelWeight: Double = 0.10
    ): Int {
        require(technicalConfidence in 0..100)
        require(modelWeight in 0.0..0.25)
        val predicted = predictedDirection(probabilityUp)
        if (predicted == "NEUTRAL") return technicalConfidence
        val strength = (maxOf(probabilityUp, 1.0 - probabilityUp) * 100.0)
            .toInt().coerceIn(50, 99)
        val aligned = if (predicted == technicalDirection) strength else 100 - strength
        return (technicalConfidence * (1.0 - modelWeight) + aligned * modelWeight)
            .toInt().coerceIn(0, 100)
    }
}
