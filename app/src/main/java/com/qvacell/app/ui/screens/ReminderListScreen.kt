package com.qvacell.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qvacell.app.BuildConfig
import com.qvacell.app.R
import com.qvacell.app.data.SettingsDataStore
import com.qvacell.app.model.Reminder
import com.qvacell.app.model.ReminderTemplate
import com.qvacell.app.service.AutoEventNotificationScheduler
import com.qvacell.app.service.ReminderRepository
import com.qvacell.app.service.ReminderScheduler
import com.qvacell.app.ui.components.BackNavigationIcon
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun templateIcon(key: String): ImageVector = when (key) {
    "purchase-package" -> Icons.Filled.Inventory2
    "transfer-direct" -> Icons.Filled.SwapHoriz
    "recharge-card" -> Icons.Filled.CreditCard
    else -> Icons.Filled.Notifications
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderListScreen(
    onAdd: (templateKey: String) -> Unit = {},
    onEdit: (Reminder) -> Unit = {},
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val repository = remember { ReminderRepository(context) }
    val scheduler = remember { ReminderScheduler(context) }
    val settings = remember { SettingsDataStore(context) }
    val scope = rememberCoroutineScope()
    val reminders by repository.observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val formatter = remember { SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()) }

    val autoEventsEnabled by settings.autoEventNotificationsEnabled.collectAsStateWithLifecycle(initialValue = false)
    val autoEventsDaysBefore by settings.autoEventNotifyDaysBefore.collectAsStateWithLifecycle(initialValue = 1)
    val autoEventsHour by settings.autoEventNotifyHour.collectAsStateWithLifecycle(initialValue = 9)
    val autoEventsMinute by settings.autoEventNotifyMinute.collectAsStateWithLifecycle(initialValue = 0)
    var showDaysBeforeDialog by remember { mutableStateOf(false) }
    var showAutoTimeDialog by remember { mutableStateOf(false) }

    val autoEventsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch {
                settings.setAutoEventNotificationsEnabled(true)
                AutoEventNotificationScheduler.sync(context)
            }
        }
    }

    var reminderToDelete by remember { mutableStateOf<Reminder?>(null) }
    var editingReminder by remember { mutableStateOf<Pair<String?, String?>?>(null) } // Pair(templateKey, reminderId)

    Scaffold(
        topBar = {
            TopAppBar(
                modifier = Modifier.padding(top = 12.dp),
                title = { Text(stringResource(R.string.reminders_title)) },
                navigationIcon = { if (onBack != null) BackNavigationIcon(onBack) }
            )
        }
    ) { padding ->
        editingReminder?.let { (templateKey, reminderId) ->
            ReminderEditScreen(
                templateKey = templateKey,
                reminderId = reminderId,
                onDone = { editingReminder = null },
                onBack = { editingReminder = null }
            )
        }

        if (reminderToDelete != null) {
            AlertDialog(
                onDismissRequest = { reminderToDelete = null },
                title = { Text(stringResource(R.string.dialog_delete_reminder_title)) },
                text = { Text(stringResource(R.string.dialog_delete_reminder_desc)) },
                confirmButton = {
                    TextButton(onClick = {
                        reminderToDelete?.let { r ->
                            scope.launch {
                                scheduler.cancel(r.id)
                                repository.delete(r)
                            }
                        }
                        reminderToDelete = null
                    }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(onClick = { reminderToDelete = null }) { Text(stringResource(R.string.action_cancel)) }
                }
            )
        }

        if (showDaysBeforeDialog) {
            AlertDialog(
                onDismissRequest = { showDaysBeforeDialog = false },
                title = { Text(stringResource(R.string.auto_events_remind_before)) },
                text = {
                    Column {
                        AutoEventNotificationScheduler.DAYS_BEFORE_OPTIONS.forEach { days ->
                            val label = when (days) {
                                0 -> stringResource(R.string.auto_events_same_day)
                                1 -> stringResource(R.string.auto_events_one_day_before)
                                else -> stringResource(R.string.auto_events_days_before, days)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showDaysBeforeDialog = false
                                        scope.launch {
                                            settings.setAutoEventNotifyDaysBefore(days)
                                            AutoEventNotificationScheduler.sync(context)
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = days == autoEventsDaysBefore, onClick = null)
                                Spacer(Modifier.width(8.dp))
                                Text(label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showDaysBeforeDialog = false }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            )
        }

        if (showAutoTimeDialog) {
            val timeState = rememberTimePickerState(
                initialHour = autoEventsHour,
                initialMinute = autoEventsMinute,
                is24Hour = true
            )
            AlertDialog(
                onDismissRequest = { showAutoTimeDialog = false },
                title = { Text(stringResource(R.string.auto_events_remind_time)) },
                text = { TimePicker(state = timeState) },
                confirmButton = {
                    TextButton(onClick = {
                        showAutoTimeDialog = false
                        scope.launch {
                            settings.setAutoEventNotifyTime(timeState.hour, timeState.minute)
                            AutoEventNotificationScheduler.sync(context)
                        }
                    }) { Text(stringResource(R.string.action_accept)) }
                },
                dismissButton = {
                    TextButton(onClick = { showAutoTimeDialog = false }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (BuildConfig.DASHBOARD_CAPTURE_ENABLED) {
                item(key = "header-auto-events") {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                    ) {
                        Icon(
                            Icons.Filled.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.auto_events_section).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item(key = "card-auto-events") {
                    val daysBeforeLabel = when (autoEventsDaysBefore) {
                        0 -> stringResource(R.string.auto_events_same_day)
                        1 -> stringResource(R.string.auto_events_one_day_before)
                        else -> stringResource(R.string.auto_events_days_before, autoEventsDaysBefore)
                    }
                    val formattedTime = remember(autoEventsHour, autoEventsMinute) {
                        String.format(Locale.getDefault(), "%02d:%02d", autoEventsHour, autoEventsMinute)
                    }
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        stringResource(R.string.auto_events_title),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        stringResource(R.string.auto_events_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Switch(
                                    checked = autoEventsEnabled,
                                    onCheckedChange = { checked ->
                                        if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                                            != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            autoEventsPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            scope.launch {
                                                settings.setAutoEventNotificationsEnabled(checked)
                                                AutoEventNotificationScheduler.sync(context)
                                            }
                                        }
                                    }
                                )
                            }
                            if (autoEventsEnabled) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showDaysBeforeDialog = true }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(stringResource(R.string.auto_events_remind_before), style = MaterialTheme.typography.bodyMedium)
                                    Text(daysBeforeLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                }
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showAutoTimeDialog = true }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(stringResource(R.string.auto_events_remind_time), style = MaterialTheme.typography.bodyMedium)
                                    Text(formattedTime, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
            // Template sections
            ReminderTemplate.quickTemplates.forEach { template ->
                val instances = reminders.filter { it.templateKey == template.key }
                item(key = "header-${template.key}") {
                    val templateTitle = stringResource(ReminderTemplate.titleRes(template.key))
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                    ) {
                        Icon(
                            templateIcon(template.key),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            templateTitle.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item(key = "card-${template.key}") {
                    val templateTitle = stringResource(ReminderTemplate.titleRes(template.key))
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        Column {
                            if (instances.isEmpty()) {
                                Text(
                                    stringResource(R.string.reminders_empty_template),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            } else {
                                instances.forEachIndexed { index, reminder ->
                                    ReminderRowSwipeable(
                                        reminder = reminder,
                                        formatter = formatter,
                                        onTap = {
                                            editingReminder = Pair(reminder.templateKey, reminder.id)
                                            onEdit(reminder)
                                        },
                                        onToggle = { enabled ->
                                            scope.launch {
                                                repository.setEnabled(reminder, enabled)
                                                if (enabled) scheduler.schedule(reminder.copy(isEnabled = true))
                                                else scheduler.cancel(reminder.id)
                                            }
                                        },
                                        onDelete = { reminderToDelete = reminder }
                                    )
                                    if (index < instances.lastIndex) {
                                        androidx.compose.material3.HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                            }

                            // Add button
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        editingReminder = Pair(template.key, null)
                                        onAdd(template.key)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    stringResource(R.string.reminders_add_template, templateTitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // Custom section
            val customReminders = reminders.filter { it.templateKey == null || it.templateKey == "custom" }

            item(key = "header-custom") {
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                ) {
                    Icon(
                        Icons.Filled.Notifications,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.reminders_custom_section),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item(key = "card-custom") {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Column {
                        if (customReminders.isEmpty()) {
                            Text(
                                stringResource(R.string.reminders_empty_custom),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            customReminders.forEachIndexed { index, reminder ->
                                ReminderRowSwipeable(
                                    reminder = reminder,
                                    formatter = formatter,
                                    onTap = {
                                        editingReminder = Pair(reminder.templateKey, reminder.id)
                                        onEdit(reminder)
                                    },
                                    onToggle = { enabled ->
                                        scope.launch {
                                            repository.setEnabled(reminder, enabled)
                                            if (enabled) scheduler.schedule(reminder.copy(isEnabled = true))
                                            else scheduler.cancel(reminder.id)
                                        }
                                    },
                                    onDelete = { reminderToDelete = reminder }
                                )
                                if (index < customReminders.lastIndex) {
                                    androidx.compose.material3.HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    editingReminder = Pair("custom", null)
                                    onAdd("custom")
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.reminders_new_custom),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderRowSwipeable(
    reminder: Reminder,
    formatter: SimpleDateFormat,
    onTap: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState()

    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
            onDelete()
            dismissState.snapTo(SwipeToDismissBoxValue.Settled)
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            val color by animateColorAsState(
                if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart)
                    MaterialTheme.colorScheme.error
                else Color.Transparent,
                label = "bg"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(color)
                    .padding(end = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete), tint = Color.White)
            }
        }
    ) {
        ReminderRow(
            reminder = reminder,
            formatter = formatter,
            onTap = onTap,
            onToggle = onToggle
        )
    }
}

@Composable
private fun ReminderRow(
    reminder: Reminder,
    formatter: SimpleDateFormat,
    onTap: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onTap)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                templateIcon(reminder.templateKey ?: "custom"),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                reminder.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val recurrenceLabel = stringResource(reminder.recurrence.labelRes)
            Text(
                "$recurrenceLabel · ${formatter.format(Date(reminder.date))}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.width(8.dp))

        Switch(
            checked = reminder.isEnabled,
            onCheckedChange = onToggle
        )
    }
}
