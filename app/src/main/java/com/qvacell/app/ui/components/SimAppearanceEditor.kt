package com.qvacell.app.ui.components

import android.telephony.SubscriptionInfo
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qvacell.app.R
import com.qvacell.app.data.SimAppearance
import com.qvacell.app.service.SimUtils
import java.util.Locale

private val simColors = listOf("#FFB300", "#E91E63", "#1976D2", "#008577", "#7B1FA2", "#D84315")

private fun simIcon(icon: String): ImageVector? = when (icon) {
    "home" -> Icons.Filled.Home
    "work" -> Icons.Filled.Work
    "favorite" -> Icons.Filled.Favorite
    "star" -> Icons.Filled.Star
    "travel" -> Icons.Filled.Public
    else -> null
}

@Composable
fun SimBadge(
    slotIndex: Int,
    appearance: SimAppearance?,
    modifier: Modifier = Modifier,
    width: androidx.compose.ui.unit.Dp = 28.dp,
    height: androidx.compose.ui.unit.Dp = 34.dp,
    iconScale: Float = 0.56f
) {
    val color = SimUtils.simColor(slotIndex, appearance)
    SimCardGlyph(
        slotIndex = slotIndex,
        icon = appearance?.icon ?: "number",
        color = color,
        width = width,
        height = height,
        iconScale = iconScale,
        modifier = modifier
    )
}

