package com.bioengine.core.math

import com.bioengine.core.model.UserState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class F02SleepPreprocessingTest {

    @Test
    fun `TC-F02-01 UT-01 midnight wrap t_sleep and TST match spec within 0_01h`() {
        // t_bed_raw = 23:45 (1425m), sol = 25m, t_wake = 07:10 (430m)
        val res = SleepPreprocessingEngine.preprocess(
            tBedRawMin = 23 * 60 + 45,
            solMin = 25,
            tWakeMin = 7 * 60 + 10
        )
        // t_sleep = 00:10 = 10/60 = 0.1667h, TST = 7.00h
        assertEquals(10.0 / 60.0, res.tSleepHour, 0.01)
        assertEquals(7.00, res.tstHours, 0.01)
    }

    @Test
    fun `TC-F02-02 cold start Day 0 returns prior defaults`() {
        val initial = UserState()
        assertEquals(0, initial.nCal)
        assertEquals(8.0, initial.sBaseMu, 1e-9)
        assertEquals(0.5625, initial.sBaseVar, 1e-9)
        assertEquals(8.0, SleepPreprocessingEngine.clampedSBase(initial), 1e-9)
    }

    @Test
    fun `TC-F02-03 Bayesian S_base update gates strictly on is_free_day or kss_morning le 3`() {
        val state0 = UserState()

        // Workday + KSS = 5 -> MUST NOT update
        val afterSkipped = SleepPreprocessingEngine.updateSBase(
            currentState = state0,
            tstHours = 6.0,
            isFreeDay = false,
            kssMorning = 5
        )
        assertEquals(0, afterSkipped.nCal)
        assertEquals(8.0, afterSkipped.sBaseMu, 1e-9)
        assertEquals(0.5625, afterSkipped.sBaseVar, 1e-9)

        // Workday + KSS = 3 -> MUST update
        val afterKss3 = SleepPreprocessingEngine.updateSBase(
            currentState = afterSkipped,
            tstHours = 7.0,
            isFreeDay = false,
            kssMorning = 3
        )
        val expectedVar1 = 1.0 / (1.0 / 0.5625 + 1.0 / 0.4225)
        val expectedMu1 = expectedVar1 * (8.0 / 0.5625 + 7.0 / 0.4225)
        assertEquals(1, afterKss3.nCal)
        assertEquals(expectedVar1, afterKss3.sBaseVar, 1e-9)
        assertEquals(expectedMu1, afterKss3.sBaseMu, 1e-9)
        assertTrue(afterKss3.sBaseVar < state0.sBaseVar)

        // Free day + KSS = 6 -> MUST update
        val afterFree = SleepPreprocessingEngine.updateSBase(
            currentState = afterKss3,
            tstHours = 9.0,
            isFreeDay = true,
            kssMorning = 6
        )
        val expectedVar2 = 1.0 / (1.0 / 0.5625 + 2.0 / 0.4225)
        val expectedMu2 = expectedVar2 * (8.0 / 0.5625 + 16.0 / 0.4225)
        assertEquals(2, afterFree.nCal)
        assertEquals(expectedVar2, afterFree.sBaseVar, 1e-9)
        assertEquals(expectedMu2, afterFree.sBaseMu, 1e-9)
    }

    @Test
    fun `TC-F02-04 S_base clamps strictly within 6_5 to 9_5 hours`() {
        var shortSleeper = UserState()
        repeat(20) {
            shortSleeper = SleepPreprocessingEngine.updateSBase(shortSleeper, 5.0, isFreeDay = true, kssMorning = 2)
        }
        assertEquals(6.5, SleepPreprocessingEngine.clampedSBase(shortSleeper), 1e-9)

        var longSleeper = UserState()
        repeat(20) {
            longSleeper = SleepPreprocessingEngine.updateSBase(longSleeper, 11.0, isFreeDay = true, kssMorning = 2)
        }
        assertEquals(9.5, SleepPreprocessingEngine.clampedSBase(longSleeper), 1e-9)
    }
}
