package com.qvacell.app.service

import android.telephony.TelephonyManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SimNetworkTest {
    @Test fun reportsCellularGenerationOnly() {
        assertEquals("5G", networkGeneration(TelephonyManager.NETWORK_TYPE_NR))
        assertEquals("4G", networkGeneration(TelephonyManager.NETWORK_TYPE_LTE))
        assertEquals("3G", networkGeneration(TelephonyManager.NETWORK_TYPE_HSPAP))
        assertEquals("2G", networkGeneration(TelephonyManager.NETWORK_TYPE_EDGE))
        assertNull(networkGeneration(TelephonyManager.NETWORK_TYPE_UNKNOWN))
        assertNull(networkGeneration(TelephonyManager.NETWORK_TYPE_IWLAN))
    }
}
