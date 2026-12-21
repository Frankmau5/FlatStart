package com.knrf.flatstart.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlphaIndexTest {
    @Test fun buckets() {
        assertEquals("a", AlphaIndex.bucket("Alarm"))
        assertEquals("a", AlphaIndex.bucket("alarm"))
        assertEquals("e", AlphaIndex.bucket("Éclair"))
        assertEquals("#", AlphaIndex.bucket("7-Zip"))
        assertEquals("#", AlphaIndex.bucket("@home"))
        assertEquals("#", AlphaIndex.bucket(""))
        assertEquals(AlphaIndex.GLOBE, AlphaIndex.bucket("Вконтакте"))
        assertEquals(AlphaIndex.GLOBE, AlphaIndex.bucket("微信"))
    }

    @Test fun groupsInWpOrderAndSortsCaseInsensitive() {
        val apps = listOf("zoom", "Camera", "calendar", "2048", "Ärzte", "微信", "Browser")
        val sections = AlphaIndex.group(apps) { it }
        assertEquals(listOf("#", "a", "b", "c", "z", AlphaIndex.GLOBE), sections.map { it.letter })
        assertEquals(listOf("calendar", "Camera"), sections.first { it.letter == "c" }.items)
    }

    @Test fun search() {
        assertTrue(AlphaIndex.matches("Google Maps", "map"))
        assertTrue(AlphaIndex.matches("Google Maps", "gm"))
        assertTrue(AlphaIndex.matches("Café Finder", "cafe"))
        assertTrue(AlphaIndex.matches("Anything", "  "))
        assertFalse(AlphaIndex.matches("Google Maps", "xyz"))
        assertFalse(AlphaIndex.matches("Google Maps", "mg"))
    }
}
