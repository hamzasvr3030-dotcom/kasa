package com.kasa.merkez

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.random.Random

class ParcaTest {
    private val k = ByteArray(32) { it.toByte() }
    private fun kapat(b: ByteArray) = ByteArrayOutputStream().also { o -> ParcaYaz(o, k).use { it.write(b) } }.toByteArray()
    private fun ac(b: ByteArray, a: ByteArray = k) = ParcaOku(ByteArrayInputStream(b), a).use { it.readBytes() }
    private fun dus(f: () -> Unit) { try { f() } catch (_: IOException) { return }; fail("açılmamalıydı") }

    @Test fun gidisGelis() { for (n in listOf(0, 1, 262_143, 262_144, 262_145, 1_000_000)) { val b = Random(n).nextBytes(n); assertArrayEquals(b, ac(kapat(b))) } }
    @Test fun bozukAcilmaz() {
        val b = Random(1).nextBytes(600_000); val c = kapat(b); val p = 262_144 + 16 + 5
        dus { ac(c, ByteArray(32)) }
        dus { ac(c.copyOf().also { it[5000] = (it[5000] + 1).toByte() }) }
        dus { ac(c.copyOf(12 + p)) }                                                         // sonu kesik
        dus { ac(c.copyOf(12) + c.copyOfRange(12 + p, 12 + 2 * p) + c.copyOfRange(12, 12 + p) + c.copyOfRange(12 + 2 * p, c.size)) }   // yeri değişmiş
    }
}
