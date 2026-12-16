package com.qvacell.app.service

import com.qvacell.app.model.LocalizedString
import com.qvacell.app.model.UssdActionType
import com.qvacell.app.model.UssdCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LineTypeSuggestionTest {
    private val personalLine = SimUtils.DashboardLine(subscriptionId = 41, isCorporate = false)
    private val balance = UssdCode(
        id = "main-balance",
        code = "*222#",
        title = LocalizedString("Saldo", "Balance"),
        details = LocalizedString("", ""),
        type = UssdActionType.USSD,
        requiresInput = false
    )

    @Test
    fun `generic failures and ambiguous replies do not suggest a corporate line`() {
        listOf(
            "Problema de conexión o código incorrecto de MMI.",
            "Connection problem or invalid MMI code.",
            "Solicitud fallida. Inténtelo más tarde.",
            "Esta línea no es corporativa.",
            "Servicio disponible para líneas corporativas.",
            "Saldo: 23.50 CUP."
        ).forEach { response ->
            assertNull(response, LineTypeSuggestion.fromBalanceResponse(personalLine, balance, response))
        }
    }

    @Test
    fun `an explicit different type suggests a change on the queried SIM`() {
        assertEquals(
            LineTypeSuggestion(41, isCorporate = true, failedCode = "*222#"),
            LineTypeSuggestion.fromBalanceResponse(personalLine, balance, "Tipo de línea: Corporativa.")
        )
        val corporateLine = personalLine.copy(isCorporate = true)
        val corporateBalance = balance.copy(id = "corp-balance", code = "*111#")
        assertEquals(
            LineTypeSuggestion(41, isCorporate = false, failedCode = "*111#"),
            LineTypeSuggestion.fromBalanceResponse(corporateLine, corporateBalance, "Your line is personal.")
        )
    }

    @Test
    fun `other queries and replies matching the current type do not suggest a change`() {
        assertNull(LineTypeSuggestion.fromBalanceResponse(personalLine, balance, "Línea: Personal"))
        assertNull(
            LineTypeSuggestion.fromBalanceResponse(personalLine, balance.copy(id = "data-plan"), "Línea: Corporativa")
        )
    }
}
