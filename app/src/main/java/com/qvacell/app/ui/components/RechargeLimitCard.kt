package com.qvacell.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import com.qvacell.app.R
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** "24-10-2026" (dd-MM-yyyy) — the format Options/backend hand us for this date; null on parse failure. */
private fun parseDmyDate(value: String): LocalDate? {
    val parts = value.split("-")
    if (parts.size != 3) return null
    val day = parts[0].toIntOrNull() ?: return null
    val month = parts[1].toIntOrNull() ?: return null
    val year = parts[2].toIntOrNull() ?: return null
    return runCatching { LocalDate.of(year, month, day) }.getOrNull()
}

@Composable
fun RechargeLimitCard(
    reached: Boolean,
    limitAmount: String,
    availableFrom: String,
    lastUpdatedAt: Long? = null,
    onQuery: (() -> Unit)? = null
) {
    val parsedAvailableDate = parseDmyDate(availableFrom)
    val rawDaysUntilAvailable = parsedAvailableDate?.let { ChronoUnit.DAYS.between(LocalDate.now(), it) }
    val hasData = lastUpdatedAt != null
    val cycleResetPassed = hasData && rawDaysUntilAvailable != null && rawDaysUntilAvailable <= 0L
    val canRechargeNow = hasData && (!reached || cycleResetPassed)
    val waitingForDate = hasData && reached && !cycleResetPassed
    val availableAllowance = when {
        !hasData -> "--"
        waitingForDate -> "0 CUP"
        cycleResetPassed -> if (reached && limitAmount != "--") limitAmount else "360 CUP"
        else -> limitAmount
    }
    val readyGreen = Color(0xFF43A047)
    val cardShape = RoundedCornerShape(20.dp)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .then(if (onQuery != null) Modifier.dashboardQueryGesture(onQuery) else Modifier),
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    when {
                        canRechargeNow -> {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = readyGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                stringResource(R.string.dashboard_can_recharge_now),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = readyGreen,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }
                        waitingForDate -> {
                            Icon(
                                Icons.Filled.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                stringResource(R.string.dashboard_recharge_limit_card, limitAmount),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }
                        else -> {
                            Icon(
                                Icons.Filled.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                stringResource(R.string.dashboard_recharge_limit),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }
                    }
                }
                Text(
                    stringResource(R.string.dashboard_recharge_available_amount, availableAllowance),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 3.dp)
                )
                val dateLine = when {
                    waitingForDate && parsedAvailableDate != null ->
                        stringResource(R.string.dashboard_can_recharge_on, formatSpanishDate(parsedAvailableDate))
                    cycleResetPassed && parsedAvailableDate != null ->
                        stringResource(R.string.dashboard_recharge_reset_since, formatSpanishDate(parsedAvailableDate))
                    canRechargeNow && !reached && parsedAvailableDate != null ->
                        stringResource(R.string.dashboard_recharge_resets_on, formatSpanishDate(parsedAvailableDate))
                    else -> null
                }
                if (dateLine != null) {
                    Text(
                        dateLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                TimeAgoText(lastUpdatedAt)
            }
            when {
                waitingForDate && rawDaysUntilAvailable != null -> {
                    val dayUnit = stringResource(if (rawDaysUntilAvailable == 1L) R.string.dashboard_day_unit else R.string.dashboard_days_unit)
                    Text(
                        buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 26.sp
                                )
                            ) {
                                append("$rawDaysUntilAvailable")
                            }
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                                append(" ")
                                append(dayUnit)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                cycleResetPassed -> {
                    val dayUnit = stringResource(R.string.dashboard_days_unit)
                    Text(
                        buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    color = readyGreen,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 26.sp
                                )
                            ) {
                                append("0")
                            }
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                                append(" ")
                                append(dayUnit)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                canRechargeNow && !reached && rawDaysUntilAvailable != null && rawDaysUntilAvailable > 0L -> {
                    val dayUnit = stringResource(if (rawDaysUntilAvailable == 1L) R.string.dashboard_day_unit else R.string.dashboard_days_unit)
                    Text(
                        buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 26.sp
                                )
                            ) {
                                append("$rawDaysUntilAvailable")
                            }
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                                append(" ")
                                append(dayUnit)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                else -> {
                    Text(
                        "--",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp
                        )
                    )
                }
            }
        }
    }
}
