package com.out.androidtvremote.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun higherVersionIsNewer() {
        assertTrue(AppUpdater.isNewer("1.0.5", "1.0.4"))
        assertTrue(AppUpdater.isNewer("1.1.0", "1.0.9"))
        assertTrue(AppUpdater.isNewer("2.0", "1.9.9"))
    }

    @Test
    fun partsAreComparedAsNumbers() {
        assertTrue(AppUpdater.isNewer("1.0.10", "1.0.9"))
        assertFalse(AppUpdater.isNewer("1.0.9", "1.0.10"))
    }

    @Test
    fun sameOrLowerVersionIsNotNewer() {
        assertFalse(AppUpdater.isNewer("1.0.4", "1.0.4"))
        assertFalse(AppUpdater.isNewer("1.0", "1.0.0"))
        assertFalse(AppUpdater.isNewer("1.0.3", "1.0.4"))
    }

    @Test
    fun tagPrefixAndSuffixAreIgnored() {
        assertTrue(AppUpdater.isNewer("v1.0.5", "1.0.4"))
        assertFalse(AppUpdater.isNewer("v1.0.4", "1.0.4"))
        assertTrue(AppUpdater.isNewer("1.0.5-beta", "1.0.4"))
    }
}
