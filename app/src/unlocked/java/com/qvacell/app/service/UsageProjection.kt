package com.qvacell.app.service

import android.content.Context
import com.qvacell.app.model.DashboardValueSnapshot
import com.qvacell.app.model.SourceKind
import android.net.TrafficStats
import android.provider.Settings
import android.telephony.SubscriptionManager

/** Recalculate from the confirmed reading so refreshes never debit the same usage twice. */
internal object UsageProjection {
    fun read(context: Context, sub: Int, anchor: DashboardValueSnapshot): DashboardValueSnapshot? =
        try {
            collect(context, sub, anchor)
        } catch (_: RuntimeException) {
            // The provider may be unavailable or permission revoked while the screen is open.
            null
        }

    private fun collect(context: Context, sub: Int, anchor: DashboardValueSnapshot): DashboardValueSnapshot? {
        val prefs = context.getSharedPreferences("mobile_usage", Context.MODE_PRIVATE)
        if (SimUtils.getActiveSubscriptions(context).singleOrNull()?.subscriptionId != sub ||
            SubscriptionManager.getDefaultDataSubscriptionId() != sub) {
            // A device-wide counter cannot separate the traffic of different SIMs.
            prefs.edit().remove("boot").apply()
            return null
        }
        val rx = TrafficStats.getMobileRxBytes()
        val tx = TrafficStats.getMobileTxBytes()
        if (rx < 0 || tx < 0) return null
        val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        if (boot < 0) return null
        val key = "$sub:${anchor.id}:${anchor.capturedAt}"
        val total = rx + tx
        if (prefs.getString("reading", null) != key) {
            if (!prefs.edit().putString("reading", key).putInt("boot", boot)
                    .putLong("start", total).commit()) return null
        }
        val start = prefs.getLong("start", -1)
        // Never treat a reboot or counter reset as a new confirmed allowance.
        if (prefs.getInt("boot", -1) != boot || start !in 0..total) return null
        return subtract(anchor, total - start)
    }

    fun subtract(anchor: DashboardValueSnapshot, used: Long): DashboardValueSnapshot? {
        val base = anchor.numericValue ?: return null
        if (anchor.sourceKind == SourceKind.ESTIMATED || used < 0) return null
        val remaining = (base - used / 1048576.0).coerceAtLeast(0.0)
        return anchor.copy(numericValue = remaining, sourceKind = SourceKind.ESTIMATED)
    }
}
