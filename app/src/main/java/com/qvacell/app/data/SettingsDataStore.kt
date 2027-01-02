package com.qvacell.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.qvacell.app.service.SimUtils
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "qvacell_settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

class SettingsDataStore(private val context: Context) {

    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val defaultTabKey = stringPreferencesKey("default_tab")
    private val accentColorKey = stringPreferencesKey("accent_color")
    private val debugDbSearchKey = stringPreferencesKey("debug_db_search_enabled")
    private val quickPurchaseNoConfirmKey = booleanPreferencesKey("quick_purchase_no_confirm_default")
    private val showNetworkStatusKey = booleanPreferencesKey("show_network_status")
    private val contactCallModeKey = stringPreferencesKey("contact_call_mode")
    private val smsSentEstimateKey = booleanPreferencesKey("estimate_usage")
    val smsSentEstimateEnabled = context.dataStore.data.map { it[smsSentEstimateKey] ?: false }

    suspend fun setSmsSentEstimateEnabled(enabled: Boolean) {
        context.dataStore.edit { it[smsSentEstimateKey] = enabled }
    }

    private val callsEstimateKey = booleanPreferencesKey("estimate_calls")
    val callsEstimateEnabled = context.dataStore.data.map { it[callsEstimateKey] ?: false }

    suspend fun setCallsEstimateEnabled(enabled: Boolean) {
        context.dataStore.edit { it[callsEstimateKey] = enabled }
    }

    private val dataEstimateKey = booleanPreferencesKey("estimate_data")
    val dataEstimateEnabled = context.dataStore.data.map { it[dataEstimateKey] ?: false }

    suspend fun setDataEstimateEnabled(enabled: Boolean) {
        context.dataStore.edit { it[dataEstimateKey] = enabled }
    }

    private val smsCaptureEnabledKey = booleanPreferencesKey("sms_capture_enabled")
    private val smsHistoryEnabledKey = booleanPreferencesKey("sms_history_enabled_v2")
    private val hasCompletedOnboardingKey = booleanPreferencesKey("has_completed_onboarding")
    private val quickActionsStyleKey = stringPreferencesKey("quick_actions_style")
    private val cardTapModeKey = stringPreferencesKey("card_tap_mode")
    private val dashboardLoadingStyleKey = stringPreferencesKey("dashboard_loading_style")
    private val manualHiddenSectionsKey = stringSetPreferencesKey("manual_hidden_sections")
    private val selectedSimSlotKey = intPreferencesKey("selected_sim_slot")
    private val selectedSimSubscriptionIdKey = intPreferencesKey("selected_sim_subscription_id")
    private val numberRequestedKey = booleanPreferencesKey("sim_number_requested")
    private val simAppearancesKey = stringPreferencesKey("sim_appearances")
    private val simSwitchActionKey = stringPreferencesKey("sim_switch_action")
    private val staleDaysThresholdKey = intPreferencesKey("stale_days_threshold")
    private val autoUpdateCheckKey = stringPreferencesKey("auto_update_check")
    private val lastSuccessfulUpdateCheckAtKey = longPreferencesKey("last_successful_update_check_at")
    private val autoEventNotificationsEnabledKey = booleanPreferencesKey("auto_event_notifications_enabled")
    private val autoEventNotifyDaysBeforeKey = intPreferencesKey("auto_event_notify_days_before")
    private val autoEventNotifyHourKey = intPreferencesKey("auto_event_notify_hour")
    private val autoEventNotifyMinuteKey = intPreferencesKey("auto_event_notify_minute")
    private val persistentNotifEnabledKey = booleanPreferencesKey("persistent_notif_enabled")
    private val persistentNotifMetricsKey = stringSetPreferencesKey("persistent_notif_metrics")
    private val floatingBubbleEnabledKey = booleanPreferencesKey("floating_bubble_enabled")
    private val floatingBubbleMetricsKey = stringSetPreferencesKey("floating_bubble_metrics")

    /** Ask automatically once, even when multiple SIM cards are displayed. */
    suspend fun claimNumberPermissionPrompt(): Boolean {
        var first = false
        context.dataStore.edit {
            if (it[numberRequestedKey] != true) {
                it[numberRequestedKey] = true
                first = true
            }
        }
        return first
    }

    val themeMode = context.dataStore.data.map {
        ThemeMode.valueOf(it[themeModeKey] ?: ThemeMode.SYSTEM.name)
    }

    val defaultTab = context.dataStore.data.map {
        val tab = it[defaultTabKey] ?: "home"
        if (tab == "settings") "options" else tab
    }

    // Hex string, e.g. "#0099CC" — defaults to the brand cyan from the logo/iOS's Color.brandCyan.
    val accentColor = context.dataStore.data.map { it[accentColorKey] ?: DEFAULT_ACCENT_COLOR }

    val debugDatabaseSearchEnabled = context.dataStore.data.map {
        (it[debugDbSearchKey] ?: "false").toBoolean()
    }

