package com.bioengine.core.math

import com.bioengine.core.model.AlertnessPoint
import com.bioengine.core.model.NapPlan
import com.bioengine.core.model.RecoveryNight
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Module D (F05): 7-Night Constrained Recovery Sleep Optimizer (Block Projected Coordinate Descent)
 * and Strategic Nap Planner.
 */
object RecoverySleepOptimizer {
    const val HORIZON_NIGHTS: Int = 7
    const val ETA: Double = 0.70
    const val A_MAX: Double = 1.50
    const val W_MAX: Double = 0.75
    const val SUM_MAX: Double = 1.75
    const val COORDINATE_DESCENT_ITERATIONS: Int = 30

    const val WEIGHT_DEBT_STAGE: Double = 2.5
    const val WEIGHT_DEBT_TERMINAL: Double = 10.0
    const val WEIGHT_WAKE_DELAY: Double = 15.0
    const val WEIGHT_BED_ADVANCE: Double = 2.0
    const val WEIGHT_MIDPOINT_SHIFT: Double = 4.0

    /**
     * Exact optimal split (a_k, w_k) for a fixed total extension s_k = a_k + w_k in [0, 1.75].
     * Minimizes 15 w^2 + 2 a^2 + 4((w - a)/2)^2 = 21 w^2 - 8 s w + 3 s^2 subject to box constraints.
     */
    internal fun optimalSplitForTotal(s: Double): Pair<Double, Double> {
        val clampedS = NumericSafety.clip(s, 0.0, SUM_MAX)
        val wMin = max(0.0, clampedS - A_MAX)
        val wMax = min(W_MAX, clampedS)
        val wUnconstrained = (4.0 / 21.0) * clampedS
        val w = NumericSafety.clip(wUnconstrained, wMin, wMax)
        val a = clampedS - w
        return a to w
    }

    /** Evaluates the exact objective J(a, w) from Module D. */
    fun evaluateObjective(d0: Double, a: DoubleArray, w: DoubleArray): Double {
        var d = NumericSafety.clip(d0, 0.0, 15.0)
        var cost = 0.0
        for (k in 0 until HORIZON_NIGHTS) {
            d = max(0.0, d - ETA * (a[k] + w[k]))
            val midShift = (w[k] - a[k]) / 2.0
            cost += WEIGHT_DEBT_STAGE * d * d +
                WEIGHT_WAKE_DELAY * w[k] * w[k] +
                WEIGHT_BED_ADVANCE * a[k] * a[k] +
                WEIGHT_MIDPOINT_SHIFT * midShift * midShift
        }
        cost += WEIGHT_DEBT_TERMINAL * d * d
        return cost
    }

    /**
     * Computes the optimal 7-night recovery schedule using 30 iterations of
     * Block Projected Coordinate Descent on the 7 night-pairs (a_k, w_k).
     */
    fun optimize7Nights(
        initialDebtHours: Double,
        baseBedHour: Double,
        baseWakeHour: Double
    ): List<RecoveryNight> {
        val d0 = NumericSafety.clip(initialDebtHours, 0.0, 15.0)
        val baseBed = CircularTime.mod24(baseBedHour)
        val baseWake = CircularTime.mod24(baseWakeHour)

        val a = DoubleArray(HORIZON_NIGHTS)
        val w = DoubleArray(HORIZON_NIGHTS)
        val s = DoubleArray(HORIZON_NIGHTS)

        if (d0 > 1e-9) {
            for (iter in 0 until COORDINATE_DESCENT_ITERATIONS) {
                for (k in 0 until HORIZON_NIGHTS) {
                    val bestS = goldenSectionMinimize(0.0, SUM_MAX) { candidateS ->
                        val (candA, candW) = optimalSplitForTotal(candidateS)
                        val oldA = a[k]
                        val oldW = w[k]
                        a[k] = candA
                        w[k] = candW
                        val value = evaluateObjective(d0, a, w)
                        a[k] = oldA
                        w[k] = oldW
                        value
                    }
                    s[k] = bestS
                    val (optA, optW) = optimalSplitForTotal(bestS)
                    a[k] = optA
                    w[k] = optW
                }
            }
        }

        var currentDebt = d0
        return List(HORIZON_NIGHTS) { idx ->
            val ak = a[idx]
            val wk = w[idx]
            currentDebt = max(0.0, currentDebt - ETA * (ak + wk))
            RecoveryNight(
                nightIndex = idx + 1,
                advanceBedHours = ak,
                delayWakeHours = wk,
                targetBedHour = CircularTime.mod24(baseBed - ak),
                targetWakeHour = CircularTime.mod24(baseWake + wk),
                projectedDebtHours = currentDebt
            )
        }
    }

