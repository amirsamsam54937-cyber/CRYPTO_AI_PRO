package com.cryptoaipro.monitor

import org.junit.Assert.assertTrue
import org.junit.Test

class NexusGoalExecutorTest {
    @Test fun everyMindPhaseHasConcreteResearchTopics() {
        val phases = listOf(
            "SELF_CHECK", "VALIDATION_RESEARCH", "DATA_QUALITY_REVIEW",
            "ADVERSARIAL_REVIEW", "VOLATILITY_ADAPTATION",
            "MODEL_CONFLICT_REVIEW", "CONTINUOUS_REASONING"
        )
        phases.forEach { phase ->
            val topics = NexusGoalExecutor.topicsForPhase(phase)
            assertTrue("$phase must define at least two research topics", topics.size >= 2)
            assertTrue("$phase must not contain blank topics", topics.all { it.isNotBlank() })
        }
    }

    @Test fun adverseReviewTargetsEntryAndExecutionFailureModes() {
        val topics = NexusGoalExecutor.topicsForPhase("ADVERSARIAL_REVIEW").joinToString(" ").lowercase()
        assertTrue(topics.contains("false breakout"))
        assertTrue(topics.contains("slippage"))
    }

    @Test fun validationPhaseTargetsOutOfSampleCalibration() {
        val topics = NexusGoalExecutor.topicsForPhase("VALIDATION_RESEARCH").joinToString(" ").lowercase()
        assertTrue(topics.contains("walk forward"))
        assertTrue(topics.contains("brier"))
    }
}
