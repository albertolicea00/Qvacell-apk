package com.qvacell.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qvacell.app.R
import com.qvacell.app.data.SettingsDataStore
import com.qvacell.app.service.DashboardDataRepository
import com.qvacell.app.service.DashboardMetric
import com.qvacell.app.service.DashboardMonitorService
import com.qvacell.app.service.LiveMetricLabels
import com.qvacell.app.service.SimUtils
import com.qvacell.app.service.formatLiveMetrics
import com.qvacell.app.ui.components.BackNavigationIcon
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DashboardMonitorSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = remember { SettingsDataStore(context) }
    val repository = remember { DashboardDataRepository(context) }

    val notifEnabled by settings.persistentNotifEnabled.collectAsStateWithLifecycle(initialValue = false)
    val notifMetrics by settings.persistentNotifMetrics.collectAsStateWithLifecycle(initialValue = SettingsDataStore.DEFAULT_LIVE_METRICS)
    val bubbleEnabled by settings.floatingBubbleEnabled.collectAsStateWithLifecycle(initialValue = false)
    val bubbleMetrics by settings.floatingBubbleMetrics.collectAsStateWithLifecycle(initialValue = SettingsDataStore.DEFAULT_LIVE_METRICS)
    val selectedSlot by settings.selectedSimSlot.collectAsStateWithLifecycle(initialValue = -1)

    val activeSubId = remember(selectedSlot) {
        val sims = SimUtils.getActiveSubscriptions(context)
        val resolved = SimUtils.resolveSelectedSlot(context, selectedSlot)
        sims.firstOrNull { it.simSlotIndex == resolved }?.subscriptionId
    }
    val values by remember(activeSubId) {
        if (activeSubId != null) repository.observeCurrentValues(activeSubId)
        else kotlinx.coroutines.flow.flowOf(emptyMap())
    }.collectAsStateWithLifecycle(initialValue = emptyMap())

    var canOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var showOverlayDialog by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canOverlay = Settings.canDrawOverlays(context)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch {
                settings.setPersistentNotifEnabled(true)
                DashboardMonitorService.sync(context)
            }
        }
    }

    val metricLabels = LiveMetricLabels(
        balance = stringResource(R.string.monitor_metric_balance),
        data = stringResource(R.string.monitor_metric_data),
        voice = stringResource(R.string.monitor_metric_voice),
        sms = stringResource(R.string.monitor_metric_sms),
        bonus = stringResource(R.string.monitor_metric_bonus),
        rechargeLimit = stringResource(R.string.monitor_metric_recharge_limit)
    )
    val previewMetrics = (if (bubbleEnabled) bubbleMetrics else notifMetrics)
    val previewLines = formatLiveMetrics(
        selectedKeys = previewMetrics,
        values = values,
        networkType = "LTE",
        downBytesPerSec = 148_000L,
        upBytesPerSec = 24_000L,
        labels = metricLabels
    )

    if (showOverlayDialog) {
        AlertDialog(
            onDismissRequest = { showOverlayDialog = false },
            title = { Text(stringResource(R.string.monitor_bubble_title)) },
            text = { Text(stringResource(R.string.monitor_bubble_permission_needed)) },
            confirmButton = {
                TextButton(onClick = {
                    showOverlayDialog = false
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                    )
                }) { Text(stringResource(R.string.monitor_bubble_open_settings)) }
            },
            dismissButton = {
                TextButton(onClick = { showOverlayDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                modifier = Modifier.padding(top = 12.dp),
                title = { Text(stringResource(R.string.monitor_screen_title)) },
                navigationIcon = { BackNavigationIcon(onBack) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(R.string.monitor_preview_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (previewLines.isEmpty()) {
                        Text(
                            stringResource(R.string.monitor_preview_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        previewLines.forEach { line ->
                            Text(line, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            OptionsSection(header = stringResource(R.string.monitor_persistent_section)) {
                OptionsRow(
                    headline = stringResource(R.string.monitor_persistent_title),
                    supporting = stringResource(R.string.monitor_persistent_desc),
                    trailingContent = {
                        Switch(
                            checked = notifEnabled,
                            onCheckedChange = { checked ->
                                if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                                    != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    scope.launch {
                                        settings.setPersistentNotifEnabled(checked)
                                        DashboardMonitorService.sync(context)
                                    }
                                }
                            }
                        )
                    }
                )
                OptionsDivider()
                MetricChipSelector(
                    selected = notifMetrics,
                    onToggle = { key ->
                        val updated = if (key in notifMetrics) notifMetrics - key else notifMetrics + key
                        scope.launch { settings.setPersistentNotifMetrics(updated) }
                    }
                )
            }

            OptionsSection(header = stringResource(R.string.monitor_bubble_section)) {
                OptionsRow(
                    headline = stringResource(R.string.monitor_bubble_title),
                    supporting = stringResource(R.string.monitor_bubble_desc),
                    trailingContent = {
                        Switch(
                            checked = bubbleEnabled,
                            onCheckedChange = { checked ->
                                if (checked && !Settings.canDrawOverlays(context)) {
                                    showOverlayDialog = true
                                } else {
                                    scope.launch {
                                        settings.setFloatingBubbleEnabled(checked)
                                        DashboardMonitorService.sync(context)
                                    }
                                }
                            }
                        )
                    }
                )
                OptionsDivider()
                MetricChipSelector(
                    selected = bubbleMetrics,
                    onToggle = { key ->
                        val updated = if (key in bubbleMetrics) bubbleMetrics - key else bubbleMetrics + key
                        scope.launch { settings.setFloatingBubbleMetrics(updated) }
                    }
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetricChipSelector(
    selected: Set<String>,
    onToggle: (String) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(
            stringResource(R.string.monitor_metrics_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DashboardMetric.entries.forEach { metric ->
                FilterChip(
                    selected = metric.key in selected,
                    onClick = { onToggle(metric.key) },
                    label = { Text(stringResource(metric.labelRes)) }
                )
            }
        }
    }
}
