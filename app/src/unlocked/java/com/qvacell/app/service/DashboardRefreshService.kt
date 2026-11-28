package com.qvacell.app.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.telephony.ServiceState
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.qvacell.app.R
import com.qvacell.app.data.CatalogRepository
import com.qvacell.app.data.FieldTypes
import com.qvacell.app.data.SettingsDataStore
import com.qvacell.app.model.UssdCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object DashboardRefreshService {

    private val REFRESH_ORDER = listOf(
        "bonus-usd-plans",
        "data-plan",
        "national-recharge-limit",
        "voice-balance",
        "sms-balance"
    )

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing

    private val _currentCodeId = MutableStateFlow<String?>(null)
    val currentCodeId: StateFlow<String?> = _currentCodeId

    private val _refreshFailure = MutableStateFlow<String?>(null)
    val refreshFailure: StateFlow<String?> = _refreshFailure

    private val _lineTypeSuggestion = MutableStateFlow<LineTypeSuggestion?>(null)
    val lineTypeSuggestion: StateFlow<LineTypeSuggestion?> = _lineTypeSuggestion

    fun clearLineTypeSuggestion() {
        _lineTypeSuggestion.value = null
        _refreshFailure.value = null
    }

    fun setCurrentCode(codeId: String?) {
        _currentCodeId.value = codeId
    }

    fun refresh(context: Context, catalogRepository: CatalogRepository, dashboardRepository: DashboardDataRepository) {
        launchRefresh(context, batch = true) {
            val settings = SettingsDataStore(context).simSelectorPreferences.first() ?: return@launchRefresh
            val line = SimUtils.resolveDashboardLine(context, settings.selectedSlot, settings.appearances)
            val subscriptionId = checkLine(context, line, batch = true) ?: return@launchRefresh
            var skipVoice = false
            var skipSms = false
            var completedQuerySuccessfully = false

            val refreshCodes = if (line.isCorporate) listOf(line.balanceCodeId)
                else listOf(line.balanceCodeId) + REFRESH_ORDER
            for (codeId in refreshCodes) {
                if (skipVoice && codeId == "voice-balance") continue
                if (skipSms && codeId == "sms-balance") continue

                val code = catalogRepository.findCodeById(codeId)
                if (code == null) {
                    _refreshFailure.value = context.getString(R.string.dashboard_refresh_stopped)
                    break
                }
                val succeeded = query(
                    context, code, line, subscriptionId, dashboardRepository,
                    batch = true, previousQuerySucceeded = completedQuerySuccessfully
                )
                if (!succeeded) break

                completedQuerySuccessfully = true
                if (codeId == line.balanceCodeId) {
                    val current = dashboardRepository.getCurrentValues(subscriptionId)
                    skipVoice = current[FieldTypes.VOICE_MINUTES_REMAINING] == null
                    skipSms = current[FieldTypes.SMS_COUNT_REMAINING] == null
                }
            }
        }
    }

    fun refreshCode(
        context: Context,
        code: UssdCode,
        line: SimUtils.DashboardLine,
        dashboardRepository: DashboardDataRepository
    ) {
        launchRefresh(context, batch = false) {
            val subscriptionId = checkLine(context, line, batch = false) ?: return@launchRefresh
            if (code.id in setOf("main-balance", "corp-balance") && code.id != line.balanceCodeId) {
                _refreshFailure.value = context.getString(R.string.dashboard_refresh_sim_not_applicable)
                return@launchRefresh
            }
            query(context, code, line, subscriptionId, dashboardRepository, batch = false)
        }
    }

    private fun launchRefresh(context: Context, batch: Boolean, refresh: suspend () -> Unit) {
        if (_currentCodeId.value != null || !_isRefreshing.compareAndSet(false, true)) return
        clearLineTypeSuggestion()
        if (!DialService.hasCallPermission(context)) {
            _refreshFailure.value = context.getString(R.string.dashboard_refresh_call_permission)
            _isRefreshing.value = false
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("DashboardRefresh", "Dashboard query failed", e)
                _refreshFailure.value = context.getString(
                    if (batch) R.string.dashboard_refresh_parse_failed_batch else R.string.dashboard_refresh_parse_failed
                )
            } finally {
                _currentCodeId.value = null
                _isRefreshing.value = false
            }
        }
    }

    private fun checkLine(context: Context, line: SimUtils.DashboardLine, batch: Boolean): Int? {
        val status = CubacelStatus.forSubscription(context, line.subscriptionId)
        val subscriptionId = line.subscriptionId
        val warning = when {
            line.needsSelection -> R.string.dashboard_choose_sim
            status.blocksDashboardRefresh || subscriptionId == null -> status.warningRes ?: R.string.dashboard_choose_sim
            !hasDashboardService(context, subscriptionId) -> {
                if (batch) R.string.dashboard_refresh_no_service else R.string.dashboard_refresh_no_service_query
            }
            else -> return subscriptionId
        }
        _refreshFailure.value = context.getString(warning)
        return null
    }

    private suspend fun query(
        context: Context,
        code: UssdCode,
        line: SimUtils.DashboardLine,
        subscriptionId: Int,
        dashboardRepository: DashboardDataRepository,
        batch: Boolean,
        previousQuerySucceeded: Boolean = false
    ): Boolean {
        _currentCodeId.value = code.id
        val status = CubacelStatus.forSubscription(context, subscriptionId)
        if (status.blocksDashboardRefresh) {
            _refreshFailure.value = context.getString(requireNotNull(status.warningRes))
            return false
        }
        val result = if (hasDashboardService(context, subscriptionId)) {
            requestUssdSuspend(context, code, subscriptionId)
        } else {
            UssdCaptureResult.Failure("service_lost")
        }

        when (result) {
            is UssdCaptureResult.Success -> {
                val suggestion = LineTypeSuggestion.fromBalanceResponse(line, code, result.response)
                if (suggestion != null) {
                    _lineTypeSuggestion.value = suggestion
                    _refreshFailure.value = context.getString(
                        if (suggestion.isCorporate) R.string.dashboard_refresh_possible_corporate
                        else R.string.dashboard_refresh_possible_personal
                    )
                } else if (MmiErrorClassifier.isMmiErrorResponse(result.response)) {
                    reportFailure(context, "mmi_error", batch, subscriptionId, previousQuerySucceeded)
                } else if (dashboardRepository.recordUssdParse(code.id, result.response, subscriptionId = subscriptionId)) {
                    return true
                } else {
                    _refreshFailure.value = context.getString(
                        if (batch) R.string.dashboard_refresh_parse_failed_batch else R.string.dashboard_refresh_parse_failed
                    )
                }
            }
            is UssdCaptureResult.Failure ->
                reportFailure(context, result.reason, batch, subscriptionId, previousQuerySucceeded)
        }
        return false
    }

    private fun reportFailure(
        context: Context,
        reason: String,
        batch: Boolean,
        subscriptionId: Int,
        previousQuerySucceeded: Boolean
    ) {
        if (reason == "service_lost" || !hasDashboardService(context, subscriptionId)) {
            _refreshFailure.value = context.getString(R.string.dashboard_refresh_service_lost)
            return
        }
        val cause = context.getString(
            if (reason == "timeout") R.string.dashboard_refresh_ussd_timeout
            else R.string.dashboard_refresh_ussd_failed
        )
        val stopped = if (batch) context.getString(R.string.dashboard_refresh_stopped) else null
        val advice = context.getString(
            if (!previousQuerySucceeded && stillOnLte(context, subscriptionId)) R.string.dashboard_refresh_advice_4g
            else R.string.dashboard_refresh_advice_signal
        )
        _refreshFailure.value = listOfNotNull(cause, stopped, advice).joinToString(" ")
    }

    private suspend fun requestUssdSuspend(
        context: Context,
        code: UssdCode,
        subscriptionId: Int
    ): UssdCaptureResult = suspendCancellableCoroutine { cont ->
        UssdCaptureService.requestUssd(context, code, subscriptionId) { result ->
            if (cont.isActive) cont.resume(result)
        }
    }

    private fun hasDashboardService(context: Context, subscriptionId: Int): Boolean {
        if (Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1) return false
        val telephonyManager = context.getSystemService(TelephonyManager::class.java)
            ?.createForSubscriptionId(subscriptionId)
        val state = try {
            telephonyManager?.serviceState?.state
        } catch (_: SecurityException) {
            null
        } catch (_: UnsupportedOperationException) {
            null
        }
        return state == null || state == ServiceState.STATE_IN_SERVICE
    }

    private fun stillOnLte(context: Context, subscriptionId: Int): Boolean {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) !=
            PackageManager.PERMISSION_GRANTED) return false
        val telephonyManager = context.getSystemService(TelephonyManager::class.java)
            ?.createForSubscriptionId(subscriptionId)
            ?: return false
        return try {
            val voice = telephonyManager.voiceNetworkType
            val observed = if (voice != TelephonyManager.NETWORK_TYPE_UNKNOWN) voice
                else telephonyManager.dataNetworkType
            observed == TelephonyManager.NETWORK_TYPE_LTE || observed == TelephonyManager.NETWORK_TYPE_NR
        } catch (_: SecurityException) {
            false
        }
    }
}
