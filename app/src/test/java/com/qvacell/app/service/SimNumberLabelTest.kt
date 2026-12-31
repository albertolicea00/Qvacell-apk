package com.qvacell.app.service

import org.junit.Assert.assertEquals
import org.junit.Test

class SimNumberLabelTest {
    @Test fun formatsCubanNumbersWithoutDuplicatingThePrefix() {
        for (number in listOf("51234567", "5351234567", "+53 5123 4567")) {
            assertEquals("+53 51234567", simNumberLabel(number, true))
        }
        assertEquals("+53 61234567", simNumberLabel("61234567", true))
        assertEquals("51234567", simNumberLabel("51234567", false))
    }
}
