package com.qvacell.app.data

/**
 * String keys for [com.qvacell.app.model.DashboardValueSnapshot.fieldType] — plain strings, not
 * an enum, so a new metric discovered from real USSD/SMS text later is a one-line addition here,
 * with zero Room schema migration.
 */
object FieldTypes {
    const val DATA_EXPIRY_SMS = "data_expiry_sms"
    const val MAIN_BALANCE = "main_balance"
    const val LINE_ACTIVE_UNTIL = "line_active_until"
    const val ACCOUNT_DUE_DATE = "account_due_date"
    const val BONUS_USD_AMOUNT = "bonus_usd_amount"
    const val BONUS_ACTIVE = "bonus_active"
    const val BONUS_DATOS_CU_MB = "bonus_datos_cu_mb"
    const val BONUS_DATOS_CU_EXPIRY = "bonus_datos_cu_expiry"
    const val BONUS_DATOS_NOCTURNO_EXPIRY = "bonus_datos_nocturno_expiry"
    const val DATA_PLAN_GB = "data_plan_gb"
    const val DATA_DAYS_REMAINING = "data_days_remaining"
    const val DATA_TARIFF_ACTIVE = "data_tariff_active"
    const val DATA_PLAN_ACTIVE = "data_plan_active"
    const val DATA_DATOS_MB = "data_datos_mb"
    const val DATA_DATOS_DAYS = "data_datos_days"
    const val DATA_DATOS_ACTIVE = "data_datos_active"
    const val DATA_DIARIA_MB = "data_diaria_mb"
    const val DATA_DIARIA_ACTIVE = "data_diaria_active"
    const val DATA_TODUS_MB = "data_todus_mb"
    const val DATA_TODUS_DAYS = "data_todus_days"
    const val VOICE_PLAN_ACTIVE = "voice_plan_active"
    const val VOICE_MINUTES_REMAINING = "voice_minutes_remaining"
    const val CORPORATE_VOICE_CONSUMED_CUP = "corporate_voice_consumed_cup"
    const val VOICE_DAYS_REMAINING = "voice_days_remaining"
    const val SMS_PLAN_ACTIVE = "sms_plan_active"
    const val SMS_COUNT_REMAINING = "sms_count_remaining"
    const val CORPORATE_SMS_CONSUMED_CUP = "corporate_sms_consumed_cup"
    const val CORPORATE_ROAMING = "corporate_roaming"
    const val SMS_DAYS_REMAINING = "sms_days_remaining"
    const val NATIONAL_RECHARGE_LIMIT_AMOUNT = "national_recharge_limit_amount"
    const val NATIONAL_RECHARGE_LIMIT_REMAINING = "national_recharge_limit_remaining"
    const val NATIONAL_RECHARGE_LIMIT_REACHED = "national_recharge_limit_reached"
    const val NATIONAL_RECHARGE_LIMIT_AVAILABLE_FROM = "national_recharge_limit_available_from"
    const val NATIONAL_RECHARGE_LIMIT_PERIOD_DAYS = "national_recharge_limit_period_days"

    // Estimation-engine-only fields — Cuban-numbers-only usage since the last confirmed anchor.
    const val CALLS_MADE_ESTIMATE = "calls_made_estimate"
    const val VOICE_MINUTES_ESTIMATE = "voice_minutes_estimate"
    const val SMS_SENT_ESTIMATE = "sms_sent_estimate"
}
