package com.cryptoaipro.monitor

import android.content.Intent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexusServiceRecoveryPolicyTest {
    @Test fun rebootResumesOnlyPreviouslyEnabledMonitoring() {
        assertTrue(NexusServiceRecoveryPolicy.shouldResume(Intent.ACTION_BOOT_COMPLETED, true))
        assertTrue(NexusServiceRecoveryPolicy.shouldResume(Intent.ACTION_MY_PACKAGE_REPLACED, true))
        assertFalse(NexusServiceRecoveryPolicy.shouldResume(Intent.ACTION_BOOT_COMPLETED, false))
    }

    @Test fun unrelatedBroadcastsNeverStartMonitoring() {
        assertFalse(NexusServiceRecoveryPolicy.shouldResume(Intent.ACTION_AIRPLANE_MODE_CHANGED, true))
        assertFalse(NexusServiceRecoveryPolicy.shouldResume(null, true))
    }
}
