package com.qvacell.app.ui.screens

import com.qvacell.app.data.FieldTypes
import com.qvacell.app.model.DashboardValueSnapshot
import com.qvacell.app.model.SourceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class DashboardPackageExpiryTest {
    private val zone = ZoneOffset.ofHours(-5)
    private val capturedAt = Instant.parse("2026-11-28T02:00:00Z")
    private val amount = DashboardValueSnapshot(
        fieldType = FieldTypes.VOICE_MINUTES_REMAINING,
        numericValue = 45.0,
        capturedAt = capturedAt.toEpochMilli(),
        sourceSignalId = "sim:41:ussd:voice-balance",
        sourceKind = SourceKind.USSD_REAL
    )
    private val validity = amount.copy(fieldType = FieldTypes.VOICE_DAYS_REMAINING, numericValue = 2.0)
    private val expiryDate = LocalDate.of(2026, 11, 29)

    @Test
    fun `saved validity expires on the recorded local date without another reading`() {
        val expiry = amount.expiryFrom(validity, zone)

        assertEquals(expiryDate, expiry)
        assertEquals(1L, expiry.daysLeft(expiryDate.minusDays(1)))
        assertFalse(expiry.hasExpiredBy(expiryDate.minusDays(1)))
        assertTrue(expiry.hasExpiredBy(expiryDate))
        assertNull(expiry.daysLeft(expiryDate))
        assertTrue(expiry.hasExpiredBy(expiryDate.plusDays(1)))
    }

    @Test
    fun `a reading without validity cannot be marked expired from its age`() {
        val expiry = amount.expiryFrom(null, zone)

        assertNull(expiry)
        assertFalse(expiry.hasExpiredBy(expiryDate.plusMonths(1)))
    }

    @Test
    fun `a newer allowance does not inherit the expired validity of the old allowance`() {
        val renewedAmount = amount.copy(
            capturedAt = expiryDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        )

        assertNull(renewedAmount.expiryFrom(validity, zone))
    }

    @Test
    fun `daily packages expire at exactly 24 hours even across midnight`() {
        val daily = amount.copy(fieldType = FieldTypes.DATA_DIARIA_MB)
        val expiry = daily.dailyExpiry()
        val expected = Instant.parse("2026-11-29T02:00:00Z")

        assertEquals(expected, expiry)
        assertFalse(expiry.hasExpiredBy(expected.minusMillis(1)))
        assertTrue(expiry.hasExpiredBy(expected))
    }

    @Test
    fun `a saved bonus date expires that day without shifting to the previous date`() {
        val bonus = amount.copy(
            fieldType = FieldTypes.BONUS_DATOS_CU_EXPIRY,
            dateValue = expiryDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        val expiry = bonus.recordedBonusExpiry()

        assertEquals(expiryDate, expiry)
        assertFalse(expiry.hasExpiredBy(expiryDate.minusDays(1)))
        assertTrue(expiry.hasExpiredBy(expiryDate))
    }
}
