package com.qvacell.app.service

import android.content.Context
import com.qvacell.app.model.DashboardValueSnapshot
import com.qvacell.app.model.SourceKind
import android.provider.Telephony.Sms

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
        val count = UsageEstimateAccumulator()
        context.contentResolver.query(
            Sms.Sent.CONTENT_URI, arrayOf(Sms.ADDRESS),
            "${Sms.DATE} > ? AND ${Sms.SUBSCRIPTION_ID} = ?",
            arrayOf(anchor.capturedAt.toString(), sub.toString()), null
        )?.use { cursor ->
            while (cursor.moveToNext()) count.addSentSms(cursor.getString(0))
        } ?: return null
        return subtract(anchor, count.smsSent.toLong())
    }

    fun subtract(anchor: DashboardValueSnapshot, used: Long): DashboardValueSnapshot? {
        val base = anchor.numericValue ?: return null
        if (anchor.sourceKind == SourceKind.ESTIMATED || used < 0) return null
        return anchor.copy(numericValue = (base - used).coerceAtLeast(0.0), sourceKind = SourceKind.ESTIMATED)
    }
}
