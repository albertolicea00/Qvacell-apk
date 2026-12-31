package com.qvacell.app.service

import android.content.Context

object DashboardCapture {
    fun scheduleEstimationIfEnabled(context: Context, enabled: Boolean) = Unit

    suspend fun triggerSmsBackfill(context: Context, repository: DashboardDataRepository): Boolean = false
}
