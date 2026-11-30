package com.example.myebookapp

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {
    @Test
    fun comparesNumericParts() {
        assertTrue(UpdateChecker.isNewer("1.19.10", "1.19.9"))
        assertTrue(UpdateChecker.isNewer("1.20.0", "1.19.7"))
        assertTrue(UpdateChecker.isNewer("2.0", "1.99.99"))
        assertFalse(UpdateChecker.isNewer("1.19.7", "1.19.7"))
        assertFalse(UpdateChecker.isNewer("1.19.7", "1.19.8"))
    }

    @Test
    fun acceptsTagPrefixes() {
        assertTrue(UpdateChecker.isNewer("v1.19.7", "1.19.6"))
        assertFalse(UpdateChecker.isNewer("v1.19.6", "1.19.7"))
    }

    @Test
    fun ignoresNonsense() {
        assertFalse(UpdateChecker.isNewer("", "1.19.7"))
        assertFalse(UpdateChecker.isNewer("nonsense", "1.19.7"))
    }
}
