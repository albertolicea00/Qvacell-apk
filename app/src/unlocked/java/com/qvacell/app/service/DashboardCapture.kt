package com.qvacell.app.service

import android.content.Context
import android.telecom.PhoneAccountHandle
import android.provider.Telephony
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object DashboardCapture {
    internal fun onDirectCall(context: Context, inquiryId: String?, account: PhoneAccountHandle?) =
        UssdDialogService.onDial(context, inquiryId, account)

    fun scheduleEstimationIfEnabled(context: Context, enabled: Boolean) {
        if (enabled) EstimationScheduler(context).schedule() else EstimationScheduler(context).cancel()
    }

    /** One-time historical SMS scan, independent of live incoming-SMS capture. */
    suspend fun triggerSmsBackfill(context: Context, repository: DashboardDataRepository): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val cursor = context.contentResolver.query(
                    Telephony.Sms.Inbox.CONTENT_URI,
                    arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
                    null,
                    null,
                    "${Telephony.Sms.DATE} ASC"
                ) ?: return@withContext false
                cursor.use {
                    val addressIdx = it.getColumnIndex(Telephony.Sms.ADDRESS)
                    val bodyIdx = it.getColumnIndex(Telephony.Sms.BODY)
                    val dateIdx = it.getColumnIndex(Telephony.Sms.DATE)
                    while (it.moveToNext()) {
                        val sender = it.getString(addressIdx) ?: continue
                        val body = it.getString(bodyIdx) ?: continue
                        val date = it.getLong(dateIdx)
                        if (EtecsaSmsFilter.isEtecsaMessage(sender, body)) {
                            repository.recordSmsBody(sender, body, date)
                        }
                    }
                }
                true
            } catch (_: SecurityException) {
                false
            }
        }
}
