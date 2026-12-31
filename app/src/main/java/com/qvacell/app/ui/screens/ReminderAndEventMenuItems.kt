package com.qvacell.app.ui.screens

import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.qvacell.app.BuildConfig
import com.qvacell.app.R

@Composable
internal fun ReminderAndEventMenuItems(
    onDismiss: () -> Unit,
    onReminders: () -> Unit,
    onEvents: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(stringResource(R.string.reminders_title)) },
        onClick = {
            onDismiss()
            onReminders()
        }
    )
    if (BuildConfig.DASHBOARD_CAPTURE_ENABLED) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.title_events)) },
            onClick = {
                onDismiss()
                onEvents()
            }
        )
    }
}
