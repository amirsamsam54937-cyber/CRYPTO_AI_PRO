package com.cryptoaipro.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

/** Resumes only a monitoring session that the user explicitly enabled before reboot/update. */
internal object NexusServiceRecoveryPolicy {
    fun shouldResume(action: String?, monitoringEnabled: Boolean): Boolean =
        monitoringEnabled && (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED)
}

class NexusServiceRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val enabled = context.getSharedPreferences("wolf_app_settings", Context.MODE_PRIVATE)
            .getBoolean("background_monitoring", false)
        if (!NexusServiceRecoveryPolicy.shouldResume(intent?.action, enabled)) return

        val serviceIntent = Intent(context, HopeHunterMonitorService::class.java).apply {
            action = HopeHunterMonitorService.ACTION_START
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
            ZoroDiagnostics.record(
                context, "NEXUS Service Recovery", "INFO",
                "userEnabledMonitoring=true; trigger=${intent?.action}; resumeRequested=true"
            )
        }.onFailure { error ->
            ZoroDiagnostics.record(
                context, "NEXUS Service Recovery", "ERROR",
                "resume failed: ${error.message ?: error.javaClass.simpleName}"
            )
        }
    }
}
