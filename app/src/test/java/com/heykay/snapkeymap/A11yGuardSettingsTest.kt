package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject

class A11yGuardSettingsTest {
    private val macro = "com.arlosoft.macrodroid/com.arlosoft.macrodroid.triggers.services.MacroDroidAccessibilityServiceJellyBean"

    @Test
    fun theDefaultGuardsPayPayAndStopsOnlySnapKeyMap() {
        val config = Config()

        assertEquals(setOf(PAYPAY_PACKAGE), config.a11yGuardApps)
        assertEquals(setOf(OWN_SERVICE), config.a11yGuardServices)
    }

    @Test
    fun theGuardSettingsSurviveABackupRoundTrip() {
        val config = Config(
            a11yGuardApps = setOf(PAYPAY_PACKAGE, "com.example.bank"),
            a11yGuardServices = setOf(OWN_SERVICE, macro),
        )

        val result = parseBackup(backupToJson(config)) as BackupResult.Ok
        val restored = result.backup.applyTo(Config())

        assertEquals(config.a11yGuardApps, restored.a11yGuardApps)
        assertEquals(config.a11yGuardServices, restored.a11yGuardServices)
    }

    @Test
    fun anEmptyGuardListIsKeptAsEmpty() {
        val config = Config(a11yGuardApps = emptySet(), a11yGuardServices = emptySet())

        val restored = (parseBackup(backupToJson(config)) as BackupResult.Ok).backup.applyTo(Config())

        assertTrue(restored.a11yGuardApps.isEmpty())
        assertTrue(restored.a11yGuardServices.isEmpty())
    }

    @Test
    fun anOlderBackupWithoutTheFieldsRestoresTheDefaults() {
        val old = JSONObject(backupToJson(Config())).apply {
            remove("a11yGuardApps")
            remove("a11yGuardServices")
        }.toString()

        val restored = (parseBackup(old) as BackupResult.Ok).backup.applyTo(Config(a11yGuardApps = setOf("x")))

        assertEquals(Config().a11yGuardApps, restored.a11yGuardApps)
        assertEquals(Config().a11yGuardServices, restored.a11yGuardServices)
    }
}
