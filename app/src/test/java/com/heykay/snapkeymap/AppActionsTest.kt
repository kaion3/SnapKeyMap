package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppActionsTest {
    private val camera = "com.example.camera"
    private val shutter = SnapAction.Device(DeviceAction.FLASHLIGHT)
    private val base = Config(
        actions = mapOf(Gesture.SINGLE to SnapAction.Device(DeviceAction.DO_NOT_DISTURB)),
    )

    @Test
    fun usesTheDefaultWhenTheAppHasNoOverride() {
        assertEquals(base.action(Gesture.SINGLE), base.actionFor(Gesture.SINGLE, camera))
    }

    @Test
    fun usesTheOverrideWhenTheAppHasOne() {
        val config = base.withAppAction(camera, Gesture.SINGLE, shutter)

        assertEquals(shutter, config.actionFor(Gesture.SINGLE, camera))
        assertEquals(base.action(Gesture.SINGLE), config.actionFor(Gesture.SINGLE, "com.example.other"))
    }

    @Test
    fun anOverrideOfNoActionDoesNotFallBackToTheDefault() {
        val config = base.withAppAction(camera, Gesture.SINGLE, SnapAction.NoAction)

        assertEquals(SnapAction.NoAction, config.actionFor(Gesture.SINGLE, camera))
    }

    @Test
    fun withoutAForegroundAppTheDefaultApplies() {
        val config = base.withAppAction(camera, Gesture.SINGLE, shutter)

        assertEquals(base.action(Gesture.SINGLE), config.actionFor(Gesture.SINGLE, null))
    }

    @Test
    fun anAppOnlyGestureCountsAsWantedEvenWhenTheDefaultIsNoAction() {
        assertFalse(base.wantsGesture(Gesture.DOUBLE))

        val config = base.withAppAction(camera, Gesture.DOUBLE, shutter)

        assertTrue(config.wantsGesture(Gesture.DOUBLE))
    }

    @Test
    fun anAppOverrideOfNoActionAloneDoesNotMakeAGestureWanted() {
        val config = base.withAppAction(camera, Gesture.DOUBLE, SnapAction.NoAction)

        assertFalse(config.wantsGesture(Gesture.DOUBLE))
    }

    @Test
    fun removingTheLastOverrideDropsTheAppEntry() {
        val config = base.withAppAction(camera, Gesture.SINGLE, shutter)
            .withAppAction(camera, Gesture.SINGLE, null)

        assertTrue(config.appActions.isEmpty())
    }

    @Test
    fun removingOneOverrideKeepsTheOthers() {
        val config = base.withAppAction(camera, Gesture.SINGLE, shutter)
            .withAppAction(camera, Gesture.LONG, SnapAction.Device(DeviceAction.HOME))
            .withAppAction(camera, Gesture.SINGLE, null)

        assertEquals(mapOf(Gesture.LONG to SnapAction.Device(DeviceAction.HOME)), config.appActions[camera])
    }

    @Test
    fun resolveActionIsNullForAPausedAppEvenWithAnOverride() {
        val config = base.copy(pausedApps = setOf(camera)).withAppAction(camera, Gesture.SINGLE, shutter)

        assertNull(config.resolveAction(Gesture.SINGLE, camera))
    }

    @Test
    fun resolveActionUsesTheOverrideThenTheDefault() {
        val config = base.withAppAction(camera, Gesture.SINGLE, shutter)

        assertEquals(shutter, config.resolveAction(Gesture.SINGLE, camera))
        assertEquals(base.action(Gesture.SINGLE), config.resolveAction(Gesture.SINGLE, "com.example.other"))
        assertEquals(base.action(Gesture.SINGLE), config.resolveAction(Gesture.SINGLE, null))
    }

    @Test
    fun offersToUnpauseOnlyWhenTheAppIsPaused() {
        val config = base.copy(pausedApps = setOf(camera))

        assertTrue(config.shouldOfferUnpause(camera))
        assertFalse(config.shouldOfferUnpause("com.example.other"))
        assertFalse(config.shouldOfferUnpause(null))
    }

    @Test
    fun unpausingRemovesOnlyThatApp() {
        val config = base.copy(pausedApps = setOf(camera, "com.example.other")).withoutPausedApp(camera)

        assertEquals(setOf("com.example.other"), config.pausedApps)
    }
}
