package com.qvacell.app.service

import com.qvacell.app.model.DashboardValueSnapshot
import com.qvacell.app.model.SourceKind
import com.qvacell.app.data.FieldTypes
import com.qvacell.app.parsing.MainBalanceParser
import com.qvacell.app.parsing.ParseResult
import org.junit.Assert.*
import org.junit.Test

class UsageProjectionTest {
    @Test fun projectsFromConfirmedQuotaOnly() {
        val base = DashboardValueSnapshot(fieldType = "quota", numericValue = 10.0,
            capturedAt = 100, sourceSignalId = "sim:1:ussd:test", sourceKind = SourceKind.USSD_REAL)
        val result = UsageProjection.subtract(base, 61)!!
        assertEquals(8.983333333333333, result.numericValue!!, 0.00001)
        assertEquals("00:08:59", result.textValue)
        assertEquals(0.0, UsageProjection.subtract(base, 999999999)!!.numericValue!!, 0.0)
        assertNull(UsageProjection.subtract(result, 1))
        assertEquals(10.0, base.numericValue!!, 0.0)
    }

    @Test fun repeatedRefreshProjectsOnceFromParsedUssd() {
        val reply = "Saldo: 227.05 CUP. Datos: 57.50 MB. Voz: 00:45:00. SMS: 57 Linea activa hasta 17-08-27 vence 17-02-28."
        val parsed = MainBalanceParser().parse(reply) as ParseResult.Success
        val reading = parsed.value.single { it.fieldType == FieldTypes.VOICE_MINUTES_REMAINING }
        val anchor = DashboardValueSnapshot(
            fieldType = reading.fieldType, numericValue = reading.numericValue, textValue = reading.textValue,
            unit = reading.unit, capturedAt = 123L, sourceSignalId = "sim:2:ussd:main-balance",
            sourceKind = SourceKind.USSD_REAL
        )
        repeat(2) {
            val projected = UsageProjection.subtract(anchor, 59)!!
            assertEquals(44.016666666666666, projected.numericValue!!, 0.000001)
            assertEquals("00:44:01", projected.textValue)
            assertEquals(anchor.unit, projected.unit)
            assertEquals(anchor.capturedAt, projected.capturedAt)
            assertEquals(anchor.sourceSignalId, projected.sourceSignalId)
            assertEquals(SourceKind.ESTIMATED, projected.sourceKind)
        }
        assertEquals(anchor.numericValue, UsageProjection.subtract(anchor, 0)!!.numericValue)
        assertNull(UsageProjection.subtract(anchor, -1))
        assertNull(UsageProjection.subtract(anchor.copy(numericValue = null), 1))
    }
}
