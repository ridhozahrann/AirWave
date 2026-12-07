package com.airwave.wifianalyzer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OuiLookupTest {

    @Test
    fun `resolves common Indonesian ISP and consumer router vendors`() {
        assertEquals("ZTE", OuiLookup.vendorFor("9c:6f:52:11:22:33"))
        assertEquals("Huawei", OuiLookup.vendorFor("0C-96-BF-AA-BB-CC"))
        assertEquals("FiberHome", OuiLookup.vendorFor("00:0A:C2:01:02:03"))
        assertEquals("Nokia", OuiLookup.vendorFor("44:C7:FC:10:20:30"))
        assertEquals("Ruijie/Reyee", OuiLookup.vendorFor("58:69:6C:12:34:56"))
        assertEquals("Mercusys", OuiLookup.vendorFor("98:00:6A:AB:CD:EF"))
        assertEquals("Totolink", OuiLookup.vendorFor("78:44:76:00:11:22"))
    }

    @Test
    fun `detects locally-administered randomized MAC addresses`() {
        assertEquals("Privat/Acak", OuiLookup.vendorFor("02:11:22:33:44:55"))
        assertNull(OuiLookup.vendorFor("00:00:00:11:22:33"))
        assertNull(OuiLookup.vendorFor(null))
    }
}
