package com.qvacell.app.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.qvacell.app.BuildConfig
import com.qvacell.app.data.SettingsDataStore
import com.qvacell.app.receiver.AutoEventAlarmReceiver
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId

object AutoEventNotificationScheduler {

    private const val PREFS_NAME = "auto_event_alarms"
    private const val KEY_SCHEDULED = "scheduled_keys"

    val DAYS_BEFORE_OPTIONS = listOf(0, 1, 2, 3, 7)

    /**
     * Computes the next future trigger timestamp for an event date.
     * Prefers [daysBefore] days before at [hour]:[minute]. If that moment has already
     * passed and [daysBefore] > 0, falls back to the same day at [hour]:[minute] if still future.
     */
    fun computeTriggerMillis(
        eventDate: LocalDate,
        daysBefore: Int,
        hour: Int,
        minute: Int,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long? {
        val safeDays = daysBefore.coerceAtLeast(0).toLong()
        val primary = eventDate.minusDays(safeDays)
            .atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        if (primary > nowMillis) return primary

        if (safeDays > 0L) {
            val sameDay = eventDate
                .atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
            if (sameDay > nowMillis) return sameDay
        }
        return null
    }

    suspend fun sync(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val previousKeys = prefs.getStringSet(KEY_SCHEDULED, emptySet()).orEmpty()

        for (key in previousKeys) {
            alarmManager.cancel(pendingIntentFor(appContext, key))
        }

        if (!BuildConfig.DASHBOARD_CAPTURE_ENABLED) {
            prefs.edit().putStringSet(KEY_SCHEDULED, emptySet()).apply()
            return
        }

        val settings = SettingsDataStore(appContext)
        if (!settings.autoEventNotificationsEnabled.first()) {
            prefs.edit().putStringSet(KEY_SCHEDULED, emptySet()).apply()
            return
        }

        val daysBefore = settings.autoEventNotifyDaysBefore.first()
        val hour = settings.autoEventNotifyHour.first()
        val minute = settings.autoEventNotifyMinute.first()
        val appearances = settings.simAppearances.first()
        val repository = DashboardDataRepository(appContext)
        val nowMillis = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

        val scheduledKeys = mutableSetOf<String>()
        val sims = SimUtils.getActiveSubscriptions(appContext)
        for (sim in sims) {
            val appearance = appearances[sim.subscriptionId.toString()]
            val values = repository.getCurrentValues(sim.subscriptionId)
            val events = buildDashboardEvents(
                values = values,
                simLabel = SimUtils.simLabel(sim, appearance),
                simSlotIndex = sim.simSlotIndex,
                subscriptionId = sim.subscriptionId,
                simAppearance = appearance,
                zone = zone
            )
            for (event in events) {
                val triggerAt = computeTriggerMillis(
                    eventDate = event.date,
                    daysBefore = daysBefore,
                    hour = hour,
                    minute = minute,
                    nowMillis = nowMillis,
                    zone = zone
                ) ?: continue

                val key = "${event.subscriptionId}:${event.kind.name}"
                val intent = Intent(appContext, AutoEventAlarmReceiver::class.java).apply {
                    putExtra(AutoEventAlarmReceiver.EXTRA_EVENT_KEY, key)
                    putExtra(AutoEventAlarmReceiver.EXTRA_EVENT_KIND, event.kind.name)
                    putExtra(AutoEventAlarmReceiver.EXTRA_EVENT_EPOCH_DAY, event.date.toEpochDay())
                    putExtra(AutoEventAlarmReceiver.EXTRA_SIM_LABEL, event.simLabel)
                }
                val pi = PendingIntent.getBroadcast(
                    appContext,
                    key.hashCode(),
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                if (canExact) {
                    runCatching {
                        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                    }.onFailure {
                        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                    }
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
                scheduledKeys += key
            }
        }
        prefs.edit().putStringSet(KEY_SCHEDULED, scheduledKeys).apply()
    }

    private fun pendingIntentFor(context: Context, key: String): PendingIntent {
        val intent = Intent(context, AutoEventAlarmReceiver::class.java).apply {
            putExtra(AutoEventAlarmReceiver.EXTRA_EVENT_KEY, key)
        }
        return PendingIntent.getBroadcast(
            context,
            key.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
