package com.qvacell.app.ui.screens

import com.qvacell.app.model.DashboardValueSnapshot
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

internal fun DashboardValueSnapshot?.expiryFrom(
    validity: DashboardValueSnapshot?,
    zone: ZoneId
): LocalDate? {
    val amount = this ?: return null
    val days = validity?.numericValue?.toLong() ?: return null
    val expiry = Instant.ofEpochMilli(validity.capturedAt).atZone(zone).toLocalDate().plusDays(days)
    val amountDate = Instant.ofEpochMilli(amount.capturedAt).atZone(zone).toLocalDate()
    return expiry.takeIf { days >= 0 && it >= amountDate }
}

internal fun LocalDate?.daysLeft(today: LocalDate): Long? =
    this?.let { ChronoUnit.DAYS.between(today, it) }?.takeIf { it > 0 }

internal fun LocalDate?.hasExpiredBy(today: LocalDate): Boolean = this != null && this <= today

internal fun DashboardValueSnapshot?.recordedBonusExpiry(): LocalDate? =
    this?.dateValue?.let { Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC).toLocalDate() }

internal fun DashboardValueSnapshot?.dailyExpiry(): Instant? =
    this?.let { Instant.ofEpochMilli(it.capturedAt).plus(1, ChronoUnit.DAYS) }

internal fun Instant?.hasExpiredBy(now: Instant): Boolean = this != null && this <= now
