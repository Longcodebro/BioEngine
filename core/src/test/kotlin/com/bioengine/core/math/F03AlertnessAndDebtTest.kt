package com.bioengine.core.math

import com.bioengine.core.model.CaffeineLog
import com.bioengine.core.model.UserState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.exp

class F03AlertnessAndDebtTest {

    @Test
    fun `TC-F03-01 UT-06b BIFURCATION triggers strictly when TST lt 3_8h or wake gt 20_2h`() {
        // UT-06(b): TST = 3.5h -> BIFURCATION ON
        assertTrue(AlertnessAndDebtEngine.isBifurcation(continuousWakeHours = 16.0, tstHours = 3.5))

        // Exact thresholds -> OFF (strict inequalities < 3.8 and > 20.2)
        assertFalse(AlertnessAndDebtEngine.isBifurcation(continuousWakeHours = 20.2, tstHours = 3.8))

        // Wake > 20.2h -> BIFURCATION ON
        assertTrue(AlertnessAndDebtEngine.isBifurcation(continuousWakeHours = 20.3, tstHours = 7.0))

        // Via evaluateDay
        val eval = AlertnessAndDebtEngine.evaluateDay(
            priorState = UserState(),
            tstHours = 3.5,
            tWakeHour = 7.0
        )
        assertTrue(eval.bifurcation)
    }

    @Test
    fun `TC-F03-02 TPM covers all 3 piecewise sleep branches, sleep inertia and 96-point curve`() {
        // Branch 1: S_s >= bl (12.2)
        val s1 = AlertnessAndDebtEngine.tpmSleepRecovery(sStart = 13.0, sleepDurationHours = 2.0)
        val expectedS1 = 14.3 - (14.3 - 13.0) * exp(-0.38136 * 2.0)
        assertEquals(expectedS1, s1, 1e-6)

        // Branch 2: S_s < bl and t_as <= bt
        // S_s = 9.0 => bt = (12.2 - 9.0) / 0.80085 = 3.99575h; test at t_as = 2.0h
        val s2 = AlertnessAndDebtEngine.tpmSleepRecovery(sStart = 9.0, sleepDurationHours = 2.0)
        assertEquals(9.0 + 0.80085 * 2.0, s2, 1e-6)

        // Branch 3: S_s < bl and t_as > bt (t_as = 8.0h)
        val bt = (12.2 - 9.0) / 0.80085
        val s3 = AlertnessAndDebtEngine.tpmSleepRecovery(sStart = 9.0, sleepDurationHours = 8.0)
        val expectedS3 = 14.3 - (14.3 - 12.2) * exp(-0.38136 * (8.0 - bt))
        assertEquals(expectedS3, s3, 1e-6)

        // Sleep inertia at wake W(0) == -5.72
        assertEquals(-5.72, AlertnessAndDebtEngine.tpmInertiaW(0.0), 1e-9)

        // Phase p for default MSF_sc = 3.5 is 16.8
        assertEquals(16.8, AlertnessAndDebtEngine.circadianPhaseP(3.5), 1e-9)

        // 96-point curve validity
        val curve = AlertnessAndDebtEngine.generateAlertnessCurve(
            sWake = 13.82,
            tWakeHour = 7.0,
            phaseP = 16.8
        )
        assertEquals(96, curve.size)
        curve.forEach { pt ->
            assertTrue(pt.kssRaw in 1.0..9.0 && pt.kssRaw.isFinite())
            assertTrue(pt.alertnessRaw in 0.0..100.0 && pt.alertnessRaw.isFinite())
            assertEquals(1.0, pt.caffeineFactor, 1e-9)
        }
    }

    @Test
    fun `TC-F03-03 UMP wake-sleep dynamics match analytical formula and respect L_min floor`() {
        val afterWake = AlertnessAndDebtEngine.umpWakeSegment(UmpState(176.0, 140.0), 16.0)
        val afterSleep = AlertnessAndDebtEngine.umpSleepSegment(afterWake, 8.0)

        // Independently verified values from Subramaniyan 2025 equations:
        // Day 1 (16h wake / 8h sleep from S=176, L=140) -> S ≈ 163.72, L ≈ 118.19
        assertEquals(163.72, afterSleep.s, 0.05)
        assertEquals(118.19, afterSleep.l, 0.05)

        // Floor test: very long sleep must clamp L >= -54.67
        val deepRecovery = AlertnessAndDebtEngine.umpSleepSegment(UmpState(10.0, -50.0), 120.0)
        assertEquals(-54.67, deepRecovery.l, 1e-9)
    }

    @Test
    fun `TC-F03-04 Caffeine g_PD behaves correctly before intake, at 0mg and after 200mg dose`() {
        assertEquals(1.0, AlertnessAndDebtEngine.caffeineFactorGpd(elapsedHours = -0.5, doseMg = 200.0), 1e-9)
        assertEquals(1.0, AlertnessAndDebtEngine.caffeineFactorGpd(elapsedHours = 1.0, doseMg = 0.0), 1e-9)

        val g1h = AlertnessAndDebtEngine.caffeineFactorGpd(elapsedHours = 1.0, doseMg = 200.0)
        val expected = 1.0 / (1.0 + 0.004 * 200.0 * (2.06 / (2.06 - 0.139)) * (exp(-0.139) - exp(-2.06)))
        assertEquals(expected, g1h, 1e-4)
        assertTrue(g1h < 1.0 && g1h > 0.0)

        // Caffeine improves effective alertness after intake time (09:00 = 540 min)
        val curveWithCaf = AlertnessAndDebtEngine.generateAlertnessCurve(
            sWake = 13.82,
            tWakeHour = 7.0,
            phaseP = 16.8,
            caffeineLogs = listOf(CaffeineLog(dateIso = "2026-12-11", amountMg = 200.0, intakeTimeMin = 9 * 60))
        )
        // Index 4 = 1h awake (08:00, before intake) -> factor == 1.0
        assertEquals(1.0, curveWithCaf[4].caffeineFactor, 1e-9)
        // Index 12 = 3h awake (10:00, 1h after intake) -> factor < 1.0 & effective alertness >= raw
        assertTrue(curveWithCaf[12].caffeineFactor < 1.0)
        assertTrue(curveWithCaf[12].alertnessEffective >= curveWithCaf[12].alertnessRaw)
    }

    @Test
    fun `TC-F03-05 effective debt clamping, x_sleep monotonicity and 3 missing days stability`() {
        // Debt accumulates & clamps to 15.0
        var d = 0.0
        repeat(20) {
            d = AlertnessAndDebtEngine.updateEffectiveDebt(d, sBase = 8.0, tstHours = 4.0)
        }
        assertTrue(d in 0.0..15.0)

        // Higher debt strictly reduces or keeps equal x_sleep
        val xLowDebt = AlertnessAndDebtEngine.computeSleepPillar(8.0, 7.0, debtEff = 1.0, umpLNew = 0.0)
        val xHighDebt = AlertnessAndDebtEngine.computeSleepPillar(8.0, 7.0, debtEff = 5.0, umpLNew = 0.0)
        assertTrue(xLowDebt > xHighDebt)

        // 3 missing days decay debt by 0.85^3 without NaN
        val prior = UserState(debtEff = 4.0)
        val afterGap = AlertnessAndDebtEngine.propagateMissingDays(prior, missingDays = 3)
        assertEquals(4.0 * 0.85 * 0.85 * 0.85, afterGap.debtEff, 1e-6)
        assertTrue(afterGap.umpS.isFinite() && afterGap.umpL.isFinite() && afterGap.tpmS.isFinite())
    }
}
