package com.qvacell.app.service

import android.content.Context
import android.provider.Telephony
import android.util.Log
import com.qvacell.app.R
import com.qvacell.app.data.SettingsDataStore
import com.qvacell.app.model.UssdCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full/sideload-flavor implementation — same package + object name + function signatures as the
 * play-flavor stand-in in app/src/play, so app/src/main call sites compile against either flavor
 * without any shared interface. This is the single seam between the capture mechanism and the
 * rest of the app.
 */
object DashboardCapture {

    /** Shows the carrier reply for manual inquiries and stores readings supported by the dashboard. */
    fun runInquiry(
        context: Context,
        code: UssdCode,
        repository: DashboardDataRepository,
        onResult: (String) -> Unit
    ) {
        if (DashboardRefreshService.currentCodeId.value != null || DashboardRefreshService.isRefreshing.value) {
            onResult(context.getString(R.string.inquiry_in_progress))
            return
        }
        val appContext = context.applicationContext
        DashboardRefreshService.setCurrentCode(code.id)
        CoroutineScope(Dispatchers.Main).launch {
            val reply = try {
                withContext(Dispatchers.IO) {
                    captureInquiry(appContext, code, repository)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("DashboardCapture", "Manual USSD query failed", e)
                appContext.getString(R.string.dashboard_refresh_ussd_failed)
            } finally {
                DashboardRefreshService.setCurrentCode(null)
            }
            onResult(reply)
        }
    }

    private suspend fun captureInquiry(
        context: Context,
        code: UssdCode,
        repository: DashboardDataRepository
    ): String {
        val preferences = SettingsDataStore(context).simSelectorPreferences.first()
            ?: return context.getString(R.string.dashboard_choose_sim)
        val line = SimUtils.resolveDashboardLine(context, preferences.selectedSlot, preferences.appearances)
        if (line.needsSelection) return context.getString(R.string.dashboard_choose_sim)

        return when (val result = UssdCaptureService.requestUssd(context, code, line.subscriptionId)) {
            is UssdCaptureResult.Success -> {
                val response = result.response.trim()
                if (response.isBlank()) return context.getString(R.string.dashboard_refresh_ussd_failed)

                // Manual balance inquiries can target either line type. Keep readings from the
                // other balance code out of the active dashboard.
                val otherBalance = code.id in setOf("main-balance", "corp-balance") && code.id != line.balanceCodeId
                if (!otherBalance && !MmiErrorClassifier.isMmiErrorResponse(response)) {
                    try {
                        repository.recordUssdParse(code.id, response, subscriptionId = line.subscriptionId)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e("DashboardCapture", "Could not save the manual USSD reply", e)
                    }
                }
                response
            }
            is UssdCaptureResult.Failure -> context.getString(
                if (result.reason == "timeout") R.string.dashboard_refresh_ussd_timeout
                else R.string.dashboard_refresh_ussd_failed
            )
        }
    }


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
                true
            } catch (_: RuntimeException) {
                false
            }
        }
}
