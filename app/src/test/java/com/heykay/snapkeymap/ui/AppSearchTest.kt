package com.heykay.snapkeymap.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSearchTest {
    @Test
    fun blankQueryMatchesEveryApp() {
        assertTrue(matchesAppQuery("カメラ", "com.oplus.camera", ""))
        assertTrue(matchesAppQuery("カメラ", "com.oplus.camera", "   "))
    }

    @Test
    fun matchesTheLabelIgnoringCase() {
        assertTrue(matchesAppQuery("Google Chrome", "com.android.chrome", "chrome"))
        assertTrue(matchesAppQuery("カメラ", "com.oplus.camera", "カメ"))
    }

    @Test
    fun matchesThePackageName() {
        assertTrue(matchesAppQuery("カメラ", "com.oplus.camera", "oplus"))
    }

    @Test
    fun ignoresSurroundingSpacesInTheQuery() {
        assertTrue(matchesAppQuery("カメラ", "com.oplus.camera", " カメラ "))
    }

    @Test
    fun doesNotMatchAnUnrelatedApp() {
        assertFalse(matchesAppQuery("カメラ", "com.oplus.camera", "chrome"))
    }
}
