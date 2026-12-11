package com.bioengine.core.math

import com.bioengine.core.model.AlertnessPoint
import com.bioengine.core.model.CaffeineLog
import com.bioengine.core.model.UserState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max

data class UmpState(
    val s: Double,
    val l: Double
)

data class SleepDebtEvaluation(
    val newTpmSw: Double,
    val newUmp: UmpState,
    val newDebtEff: Double,
    val xSleep: Double,
    val bifurcation: Boolean,
    val alertnessCurve: List<AlertnessPoint>
)

/**
 * Module B (F03): Two-Process Model (TPM — Ingre 2014) & Unified Model of Performance (UMP — Subramaniyan 2025).
 */
object AlertnessAndDebtEngine {
    // TPM (Ingre 2014) constants
    const val HA: Double = 14.3
    const val LA: Double = 2.4
    const val BL: Double = 12.2
    const val D_DECAY: Double = -0.0353
    const val G_RECOVERY: Double = -0.38136
    const val W_C: Double = -5.72
    const val W_D: Double = -1.51
    const val C_A: Double = 2.5
    const val U_M: Double = -0.5
    const val U_A: Double = 0.5
    const val K_DEEP: Double = 0.80085

    // UMP (Subramaniyan 2025) constants
    const val U_ASYMPTOTE: Double = 497.0
    const val TAU_W: Double = 23.0
    const val TAU_S: Double = 4.0
    const val TAU_LA: Double = 168.0
    const val L_MIN: Double = -54.67

    // Caffeine pharmacodynamic constants
    const val CAF_KA: Double = 2.06
    const val CAF_KE: Double = 0.139
    const val CAF_SCALE: Double = 0.004

    // Bifurcation thresholds
    const val BIFURCATION_MAX_WAKE_HOURS: Double = 20.2
    const val BIFURCATION_MIN_TST_HOURS: Double = 3.8

    fun circadianPhaseP(msfSc: Double): Double =
        CircularTime.mod24(16.8 + (NumericSafety.requireFinite(msfSc, "msfSc") - 3.5))

    /** TPM sleep recovery S'(S_s, t_as) with all 3 piecewise branches. */
    fun tpmSleepRecovery(sStart: Double, sleepDurationHours: Double): Double {
        val s0 = NumericSafety.requireFinite(sStart, "sStart")
        val tas = NumericSafety.requireFinite(sleepDurationHours, "sleepDurationHours").coerceAtLeast(0.0)
        if (s0 >= BL) {
            return HA - (HA - s0) * exp(G_RECOVERY * tas)
        }
        val bt = (BL - s0) / K_DEEP
        return if (tas <= bt) {
            s0 + K_DEEP * tas
        } else {
            HA - (HA - BL) * exp(G_RECOVERY * (tas - bt))
        }
    }

    /** TPM wake homeostat S(t_aw). */
    fun tpmWakeProcessS(sWake: Double, hoursAwake: Double): Double {
        val sw = NumericSafety.requireFinite(sWake, "sWake")
        val taw = NumericSafety.requireFinite(hoursAwake, "hoursAwake").coerceAtLeast(0.0)
        return LA + (sw - LA) * exp(D_DECAY * taw)
    }

    /** TPM sleep inertia W(t_aw). */
    fun tpmInertiaW(hoursAwake: Double): Double {
        val taw = NumericSafety.requireFinite(hoursAwake, "hoursAwake").coerceAtLeast(0.0)
        return W_C * exp(W_D * taw)
    }

    /** TPM circadian component C(tod). */
    fun tpmCircadianC(todHours: Double, phaseP: Double): Double {
        val tod = CircularTime.mod24(todHours)
        val p = CircularTime.mod24(phaseP)
        return C_A * cos((2.0 * PI / 24.0) * (tod - p))
    }

    /** TPM ultradian component U(tod). */
    fun tpmUltradianU(todHours: Double, phaseP: Double): Double {
        val tod = CircularTime.mod24(todHours)
        val p = CircularTime.mod24(phaseP)
        return U_M + U_A * cos((2.0 * PI / 12.0) * (tod - p - 3.0))
    }

    fun computeKss(sWake: Double, hoursAwake: Double, todHours: Double, phaseP: Double): Double {
        val s = tpmWakeProcessS(sWake, hoursAwake)
        val c = tpmCircadianC(todHours, phaseP)
        val u = tpmUltradianU(todHours, phaseP)
        val w = tpmInertiaW(hoursAwake)
        return NumericSafety.clip(10.6 - 0.6 * (s + c + u + w), 1.0, 9.0)
    }

    fun kssToAlertness(kss: Double): Double {
        val clamped = NumericSafety.clip(kss, 1.0, 9.0)
        return NumericSafety.clip(100.0 * (9.0 - clamped) / 8.0, 0.0, 100.0)
    }

