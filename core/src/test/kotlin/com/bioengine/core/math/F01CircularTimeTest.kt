package com.bioengine.core.math

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class F01CircularTimeTest {

    @Test
    fun `TC-F01-01 UT-01 d_circ across midnight is symmetric and exact`() {
        assertEquals(1.00, CircularTime.dCirc(23.5, 0.5), 0.01)
        assertEquals(1.00, CircularTime.dCirc(0.5, 23.5), 0.01)
        assertEquals(0.0, CircularTime.dCirc(0.0, 24.0), 1e-9)
        assertEquals(12.0, CircularTime.dCirc(6.0, 18.0), 1e-9)
    }

    @Test
    fun `TC-F01-02 mod24 and mod1440 handle negative and boundary values`() {
        assertEquals(23.5, CircularTime.mod24(-0.5), 1e-9)
        assertEquals(0.0, CircularTime.mod24(24.0), 1e-9)
        assertEquals(0.0, CircularTime.mod24(-24.0), 1e-9)
        assertEquals(1425, CircularTime.mod1440(-15))
        assertEquals(0, CircularTime.mod1440(1440))
        assertEquals(45, CircularTime.signedDeltaMinutes(15, 1410))
        assertEquals(-45, CircularTime.signedDeltaMinutes(1410, 15))
    }

    @Test
    fun `TC-F01-03 circularMeanHours handles midnight wrap cleanly`() {
        val mean = CircularTime.circularMeanHours(listOf(23.5, 0.5))
        assertEquals(0.0, CircularTime.dCirc(mean, 0.0), 1e-6)

        val lateMean = CircularTime.circularMeanHours(listOf(23.0, 23.5, 0.5, 1.0))
        assertEquals(0.0, CircularTime.dCirc(lateMean, 0.0), 1e-6)
    }

    @Test
    fun `TC-F01-04 safeClip blocks NaN and Infinities`() {
        val nanClipped = NumericSafety.safeClip(Double.NaN, 0.0, 100.0, fallback = 50.0)
        assertTrue(nanClipped.isFinite())
        assertEquals(50.0, nanClipped, 1e-9)

        val posInfClipped = NumericSafety.safeClip(Double.POSITIVE_INFINITY, 0.0, 100.0, fallback = 0.0)
        assertTrue(posInfClipped.isFinite())
        assertEquals(0.0, posInfClipped, 1e-9)

        val negInfClipped = NumericSafety.safeClip(Double.NEGATIVE_INFINITY, 6.5, 9.5, fallback = 8.0)
        assertTrue(negInfClipped.isFinite())
        assertEquals(8.0, negInfClipped, 1e-9)
    }
}
