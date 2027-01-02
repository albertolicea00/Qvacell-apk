package com.qvacell.app.service

import com.qvacell.app.R
import com.qvacell.app.data.FieldTypes
import com.qvacell.app.data.SimAppearance
import com.qvacell.app.model.DashboardValueSnapshot
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class EventKind(val labelRes: Int, val reminderMessageRes: Int) {
    LINE_EXPIRY(R.string.events_line_expiry, R.string.events_reminder_line),
    RECHARGE_DEADLINE(R.string.events_recharge_deadline, R.string.events_reminder_recharge),
    RECHARGE_LIMIT_AVAILABLE(R.string.events_recharge_limit_available, R.string.events_reminder_recharge_limit_available),
    VOICE_EXPIRY(R.string.events_voice_expiry, R.string.events_reminder_voice),
    SMS_EXPIRY(R.string.events_sms_expiry, R.string.events_reminder_sms),
    DATA_CU_EXPIRY(R.string.events_data_expiry, R.string.events_reminder_data),
    DATA_TODUS_EXPIRY(R.string.events_todus_expiry, R.string.events_reminder_todus),
    DATA_DAILY_EXPIRY(R.string.events_daily_expiry, R.string.events_reminder_daily),
    BONUS_CU_EXPIRY(R.string.events_bonus_expiry, R.string.events_reminder_bonus),
    BONUS_NIGHT_EXPIRY(R.string.events_night_bonus_expiry, R.string.events_reminder_night_bonus)
}

data class DashboardEvent(
    val date: LocalDate,
    val kind: EventKind,
    val simLabel: String,
    val simSlotIndex: Int,
    val subscriptionId: Int,
    val simAppearance: SimAppearance?
)

fun buildDashboardEvents(
    values: Map<String, DashboardValueSnapshot>,
    simLabel: String,
    simSlotIndex: Int,
    subscriptionId: Int,
    simAppearance: SimAppearance?,
    zone: ZoneId = ZoneId.systemDefault()
): List<DashboardEvent> {
    val events = mutableListOf<DashboardEvent>()
    fun add(kind: EventKind, date: LocalDate?) {
        if (date != null) {
            events += DashboardEvent(date, kind, simLabel, simSlotIndex, subscriptionId, simAppearance)
        }
    }
    fun exactDate(field: String): LocalDate? = values[field]?.dateValue?.let {
        Instant.ofEpochMilli(it).atZone(zone).toLocalDate()
    }
    fun daysDate(field: String): LocalDate? = values[field]?.let { snapshot ->
        val days = snapshot.numericValue?.toInt() ?: return@let null
        if (days < 0) return@let null
        Instant.ofEpochMilli(snapshot.capturedAt).atZone(zone).toLocalDate().plusDays(days.toLong())
    }
    add(EventKind.LINE_EXPIRY, exactDate(FieldTypes.LINE_ACTIVE_UNTIL))
    add(EventKind.RECHARGE_DEADLINE, exactDate(FieldTypes.ACCOUNT_DUE_DATE))
    add(EventKind.RECHARGE_LIMIT_AVAILABLE, exactDate(FieldTypes.NATIONAL_RECHARGE_LIMIT_AVAILABLE_FROM))
    if (values[FieldTypes.VOICE_PLAN_ACTIVE]?.numericValue == 1.0) add(EventKind.VOICE_EXPIRY, daysDate(FieldTypes.VOICE_DAYS_REMAINING))
    if (values[FieldTypes.SMS_PLAN_ACTIVE]?.numericValue == 1.0) add(EventKind.SMS_EXPIRY, daysDate(FieldTypes.SMS_DAYS_REMAINING))
    if (values[FieldTypes.DATA_DATOS_ACTIVE]?.numericValue == 1.0) add(EventKind.DATA_CU_EXPIRY, daysDate(FieldTypes.DATA_DATOS_DAYS))
    add(EventKind.DATA_TODUS_EXPIRY, daysDate(FieldTypes.DATA_TODUS_DAYS))
    if (values[FieldTypes.DATA_DIARIA_ACTIVE]?.numericValue == 1.0) {
        values[FieldTypes.DATA_DIARIA_ACTIVE]?.let { snapshot ->
            add(EventKind.DATA_DAILY_EXPIRY, Instant.ofEpochMilli(snapshot.capturedAt).atZone(zone).toLocalDate().plusDays(1))
        }
    }
    add(EventKind.BONUS_CU_EXPIRY, exactDate(FieldTypes.BONUS_DATOS_CU_EXPIRY))
    add(EventKind.BONUS_NIGHT_EXPIRY, exactDate(FieldTypes.BONUS_DATOS_NOCTURNO_EXPIRY))
    return events.distinctBy { it.kind to it.date }
}
