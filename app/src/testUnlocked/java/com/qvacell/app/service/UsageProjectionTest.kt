package com.qvacell.app.service

import com.qvacell.app.model.DashboardValueSnapshot
import com.qvacell.app.model.SourceKind
import com.qvacell.app.data.FieldTypes
import com.qvacell.app.parsing.MainBalanceParser
import com.qvacell.app.parsing.ParseResult
import org.junit.Assert.*
import org.junit.Test

class UsageProjectionTest {
    @Test fun smsProjectsFromConfirmedQuotaOnly() {
        val base = DashboardValueSnapshot(fieldType = "quota", numericValue = 10.0,
            capturedAt = 100, sourceSignalId = "sim:1:ussd:test", sourceKind = SourceKind.USSD_REAL)
        val result = UsageProjection.subtractSms(base, 3)!!
        assertEquals(7.0, result.numericValue!!, 0.00001)
        assertEquals(0.0, UsageProjection.subtractSms(base, 999999999)!!.numericValue!!, 0.0)
        assertNull(UsageProjection.subtractSms(result, 1))
        assertEquals(10.0, base.numericValue!!, 0.0)
    }

    @Test fun smsRepeatedRefreshProjectsOnceFromParsedUssd() {
        val reply = "Saldo: 227.05 CUP. Datos: 57.50 MB. Voz: 00:45:00. SMS: 57 Linea activa hasta 17-08-27 vence 17-02-28."
        val parsed = MainBalanceParser().parse(reply) as ParseResult.Success
        val reading = parsed.value.single { it.fieldType == FieldTypes.SMS_COUNT_REMAINING }
        val anchor = DashboardValueSnapshot(
            fieldType = reading.fieldType, numericValue = reading.numericValue, textValue = reading.textValue,
            unit = reading.unit, capturedAt = 123L, sourceSignalId = "sim:2:ussd:main-balance",
            sourceKind = SourceKind.USSD_REAL
        )
        repeat(2) {
            val projected = UsageProjection.subtractSms(anchor, 1)!!
            assertEquals(56.0, projected.numericValue!!, 0.000001)
            assertEquals(anchor.unit, projected.unit)
            assertEquals(anchor.capturedAt, projected.capturedAt)
            assertEquals(anchor.sourceSignalId, projected.sourceSignalId)
            assertEquals(SourceKind.ESTIMATED, projected.sourceKind)
        }
        assertEquals(anchor.numericValue, UsageProjection.subtractSms(anchor, 0)!!.numericValue)
        assertNull(UsageProjection.subtractSms(anchor, -1))
        assertNull(UsageProjection.subtractSms(anchor.copy(numericValue = null), 1))
    }

    @Test fun callsProjectsFromConfirmedQuotaOnly() {
        val base = DashboardValueSnapshot(fieldType = "quota", numericValue = 10.0,
            capturedAt = 100, sourceSignalId = "sim:1:ussd:test", sourceKind = SourceKind.USSD_REAL)
        val result = UsageProjection.subtractCalls(base, 61)!!
        assertEquals(8.983333333333333, result.numericValue!!, 0.00001)
        assertEquals("00:08:59", result.textValue)
        assertEquals(0.0, UsageProjection.subtractCalls(base, 999999999)!!.numericValue!!, 0.0)
        assertNull(UsageProjection.subtractCalls(result, 1))
        assertEquals(10.0, base.numericValue!!, 0.0)
    }

    @Test fun callsRepeatedRefreshProjectsOnceFromParsedUssd() {
        val reply = "Saldo: 227.05 CUP. Datos: 57.50 MB. Voz: 00:45:00. SMS: 57 Linea activa hasta 17-08-27 vence 17-02-28."
        val parsed = MainBalanceParser().parse(reply) as ParseResult.Success
        val reading = parsed.value.single { it.fieldType == FieldTypes.VOICE_MINUTES_REMAINING }
        val anchor = DashboardValueSnapshot(
            fieldType = reading.fieldType, numericValue = reading.numericValue, textValue = reading.textValue,
            unit = reading.unit, capturedAt = 123L, sourceSignalId = "sim:2:ussd:main-balance",
            sourceKind = SourceKind.USSD_REAL
        )
        repeat(2) {
            val projected = UsageProjection.subtractCalls(anchor, 59)!!
            assertEquals(44.016666666666666, projected.numericValue!!, 0.000001)
            assertEquals("00:44:01", projected.textValue)
            assertEquals(anchor.unit, projected.unit)
            assertEquals(anchor.capturedAt, projected.capturedAt)
            assertEquals(anchor.sourceSignalId, projected.sourceSignalId)
            assertEquals(SourceKind.ESTIMATED, projected.sourceKind)
        }
        assertEquals(anchor.numericValue, UsageProjection.subtractCalls(anchor, 0)!!.numericValue)
        assertNull(UsageProjection.subtractCalls(anchor, -1))
        assertNull(UsageProjection.subtractCalls(anchor.copy(numericValue = null), 1))
    }

    @Test fun dataProjectsFromConfirmedQuotaOnly() {
        val base = DashboardValueSnapshot(fieldType = "quota", numericValue = 10.0,
            capturedAt = 100, sourceSignalId = "sim:1:ussd:test", sourceKind = SourceKind.USSD_REAL)
        val result = UsageProjection.subtractData(base, 1572864)!!
        assertEquals(8.5, result.numericValue!!, 0.00001)
        assertEquals(0.0, UsageProjection.subtractData(base, 999999999)!!.numericValue!!, 0.0)
        assertNull(UsageProjection.subtractData(result, 1))
        assertEquals(10.0, base.numericValue!!, 0.0)
    }

    @Test fun dataRepeatedRefreshProjectsOnceFromParsedUssd() {
        val reply = "Saldo: 227.05 CUP. Datos: 57.50 MB. Voz: 00:45:00. SMS: 57 Linea activa hasta 17-08-27 vence 17-02-28."
        val parsed = MainBalanceParser().parse(reply) as ParseResult.Success
        val reading = parsed.value.single { it.fieldType == FieldTypes.DATA_DATOS_MB }
        val anchor = DashboardValueSnapshot(
            fieldType = reading.fieldType, numericValue = reading.numericValue, textValue = reading.textValue,
            unit = reading.unit, capturedAt = 123L, sourceSignalId = "sim:2:ussd:main-balance",
            sourceKind = SourceKind.USSD_REAL
        )
        repeat(2) {
            val projected = UsageProjection.subtractData(anchor, 524288)!!
            assertEquals(57.0, projected.numericValue!!, 0.000001)
            assertEquals(anchor.unit, projected.unit)
            assertEquals(anchor.capturedAt, projected.capturedAt)
            assertEquals(anchor.sourceSignalId, projected.sourceSignalId)
            assertEquals(SourceKind.ESTIMATED, projected.sourceKind)
        }
        assertEquals(anchor.numericValue, UsageProjection.subtractData(anchor, 0)!!.numericValue)
        assertNull(UsageProjection.subtractData(anchor, -1))
        assertNull(UsageProjection.subtractData(anchor.copy(numericValue = null), 1))
    }
}