    // "Activar por Defecto..." — Compras' own "Acción sin Confirmación" toggle starts matching
    // this every time that screen opens, same as iOS's AppStorage("quickPurchaseNoConfirmDefault").
    val quickPurchaseNoConfirmDefault = context.dataStore.data.map { it[quickPurchaseNoConfirmKey] ?: false }

    // "Aviso de señal celular" — shows a banner on Home/Compras/Ayuda/SMS warning about weak
    // cellular signal before a USSD dial, same AppStorage flag as iOS's showNetworkStatus.
    val showNetworkStatus = context.dataStore.data.map { it[showNetworkStatusKey] ?: false }

    // "dialer" (default) or "direct" for *99 and hidden-number calls from Contacts.
    val contactCallMode = context.dataStore.data.map { it[contactCallModeKey] ?: "dialer" }

    // New ETECSA SMS capture. Off by default.
    val smsCaptureEnabled = context.dataStore.data.map { it[smsCaptureEnabledKey] ?: false }

    val smsHistoryEnabled = context.dataStore.data.map { it[smsHistoryEnabledKey] ?: false }

    val hasCompletedOnboarding = context.dataStore.data.map { it[hasCompletedOnboardingKey] ?: false }

    // "filled" (default), "outline", or "list" for manual-dashboard actions.
    val quickActionsStyle = context.dataStore.data.map { it[quickActionsStyleKey] ?: "filled" }

    // How dashboard cards trigger USSD queries: double_tap (default), tap_confirm, tap,
    // long_confirm, long, triple_tap.
    val cardTapMode = context.dataStore.data.map { it[cardTapModeKey] ?: "double_tap" }
    val dashboardLoadingStyle = context.dataStore.data.map { it[dashboardLoadingStyleKey] ?: "sweep" }

    // Empty by default, so all manual-dashboard sections are visible.
    // Optional hidden sections: "consultas", "transferir", "recargar", "adelanta".
    val manualHiddenSections = context.dataStore.data.map { it[manualHiddenSectionsKey] ?: emptySet() }

    // Use the saved SIM, or choose an active SIM for existing installs without a selection.
    data class SimSelectorPreferences(val selectedSlot: Int, val appearances: Map<String, SimAppearance>)

    val simSelectorPreferences: Flow<SimSelectorPreferences?> = context.dataStore.data.map { preferences ->
        SimSelectorPreferences(
            selectedSlot = SimUtils.resolveSelectedSlot(
                context,
                preferences[selectedSimSlotKey] ?: -1,
                preferences[selectedSimSubscriptionIdKey] ?: -1
            ),
            appearances = decodeSimAppearances(preferences[simAppearancesKey])
        )
    }
    val selectedSimSlot = context.dataStore.data.map {
        SimUtils.resolveSelectedSlot(
            context,
            it[selectedSimSlotKey] ?: -1,
            it[selectedSimSubscriptionIdKey] ?: -1
        )
    }
    val simAppearances = context.dataStore.data.map { decodeSimAppearances(it[simAppearancesKey]) }
    val simSwitchAction = context.dataStore.data.map { it[simSwitchActionKey] ?: "sheet" }

    val staleDaysThreshold = context.dataStore.data.map { it[staleDaysThresholdKey] ?: 14 }

    // "unlocked" (default), "playstore", or "none"
    val autoUpdateCheck = context.dataStore.data.map { it[autoUpdateCheckKey] ?: "unlocked" }
    val lastSuccessfulUpdateCheckAt = context.dataStore.data.map { it[lastSuccessfulUpdateCheckAtKey] ?: 0L }

