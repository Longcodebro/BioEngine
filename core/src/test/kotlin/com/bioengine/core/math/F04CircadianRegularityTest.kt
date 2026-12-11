package com.bioengine.core.math

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class F04CircadianRegularityTest {

    @Test
    fun `TC-F04-01 UT-02 SRI blind spot trap matches spec within 0_5`() {
        // Mon-Fri: 00:00 - 06:00 (isFreeDay = false); Sat-Sun: 01:00 - 10:30 (isFreeDay = true)
        val week = listOf(
            SleepDayEntry("2026-12-07", tSleepHour = 0.0, tstHours = 6.0, isFreeDay = false),
            SleepDayEntry("2026-12-08", tSleepHour = 0.0, tstHours = 6.0, isFreeDay = false),
            SleepDayEntry("2026-12-09", tSleepHour = 0.0, tstHours = 6.0, isFreeDay = false),
            SleepDayEntry("2026-12-10", tSleepHour = 0.0, tstHours = 6.0, isFreeDay = false),
            SleepDayEntry("2026-12-11", tSleepHour = 0.0, tstHours = 6.0, isFreeDay = false),
            SleepDayEntry("2026-12-12", tSleepHour = 1.0, tstHours = 9.5, isFreeDay = true),
            SleepDayEntry("2026-12-13", tSleepHour = 1.0, tstHours = 9.5, isFreeDay = true)
        )
        val result = CircadianRegularityEngine.evaluate(week)
        assertEquals(6, result.validSriPairs)
        assertEquals(92.4, result.sri, 0.5)
        assertEquals(2.75, result.sjl, 0.01)
        assertEquals(30.7, result.cAlign, 0.5)
        assertTrue(result.msfScUpdated)
    }

    @Test
    fun `TC-F04-02 MSF_sc both branches and midnight crossing sleep schedule`() {
        // Identical schedule across midnight (23:30 - 07:30 -> 8h) -> SD_f <= SD_w branch
        val uniform = (1..7).map { day ->
            SleepDayEntry(
                dateIso = "2026-12-%02d".format(day),
                tSleepHour = 23.5,
                tstHours = 8.0,
                isFreeDay = day >= 6
            )
        }
        val resUniform = CircadianRegularityEngine.evaluate(uniform)
        assertEquals(100.0, resUniform.sri, 1e-6)
        assertEquals(0.0, resUniform.sjl, 1e-6)
        assertEquals(3.5, resUniform.msfSc, 1e-6)
        assertEquals(100.0, resUniform.cAlign, 1e-6)

        // Branch SD_f > SD_w across midnight: Workdays 23:30-06:30 (7h), Free days 23:30-08:30 (9h)
        val catchUp = (1..7).map { day ->
            val free = day >= 6
            SleepDayEntry(
                dateIso = "2026-12-%02d".format(day),
                tSleepHour = 23.5,
                tstHours = if (free) 9.0 else 7.0,
                isFreeDay = free
            )
        }
        val resCatchUp = CircadianRegularityEngine.evaluate(catchUp)
        // SD_w = 7.0, SD_f = 9.0, WD = 5 -> SD_week = (35+18)/7 = 7.5714
        // MSF = (23.5 + 4.5) mod 24 = 4.0 -> MSF_sc = 4.0 - (9.0 - 7.5714)/2 = 3.2857
        assertEquals(4.0 - (9.0 - (35.0 + 18.0) / 7.0) / 2.0, resCatchUp.msfSc, 1e-4)
        assertEquals(1.0, resCatchUp.sjl, 1e-4)
    }

    @Test
    fun `TC-F04-03 cold start N=0,1 and all-workday week handle safely without NaN`() {
        val empty = CircadianRegularityEngine.evaluate(emptyList(), fallbackMsfSc = 3.5)
        assertEquals(0, empty.validSriPairs)
        assertTrue(empty.sri.isFinite() && empty.cAlign.isFinite())
        assertFalse(empty.msfScUpdated)
        assertEquals(3.5, empty.msfSc, 1e-9)

        val oneDay = CircadianRegularityEngine.evaluate(
            listOf(SleepDayEntry("2026-12-07", 23.5, 8.0, false)),
            fallbackMsfSc = 3.8
        )
        assertEquals(0, oneDay.validSriPairs)
        assertEquals(3.8, oneDay.msfSc, 1e-9)
        assertTrue(oneDay.cAlign in 0.0..100.0)

        val workOnly = (1..7).map { day ->
            SleepDayEntry("2026-12-%02d".format(day), 23.5, 7.5, isFreeDay = false)
        }
        val resWorkOnly = CircadianRegularityEngine.evaluate(workOnly, fallbackMsfSc = 3.8)
        assertEquals(100.0, resWorkOnly.sri, 1e-6)
        assertEquals(3.8, resWorkOnly.msfSc, 1e-9)
        assertFalse(resWorkOnly.msfScUpdated)
    }

    @Test
    fun `TC-F04-04 missing day in middle of 7-day window counts only consecutive pairs`() {
        // Missing Dec 09 (Wed) -> pairs are (07-08), (10-11), (11-12), (12-13) = 4 consecutive pairs
        val gapped = listOf(
            SleepDayEntry("2026-12-07", 23.0, 8.0, false),
            SleepDayEntry("2026-12-08", 23.0, 8.0, false),
            SleepDayEntry("2026-12-10", 23.0, 8.0, false),
            SleepDayEntry("2026-12-11", 23.0, 8.0, false),
            SleepDayEntry("2026-12-12", 23.0, 8.0, true),
            SleepDayEntry("2026-12-13", 23.0, 8.0, true)
        )
        val res = CircadianRegularityEngine.evaluate(gapped)
        assertEquals(4, res.validSriPairs)
        assertEquals(100.0, res.sri, 1e-6)
        assertEquals(100.0, res.cAlign, 1e-6)
    }
}
