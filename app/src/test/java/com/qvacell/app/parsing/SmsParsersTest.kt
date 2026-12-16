package com.qvacell.app.parsing

import com.qvacell.app.data.FieldTypes
import org.junit.Assert.*
import org.junit.Test

class SmsParsersTest {
    @Test fun purchasesOnlyConfirmBalance() {
        val body = "Ha comprado un plan de 2GB +15MIN +20SMS valido por 35 dias. Saldo actual  490.00"
        assertEquals(490.0, SmsParsers.parse("CUBACEL", body).single().numericValue)
        assertTrue(SmsParsers.parse("12345", body).isEmpty())
        assertTrue(SmsParsers.parse("ETECSA", "El codigo para cambiar su contraseña es 123").isEmpty())
        assertTrue(SmsParsers.parse("Cubacel", "Promoción de 2GB en su saldo principal.").isEmpty())
    }

    @Test fun expiryAndInsufficientFunds() {
        val notice = "ALERTA. Su paquete de Datos vence el 15-10-26. Para una nueva compra marque *133#"
        assertEquals(FieldTypes.DATA_EXPIRY_SMS, SmsParsers.parse("Cubacel", notice).single().fieldType)
        val failure = "Transferencia de saldo fallida. Ud tiene solo 110.0 CUP."
        assertEquals(110.0, SmsParsers.parse("ETECSA", failure).single().numericValue)
    }

    @Test fun transferDatesAndLimit() {
        val transfer = SmsParsers.parse("ETECSA", "Transferencia.Saldo principal 9.05 CUP, linea activa hasta 2026-11-25, vence 2027-05-24")
        assertEquals(3, transfer.size)
        assertEquals(9.05, transfer.first().numericValue)
        val limit = SmsParsers.parse("Cubacel", "Usted alcanzó el monto de recarga permitido en 30 días (360 CUP), puede recargar posterior al día  29-01-26")
        assertEquals(FieldTypes.NATIONAL_RECHARGE_LIMIT_AVAILABLE_FROM, limit.last().fieldType)
        assertEquals(360.0, limit.first().numericValue)
    }
}
