package com.qvacell.app.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SubscriptionInfo
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.qvacell.app.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qvacell.app.data.SettingsDataStore
import com.qvacell.app.data.SimAppearance
import com.qvacell.app.service.observeSimNetwork
import com.qvacell.app.service.SimUtils
import com.qvacell.app.service.simNumberLabel

/** One permission request per screen, shared by all active SIMs. */
@Composable
internal fun rememberSimNumberRequest(): (() -> Unit)? {
    val context = LocalContext.current
    fun canReadNumber() = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_NUMBERS) ==
        PackageManager.PERMISSION_GRANTED
    var granted by remember { mutableStateOf(canReadNumber()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = canReadNumber() }
    LaunchedEffect(granted) {
        if (!granted && SettingsDataStore(context).claimNumberPermissionPrompt()) {
            launcher.launch(Manifest.permission.READ_PHONE_NUMBERS)
        }
    }
    if (granted) return null
    return { launcher.launch(Manifest.permission.READ_PHONE_NUMBERS) }
}

@Composable
internal fun SimDetailsRow(
    sim: SubscriptionInfo,
    appearance: SimAppearance?,
    onRequestNumber: (() -> Unit)?,
    isCorporate: Boolean? = appearance?.isCorporate ?: false,
    modifier: Modifier = Modifier,
    showFormatAndNetwork: Boolean = true
) {
    val context = LocalContext.current
    val carrier = if (isCubacel(sim)) "CUBACEL" else sim.carrierName?.toString()?.trim()?.ifBlank { null }
    val slot = stringResource(R.string.sim_details_slot, sim.simSlotIndex + 1)
    val name = appearance?.name?.trim()?.takeIf { it.isNotEmpty() }
        ?: sim.displayName?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    val line = when (isCorporate) {
        true -> stringResource(R.string.sim_corporate_line)
        false -> stringResource(R.string.sim_personal_line)
        null -> null
    }
    val title = if (showFormatAndNetwork) {
        listOfNotNull(slot, name, carrier).distinctBy { it.lowercase() }.joinToString(" · ")
    } else {
        listOfNotNull(line, name ?: slot).joinToString(" - ")
    }
    val systemIcon = remember(context, sim, appearance) {
        if (appearance?.colorHex == null && (appearance == null || appearance.icon == "number")) {
            runCatching { sim.createIconBitmap(context)?.asImageBitmap() }.getOrNull()
        } else null
    }
    ListItem(
        modifier = modifier,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = {
            if (systemIcon != null) {
                Image(systemIcon, contentDescription = null, modifier = Modifier.size(40.dp))
            } else {
                val tint = Color(sim.iconTint).takeIf { it.alpha > 0f && appearance?.colorHex == null }
                SimCardGlyph(
                    slotIndex = sim.simSlotIndex,
                    icon = appearance?.icon ?: "number",
                    color = tint ?: SimUtils.simColor(sim.simSlotIndex, appearance),
                    width = 34.dp,
                    height = 40.dp
                )
            }
        },
        headlineContent = {
            Text(title)
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SimPhoneNumber(sim, onRequestNumber)
                if (showFormatAndNetwork) SimLineDetails(sim, line)
            }
        }
    )
}

@Composable
private fun SimLineDetails(sim: SubscriptionInfo, line: String?) {
    val context = LocalContext.current
    val network by remember(context, sim.subscriptionId) {
        observeSimNetwork(context, sim.subscriptionId)
    }.collectAsStateWithLifecycle(initialValue = null)
    val format = if (Build.VERSION.SDK_INT >= 28) {
        if (sim.isEmbedded) "eSIM" else stringResource(R.string.sim_physical)
    } else null

    if (line != null || format != null || network != null) {
        Text(listOfNotNull(line, format, network).joinToString(" · "))
    }
}

private fun isCubacel(sim: SubscriptionInfo) = if (Build.VERSION.SDK_INT >= 29) {
    sim.mccString == "368" && sim.mncString == "01"
} else {
    @Suppress("DEPRECATION")
    (sim.mcc == 368 && sim.mnc == 1)
}

@Composable
internal fun SimPhoneNumber(sim: SubscriptionInfo, onRequestNumber: (() -> Unit)?) {
    val context = LocalContext.current
    val number = remember(context, sim, onRequestNumber == null) {
        SimUtils.getPhoneNumber(context, sim)?.let {
            simNumberLabel(it, isCubacel(sim) || sim.countryIso.equals("cu", ignoreCase = true))
        }
    }
    if (number == null && onRequestNumber != null) {
        Text(
            stringResource(R.string.sim_show_number),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable(onClick = onRequestNumber).padding(vertical = 4.dp)
        )
    } else {
        Text(number ?: stringResource(R.string.sim_number_unavailable))
    }
}
