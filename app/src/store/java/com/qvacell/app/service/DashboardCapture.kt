package com.qvacell.app.service

import android.content.Context
import android.telecom.PhoneAccountHandle

object DashboardCapture {
    internal fun onDirectCall(context: Context, inquiryId: String?, account: PhoneAccountHandle?) =
        Unit

    fun scheduleEstimationIfEnabled(context: Context, enabled: Boolean) = Unit

    suspend fun triggerSmsBackfill(context: Context, repository: DashboardDataRepository): Boolean = false
}
