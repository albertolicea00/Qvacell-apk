package com.qvacell.app.service

import org.junit.Assert.*
import org.junit.Test

class InquiryWindowTest {
    private val window = InquiryWindow()
    private val reply = "Saldo: 227.05 CUP."
    private fun receive(text: String = reply) = window.receive("com.android.phone", 101, 102) { text }

    @Test fun acceptsOnlyOneMatchingReply() {
        window.begin("main-balance", 7, 100)
        assertNull(receive("Código MMI en curso"))
        assertNull(receive("Problema de conexión o código MMI incorrecto"))
        assertEquals(InquiryWindow.Request("main-balance", 7, 100) to reply, receive())
        assertNull(receive())
    }

    @Test fun neverReadsUnrelatedStaleOrExpiredEvents() {
        fun check(pkg: String, time: Long, now: Long) {
            assertNull(window.receive(pkg, time, now) { error("unexpected text access") })
        }
        check("com.android.phone", 100, 100)
        window.begin("main-balance", 7, 100)
        check("other", 101, 102)
        check("com.android.phone", 99, 102)
        check("com.android.phone", 20101, 20101)
    }

    @Test fun skipsUnknownSimUnsupportedCodesAndInterveningCalls() {
        window.begin("main-balance", null, 100)
        assertNull(receive())
        window.begin("tfa", 7, 100)
        assertNull(receive())
        window.begin("main-balance", 7, 100)
        window.begin(null, null, 101)
        assertNull(receive())
    }
}
