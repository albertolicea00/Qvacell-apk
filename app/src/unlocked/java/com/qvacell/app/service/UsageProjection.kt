package com.qvacell.app.service

import android.content.ComponentName
import android.content.Context
import android.net.TrafficStats
import android.os.Build
import android.provider.CallLog.Calls
import android.provider.Settings
import android.provider.Telephony.Sms
import android.telecom.PhoneAccountHandle
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import com.qvacell.app.model.DashboardValueSnapshot
import com.qvacell.app.model.SourceKind
import kotlin.math.roundToLong

/** Recalculate from the confirmed reading so refreshes never debit the same usage twice. */
internal object UsageProjection {
    fun readSms(context: Context, sub: Int, anchor: DashboardValueSnapshot): DashboardValueSnapshot? =
        try {
            collectSms(context, sub, anchor)
        } catch (_: RuntimeException) {
            // The provider may be unavailable or permission revoked while the screen is open.
            null
        }

    private fun collectSms(context: Context, sub: Int, anchor: DashboardValueSnapshot): DashboardValueSnapshot? {
        val count = UsageEstimateAccumulator()
        context.contentResolver.query(
            Sms.Sent.CONTENT_URI, arrayOf(Sms.ADDRESS),
            "${Sms.DATE} > ? AND ${Sms.SUBSCRIPTION_ID} = ?",
            arrayOf(anchor.capturedAt.toString(), sub.toString()), null
        )?.use { cursor ->
            while (cursor.moveToNext()) count.addSentSms(cursor.getString(0))
        } ?: return null
        return subtractSms(anchor, count.smsSent.toLong())
    }

    fun subtractSms(anchor: DashboardValueSnapshot, used: Long): DashboardValueSnapshot? {
        val base = anchor.numericValue ?: return null
        if (anchor.sourceKind == SourceKind.ESTIMATED || used < 0) return null
        return anchor.copy(numericValue = (base - used).coerceAtLeast(0.0), sourceKind = SourceKind.ESTIMATED)
    }

    fun readCalls(context: Context, sub: Int, anchor: DashboardValueSnapshot): DashboardValueSnapshot? =
        try {
            collectCalls(context, sub, anchor)
        } catch (_: RuntimeException) {
            // The provider may be unavailable or permission revoked while the screen is open.
            null
        }

    private fun collectCalls(context: Context, sub: Int, anchor: DashboardValueSnapshot): DashboardValueSnapshot? {
        val single = SimUtils.getActiveSubscriptions(context).singleOrNull()?.subscriptionId == sub
        if (!single && Build.VERSION.SDK_INT < 30) return null
        val phone = context.getSystemService(TelephonyManager::class.java) ?: return null
        var seconds = 0L
        context.contentResolver.query(
            Calls.CONTENT_URI,
            arrayOf(Calls.NUMBER, Calls.DURATION, Calls.PHONE_ACCOUNT_COMPONENT_NAME, Calls.PHONE_ACCOUNT_ID),
            "${Calls.DATE} > ? AND ${Calls.TYPE} = ? AND ${Calls.DURATION} > 0",
            arrayOf(anchor.capturedAt.toString(), Calls.OUTGOING_TYPE.toString()), null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                if (com.qvacell.app.model.CubanPhoneNumber.normalize(cursor.getString(0).orEmpty()) == null) continue
                if (Build.VERSION.SDK_INT >= 30) {
                    val component = cursor.getString(2)?.let { ComponentName.unflattenFromString(it) }
                    val id = cursor.getString(3)
                    if (component == null || id == null) {
                        if (!single) return null
                    } else {
                        val accountSub = phone.getSubscriptionId(PhoneAccountHandle(component, id))
                        if (accountSub < 0 && !single) return null
                        if (accountSub != sub) continue
                    }
                }
                seconds += cursor.getLong(1)
            }
        } ?: return null
        return subtractCalls(anchor, seconds)
    }

    fun subtractCalls(anchor: DashboardValueSnapshot, used: Long): DashboardValueSnapshot? {
        val base = anchor.numericValue ?: return null
        if (anchor.sourceKind == SourceKind.ESTIMATED || used < 0) return null
        val seconds = ((base * 60).roundToLong() - used).coerceAtLeast(0)
        val duration = String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
        return anchor.copy(numericValue = seconds / 60.0, textValue = duration, sourceKind = SourceKind.ESTIMATED)
    }

    fun readData(context: Context, sub: Int, anchor: DashboardValueSnapshot): DashboardValueSnapshot? =
        try {
            collectData(context, sub, anchor)
        } catch (_: RuntimeException) {
            // The provider may be unavailable or permission revoked while the screen is open.
            null
        }

    private fun collectData(context: Context, sub: Int, anchor: DashboardValueSnapshot): DashboardValueSnapshot? {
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
        return subtractData(anchor, total - start)
    }

    fun subtractData(anchor: DashboardValueSnapshot, used: Long): DashboardValueSnapshot? {
        val base = anchor.numericValue ?: return null
        if (anchor.sourceKind == SourceKind.ESTIMATED || used < 0) return null
        val remaining = (base - used / 1048576.0).coerceAtLeast(0.0)
        return anchor.copy(numericValue = remaining, sourceKind = SourceKind.ESTIMATED)
    }
}
