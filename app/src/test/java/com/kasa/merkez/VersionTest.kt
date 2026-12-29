package com.kasa.merkez

import org.junit.Assert.*
import org.junit.Test

class VersionTest {
    @Test fun compare() {
        assertTrue(newer("2.4.0", "2.3.9")); assertTrue(newer("v1.10", "1.9")); assertFalse(newer("1.0", "1.0.0"))
        assertTrue(newer("1.0", null)); assertFalse(newer(null, "1.0"))
    }
}

class EtiketTest {
    @org.junit.Test fun ayrilir() { org.junit.Assert.assertTrue(etiketli("v2.4.0", "v")); org.junit.Assert.assertFalse(etiketli("vakit-v1.0.0", "v")); org.junit.Assert.assertTrue(etiketli("vakit-v1.0.0", "vakit-v")); org.junit.Assert.assertFalse(etiketli("v2.4.0", "vakit-v")) }
    @org.junit.Test fun kurulumDosyasi() { org.junit.Assert.assertTrue(kurulumDosyasi("Vakit.apk")); org.junit.Assert.assertTrue(kurulumDosyasi("Vakit.paket")); org.junit.Assert.assertFalse(kurulumDosyasi("notlar.md")) }
    @org.junit.Test fun yarimKalma() { org.junit.Assert.assertFalse(yarimKaldi(14_184_520, 14_184_520)); org.junit.Assert.assertFalse(yarimKaldi(14_184_520, -1)); org.junit.Assert.assertTrue(yarimKaldi(9_000, 14_184_520)); org.junit.Assert.assertTrue(yarimKaldi(0, -1)) }
}