    val autoEventNotificationsEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[autoEventNotificationsEnabledKey] ?: false
    }
    val autoEventNotifyDaysBefore: Flow<Int> = context.dataStore.data.map {
        it[autoEventNotifyDaysBeforeKey] ?: 1
    }
    val autoEventNotifyHour: Flow<Int> = context.dataStore.data.map {
        it[autoEventNotifyHourKey] ?: 9
    }
    val autoEventNotifyMinute: Flow<Int> = context.dataStore.data.map {
        it[autoEventNotifyMinuteKey] ?: 0
    }

    val persistentNotifEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[persistentNotifEnabledKey] ?: false
    }
    val persistentNotifMetrics: Flow<Set<String>> = context.dataStore.data.map {
        it[persistentNotifMetricsKey] ?: DEFAULT_LIVE_METRICS
    }
    val floatingBubbleEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[floatingBubbleEnabledKey] ?: false
    }
    val floatingBubbleMetrics: Flow<Set<String>> = context.dataStore.data.map {
        it[floatingBubbleMetricsKey] ?: DEFAULT_LIVE_METRICS
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[themeModeKey] = mode.name }
    }

    suspend fun setDefaultTab(tab: String) {
        context.dataStore.edit { it[defaultTabKey] = tab }
    }

    suspend fun setAccentColor(color: String) {
        context.dataStore.edit { it[accentColorKey] = color }
    }

    suspend fun setDebugDatabaseSearchEnabled(enabled: Boolean) {
        context.dataStore.edit { it[debugDbSearchKey] = enabled.toString() }
    }

    suspend fun setQuickPurchaseNoConfirmDefault(enabled: Boolean) {
        context.dataStore.edit { it[quickPurchaseNoConfirmKey] = enabled }
    }

    suspend fun setShowNetworkStatus(enabled: Boolean) {
        context.dataStore.edit { it[showNetworkStatusKey] = enabled }
    }

    suspend fun setContactCallMode(mode: String) {
        context.dataStore.edit { it[contactCallModeKey] = mode }
    }

    suspend fun setSmsCaptureEnabled(enabled: Boolean) {
        context.dataStore.edit { it[smsCaptureEnabledKey] = enabled }
    }

    suspend fun setSmsHistoryEnabled(enabled: Boolean) {
        context.dataStore.edit { it[smsHistoryEnabledKey] = enabled }
    }

    suspend fun setHasCompletedOnboarding(completed: Boolean) {
        context.dataStore.edit { it[hasCompletedOnboardingKey] = completed }
    }

    suspend fun setQuickActionsStyle(style: String) {
        context.dataStore.edit { it[quickActionsStyleKey] = style }
    }

    suspend fun setCardTapMode(mode: String) {
        context.dataStore.edit { it[cardTapModeKey] = mode }
    }

    suspend fun setDashboardLoadingStyle(style: String) {
        context.dataStore.edit { it[dashboardLoadingStyleKey] = style }
    }

    suspend fun setManualHiddenSections(sections: Set<String>) {
        context.dataStore.edit { it[manualHiddenSectionsKey] = sections }
    }

    suspend fun setSelectedSimSlot(slot: Int) {
        require(slot >= 0) { "A SIM must be selected" }
        val subscriptionId = SimUtils.getActiveSubscriptions(context)
            .firstOrNull { it.simSlotIndex == slot }
            ?.subscriptionId
        context.dataStore.edit { preferences ->
            preferences[selectedSimSlotKey] = slot
            if (subscriptionId != null) preferences[selectedSimSubscriptionIdKey] = subscriptionId
        }
    }

    suspend fun setSimSwitchAction(action: String) {
        require(action in setOf("sheet", "cycle", "menu")) { "Unknown SIM switch action" }
        context.dataStore.edit { it[simSwitchActionKey] = action }
    }

    suspend fun setSimAppearance(subscriptionId: Int, appearance: SimAppearance) {
        context.dataStore.edit { preferences ->
            val current = decodeSimAppearances(preferences[simAppearancesKey])
            preferences[simAppearancesKey] = Json.encodeToString(current + (subscriptionId.toString() to appearance))
        }
    }

    suspend fun setSimLineType(subscriptionId: Int, isCorporate: Boolean) {
        context.dataStore.edit { preferences ->
            val current = decodeSimAppearances(preferences[simAppearancesKey])
            val key = subscriptionId.toString()
            val appearance = current[key] ?: SimAppearance()
            preferences[simAppearancesKey] = Json.encodeToString(
                current + (key to appearance.copy(isCorporate = isCorporate))
            )
        }
    }

    private fun decodeSimAppearances(value: String?): Map<String, SimAppearance> =
        runCatching { Json.decodeFromString<Map<String, SimAppearance>>(value ?: "{}") }
            .getOrDefault(emptyMap())

    suspend fun setStaleDaysThreshold(days: Int) {
        context.dataStore.edit { it[staleDaysThresholdKey] = days }
    }

    suspend fun setAutoUpdateCheck(mode: String) {
        context.dataStore.edit {
            if (it[autoUpdateCheckKey] != mode) it.remove(lastSuccessfulUpdateCheckAtKey)
            it[autoUpdateCheckKey] = mode
        }
    }

    suspend fun setLastSuccessfulUpdateCheckAt(timeMillis: Long) {
        context.dataStore.edit { it[lastSuccessfulUpdateCheckAtKey] = timeMillis }
    }

    suspend fun setAutoEventNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[autoEventNotificationsEnabledKey] = enabled }
    }

    suspend fun setAutoEventNotifyDaysBefore(days: Int) {
        context.dataStore.edit { it[autoEventNotifyDaysBeforeKey] = days.coerceAtLeast(0) }
    }

    suspend fun setAutoEventNotifyTime(hour: Int, minute: Int) {
        context.dataStore.edit {
            it[autoEventNotifyHourKey] = hour.coerceIn(0, 23)
            it[autoEventNotifyMinuteKey] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setPersistentNotifEnabled(enabled: Boolean) {
        context.dataStore.edit { it[persistentNotifEnabledKey] = enabled }
    }

    suspend fun setPersistentNotifMetrics(metrics: Set<String>) {
        context.dataStore.edit { it[persistentNotifMetricsKey] = metrics }
    }

    suspend fun setFloatingBubbleEnabled(enabled: Boolean) {
        context.dataStore.edit { it[floatingBubbleEnabledKey] = enabled }
    }

    suspend fun setFloatingBubbleMetrics(metrics: Set<String>) {
        context.dataStore.edit { it[floatingBubbleMetricsKey] = metrics }
    }

    companion object {
        const val DEFAULT_ACCENT_COLOR = "#0099CC"
        val DEFAULT_LIVE_METRICS: Set<String> = setOf("balance", "data", "network_speed")
    }
}
