package com.qvacell.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.SettingsCell
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.qvacell.app.R
import com.qvacell.app.ui.components.BackNavigationIcon

private const val NAUTA_PORTAL_URL = "https://www.nauta.cu"
private const val NAUTA_WEBMAIL_URL = "https://webmail.nauta.cu"

@Composable
fun EtecsaGuideScreen(onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current

    Scaffold(
        topBar = {
            TopAppBar(
                modifier = Modifier.padding(top = 12.dp),
                title = { Text(stringResource(R.string.etecsa_guide_title)) },
                navigationIcon = { BackNavigationIcon(onBack) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.etecsa_guide_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 2.dp)
            )
            Text(
                text = stringResource(R.string.etecsa_guide_last_updated),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )

            GuideSectionCard(
                title = stringResource(R.string.etecsa_guide_apn_title),
                subtitle = stringResource(R.string.etecsa_guide_apn_sub),
                icon = Icons.Filled.SettingsCell,
                body = stringResource(R.string.etecsa_guide_apn_body),
                initiallyExpanded = true
            )

            GuideSectionCard(
                title = stringResource(R.string.etecsa_guide_wifi_title),
                subtitle = stringResource(R.string.etecsa_guide_wifi_sub),
                icon = Icons.Filled.Wifi,
                body = stringResource(R.string.etecsa_guide_wifi_body),
                actionLabel = stringResource(R.string.etecsa_guide_open_portal),
                onAction = { uriHandler.openUri(NAUTA_PORTAL_URL) }
            )

            GuideSectionCard(
                title = stringResource(R.string.etecsa_guide_dialing_title),
                subtitle = stringResource(R.string.etecsa_guide_dialing_sub),
                icon = Icons.Filled.Call,
                body = stringResource(R.string.etecsa_guide_dialing_body)
            )

            GuideSectionCard(
                title = stringResource(R.string.etecsa_guide_email_title),
                subtitle = stringResource(R.string.etecsa_guide_email_sub),
                icon = Icons.Filled.Email,
                body = stringResource(R.string.etecsa_guide_email_body),
                actionLabel = stringResource(R.string.etecsa_guide_open_webmail),
                onAction = { uriHandler.openUri(NAUTA_WEBMAIL_URL) }
            )

            GuideSectionCard(
                title = stringResource(R.string.etecsa_guide_rates_title),
                subtitle = stringResource(R.string.etecsa_guide_rates_sub),
                icon = Icons.Filled.Payments,
                body = stringResource(R.string.etecsa_guide_rates_body)
            )

            GuideSectionCard(
                title = stringResource(R.string.etecsa_guide_internet_title),
                subtitle = stringResource(R.string.etecsa_guide_internet_sub),
                icon = Icons.Filled.Language,
                body = stringResource(R.string.etecsa_guide_internet_body)
            )

            GuideSectionCard(
                title = stringResource(R.string.etecsa_guide_friends_title),
                subtitle = stringResource(R.string.etecsa_guide_friends_sub),
                icon = Icons.Filled.People,
                body = stringResource(R.string.etecsa_guide_friends_body)
            )
        }
    }
}

@Composable
private fun GuideSectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    body: String,
    initiallyExpanded: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val shape = RoundedCornerShape(16.dp)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                    if (actionLabel != null && onAction != null) {
                        TextButton(
                            onClick = onAction,
                            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
                        ) {
                            Text(actionLabel)
                            Icon(
                                imageVector = Icons.Filled.ArrowOutward,
                                contentDescription = null,
                                modifier = Modifier.padding(start = 4.dp).size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
