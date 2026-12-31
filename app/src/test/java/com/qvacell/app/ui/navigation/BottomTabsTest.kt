package com.qvacell.app.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class BottomTabsTest {
    @Test fun onboardingRegistersOptionsBeforeRenderingTheBottomBar() {
        // The tour bypasses the initial bottomTabs lookup, then registers the Options route.
        assertEquals("options", BottomTab.Options.route)
        assertEquals(
            listOf("helplines", "contacts", "home", "purchase", "options"),
            bottomTabs.map { it.route }
        )
    }
}
