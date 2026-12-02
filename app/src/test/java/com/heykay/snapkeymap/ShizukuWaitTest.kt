package com.heykay.snapkeymap

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShizukuWaitTest {
    @Test
    fun waitsRightAfterBootWhenShizukuWasChosenButIsNotUsableYet() {
        assertTrue(shouldWaitForShizuku(GrantMethod.SHIZUKU, shizukuUsable = false, sinceBootMs = 20_000L))
    }

    @Test
    fun doesNotWaitOnceShizukuIsUsable() {
        assertFalse(shouldWaitForShizuku(GrantMethod.SHIZUKU, shizukuUsable = true, sinceBootMs = 20_000L))
    }

    @Test
    fun stopsWaitingAfterTheGracePeriod() {
        assertFalse(shouldWaitForShizuku(GrantMethod.SHIZUKU, shizukuUsable = false, sinceBootMs = SHIZUKU_BOOT_GRACE_MS))
        assertFalse(shouldWaitForShizuku(GrantMethod.SHIZUKU, shizukuUsable = false, sinceBootMs = SHIZUKU_BOOT_GRACE_MS + 1))
    }

    @Test
    fun doesNotWaitWhenShizukuWasNotChosen() {
        assertFalse(shouldWaitForShizuku(GrantMethod.ADB, shizukuUsable = false, sinceBootMs = 20_000L))
        assertFalse(shouldWaitForShizuku(null, shizukuUsable = false, sinceBootMs = 20_000L))
    }
}
