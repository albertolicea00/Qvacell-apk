package com.qvacell.app.receiver

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.qvacell.app.MainActivity
import com.qvacell.app.R
import com.qvacell.app.data.SettingsDataStore
import com.qvacell.app.service.EventKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class AutoEventAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val kindName = intent.getStringExtra(EXTRA_EVENT_KIND) ?: return
        val eventKey = intent.getStringExtra(EXTRA_EVENT_KEY) ?: kindName
        val epochDay = intent.getLongExtra(EXTRA_EVENT_EPOCH_DAY, Long.MIN_VALUE)
        val simLabel = intent.getStringExtra(EXTRA_SIM_LABEL).orEmpty()
        val kind = runCatching { EventKind.valueOf(kindName) }.getOrNull() ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (!SettingsDataStore(context).autoEventNotificationsEnabled.first()) return@launch
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED
                ) {
                    return@launch
                }

                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    manager.createNotificationChannel(
                        NotificationChannel(
                            CHANNEL_ID,
                            context.getString(R.string.notif_channel_auto_events),
                            NotificationManager.IMPORTANCE_HIGH
                        )
                    )
                }

                val eventTitle = context.getString(kind.labelRes)
                val title = if (simLabel.isNotBlank()) "$eventTitle · $simLabel" else eventTitle

                val relative = if (epochDay != Long.MIN_VALUE) {
                    val days = ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.ofEpochDay(epochDay)).toInt()
                    when {
                        days <= 0 -> context.getString(R.string.auto_events_event_today)
                        days == 1 -> context.getString(R.string.auto_events_event_tomorrow)
                        else -> context.getString(R.string.auto_events_event_in_days, days)
                    }
                } else ""

                val baseMessage = context.getString(kind.reminderMessageRes)
                val body = if (relative.isNotBlank()) "$relative · $baseMessage" else baseMessage

                val contentIntent = PendingIntent.getActivity(
                    context,
                    eventKey.hashCode(),
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setAutoCancel(true)
                    .setContentIntent(contentIntent)
                    .build()

                manager.notify(eventKey.hashCode(), notification)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "auto_events"
        const val EXTRA_EVENT_KEY = "event_key"
        const val EXTRA_EVENT_KIND = "event_kind"
        const val EXTRA_EVENT_EPOCH_DAY = "event_epoch_day"
        const val EXTRA_SIM_LABEL = "sim_label"
    }
}
