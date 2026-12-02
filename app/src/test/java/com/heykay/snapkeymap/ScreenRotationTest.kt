package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenRotationTest {
    @Test
    fun portraitGoesToLandscapeAndBack() {
        assertEquals(1, rotationAfterToggle(displayRotation = 0))
        assertEquals(1, rotationAfterToggle(displayRotation = 2))
        assertEquals(0, rotationAfterToggle(displayRotation = 1))
        assertEquals(0, rotationAfterToggle(displayRotation = 3))
    }

    @Test
    fun restoresAutoRotateWhenItWasOn() {
        assertEquals(ROTATION_FREE, rotationToRestore(RotationState(autoRotate = true, userRotation = 0)))
    }

    @Test
    fun restoresTheFixedRotationWhenAutoRotateWasOff() {
        assertEquals(0, rotationToRestore(RotationState(autoRotate = false, userRotation = 0)))
        assertEquals(3, rotationToRestore(RotationState(autoRotate = false, userRotation = 3)))
    }

    @Test
    fun restoresWhenLeavingTheLockedApp() {
        assertTrue(shouldRestoreRotation("com.google.android.youtube", "com.android.launcher", setOf("com.android.systemui")))
    }

    @Test
    fun keepsTheLockWhileInTheLockedAppOrATemporaryWindow() {
        val ignored = setOf("com.android.systemui", "com.example.keyboard")
        assertFalse(shouldRestoreRotation("com.google.android.youtube", "com.google.android.youtube", ignored))
        assertFalse(shouldRestoreRotation("com.google.android.youtube", "com.android.systemui", ignored))
        assertFalse(shouldRestoreRotation("com.google.android.youtube", "com.example.keyboard", ignored))
    }

    @Test
    fun nothingToRestoreWhenNothingIsLocked() {
        assertFalse(shouldRestoreRotation(null, "com.android.launcher", emptySet()))
    }

    @Test
    fun onlyKnownRotationValuesMayBeSent() {
        assertTrue(isAllowedRotation(ROTATION_FREE))
        assertTrue((0..3).all(::isAllowedRotation))
        assertFalse(isAllowedRotation(4))
        assertFalse(isAllowedRotation(-2))
    }
}
