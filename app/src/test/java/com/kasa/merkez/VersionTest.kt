package com.kasa.merkez

import org.junit.Assert.*
import org.junit.Test

class VersionTest {
    @Test fun compare() {
        assertTrue(newer("2.4.0", "2.3.9")); assertTrue(newer("v1.10", "1.9")); assertFalse(newer("1.0", "1.0.0"))
        assertTrue(newer("1.0", null)); assertFalse(newer(null, "1.0"))
    }
}
