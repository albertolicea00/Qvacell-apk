package com.qvacell.app.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.qvacell.app.R
import com.qvacell.app.service.UssdDialogService

@Composable
internal fun UssdAccessibilitySetting() {
    val context = LocalContext.current
    var explain by remember { mutableStateOf(false) }
    OptionsRow(
        headline = stringResource(R.string.ussd_access_title),
        supporting = stringResource(if (UssdDialogService.connected) R.string.ussd_access_on else R.string.ussd_access_off),
        onClick = { explain = true }
    )
    OptionsDivider()
    if (explain) {
        AlertDialog(
            onDismissRequest = { explain = false },
            title = { Text(stringResource(R.string.ussd_access_title)) },
            text = { Text(stringResource(R.string.ussd_access_description)) },
            confirmButton = {
                TextButton(onClick = {
                    explain = false
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }) { Text(stringResource(R.string.ussd_access_open)) }
            },
            dismissButton = {
                TextButton(onClick = { explain = false }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }
}
