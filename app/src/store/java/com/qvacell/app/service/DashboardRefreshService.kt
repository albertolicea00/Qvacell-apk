package com.qvacell.app.service

import android.content.Context
import com.qvacell.app.data.CatalogRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object DashboardRefreshService {
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing

    private val _currentCodeId = MutableStateFlow<String?>(null)
    val currentCodeId: StateFlow<String?> = _currentCodeId

    val needsCallPermission: StateFlow<Boolean> = MutableStateFlow(false)
    fun onCallPermissionGranted() = Unit

    private val _refreshFailure = MutableStateFlow<String?>(null)
    val refreshFailure: StateFlow<String?> = _refreshFailure

    private val _lineTypeSuggestion = MutableStateFlow<LineTypeSuggestion?>(null)
    val lineTypeSuggestion: StateFlow<LineTypeSuggestion?> = _lineTypeSuggestion

    fun clearLineTypeSuggestion() {
        _lineTypeSuggestion.value = null
        _refreshFailure.value = null
    }

    fun refresh(context: Context, catalogRepository: CatalogRepository, dashboardRepository: DashboardDataRepository) = Unit
}
