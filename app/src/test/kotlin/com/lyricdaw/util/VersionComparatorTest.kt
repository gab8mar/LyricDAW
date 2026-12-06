package com.lyricdaw.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {

    @Test
    fun `compares semantic versions accurately`() {
        assertTrue(AppUpdater.compareVersions("0.6.0", "0.5.0") > 0)
        assertTrue(AppUpdater.compareVersions("v0.10.0", "0.6.0") > 0)
        assertTrue(AppUpdater.compareVersions("0.5.0", "0.6.0") < 0)
        assertEquals(0, AppUpdater.compareVersions("v0.6.0", "0.6.0"))
        assertEquals(0, AppUpdater.compareVersions("1.0", "1.0.0"))
    }
}
