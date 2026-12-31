package com.qvacell.app.service

import com.qvacell.app.model.CubanPhoneNumber

internal fun simNumberLabel(number: String, cuban: Boolean): String {
    val local = if (cuban) CubanPhoneNumber.normalize(number) else null
    return if (local != null) "+53 $local" else number
}
