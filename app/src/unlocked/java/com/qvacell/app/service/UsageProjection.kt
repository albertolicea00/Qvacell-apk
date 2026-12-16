package com.qvacell.app.service

import android.content.Context
import com.qvacell.app.model.DashboardValueSnapshot
import com.qvacell.app.model.SourceKind
import android.provider.CallLog.Calls
import android.os.Build
import android.content.ComponentName
import android.telecom.PhoneAccountHandle
import android.telephony.TelephonyManager
import kotlin.math.roundToLong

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
        return subtract(anchor, seconds)
    }

    fun subtract(anchor: DashboardValueSnapshot, used: Long): DashboardValueSnapshot? {
        val base = anchor.numericValue ?: return null
        if (anchor.sourceKind == SourceKind.ESTIMATED || used < 0) return null
        val seconds = ((base * 60).roundToLong() - used).coerceAtLeast(0)
        val duration = String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
        return anchor.copy(numericValue = seconds / 60.0, textValue = duration, sourceKind = SourceKind.ESTIMATED)
    }
}