    /**
     * Caffeine pharmacodynamic factor g_PD(t, c) in (0, 1].
     * Returns 1.0 if doseMg <= 0 or elapsedHours < 0.
     */
    fun caffeineFactorGpd(elapsedHours: Double, doseMg: Double): Double {
        val c = NumericSafety.safeFinite(doseMg, 0.0)
        val dt = NumericSafety.safeFinite(elapsedHours, -1.0)
        if (c <= 0.0 || dt < 0.0) return 1.0
        val pk = (CAF_KA / (CAF_KA - CAF_KE)) * (exp(-CAF_KE * dt) - exp(-CAF_KA * dt))
        val denom = 1.0 + CAF_SCALE * c * max(0.0, pk)
        return NumericSafety.clip(1.0 / denom, 1e-6, 1.0)
    }

    fun combinedCaffeineFactor(
        hoursAwake: Double,
        tWakeHour: Double,
        caffeineLogs: List<CaffeineLog>
    ): Double {
        if (caffeineLogs.isEmpty()) return 1.0
        var factor = 1.0
        for (log in caffeineLogs) {
            if (log.amountMg <= 0.0) continue
            val intakeHour = CircularTime.minutesToHours(log.intakeTimeMin)
            val intakeOffsetFromWake = CircularTime.mod24(intakeHour - tWakeHour)
            val elapsed = hoursAwake - intakeOffsetFromWake
            factor *= caffeineFactorGpd(elapsed, log.amountMg)
        }
        return NumericSafety.clip(factor, 1e-6, 1.0)
    }

    /** Generates 96 alertness curve points (every 15 minutes for 24h starting from tWakeHour). */
    fun generateAlertnessCurve(
        sWake: Double,
        tWakeHour: Double,
        phaseP: Double,
        caffeineLogs: List<CaffeineLog> = emptyList()
    ): List<AlertnessPoint> {
        val wakeHour = CircularTime.mod24(tWakeHour)
        return List(96) { idx ->
            val hoursAwake = idx * 0.25
            val tod = CircularTime.mod24(wakeHour + hoursAwake)
            val minuteOfDay = CircularTime.hoursToMinutes(tod)
            val kssRaw = computeKss(sWake, hoursAwake, tod, phaseP)
            val alertnessRaw = kssToAlertness(kssRaw)
            val cafFactor = combinedCaffeineFactor(hoursAwake, wakeHour, caffeineLogs)
            val kssEff = NumericSafety.clip(1.0 + (kssRaw - 1.0) * cafFactor, 1.0, 9.0)
            val alertnessEff = kssToAlertness(kssEff)
            AlertnessPoint(
                minuteOfDay = minuteOfDay,
                hoursAwake = hoursAwake,
                kssRaw = kssRaw,
                alertnessRaw = alertnessRaw,
                caffeineFactor = cafFactor,
                kssEffective = kssEff,
                alertnessEffective = alertnessEff
            )
        }
    }

    /** UMP wake segment update over deltaTHours >= 0. */
    fun umpWakeSegment(current: UmpState, deltaTHours: Double): UmpState {
        val dt = NumericSafety.requireFinite(deltaTHours, "deltaTHours").coerceAtLeast(0.0)
        val lNew = max(
            U_ASYMPTOTE - (U_ASYMPTOTE - current.l) * exp(-dt / TAU_LA),
            L_MIN
        )
        val sNew = U_ASYMPTOTE - (U_ASYMPTOTE - current.s) * exp(-dt / TAU_W)
        return UmpState(s = sNew, l = lNew)
    }

    /** UMP sleep segment update over deltaTHours >= 0 (uses pre-sleep L_0 in S_new). */
    fun umpSleepSegment(current: UmpState, deltaTHours: Double): UmpState {
        val dt = NumericSafety.requireFinite(deltaTHours, "deltaTHours").coerceAtLeast(0.0)
        val l0 = current.l
        val s0 = current.s
        val expLa = exp(-dt / TAU_LA)
        val expS = exp(-dt / TAU_S)

        val lNew = max(
            -2.0 * U_ASYMPTOTE + (2.0 * U_ASYMPTOTE + l0) * expLa,
            L_MIN
        )
        val sNew = -2.0 * U_ASYMPTOTE +
            (2.0 * U_ASYMPTOTE + s0) * expS +
            (2.0 * U_ASYMPTOTE + l0) * (TAU_LA / (TAU_LA - TAU_S)) * (expLa - expS)
        return UmpState(s = sNew, l = lNew)
    }

    /** Effective sleep debt D_t = max(0, clip(0.85 * D_{t-1} + (S_base - TST_t), 0, 15)). */
    fun updateEffectiveDebt(prevDebt: Double, sBase: Double, tstHours: Double): Double {
        val dPrev = NumericSafety.clip(prevDebt, 0.0, 15.0)
        val sb = NumericSafety.clip(sBase, SleepPreprocessingEngine.S_BASE_MIN, SleepPreprocessingEngine.S_BASE_MAX)
        val tst = NumericSafety.clip(tstHours, 0.0, 24.0)
        return max(0.0, NumericSafety.clip(0.85 * dPrev + (sb - tst), 0.0, 15.0))
    }

