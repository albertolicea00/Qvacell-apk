package com.qvacell.app.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qvacell.app.BuildConfig
import com.qvacell.app.R
import com.qvacell.app.service.UpdateInfo

@Composable
fun UpdateAvailableDialog(info: UpdateInfo, targetMode: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val downloadUrl = when (targetMode) {
        "playstore" -> info.storeApkUrl ?: info.htmlUrl
        else -> info.unlockedApkUrl ?: info.htmlUrl
    }
    val title = if (info.isFlavorUpgrade) {
        stringResource(R.string.options_update_unlocked_title)
    } else {
        stringResource(R.string.options_update_available_title_new)
    }
    val description = if (info.isFlavorUpgrade) {
        stringResource(R.string.options_update_upgrade_desc, BuildConfig.VERSION_NAME, info.versionName)
    } else {
        stringResource(R.string.options_update_new_desc, BuildConfig.VERSION_NAME, info.versionName)
    }
    val warningColor = Color(0xFFFB8C00)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.SystemUpdate, contentDescription = null) },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium
                )
                if (!info.isFlavorUpgrade) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = warningColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, warningColor.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = warningColor,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(18.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(R.string.options_update_warning_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = warningColor
                                )
                                Text(
                                    text = stringResource(R.string.options_update_warning_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl)))
            }) {
                Text(stringResource(R.string.options_update_download))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.options_update_not_now))
            }
        }
    )
}
