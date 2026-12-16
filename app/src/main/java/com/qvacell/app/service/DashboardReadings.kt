package com.qvacell.app.service

import com.qvacell.app.data.FieldTypes
import com.qvacell.app.model.DashboardValueSnapshot
import com.qvacell.app.model.SourceKind

private val voiceFields = listOf(FieldTypes.VOICE_MINUTES_REMAINING, FieldTypes.VOICE_DAYS_REMAINING, FieldTypes.VOICE_PLAN_ACTIVE)
private val smsFields = listOf(FieldTypes.SMS_COUNT_REMAINING, FieldTypes.SMS_DAYS_REMAINING, FieldTypes.SMS_PLAN_ACTIVE)
private val dataFields = listOf(FieldTypes.DATA_DATOS_MB, FieldTypes.DATA_DATOS_DAYS, FieldTypes.DATA_DATOS_ACTIVE)
private val dailyFields = listOf(FieldTypes.DATA_DIARIA_MB, FieldTypes.DATA_DIARIA_ACTIVE)
private val todusFields = listOf(FieldTypes.DATA_TODUS_MB, FieldTypes.DATA_TODUS_DAYS)
private val bonusFields = listOf(FieldTypes.BONUS_DATOS_CU_MB, FieldTypes.BONUS_DATOS_CU_EXPIRY, FieldTypes.BONUS_DATOS_NOCTURNO_EXPIRY)
private val mainBalancePlans = listOf(voiceFields, smsFields, dataFields)

private val readingOrder = compareBy(DashboardValueSnapshot::capturedAt, DashboardValueSnapshot::id)

/** Replays complete USSD replies together, including replies saved by earlier versions. */
internal fun reconcileDashboardReadings(rows: List<DashboardValueSnapshot>): Map<String, DashboardValueSnapshot> {
    val currentBySim = rows.groupBy { row ->
        row.sourceSignalId.takeIf { it.startsWith("sim:") }?.substringAfter(':')?.substringBefore(':')
    }.values.flatMap(::reconcileLine)

    return currentBySim.groupBy { it.fieldType }.mapValues { (_, candidates) ->
        candidates.maxWith(
            compareBy<DashboardValueSnapshot> { it.sourceKind != SourceKind.ESTIMATED }.then(readingOrder)
        )
    }
}

private fun reconcileLine(rows: List<DashboardValueSnapshot>): Collection<DashboardValueSnapshot> {
    val current = mutableMapOf<String, DashboardValueSnapshot>()
    val confirmedFields = mutableSetOf<String>()
    val replies = rows.sortedWith(readingOrder).groupBy { it.sourceSignalId to it.capturedAt }
    for (reply in replies.values) {
        val received = reply.associateBy { it.fieldType }
        val source = reply.first()
        if (source.sourceKind == SourceKind.ESTIMATED) {
            current.putAll(received.filterKeys { it !in confirmedFields })
            continue
        }

        val absent = if (source.sourceKind == SourceKind.USSD_REAL) {
            absentPackageFields(source.sourceSignalId.substringAfterLast(':'), received)
        } else {
            emptyList()
        }
        if (FieldTypes.NATIONAL_RECHARGE_LIMIT_REACHED in received) {
            // Each reply replaces the previous limit, including any previously available amount.
            current.keys.removeAll(listOf(
                FieldTypes.NATIONAL_RECHARGE_LIMIT_AMOUNT, FieldTypes.NATIONAL_RECHARGE_LIMIT_REMAINING,
                FieldTypes.NATIONAL_RECHARGE_LIMIT_PERIOD_DAYS, FieldTypes.NATIONAL_RECHARGE_LIMIT_AVAILABLE_FROM
            ))
        }
        current.putAll(received)
        confirmedFields.addAll(received.keys)
        confirmedFields.addAll(absent)
        current.keys.removeAll(absent)
    }
    return current.values
}

private fun absentPackageFields(
    codeId: String,
    received: Map<String, DashboardValueSnapshot>
): List<String> = when (codeId) {
    "main-balance" -> mainBalancePlans.filter { it.first() !in received }.flatten()
    "voice-balance" -> voiceFields.filterNot(received::containsKey)
    "sms-balance" -> smsFields.filterNot(received::containsKey)
    "data-plan" -> listOf(
        absentDataFields(dataFields, FieldTypes.DATA_DATOS_ACTIVE, received),
        absentDataFields(dailyFields, FieldTypes.DATA_DIARIA_ACTIVE, received),
        todusFields.filterNot(received::containsKey)
    ).flatten()
    "bonus-usd-plans" -> bonusFields.filterNot(received::containsKey)
    else -> emptyList()
}

private fun absentDataFields(
    fields: List<String>,
    activeField: String,
    received: Map<String, DashboardValueSnapshot>
): List<String> = fields.filter { field ->
    field !in received || (field != activeField && received[activeField]?.numericValue == 0.0)
}
