package com.qvacell.app.service

import android.content.Context
import android.provider.Telephony
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object DashboardCapture {
    /** Historical SMS scan, independent of live incoming-SMS capture. */
    suspend fun triggerSmsBackfill(context: Context, repository: DashboardDataRepository): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val cursor = context.contentResolver.query(
                    Telephony.Sms.Inbox.CONTENT_URI,
                    arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.SUBSCRIPTION_ID, Telephony.Sms.DATE_SENT),
                    "address COLLATE NOCASE IN (?, ?)",
                    arrayOf("ETECSA", "Cubacel"),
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
                        val sub = it.getColumnIndexOrThrow(Telephony.Sms.SUBSCRIPTION_ID)
                        if (it.isNull(sub)) continue
                        val sent = it.getLong(it.getColumnIndexOrThrow(Telephony.Sms.DATE_SENT))
                        repository.recordSmsBody(sender, body, sent.takeIf { time -> time > 0 } ?: date, it.getInt(sub))
                    }
                }
                runCatching { AutoEventNotificationScheduler.sync(context) }
                true
            } catch (_: RuntimeException) {
                false
            }
        }
}
