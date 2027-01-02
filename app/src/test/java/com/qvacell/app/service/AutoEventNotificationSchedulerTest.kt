package com.qvacell.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class AutoEventNotificationSchedulerTest {

    private val zone = ZoneOffset.UTC

    private fun millis(dateTime: LocalDateTime) = dateTime.atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `returns primary days-before time when in future`() {
        val eventDate = LocalDate.of(2027, 1, 10)
        val now = millis(LocalDateTime.of(2027, 1, 5, 12, 0))
        val trigger = AutoEventNotificationScheduler.computeTriggerMillis(eventDate, 2, 9, 30, now, zone)
        assertEquals(millis(LocalDateTime.of(2027, 1, 8, 9, 30)), trigger)
    }

    @Test
    fun `falls back to same day when days-before already passed`() {
        val eventDate = LocalDate.of(2027, 1, 10)
        val now = millis(LocalDateTime.of(2027, 1, 9, 12, 0))
        val trigger = AutoEventNotificationScheduler.computeTriggerMillis(eventDate, 3, 9, 0, now, zone)
        assertEquals(millis(LocalDateTime.of(2027, 1, 10, 9, 0)), trigger)
    }

    @Test
    fun `returns null when event time has already passed`() {
        val eventDate = LocalDate.of(2027, 1, 10)
        val now = millis(LocalDateTime.of(2027, 1, 10, 10, 0))
        val trigger = AutoEventNotificationScheduler.computeTriggerMillis(eventDate, 1, 9, 0, now, zone)
        assertNull(trigger)
    }
}
