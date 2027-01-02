package com.qvacell.app.service

import com.qvacell.app.data.FieldTypes
import com.qvacell.app.model.DashboardValueSnapshot
import com.qvacell.app.model.SourceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class DashboardEventsTest {

    private val zone = ZoneOffset.UTC

    private fun snap(field: String, num: Double? = null, date: Long? = null, capturedAt: Long = 0L) =
        DashboardValueSnapshot(
            id = 1L,
            fieldType = field,
            numericValue = num,
            textValue = null,
            dateValue = date,
            unit = null,
            capturedAt = capturedAt,
            sourceSignalId = "sim:1:ussd:test",
            sourceKind = SourceKind.USSD_REAL
        )

    @Test
    fun `includes recharge limit available date alongside expiry events`() {
        val resetDate = LocalDate.of(2027, 2, 1)
        val lineDate = LocalDate.of(2027, 3, 10)
        val captured = LocalDate.of(2027, 1, 2).atStartOfDay(zone).toInstant().toEpochMilli()
        val values = mapOf(
            FieldTypes.LINE_ACTIVE_UNTIL to snap(
                FieldTypes.LINE_ACTIVE_UNTIL,
                date = lineDate.atStartOfDay(zone).toInstant().toEpochMilli()
            ),
            FieldTypes.NATIONAL_RECHARGE_LIMIT_AVAILABLE_FROM to snap(
                FieldTypes.NATIONAL_RECHARGE_LIMIT_AVAILABLE_FROM,
                date = resetDate.atStartOfDay(zone).toInstant().toEpochMilli()
            ),
            FieldTypes.VOICE_PLAN_ACTIVE to snap(FieldTypes.VOICE_PLAN_ACTIVE, num = 1.0, capturedAt = captured),
            FieldTypes.VOICE_DAYS_REMAINING to snap(FieldTypes.VOICE_DAYS_REMAINING, num = 5.0, capturedAt = captured)
        )

        val events = buildDashboardEvents(values, "SIM 1", 0, 1, null, zone)
        assertTrue(events.any { it.kind == EventKind.LINE_EXPIRY && it.date == lineDate })
        assertTrue(events.any { it.kind == EventKind.RECHARGE_LIMIT_AVAILABLE && it.date == resetDate })
        assertTrue(events.any { it.kind == EventKind.VOICE_EXPIRY && it.date == LocalDate.of(2027, 1, 7) })
        assertEquals(3, events.size)
    }

    @Test
    fun `skips inactive voice plan expiry`() {
        val captured = LocalDate.of(2027, 1, 2).atStartOfDay(zone).toInstant().toEpochMilli()
        val values = mapOf(
            FieldTypes.VOICE_PLAN_ACTIVE to snap(FieldTypes.VOICE_PLAN_ACTIVE, num = 0.0, capturedAt = captured),
            FieldTypes.VOICE_DAYS_REMAINING to snap(FieldTypes.VOICE_DAYS_REMAINING, num = 5.0, capturedAt = captured)
        )
        val events = buildDashboardEvents(values, "SIM 1", 0, 1, null, zone)
        assertTrue(events.isEmpty())
    }
}