    /**
     * Strategic Nap Planner:
     * Enabled when D_t >= 2.0h OR predicted KSS at (T_wake + 7h) >= 6.0.
     * Window: [T_wake + 6.5h, min(T_wake + 8.5h, t_bed_1 - 7.0h)].
     * Duration: 20 min default; 90 min ONLY when D_t >= 5.0h AND isFreeDay == true.
     */
    fun planStrategicNap(
        debtEffHours: Double,
        predictedKssAtWakePlus7h: Double,
        baseWakeHour: Double,
        night1BedHour: Double,
        isFreeDay: Boolean
    ): NapPlan? {
        val debt = NumericSafety.clip(debtEffHours, 0.0, 15.0)
        val kss7 = NumericSafety.safeClip(predictedKssAtWakePlus7h, 1.0, 9.0, 1.0)

        val triggeredByDebt = debt >= 2.0
        val triggeredByKss = kss7 >= 6.0
        if (!triggeredByDebt && !triggeredByKss) {
            return null
        }

        val wake = CircularTime.mod24(baseWakeHour)
        val bed1 = CircularTime.mod24(night1BedHour)
        val startRel = 6.5
        val bed1Rel = CircularTime.mod24(bed1 - wake)
        val endRel = min(8.5, bed1Rel - 7.0)

        if (endRel < startRel) {
            return null
        }

        val durationMin = if (debt >= 5.0 && isFreeDay) 90 else 20
        val reason = when {
            durationMin == 90 ->
                "Nợ ngủ cao (%.1fh) vào ngày nghỉ: một chu kỳ ngủ trưa 90 phút giúp giảm áp lực ngủ mà vẫn giữ giờ ngủ tối.".format(debt)
            triggeredByDebt && triggeredByKss ->
                "Nợ ngủ %.1fh và vùng trũng tỉnh táo đầu chiều cao: chợp mắt 20 phút giúp phục hồi tập trung buổi chiều.".format(debt)
            triggeredByDebt ->
                "Nợ ngủ tích lũy %.1fh: chợp mắt ngắn 20 phút giúp bù tỉnh táo mà không gây quán tính ngủ.".format(debt)
            else ->
                "Dự báo buồn ngủ cao ở mốc +7h sau dậy (KSS %.1f): chợp mắt 20 phút giúp vượt vùng trũng sinh học.".format(kss7)
        }

        return NapPlan(
            startHour = CircularTime.mod24(wake + startRel),
            endHour = CircularTime.mod24(wake + endRel),
            durationMin = durationMin,
            reason = reason
        )
    }

    /** Convenience helper to extract predicted KSS at T_wake + 7.0h from a 96-point alertness curve. */
    fun extractKssAtWakePlus7h(alertnessCurve: List<AlertnessPoint>): Double {
        if (alertnessCurve.isEmpty()) return 1.0
        // 7.0h / 0.25h = index 28
        val point = alertnessCurve.minByOrNull { kotlin.math.abs(it.hoursAwake - 7.0) }
        return point?.kssRaw ?: 1.0
    }

    private inline fun goldenSectionMinimize(
        loInit: Double,
        hiInit: Double,
        steps: Int = 50,
        f: (Double) -> Double
    ): Double {
        val phi = (sqrt(5.0) - 1.0) / 2.0
        var lo = loInit
        var hi = hiInit
        var c = hi - phi * (hi - lo)
        var d = lo + phi * (hi - lo)
        var fc = f(c)
        var fd = f(d)
        repeat(steps) {
            if (fc < fd) {
                hi = d
                d = c
                fd = fc
                c = hi - phi * (hi - lo)
                fc = f(c)
            } else {
                lo = c
                c = d
                fc = fd
                d = lo + phi * (hi - lo)
                fd = f(d)
            }
        }
        val mid = 0.5 * (lo + hi)
        val fLo = f(loInit)
        val fHi = f(hiInit)
        val fMid = f(mid)
        return when {
            fLo <= fMid && fLo <= fHi -> loInit
            fHi <= fMid && fHi <= fLo -> hiInit
            else -> mid
        }
    }
}
