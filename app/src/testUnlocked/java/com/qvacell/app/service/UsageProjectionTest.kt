package com.qvacell.app.service

import com.qvacell.app.model.DashboardValueSnapshot
import com.qvacell.app.model.SourceKind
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
}
