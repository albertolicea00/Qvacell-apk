package com.qvacell.app.service

import com.qvacell.app.model.UssdCode
import com.qvacell.app.parsing.UssdTextNormalizer

data class LineTypeSuggestion(
    val subscriptionId: Int,
    val isCorporate: Boolean,
    val failedCode: String
) {
    companion object {
        private val spanishLineType = Regex(
            """(?:esta |su |tipo de )?linea\s*(?::| es )\s*(corporativa|personal)[.!]?""",
            RegexOption.IGNORE_CASE
        )
        private val englishLineType = Regex(
            """(?:this |your )?line(?: type)?\s*(?::| is )\s*(corporate|personal)[.!]?""",
            RegexOption.IGNORE_CASE
        )

        internal fun fromBalanceResponse(
            line: SimUtils.DashboardLine,
            code: UssdCode,
            response: String
        ): LineTypeSuggestion? {
            val subscriptionId = line.subscriptionId ?: return null
            if (code.id != line.balanceCodeId) return null

            val text = UssdTextNormalizer.normalize(response).trim()
            val match = spanishLineType.matchEntire(text) ?: englishLineType.matchEntire(text) ?: return null
            val isCorporate = !match.groupValues[1].equals("personal", ignoreCase = true)
            if (isCorporate == line.isCorporate) return null

            return LineTypeSuggestion(subscriptionId, isCorporate, code.resolvedCode())
        }
    }
}
