package com.qvacell.app.ui.screens

import androidx.compose.ui.res.stringResource
import com.qvacell.app.R
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.Warning
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qvacell.app.data.SettingsDataStore
import com.qvacell.app.service.DashboardCapture
import com.qvacell.app.service.DashboardDataRepository
import com.qvacell.app.ui.components.BackNavigationIcon
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardSettingsScreen(onBack: () -> Unit, onNavigateToHelp: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = remember { SettingsDataStore(context) }
    val dashboardRepository = remember { DashboardDataRepository(context) }

    val cardTapMode by settings.cardTapMode.collectAsStateWithLifecycle(initialValue = "double_tap")
    val loadingStyle by settings.dashboardLoadingStyle.collectAsStateWithLifecycle(initialValue = "sweep")
    val smsCaptureEnabled by settings.smsCaptureEnabled.collectAsStateWithLifecycle(initialValue = false)
    val smsHistoryEnabled by settings.smsHistoryEnabled.collectAsStateWithLifecycle(initialValue = false)
    val smsSentEstimateEnabled by settings.smsSentEstimateEnabled.collectAsStateWithLifecycle(initialValue = false)
    val callsEstimateEnabled by settings.callsEstimateEnabled.collectAsStateWithLifecycle(initialValue = false)
    val dataEstimateEnabled by settings.dataEstimateEnabled.collectAsStateWithLifecycle(initialValue = false)

    var showCardTapModeSheet by remember { mutableStateOf(false) }
    var showLoadingStyleSheet by remember { mutableStateOf(false) }
    var historyImporting by remember { mutableStateOf(false) }
    var showClearDashboardDataDialog by remember { mutableStateOf(false) }
    var showFinalClearDashboardDataDialog by remember { mutableStateOf(false) }
    var showPermissionSettingsDialog by remember { mutableStateOf(false) }
    var pendingExperimentalPrompt by remember { mutableStateOf<ExperimentalTogglePrompt?>(null) }
    var pendingPermission by remember { mutableStateOf<String?>(null) }
    var pendingOnGranted by remember { mutableStateOf<(() -> Unit)?>(null) }
    val activity = LocalActivity.current

    val cardTapModeLabel = when (cardTapMode) {
        "long_confirm" -> stringResource(R.string.dashboard_setting_long_confirm)
        "long" -> stringResource(R.string.dashboard_setting_long)
        "tap" -> stringResource(R.string.dashboard_setting_tap)
        "tap_confirm" -> stringResource(R.string.dashboard_setting_tap_confirm)
        "triple_tap" -> stringResource(R.string.dashboard_setting_triple_tap)
        else -> stringResource(R.string.dashboard_setting_double_tap)
    }

    fun enableSmsHistory() {
        if (historyImporting) return
        historyImporting = true
        scope.launch {
            try {
                if (DashboardCapture.triggerSmsBackfill(context, dashboardRepository)) {
                    settings.setSmsHistoryEnabled(true)
                } else {
                    Toast.makeText(context, context.getString(R.string.dashboard_setting_sms_history_error), Toast.LENGTH_SHORT).show()
                }
            } finally {
                historyImporting = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val perm = pendingPermission
        val onGranted = pendingOnGranted
        pendingPermission = null
        pendingOnGranted = null
        if (granted) {
            onGranted?.invoke()
        } else if (perm != null && activity?.shouldShowRequestPermissionRationale(perm) == false) {
            showPermissionSettingsDialog = true
        }
    }

    fun requestPermissionAndEnable(permission: String, onGranted: () -> Unit) {
        if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
            onGranted()
        } else {
            pendingPermission = permission
            pendingOnGranted = onGranted
            permissionLauncher.launch(permission)
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                modifier = Modifier.padding(top = 12.dp),
                title = { Text(stringResource(R.string.title_dashboard_settings)) },
                navigationIcon = { BackNavigationIcon(onBack) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp)
        ) {
            OptionsSection(header = stringResource(R.string.dashboard_setting_interaction)) {
                OptionsRow(
                    headline = stringResource(R.string.dashboard_setting_ussd_action),
                    supporting = cardTapModeLabel,
                    onClick = { showCardTapModeSheet = true }
                )
                OptionsDivider()
                OptionsRow(
                    headline = stringResource(R.string.dashboard_setting_loading),
                    supporting = when (loadingStyle) {
                        "bottom" -> stringResource(R.string.dashboard_setting_center_line)
                        "perimeter" -> stringResource(R.string.dashboard_setting_circular)
                        "skeleton" -> stringResource(R.string.dashboard_setting_skeleton)
                        else -> stringResource(R.string.dashboard_setting_animated_border)
                    },
                    onClick = { showLoadingStyleSheet = true }
                )
            }

            OptionsSection(header = stringResource(R.string.dashboard_setting_capture)) {
                OptionsRow(
                    headline = stringResource(R.string.dashboard_setting_new_sms),
                    supporting = stringResource(R.string.dashboard_setting_new_sms_desc),
                    trailingContent = {
                        Switch(
                            checked = smsCaptureEnabled,
                            onCheckedChange = { checked ->
                                if (checked) {
                                    pendingExperimentalPrompt = ExperimentalTogglePrompt(
                                        titleRes = R.string.dashboard_setting_new_sms,
                                        bodyRes = R.string.dashboard_exp_modal_new_sms,
                                        permission = Manifest.permission.RECEIVE_SMS,
                                        permissionLabelRes = R.string.dashboard_exp_modal_perm_receive_sms
                                    ) {
                                        scope.launch { settings.setSmsCaptureEnabled(true) }
                                    }
                                } else {
                                    scope.launch { settings.setSmsCaptureEnabled(false) }
                                }
                            }
                        )
                    }
                )
                OptionsDivider()
                OptionsRow(
                    headline = stringResource(R.string.dashboard_setting_sms_history),
                    supporting = if (historyImporting) stringResource(R.string.dashboard_setting_importing) else
                        stringResource(R.string.dashboard_setting_sms_history_desc),
                    trailingContent = {
                        Switch(
                            checked = smsHistoryEnabled,
                            enabled = !historyImporting,
                            onCheckedChange = { checked ->
                                if (checked) {
                                    pendingExperimentalPrompt = ExperimentalTogglePrompt(
                                        titleRes = R.string.dashboard_setting_sms_history,
                                        bodyRes = R.string.dashboard_exp_modal_sms_history,
                                        permission = Manifest.permission.READ_SMS,
                                        permissionLabelRes = R.string.dashboard_exp_modal_perm_read_sms
                                    ) {
                                        enableSmsHistory()
                                    }
                                } else {
                                    scope.launch { settings.setSmsHistoryEnabled(false) }
                                }
                            }
                        )
                    }
                )
                OptionsDivider()
                OptionsRow(
                    headline = stringResource(R.string.usage_sms_experiment),
                    supporting = stringResource(R.string.usage_sms_description),
                    trailingContent = {
                        Switch(
                            checked = smsSentEstimateEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    pendingExperimentalPrompt = ExperimentalTogglePrompt(
                                        titleRes = R.string.usage_sms_experiment,
                                        bodyRes = R.string.dashboard_exp_modal_sms_sent,
                                        permission = Manifest.permission.READ_SMS,
                                        permissionLabelRes = R.string.dashboard_exp_modal_perm_read_sms
                                    ) {
                                        scope.launch { settings.setSmsSentEstimateEnabled(true) }
                                    }
                                } else {
                                    scope.launch { settings.setSmsSentEstimateEnabled(false) }
                                }
                            }
                        )
                    }
                )
                OptionsDivider()
                OptionsRow(
                    headline = stringResource(R.string.usage_calls_experiment),
                    supporting = stringResource(R.string.usage_calls_description),
                    trailingContent = {
                        Switch(
                            checked = callsEstimateEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    pendingExperimentalPrompt = ExperimentalTogglePrompt(
                                        titleRes = R.string.usage_calls_experiment,
                                        bodyRes = R.string.dashboard_exp_modal_calls,
                                        permission = Manifest.permission.READ_CALL_LOG,
                                        permissionLabelRes = R.string.dashboard_exp_modal_perm_call_log
                                    ) {
                                        scope.launch { settings.setCallsEstimateEnabled(true) }
                                    }
                                } else {
                                    scope.launch { settings.setCallsEstimateEnabled(false) }
                                }
                            }
                        )
                    }
                )
                OptionsDivider()
                OptionsRow(
                    headline = stringResource(R.string.usage_data_experiment),
                    supporting = stringResource(R.string.usage_data_description),
                    trailingContent = {
                        Switch(
                            checked = dataEstimateEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    pendingExperimentalPrompt = ExperimentalTogglePrompt(
                                        titleRes = R.string.usage_data_experiment,
                                        bodyRes = R.string.dashboard_exp_modal_data,
                                        permission = null,
                                        permissionLabelRes = R.string.dashboard_exp_modal_perm_none
                                    ) {
                                        scope.launch { settings.setDataEstimateEnabled(true) }
                                    }
                                } else {
                                    scope.launch { settings.setDataEstimateEnabled(false) }
                                }
                            }
                        )
                    }
                )
            }

            OptionsSection(header = stringResource(R.string.dashboard_setting_data_management)) {
                OptionsRow(
                    headline = stringResource(R.string.dashboard_setting_clear_data),
                    supporting = stringResource(R.string.dashboard_setting_clear_data_desc),
                    onClick = { showClearDashboardDataDialog = true }
                )
            }

            OptionsSection(header = "") {
                OptionsRow(
                    headline = stringResource(R.string.dashboard_menu_help),
                    supporting = stringResource(R.string.dashboard_setting_help_desc),
                    icon = Icons.AutoMirrored.Filled.Help,
                    onClick = onNavigateToHelp
                )
            }
        }
    }

    if (showCardTapModeSheet) {
        ModalBottomSheet(onDismissRequest = { showCardTapModeSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    stringResource(R.string.dashboard_setting_ussd_action),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                Text(
                    stringResource(R.string.dashboard_setting_ussd_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                listOf(
                    "tap_confirm" to stringResource(R.string.dashboard_setting_tap_confirm),
                    "long_confirm" to stringResource(R.string.dashboard_setting_long_confirm),
                    "long" to stringResource(R.string.dashboard_setting_long),
                    "tap" to stringResource(R.string.dashboard_setting_tap),
                    "double_tap" to stringResource(R.string.dashboard_setting_double_tap),
                    "triple_tap" to stringResource(R.string.dashboard_setting_triple_tap)
                ).forEach { (mode, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch { settings.setCardTapMode(mode) }
                                showCardTapModeSheet = false
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = cardTapMode == mode, onClick = null)
                        Text(label, modifier = Modifier.padding(start = 8.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showLoadingStyleSheet) {
        ModalBottomSheet(onDismissRequest = { showLoadingStyleSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(stringResource(R.string.dashboard_setting_loading), style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(R.string.dashboard_setting_loading_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                )
                listOf(
                    "sweep" to stringResource(R.string.dashboard_setting_animated_border),
                    "bottom" to stringResource(R.string.dashboard_setting_center_line),
                    "perimeter" to stringResource(R.string.dashboard_setting_circular),
                    "skeleton" to stringResource(R.string.dashboard_setting_skeleton)
                ).forEach { (style, label) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            scope.launch { settings.setDashboardLoadingStyle(style) }
                            showLoadingStyleSheet = false
                        }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = loadingStyle == style, onClick = null)
                        Text(label, modifier = Modifier.padding(start = 8.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showClearDashboardDataDialog) {
        AlertDialog(
            onDismissRequest = { showClearDashboardDataDialog = false },
            title = { Text(stringResource(R.string.dashboard_setting_clear_data_confirm_title)) },
            text = { Text(stringResource(R.string.dashboard_setting_clear_data_confirm_desc)) },
            confirmButton = {
                TextButton(onClick = {
                    showClearDashboardDataDialog = false
                    showFinalClearDashboardDataDialog = true
                }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDashboardDataDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showFinalClearDashboardDataDialog) {
        AlertDialog(
            onDismissRequest = { showFinalClearDashboardDataDialog = false },
            title = { Text(stringResource(R.string.dashboard_setting_clear_data_final_title)) },
            text = {
                Text(
                    text = stringResource(R.string.dashboard_setting_clear_data_confirm_warning),
                    color = MaterialTheme.colorScheme.error
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showFinalClearDashboardDataDialog = false
                    scope.launch {
                        runCatching {
                            dashboardRepository.clearCollectedData()
                            com.qvacell.app.service.AutoEventNotificationScheduler.sync(context)
                            settings.setSmsHistoryEnabled(false)
                            context.getSharedPreferences("mobile_usage", android.content.Context.MODE_PRIVATE)
                                .edit().clear().apply()
                        }
                            .onSuccess {
                                Toast.makeText(context, R.string.dashboard_setting_clear_data_done, Toast.LENGTH_SHORT).show()
                            }
                            .onFailure {
                                Toast.makeText(context, R.string.dashboard_setting_clear_data_failed, Toast.LENGTH_SHORT).show()
                            }
                    }
                }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showFinalClearDashboardDataDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    pendingExperimentalPrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = { pendingExperimentalPrompt = null },
            title = { Text(stringResource(prompt.titleRes)) },
            text = {
                val warningYellow = Color(0xFFE69A00)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = warningYellow.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, warningYellow.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = warningYellow,
                                modifier = Modifier.padding(top = 1.dp).size(18.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.dashboard_exp_modal_badge),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = warningYellow
                                )
                                Text(
                                    text = stringResource(R.string.dashboard_exp_modal_warning),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = warningYellow
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(prompt.bodyRes),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.dashboard_exp_modal_permission_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = stringResource(prompt.permissionLabelRes),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingExperimentalPrompt = null
                    val permission = prompt.permission
                    if (permission != null) {
                        requestPermissionAndEnable(permission, prompt.onEnable)
                    } else {
                        prompt.onEnable()
                    }
                }) {
                    Text(stringResource(R.string.dashboard_experimental_enable))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingExperimentalPrompt = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showPermissionSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionSettingsDialog = false },
            title = { Text(stringResource(R.string.dashboard_permission_denied_title)) },
            text = { Text(stringResource(R.string.dashboard_permission_denied_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showPermissionSettingsDialog = false
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    )
                }) {
                    Text(stringResource(R.string.dashboard_permission_open_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionSettingsDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

}

private data class ExperimentalTogglePrompt(
    val titleRes: Int,
    val bodyRes: Int,
    val permission: String?,
    val permissionLabelRes: Int,
    val onEnable: () -> Unit
)
