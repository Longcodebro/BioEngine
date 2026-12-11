package com.bioengine.core.math

import com.bioengine.core.model.ExerciseLog
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class F06ScheduleAndExerciseTest {

    @Test
    fun `TC-F06-01 UT-04 Leota evening exercise penalty matches spec within 0_5m`() {
        // (a) RPE = 9 (S_norm = 1.0), Δt = 2.0h -> B_min = 4.0h, ΔSOL ≈ 36.0 min
        val caseA = ScheduleAndExerciseEngine.evaluateLeotaPenalty(rpe = 9, deltaTHours = 2.0)
        assertEquals(1.0, caseA.sNorm, 1e-9)
        assertEquals(4.0, caseA.bMinHours, 1e-6)
        assertEquals(36.0, caseA.deltaSolMinutes, 0.5)

        // (b) Δt = 4.0h -> ΔSOL = 0.0 min
        val caseB = ScheduleAndExerciseEngine.evaluateLeotaPenalty(rpe = 9, deltaTHours = 4.0)
        assertEquals(0.0, caseB.deltaSolMinutes, 1e-9)
    }

    @Test
    fun `TC-F06-02 UT-06a Deep Work scaling and RPE_max match spec within 1 unit`() {
        // D_t = 4.0h -> L_DW ≈ 60 min, B_DW = 21 min, RPE_max = 7.8
        val lDw = ScheduleAndExerciseEngine.deepWorkBlockMinutes(4.0)
        val bDw = ScheduleAndExerciseEngine.deepWorkBreakMinutes(4.0)
        val rpeCap = ScheduleAndExerciseEngine.rpeMax(4.0)

        assertEquals(60.0, lDw, 1.0)
        assertEquals(21.0, bDw, 0.01)
        assertEquals(7.8, rpeCap, 0.01)
    }

    @Test
    fun `TC-F06-03 midnight crossing exercise buffer and over-cap RPE penalty`() {
        // Habitual bedtime 00:30, exercise ended 22:30 -> Δt = 2.0h
        val dt = ScheduleAndExerciseEngine.hoursBeforeBed(tBedHabHour = 0.5, tExEndHour = 22.5)
        assertEquals(2.0, dt, 1e-6)

        // 45m at RPE 9 -> Load = 405 >= 400 -> x_base = 100.0
        // Debt = 4.0h -> RPE_max = 7.8 -> over-cap penalty = 12 * (9 - 7.8) = 14.4
        // Δt = 2.0h -> ΔSOL ≈ 36.0m -> 0.8 * 36.0 = 28.8
        // Expected x_exer ≈ 100 - 28.8 - 14.4 = 56.8
        val eval = ScheduleAndExerciseEngine.evaluateExerciseDay(
            exerciseLogs = listOf(
                ExerciseLog(dateIso = "2026-12-11", durationMin = 45, endTimeMin = 22 * 60 + 30, rpe = 9)
            ),
            tBedHabHour = 0.5,
            debtEffHours = 4.0
        )
        assertEquals(100.0, eval.xBase, 1e-6)
        assertEquals(56.8, eval.xExer, 0.5)
    }

    @Test
    fun `TC-F06-04 rest day scores 65 normally and 80 when debt ge 4_0h`() {
        val lowDebtRest = ScheduleAndExerciseEngine.evaluateExerciseDay(emptyList(), 23.0, debtEffHours = 1.0)
        assertEquals(65.0, lowDebtRest.xExer, 1e-6)

        val highDebtRest = ScheduleAndExerciseEngine.evaluateExerciseDay(emptyList(), 23.0, debtEffHours = 4.0)
        assertEquals(80.0, highDebtRest.xExer, 1e-6)
    }

    @Test
    fun `TC-F06-05 generates all 6 schedule blocks cleanly across midnight for default and night owl`() {
        val defaultBlocks = ScheduleAndExerciseEngine.buildDailyScheduleBlocks(msfSc = 3.5, sBase = 8.0, debtEffHours = 0.0)
        assertEquals(6, defaultBlocks.size)
        assertEquals(7.5, defaultBlocks.first().startHour, 1e-6)
        assertEquals(23.5, defaultBlocks.last().endHour, 1e-6)

        // Night owl: MSF_sc = 6.0, S_base = 8.0 -> T_wake = 10:00, T_bed = 02:00
        val owlBlocks = ScheduleAndExerciseEngine.buildDailyScheduleBlocks(msfSc = 6.0, sBase = 8.0, debtEffHours = 2.0)
        assertEquals(6, owlBlocks.size)
        assertEquals(10.0, owlBlocks.first().startHour, 1e-6)
        assertEquals(0.0, owlBlocks.last().startHour, 1e-6)
        assertEquals(2.0, owlBlocks.last().endHour, 1e-6)
        owlBlocks.forEach { b ->
            assertTrue(b.startHour in 0.0..24.0 && b.endHour in 0.0..24.0)
        }
    }
}