@Composable
fun SimAppearanceEditor(
    sim: SubscriptionInfo,
    appearance: SimAppearance,
    showDefaultOption: Boolean,
    isDefault: Boolean,
    onMakeDefault: () -> Unit,
    onSave: (SimAppearance) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(sim.subscriptionId, appearance) { mutableStateOf(appearance.name) }
    var colorHex by remember(sim.subscriptionId, appearance) {
        mutableStateOf(appearance.colorHex ?: if (sim.simSlotIndex == 1) "#E91E63" else "#FFB300")
    }
    var icon by remember(sim.subscriptionId, appearance) { mutableStateOf(appearance.icon) }
    var isCorporate by remember(sim.subscriptionId, appearance) { mutableStateOf(appearance.isCorporate) }
    var showCustomColorPicker by remember(sim.subscriptionId, appearance) { mutableStateOf(colorHex !in simColors) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SimCardPreview(
                sim = sim,
                name = name.trim().ifBlank { SimUtils.simLabel(sim) },
                icon = icon,
                color = Color(android.graphics.Color.parseColor(colorHex)),
                isCorporate = isCorporate,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            RoundedTextField(
                value = name,
                onValueChange = { name = it.take(30) },
                label = stringResource(R.string.sim_custom_name)
            )
            Text(stringResource(R.string.sim_line_type), style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(0.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !isCorporate,
                    onClick = { isCorporate = false },
                    label = { Text(stringResource(R.string.sim_personal_line)) },
                    shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp, topEnd = 4.dp, bottomEnd = 4.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = !isCorporate,
                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                        selectedBorderColor = MaterialTheme.colorScheme.primary,
                        borderWidth = 1.dp,
                        selectedBorderWidth = 2.dp
                    ),
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = isCorporate,
                    onClick = { isCorporate = true },
                    label = { Text(stringResource(R.string.sim_corporate_line)) },
                    shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 28.dp, bottomEnd = 28.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isCorporate,
                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                        selectedBorderColor = MaterialTheme.colorScheme.primary,
                        borderWidth = 1.dp,
                        selectedBorderWidth = 2.dp
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
            if (showDefaultOption) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = isDefault,
                                enabled = !isDefault,
                                onValueChange = { onMakeDefault() }
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = isDefault, onCheckedChange = null, enabled = !isDefault)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.sim_make_default))
                    }
                    if (isDefault) {
                        Text(
                            stringResource(R.string.sim_change_default_hint),
                            style = MaterialTheme.typography.bodySmall,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.Light,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Text(stringResource(R.string.sim_custom_icon), style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    "number" to R.string.sim_icon_number,
                    "home" to R.string.sim_icon_home,
                    "work" to R.string.sim_icon_work,
                    "favorite" to R.string.sim_icon_favorite,
                    "star" to R.string.sim_icon_star,
                    "travel" to R.string.sim_icon_travel
                ).forEach { (choice, label) ->
                    val selected = icon == choice
                    val iconDescription = stringResource(label)
                    Surface(
                        onClick = { icon = choice },
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val image = simIcon(choice)
                            if (image == null) {
                                Text(
                                    "#",
                                    modifier = Modifier.semantics { contentDescription = iconDescription },
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            } else {
                                Icon(
                                    image,
                                    contentDescription = stringResource(label),
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
            Text(stringResource(R.string.sim_custom_color), style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                simColors.forEach { choice ->
                    val choiceColor = Color(android.graphics.Color.parseColor(choice))
                    Surface(
                        onClick = {
                            colorHex = choice
                            showCustomColorPicker = false
                        },
                        shape = CircleShape,
                        color = choiceColor,
                        border = if (colorHex == choice) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else null,
                        modifier = Modifier.size(40.dp)
                    ) {}
                }
                val customColor = Color(android.graphics.Color.parseColor(colorHex))
                Surface(
                    onClick = { showCustomColorPicker = true },
                    shape = CircleShape,
                    color = if (showCustomColorPicker) customColor else MaterialTheme.colorScheme.surfaceContainerHighest,
                    border = if (showCustomColorPicker) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = stringResource(R.string.action_custom),
                            tint = if (showCustomColorPicker && customColor.luminance() <= 0.4f) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
            if (showCustomColorPicker) {
                Text(
                    "#%06X".format(Locale.ROOT, 0xFFFFFF and Color(android.graphics.Color.parseColor(colorHex)).toArgb()),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                ColorWheelPicker(
                    color = Color(android.graphics.Color.parseColor(colorHex)),
                    onColorChange = { selected ->
                        colorHex = "#%06X".format(Locale.ROOT, 0xFFFFFF and selected.toArgb())
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.size(2.dp))
            Button(
                onClick = { onSave(SimAppearance(name.trim(), colorHex, icon, isCorporate)) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.sim_custom_save))
            }
            Spacer(Modifier.size(12.dp))
        }
    }
}

@Composable
fun SimCardGlyph(
    slotIndex: Int,
    icon: String,
    color: Color,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    iconScale: Float = 0.56f
) {
    val foreground = if (color.luminance() > 0.4f) Color.Black else Color.White
    Surface(
        modifier = modifier.size(width = width, height = height),
        shape = CutCornerShape(
            topStart = width * 0.08f,
            topEnd = width * 0.26f,
            bottomEnd = width * 0.08f,
            bottomStart = width * 0.08f
        ),
        color = color,
        shadowElevation = if (width > 40.dp) 4.dp else 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            val image = simIcon(icon)
            if (image == null) {
                Text(
                    "${slotIndex + 1}",
                    color = foreground,
                    style = if (width > 40.dp) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge
                )
            } else {
                Icon(
                    image,
                    contentDescription = null,
                    tint = foreground,
                    modifier = Modifier.size(if (width > 40.dp) 30.dp else width * iconScale)
                )
            }
        }
    }
}

@Composable
private fun SimCardPreview(
    sim: SubscriptionInfo,
    name: String,
    icon: String,
    color: Color,
    isCorporate: Boolean,
    modifier: Modifier = Modifier
) {
    val slotIndex = sim.simSlotIndex
    val requestNumber = rememberSimNumberRequest()
    val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    Box(
        modifier = modifier.fillMaxWidth()
            .heightIn(min = 144.dp)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val step = 20.dp.toPx()
            var x = 0f
            while (x <= size.width) {
                drawLine(gridLineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = 0f
            while (y <= size.height) {
                drawLine(gridLineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 144.dp)
                .align(Alignment.Center)
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            SimCardGlyph(slotIndex, icon, color, width = 46.dp, height = 56.dp)
            Text(
                stringResource(if (isCorporate) R.string.sim_corporate_line else R.string.sim_personal_line),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                stringResource(R.string.sim_named_slot, name, slotIndex + 1),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                SimPhoneNumber(sim, requestNumber)
            }
        }
    }
}
