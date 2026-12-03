package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class A11yGuardTest {
    private val own = "com.heykay.snapkeymap/com.heykay.snapkeymap.SnapAccessibilityService"
    private val macro = "com.arlosoft.macrodroid/com.arlosoft.macrodroid.triggers.services.MacroDroidAccessibilityServiceJellyBean"
    private val paypay = "jp.ne.paypay.android.app"

    @Test
    fun parsesThePackageOfAResumedActivity() {
        val line = "I/wm_set_resumed_activity( 3009): [0,jp.ne.paypay.android.app/.MainActivity,resumeTopActivity - onActivityStateChanged]"

        assertEquals(paypay, parseResumedPackage(line))
    }

    @Test
    fun parsesAFullyQualifiedActivityName() {
        val line = "I/wm_set_resumed_activity( 3009): [0,com.google.android.deskclock/android.service.dreams.DreamActivity,realStartActivityLocked]"

        assertEquals("com.google.android.deskclock", parseResumedPackage(line))
    }

    @Test
    fun ignoresOtherLines() {
        assertNull(parseResumedPackage("I/wm_resume_activity( 3009): [0,232435421,2,com.android.launcher/.Launcher]"))
        assertNull(parseResumedPackage("--------- beginning of events"))
        assertNull(parseResumedPackage(""))
    }

    @Test
    fun suspendsWhenAGuardedAppComesToTheFront() {
        assertEquals(GuardStep.SUSPEND, guardStep(paypay, setOf(paypay), suspended = false, ignored = emptySet()))
    }

    @Test
    fun doesNothingForAnUnguardedAppWhileNotSuspended() {
        assertEquals(GuardStep.NONE, guardStep("com.example.other", setOf(paypay), suspended = false, ignored = emptySet()))
    }

    @Test
    fun staysSuspendedWhileTheGuardedAppIsInFront() {
        assertEquals(GuardStep.NONE, guardStep(paypay, setOf(paypay), suspended = true, ignored = emptySet()))
    }

    @Test
    fun restoresWhenAnotherAppComesToTheFront() {
        assertEquals(GuardStep.RESTORE, guardStep("com.android.launcher", setOf(paypay), suspended = true, ignored = emptySet()))
    }

    @Test
    fun doesNotRestoreForTemporarySurfaces() {
        assertEquals(
            GuardStep.NONE,
            guardStep("com.android.systemui", setOf(paypay), suspended = true, ignored = setOf("com.android.systemui")),
        )
    }

    @Test
    fun suspendRemovesOnlyTheChosenServices() {
        val result = servicesAfterSuspend("$macro:$own", setOf(own))

        assertEquals(macro, result.newValue)
        assertEquals(setOf(own), result.removed)
    }

    @Test
    fun suspendMatchesTheShortFormOfAComponentName() {
        val result = servicesAfterSuspend("com.heykay.snapkeymap/.SnapAccessibilityService:$macro", setOf(own))

        assertEquals(macro, result.newValue)
        assertEquals(setOf(own), result.removed)
    }

    @Test
    fun suspendRemovesNothingWhenTheServiceIsNotEnabled() {
        val result = servicesAfterSuspend(macro, setOf(own))

        assertEquals(macro, result.newValue)
        assertTrue(result.removed.isEmpty())
    }

    @Test
    fun suspendOfTheOnlyServiceLeavesAnEmptyValue() {
        val result = servicesAfterSuspend(own, setOf(own))

        assertEquals("", result.newValue)
        assertEquals(setOf(own), result.removed)
    }

    @Test
    fun suspendHandlesAMissingOrNullValue() {
        assertTrue(servicesAfterSuspend(null, setOf(own)).removed.isEmpty())
        assertTrue(servicesAfterSuspend("null", setOf(own)).removed.isEmpty())
    }

    @Test
    fun restoreAddsBackWhatWasRemovedAndKeepsWhatChangedMeanwhile() {
        assertEquals("$macro:$own", servicesAfterRestore(macro, setOf(own)))
        assertEquals(own, servicesAfterRestore(null, setOf(own)))
        assertEquals(own, servicesAfterRestore("", setOf(own)))
    }

    @Test
    fun restoreDoesNotDuplicateAServiceThatIsAlreadyOn() {
        assertEquals("$macro:$own", servicesAfterRestore("$macro:$own", setOf(own)))
        assertEquals("com.heykay.snapkeymap/.SnapAccessibilityService", servicesAfterRestore("com.heykay.snapkeymap/.SnapAccessibilityService", setOf(own)))
    }

    @Test
    fun onlyPlainComponentListsAreAllowedAsAValue() {
        assertTrue(isAllowedServicesValue(""))
        assertTrue(isAllowedServicesValue("$macro:$own"))
        assertFalse(isAllowedServicesValue("a; reboot"))
        assertFalse(isAllowedServicesValue("a b"))
        assertFalse(isAllowedServicesValue("a".repeat(5000)))
    }
}
