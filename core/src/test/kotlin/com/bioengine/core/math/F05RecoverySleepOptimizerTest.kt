package com.bioengine.core.math

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class F05RecoverySleepOptimizerTest {

    @Test
    fun `TC-F05-01 UT-05 7-day recovery sleep optimizer matches Night 1 within 5 minutes`() {
        // D_0 = 3.0h, base schedule 23:00 - 07:00
        val plan = RecoverySleepOptimizer.optimize7Nights(
            initialDebtHours = 3.0,
            baseBedHour = 23.0,
            baseWakeHour = 7.0
        )
        assertEquals(7, plan.size)
        val night1 = plan.first()

        // Expected Night 1: advance ~85 min (21:35), delay ~20 min (07:20), D_1 ≈ 1.77h
        assertEquals(85.0, night1.advanceBedHours * 60.0, 5.0)
        assertEquals(20.0, night1.delayWakeHours * 60.0, 5.0)
        assertEquals(1.775, night1.projectedDebtHours, 0.05)

        // Check clock times: 21:35 = 21.5833h, 07:20 = 7.3333h (within 5 min = 5/60 h)
        assertEquals(21.0 + 35.0 / 60.0, night1.targetBedHour, 5.0 / 60.0)
        assertEquals(7.0 + 20.0 / 60.0, night1.targetWakeHour, 5.0 / 60.0)
    }

    @Test
    fun `TC-F05-02 zero debt yields zero shifts and max debt obeys all constraints`() {
        val zeroPlan = RecoverySleepOptimizer.optimize7Nights(0.0, 23.0, 7.0)
        zeroPlan.forEach { n ->
            assertEquals(0.0, n.advanceBedHours, 1e-6)
            assertEquals(0.0, n.delayWakeHours, 1e-6)
            assertEquals(0.0, n.projectedDebtHours, 1e-6)
        }

        val maxDebtPlan = RecoverySleepOptimizer.optimize7Nights(15.0, 23.0, 7.0)
        var prevD = 15.0
        maxDebtPlan.forEach { n ->
            assertTrue(n.advanceBedHours in 0.0..1.500001)
            assertTrue(n.delayWakeHours in 0.0..0.750001)
            assertTrue(n.advanceBedHours + n.delayWakeHours <= 1.750001)
            assertTrue(n.advanceBedHours >= n.delayWakeHours)
            assertTrue(n.projectedDebtHours <= prevD + 1e-9)
            assertTrue(n.projectedDebtHours >= 0.0)
            prevD = n.projectedDebtHours
        }
    }

    @Test
    fun `TC-F05-03 strategic nap planner triggers and chooses 20m vs 90m correctly`() {
        // (a) Low debt & low KSS -> null
        assertNull(
            RecoverySleepOptimizer.planStrategicNap(1.0, 4.0, 7.0, 23.0, isFreeDay = false)
        )
        // (b) Debt >= 2.0h -> 20 min
        val napDebt = RecoverySleepOptimizer.planStrategicNap(2.0, 4.0, 7.0, 23.0, isFreeDay = false)
        assertNotNull(napDebt)
        assertEquals(20, napDebt!!.durationMin)

        // (c) Low debt but KSS >= 6.0 -> 20 min
        val napKss = RecoverySleepOptimizer.planStrategicNap(0.5, 6.2, 7.0, 23.0, isFreeDay = false)
        assertNotNull(napKss)
        assertEquals(20, napKss!!.durationMin)

        // (d) Debt >= 5.0h on workday -> still 20 min (NOT 90)
        val napWorkHighDebt = RecoverySleepOptimizer.planStrategicNap(5.5, 5.0, 7.0, 22.0, isFreeDay = false)
        assertNotNull(napWorkHighDebt)
        assertEquals(20, napWorkHighDebt!!.durationMin)

        // (e) Debt >= 5.0h on free day -> 90 min
        val napFreeHighDebt = RecoverySleepOptimizer.planStrategicNap(5.5, 5.0, 7.0, 22.0, isFreeDay = true)
        assertNotNull(napFreeHighDebt)
        assertEquals(90, napFreeHighDebt!!.durationMin)
    }

    @Test
    fun `TC-F05-04 nap window upper bound caps at night1BedHour minus 7h`() {
        // Wake = 07:00, night 1 recovery bed = 21:35 (21.5833h)
        // T_wake + 6.5h = 13:30; min(15:30, 21:35 - 7h = 14:35) = 14:35
        val nap = RecoverySleepOptimizer.planStrategicNap(
            debtEffHours = 3.0,
            predictedKssAtWakePlus7h = 5.0,
            baseWakeHour = 7.0,
            night1BedHour = 21.0 + 35.0 / 60.0,
            isFreeDay = false
        )
        assertNotNull(nap)
        assertEquals(13.5, nap!!.startHour, 1e-6)
        assertEquals(14.0 + 35.0 / 60.0, nap.endHour, 1e-4)
    }
}
