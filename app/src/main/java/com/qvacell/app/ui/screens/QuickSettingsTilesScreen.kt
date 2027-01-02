package com.qvacell.app.ui.screens

import android.app.StatusBarManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.qvacell.app.R
import com.qvacell.app.data.CatalogRepository
import com.qvacell.app.model.UssdActionType
import com.qvacell.app.service.SimUtils
import com.qvacell.app.tile.QuickActionTiles
import com.qvacell.app.tile.QuickTilePrefs
import com.qvacell.app.ui.components.BackNavigationIcon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickSettingsTilesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repository = remember { CatalogRepository(context) }
    val selectableCodes = remember {
        repository.loadCatalog().categories
            .flatMap { it.groups }
            .flatMap { it.codes }
            .filter { it.type == UssdActionType.USSD && !it.requiresInput }
    }
    val sims = remember { SimUtils.getActiveSubscriptions(context) }

    val slotCodeIds = remember {
        mutableStateMapOf<Int, String>().apply {
            (1..4).forEach { slot -> put(slot, QuickTilePrefs.getCodeId(context, slot)) }
        }
    }
    val slotSimSlots = remember {
        mutableStateMapOf<Int, Int>().apply {
            (1..4).forEach { slot -> put(slot, QuickTilePrefs.getSimSlot(context, slot)) }
        }
    }
    var pickingSlot by remember { mutableStateOf<Int?>(null) }

    val slotLabelRes = listOf(
        R.string.qs_tile_slot_1,
        R.string.qs_tile_slot_2,
        R.string.qs_tile_slot_3,
        R.string.qs_tile_slot_4
    )

    pickingSlot?.let { slot ->
        AlertDialog(
            onDismissRequest = { pickingSlot = null },
            title = { Text(stringResource(R.string.qs_tile_picker_title)) },
            text = {
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items(selectableCodes, key = { it.id }) { code ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    QuickTilePrefs.setCodeId(context, slot, code.id)
                                    slotCodeIds[slot] = code.id
                                    QuickActionTiles.refreshTile(context, slot)
                                    pickingSlot = null
                                }
                                .padding(vertical = 10.dp)
                        ) {
                            Text(code.title.value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                code.resolvedCode(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickingSlot = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                modifier = Modifier.padding(top = 12.dp),
                title = { Text(stringResource(R.string.qs_tiles_screen_title)) },
                navigationIcon = { BackNavigationIcon(onBack) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    stringResource(R.string.qs_tiles_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }

            items((1..4).toList()) { slot ->
                val codeId = slotCodeIds[slot] ?: QuickTilePrefs.defaultCodeId(slot)
                val code = selectableCodes.firstOrNull { it.id == codeId } ?: repository.findCodeById(codeId)
                val simSlot = slotSimSlots[slot] ?: -1
                val tileDefaultLabel = stringResource(slotLabelRes[slot - 1])

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.qs_tile_slot_header, slot),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            code?.title?.value ?: tileDefaultLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (code != null) {
                            Text(
                                code.resolvedCode(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (sims.size >= 2) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val nextSlot = when {
                                            simSlot < 0 -> sims.first().simSlotIndex
                                            simSlot == sims.first().simSlotIndex -> sims.last().simSlotIndex
                                            else -> -1
                                        }
                                        QuickTilePrefs.setSimSlot(context, slot, nextSlot)
                                        slotSimSlots[slot] = nextSlot
                                    }
                                ) {
                                    Text(
                                        if (simSlot < 0) stringResource(R.string.qs_tile_sim_default)
                                        else stringResource(R.string.qs_tile_sim_slot, simSlot + 1)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(onClick = { pickingSlot = slot }) {
                                Text(stringResource(R.string.qs_tile_change_code))
                            }
                            TextButton(
                                onClick = {
                                    val component = ComponentName(context, QuickActionTiles.serviceClassFor(slot))
                                    val label = code?.title?.value ?: tileDefaultLabel
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val sbm = context.getSystemService(StatusBarManager::class.java)
                                        sbm?.requestAddTileService(
                                            component,
                                            label,
                                            Icon.createWithResource(context, R.mipmap.ic_launcher),
                                            ContextCompat.getMainExecutor(context)
                                        ) { result ->
                                            val msgRes = when (result) {
                                                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> R.string.qs_tile_added
                                                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> R.string.qs_tile_already_added
                                                else -> null
                                            }
                                            if (msgRes != null) {
                                                Toast.makeText(context, msgRes, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    } else {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.qs_tile_add_manual, tileDefaultLabel),
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            ) {
                                Text(stringResource(R.string.qs_tile_add_button))
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
