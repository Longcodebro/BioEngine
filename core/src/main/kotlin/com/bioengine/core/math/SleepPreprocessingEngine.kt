package com.bioengine.core.math

import com.bioengine.core.model.SleepPreprocessed
import com.bioengine.core.model.UserState

/**
 * Module A (F02): Sleep Preprocessing & Bayesian Normal-Normal Calibration of S_base.
 */
object SleepPreprocessingEngine {
    const val PRIOR_MU_0: Double = 8.0
    const val PRIOR_VAR_0: Double = 0.5625 // 0.75^2
    const val OBS_VAR: Double = 0.4225     // 0.65^2
    const val S_BASE_MIN: Double = 6.5
    const val S_BASE_MAX: Double = 9.5

    /**
     * Computes actual sleep onset time (hours in [0, 24)) and total sleep time (TST in hours).
     * t_sleep = (t_bed_raw + sol_min / 60) mod 24
     * TST = (t_wake - t_sleep) mod 24
     */
    fun preprocess(
        tBedRawMin: Int,
        solMin: Int,
        tWakeMin: Int
    ): SleepPreprocessed {
        val safeSol = solMin.coerceAtLeast(0)
        val tBedHours = CircularTime.minutesToHours(tBedRawMin)
        val tWakeHours = CircularTime.minutesToHours(tWakeMin)
        val tSleepHour = CircularTime.mod24(tBedHours + safeSol / 60.0)
        val tstHours = CircularTime.mod24(tWakeHours - tSleepHour)
        return SleepPreprocessed(
            tSleepHour = tSleepHour,
            tstHours = tstHours
        )
    }

    /**
     * Bayesian Normal-Normal update for S_base.
     * Updates ONLY when isFreeDay == true OR kssMorning <= 3.
     */
    fun updateSBase(
        currentState: UserState,
        tstHours: Double,
        isFreeDay: Boolean,
        kssMorning: Int
    ): UserState {
        val safeTst = NumericSafety.clip(tstHours, 0.0, 24.0)
        val safeKss = kssMorning.coerceIn(1, 9)
        if (!isFreeDay && safeKss > 3) {
            return currentState
        }

        val newN = currentState.nCal + 1
        val newSumTst = currentState.sumTstCal + safeTst
        val posteriorVar = 1.0 / ((1.0 / PRIOR_VAR_0) + (newN.toDouble() / OBS_VAR))
        val posteriorMu = posteriorVar * ((PRIOR_MU_0 / PRIOR_VAR_0) + (newSumTst / OBS_VAR))

        return currentState.copy(
            sBaseMu = posteriorMu,
            sBaseVar = posteriorVar,
            nCal = newN,
            sumTstCal = newSumTst
        )
    }

    fun clampedSBase(state: UserState): Double =
        NumericSafety.clip(state.sBaseMu, S_BASE_MIN, S_BASE_MAX)
}
