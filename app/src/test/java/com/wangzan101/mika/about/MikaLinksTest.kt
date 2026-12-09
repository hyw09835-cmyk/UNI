package com.wangzan101.mika.about

import org.junit.Assert.assertEquals
import org.junit.Test

class MikaLinksTest {
    private val device = MikaLinks.Device("Google", "Pixel 8", "14", 34, "0.1.0", "65fcf92")

    @Test
    fun fieldsPrefillVersionModelAndSystem() {
        val f = MikaLinks.issueFields(device)
        assertEquals("0.1.0 (65fcf92)", f["mika-version"])
        assertEquals("Google Pixel 8", f["model"])
        assertEquals("14 (SDK 34)", f["system"])
    }

    /** 型号里已经带厂商名时不重复写。 */
    @Test
    fun modelNotDoubled() {
        val f = MikaLinks.issueFields(device.copy(manufacturer = "samsung", model = "SAMSUNG SM-S9180"))
        assertEquals("SAMSUNG SM-S9180", f["model"])
    }

    @Test
    fun issueUrlDisabledWhenPersonalFeedbackClosed() {
        assertEquals("", MikaLinks.issueUrl(device))
        assertEquals("", MikaLinks.NEW_ISSUE)
        assertEquals("", MikaLinks.X)
        assertEquals("", MikaLinks.REPO_LABEL)
    }
}
