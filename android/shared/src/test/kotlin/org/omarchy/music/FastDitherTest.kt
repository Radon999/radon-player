package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4.57) The quick dither is the same triangular dither as before: -1 to 1, centred, the same spread. */
class FastDitherTest {
    @Test fun triangularBetweenMinusOneAndOne() {
        val d = FastDither(42)
        val n = 400_000
        var sum = 0.0; var sq = 0.0; var near = 0
        repeat(n) {
            val x = d.next()
            assertTrue(x > -1.0 && x < 1.0)
            sum += x; sq += x * x
            if (kotlin.math.abs(x) < 0.5) near++
        }
        assertEquals(0.0, sum / n, 0.01)             // centred
        assertEquals(1.0 / 6, sq / n, 0.005)         // a triangle's spread (Java's Random gave the same)
        assertEquals(0.75, near.toDouble() / n, 0.01) // three in four within half a step
    }

    @Test fun evenNumbersStayInRange() {
        val d = FastDither(0)   // (a seed of nothing still works)
        var lo = 1.0; var hi = 0.0
        repeat(100_000) { val u = d.uniform(); assertTrue(u >= 0.0 && u < 1.0); if (u < lo) lo = u; if (u > hi) hi = u }
        assertTrue(lo < 0.001 && hi > 0.999)
    }
}
