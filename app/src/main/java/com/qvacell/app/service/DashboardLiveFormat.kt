package com.qvacell.app.service

import androidx.annotation.StringRes
import com.qvacell.app.R
import com.qvacell.app.data.FieldTypes
import com.qvacell.app.model.DashboardValueSnapshot
import java.util.Locale

enum class DashboardMetric(val key: String, @StringRes val labelRes: Int) {
    BALANCE("balance", R.string.monitor_metric_balance),
    DATA("data", R.string.monitor_metric_data),
    VOICE("voice", R.string.monitor_metric_voice),
    SMS("sms", R.string.monitor_metric_sms),
    BONUS("bonus", R.string.monitor_metric_bonus),
    RECHARGE_LIMIT("recharge_limit", R.string.monitor_metric_recharge_limit),
    NETWORK_SPEED("network_speed", R.string.monitor_metric_network_speed);

    companion object {
        fun fromKey(key: String): DashboardMetric? = entries.firstOrNull { it.key == key }
    }
}

data class LiveMetricLabels(
    val balance: String,
    val data: String,
    val voice: String,
    val sms: String,
    val bonus: String,
    val rechargeLimit: String
)

fun formatSpeed(bytesPerSec: Long): String {
    val safe = bytesPerSec.coerceAtLeast(0L)
    return when {
        safe < 1024L -> "$safe B/s"
        safe < 1024L * 1024L -> "${(safe / 1024.0).toInt()} KB/s"
        else -> String.format(Locale.US, "%.1f MB/s", safe / (1024.0 * 1024.0))
    }
}

fun formatDataAmount(mb: Double): String =
    if (mb >= 1024.0) String.format(Locale.US, "%.2f GB", mb / 1024.0)
    else String.format(Locale.US, "%.0f MB", mb)

fun formatLiveMetrics(
    selectedKeys: Set<String>,
    values: Map<String, DashboardValueSnapshot>,
    networkType: String?,
    downBytesPerSec: Long,
    upBytesPerSec: Long,
    labels: LiveMetricLabels
): List<String> {
    val lines = mutableListOf<String>()
    for (metric in DashboardMetric.entries) {
        if (metric.key !in selectedKeys) continue
        when (metric) {
            DashboardMetric.BALANCE -> {
                val amount = values[FieldTypes.MAIN_BALANCE]?.numericValue
                if (amount != null) {
                    lines += "${labels.balance}: ${String.format(Locale.US, "%.2f", amount)} CUP"
                }
            }
            DashboardMetric.DATA -> {
                val mb = values[FieldTypes.DATA_DATOS_MB]?.numericValue
                    ?: values[FieldTypes.DATA_DIARIA_MB]?.numericValue
                if (mb != null) {
                    lines += "${labels.data}: ${formatDataAmount(mb)}"
                }
            }
            DashboardMetric.VOICE -> {
                val minutes = values[FieldTypes.VOICE_MINUTES_REMAINING]?.numericValue
                if (minutes != null) {
                    lines += "${labels.voice}: ${minutes.toInt()} min"
                }
            }
            DashboardMetric.SMS -> {
                val count = values[FieldTypes.SMS_COUNT_REMAINING]?.numericValue
                if (count != null) {
                    lines += "${labels.sms}: ${count.toInt()}"
                }
            }
            DashboardMetric.BONUS -> {
                val cuMb = values[FieldTypes.BONUS_DATOS_CU_MB]?.numericValue
                val usd = values[FieldTypes.BONUS_USD_AMOUNT]?.numericValue
                when {
                    cuMb != null -> lines += "${labels.bonus}: ${formatDataAmount(cuMb)}"
                    usd != null -> lines += "${labels.bonus}: ${String.format(Locale.US, "%.2f", usd)} USD"
                }
            }
            DashboardMetric.RECHARGE_LIMIT -> {
                val remaining = values[FieldTypes.NATIONAL_RECHARGE_LIMIT_REMAINING]?.numericValue
                val reached = values[FieldTypes.NATIONAL_RECHARGE_LIMIT_REACHED]?.numericValue == 1.0
                when {
                    remaining != null -> lines += "${labels.rechargeLimit}: ${remaining.toInt()} CUP"
                    reached -> lines += "${labels.rechargeLimit}: 0 CUP"
                }
            }
            DashboardMetric.NETWORK_SPEED -> {
                val net = networkType?.takeIf { it.isNotBlank() } ?: "—"
                lines += "$net · ↓${formatSpeed(downBytesPerSec)} ↑${formatSpeed(upBytesPerSec)}"
            }
        }
    }
    return lines
}
