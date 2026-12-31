package com.qvacell.app.service

import android.content.Context

object DashboardCapture {
    suspend fun triggerSmsBackfill(context: Context, repository: DashboardDataRepository): Boolean = false
}
