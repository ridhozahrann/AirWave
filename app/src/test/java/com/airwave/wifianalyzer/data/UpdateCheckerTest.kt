package com.airwave.wifianalyzer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun `semver release tags map to the same monotonic versionCode formula as CI`() {
        assertEquals(10000, UpdateChecker.versionCodeFromName("1.0.0"))
        assertEquals(10001, UpdateChecker.versionCodeFromName("v1.0.1"))
        assertEquals(10100, UpdateChecker.versionCodeFromName("1.1.0"))
        assertEquals(10200, UpdateChecker.versionCodeFromName("v1.2.0"))
        assertEquals(11000, UpdateChecker.versionCodeFromName("1.10.0-beta"))
        assertTrue(UpdateChecker.versionCodeFromName("1.2.0") > UpdateChecker.versionCodeFromName("1.1.0"))
    }

    @Test
    fun `invalid version names produce zero so they cannot trigger an update`() {
        assertEquals(0, UpdateChecker.versionCodeFromName("latest"))
        assertEquals(0, UpdateChecker.versionCodeFromName(""))
    }
}