    /** Sleep pillar x_sleep in [0, 100]. */
    fun computeSleepPillar(sBase: Double, tstHours: Double, debtEff: Double, umpLNew: Double): Double {
        val sb = NumericSafety.clip(sBase, SleepPreprocessingEngine.S_BASE_MIN, SleepPreprocessingEngine.S_BASE_MAX)
        val tst = NumericSafety.clip(tstHours, 0.0, 24.0)
        val d = NumericSafety.clip(debtEff, 0.0, 15.0)
        val l = max(NumericSafety.requireFinite(umpLNew, "umpLNew"), L_MIN)

        val acutePenalty = 87.5 * max(0.0, (sb - tst) / sb)
        val debtPenalty = 6.5 * d
        val chronicPenalty = 0.12 * max(0.0, l + 22.0)
        return NumericSafety.clip(100.0 - acutePenalty - debtPenalty - chronicPenalty, 0.0, 100.0)
    }

    fun isBifurcation(continuousWakeHours: Double, tstHours: Double): Boolean {
        val wake = NumericSafety.safeFinite(continuousWakeHours, 0.0)
        val tst = NumericSafety.safeFinite(tstHours, 24.0)
        return wake > BIFURCATION_MAX_WAKE_HOURS || tst < BIFURCATION_MIN_TST_HOURS
    }

    /**
     * Propagates missing (unlogged) days neutrally (wake = 24 - S_base, sleep = S_base)
     * so D decays naturally by 0.85^gap and UMP/TPM stay bounded without NaN.
     */
    fun propagateMissingDays(state: UserState, missingDays: Int): UserState {
        if (missingDays <= 0) return state
        val sBase = SleepPreprocessingEngine.clampedSBase(state)
        val wakeDur = (24.0 - sBase).coerceAtLeast(0.0)
        var tpmSw = state.tpmS
        var ump = UmpState(state.umpS, state.umpL)
        var debt = state.debtEff
        repeat(missingDays) {
            val tpmSs = tpmWakeProcessS(tpmSw, wakeDur)
            tpmSw = tpmSleepRecovery(tpmSs, sBase)
            ump = umpWakeSegment(ump, wakeDur)
            ump = umpSleepSegment(ump, sBase)
            debt = updateEffectiveDebt(debt, sBase, sBase)
        }
        return state.copy(
            tpmS = tpmSw,
            umpS = ump.s,
            umpL = ump.l,
            debtEff = debt
        )
    }

    /**
     * Evaluates a full day transition: optional missing-day neutral propagation,
     * wake segment before sleep, sleep segment, debt, x_sleep, bifurcation, and 96-point curve.
     */
    fun evaluateDay(
        priorState: UserState,
        tstHours: Double,
        tWakeHour: Double,
        continuousWakeHours: Double? = null,
        missingDaysBefore: Int = 0,
        caffeineLogs: List<CaffeineLog> = emptyList()
    ): SleepDebtEvaluation {
        val stateAfterGap = propagateMissingDays(priorState, missingDaysBefore)
        val safeTst = NumericSafety.clip(tstHours, 0.0, 24.0)
        val wakeDuration = (continuousWakeHours ?: (24.0 - safeTst)).coerceIn(0.0, 72.0)

        // Advance TPM through prior wake and current night's sleep
        val tpmSs = tpmWakeProcessS(stateAfterGap.tpmS, wakeDuration)
        val tpmSw = tpmSleepRecovery(tpmSs, safeTst)

        // Advance UMP through prior wake and current night's sleep
        val umpAfterWake = umpWakeSegment(UmpState(stateAfterGap.umpS, stateAfterGap.umpL), wakeDuration)
        val umpAfterSleep = umpSleepSegment(umpAfterWake, safeTst)

        val sBase = SleepPreprocessingEngine.clampedSBase(stateAfterGap)
        val debt = updateEffectiveDebt(stateAfterGap.debtEff, sBase, safeTst)
        val xSleep = computeSleepPillar(sBase, safeTst, debt, umpAfterSleep.l)
        val bifurcation = isBifurcation(wakeDuration, safeTst)
        val phaseP = circadianPhaseP(stateAfterGap.msfSc)
        val curve = generateAlertnessCurve(tpmSw, tWakeHour, phaseP, caffeineLogs)

        return SleepDebtEvaluation(
            newTpmSw = tpmSw,
            newUmp = umpAfterSleep,
            newDebtEff = debt,
            xSleep = xSleep,
            bifurcation = bifurcation,
            alertnessCurve = curve
        )
    }
}
