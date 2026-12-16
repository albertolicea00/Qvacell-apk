package com.qvacell.app.parsing

import com.qvacell.app.data.FieldTypes
import java.time.LocalDate
import java.time.ZoneId

object SmsParsers {
    private val balance = Regex("""\bsaldo (?:actual|principal)\s*:?\s*(\d{1,9}(?:[.,]\d{1,2})?)(?:\s*cup)?(?=[,;]\s|\.?$| linea)""")
    private val activation = Regex("""ud\.? tiene (\d{1,9}(?:[.,]\d{1,2})?) de saldo por activar el servicio""")
    private val insufficient = Regex("""transferencia de saldo fallida\. ud\.? tiene solo (\d{1,9}(?:[.,]\d{1,2})?) cup\.?""")
    private val expiry = Regex("""alerta\. su (?:plan|paquete) de datos vence el (\d\d-\d\d-\d{2,4})\..*""")
    private val dates = Regex("""linea activa hasta (\d{4}-\d\d-\d\d),? vence (\d{4}-\d\d-\d\d)""")
    private val limit = Regex("""usted alcanzo el monto de recarga permitido en \d+ dias \((\d{1,6}) cup\), puede recargar posterior al dia (\d\d-\d\d-\d{2,4})\.?""")

    fun parse(sender: String, body: String): List<ParsedDashboardValue> {
        if (sender.trim().lowercase() !in setOf("etecsa", "cubacel")) return emptyList()
        val text = UssdTextNormalizer.normalize(body).lowercase().trim().replace(Regex("""\s+"""), " ")
        expiry.matchEntire(text)?.let {
            val date = NationalRechargeLimitParser.parseDateDmy(it.groupValues[1]) ?: return emptyList()
            return listOf(ParsedDashboardValue(FieldTypes.DATA_EXPIRY_SMS, dateValue = date))
        }
        limit.matchEntire(text)?.let {
            val utc = NationalRechargeLimitParser.parseDateDmy(it.groupValues[2]) ?: return emptyList()
            val date = java.time.Instant.ofEpochMilli(utc).atZone(java.time.ZoneOffset.UTC)
                .withZoneSameLocal(ZoneId.systemDefault()).toInstant().toEpochMilli()
            return listOf(
                ParsedDashboardValue(FieldTypes.NATIONAL_RECHARGE_LIMIT_AMOUNT, numericValue = it.groupValues[1].toDouble(), unit = "CUP"),
                ParsedDashboardValue(FieldTypes.NATIONAL_RECHARGE_LIMIT_REACHED, numericValue = 1.0),
                ParsedDashboardValue(FieldTypes.NATIONAL_RECHARGE_LIMIT_AVAILABLE_FROM, dateValue = date)
            )
        }
        // Bundles activated on first use are not a reading of remaining quota.
        val amount = (balance.find(text) ?: activation.find(text) ?: insufficient.matchEntire(text))
            ?.groupValues?.get(1) ?: return emptyList()
        return buildList {
            add(ParsedDashboardValue(FieldTypes.MAIN_BALANCE, numericValue = NationalRechargeLimitParser.parseAmount(amount), unit = "CUP"))
            dates.find(text)?.destructured?.let { (active, due) ->
                addDate(FieldTypes.LINE_ACTIVE_UNTIL, active)
                addDate(FieldTypes.ACCOUNT_DUE_DATE, due)
            }
        }
    }

    private fun MutableList<ParsedDashboardValue>.addDate(field: String, iso: String) {
        val date = runCatching { LocalDate.parse(iso) }.getOrNull() ?: return
        add(ParsedDashboardValue(field, dateValue = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()))
    }
}
