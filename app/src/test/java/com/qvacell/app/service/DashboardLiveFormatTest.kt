package com.qvacell.app.service

import com.qvacell.app.data.FieldTypes
import com.qvacell.app.model.DashboardValueSnapshot
import com.qvacell.app.model.SourceKind
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardLiveFormatTest {

    private fun snap(field: String, num: Double) = DashboardValueSnapshot(
        id = 1L,
        fieldType = field,
        numericValue = num,
        textValue = null,
        dateValue = null,
        unit = null,
        capturedAt = 1000L,
        sourceSignalId = "sim:1:ussd:test",
        sourceKind = SourceKind.USSD_REAL
    )

    private val labels = LiveMetricLabels(
        balance = "Saldo",
        data = "Datos",
        voice = "Voz",
        sms = "SMS",
        bonus = "Bono",
        rechargeLimit = "Cupo"
    )

    @Test
    fun `formatSpeed handles bytes kilobytes and megabytes`() {
        assertEquals("0 B/s", formatSpeed(-5L))
        assertEquals("512 B/s", formatSpeed(512L))
        assertEquals("10 KB/s", formatSpeed(10_240L))
        assertEquals("1.5 MB/s", formatSpeed(1_572_864L))
    }

    @Test
    fun `formatLiveMetrics outputs only selected present metrics`() {
        val values = mapOf(
            FieldTypes.MAIN_BALANCE to snap(FieldTypes.MAIN_BALANCE, 125.5),
            FieldTypes.DATA_DATOS_MB to snap(FieldTypes.DATA_DATOS_MB, 2048.0),
            FieldTypes.VOICE_MINUTES_REMAINING to snap(FieldTypes.VOICE_MINUTES_REMAINING, 45.0)
        )
        val lines = formatLiveMetrics(
            selectedKeys = setOf("balance", "data", "network_speed"),
            values = values,
            networkType = "LTE",
            downBytesPerSec = 20_480L,
            upBytesPerSec = 2048L,
            labels = labels
        )
        assertEquals(
            listOf("Saldo: 125.50 CUP", "Datos: 2.00 GB", "LTE · ↓20 KB/s ↑2 KB/s"),
            lines
        )
    }
}
