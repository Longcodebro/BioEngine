package com.bioengine.core.math

import java.time.LocalDate
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

data class SleepDayEntry(
    val dateIso: String,
    val tSleepHour: Double,
    val tstHours: Double,
    val isFreeDay: Boolean
)

data class CircadianRegularityResult(
    val sri: Double,
    val msw: Double?,
    val msf: Double?,
    val msfSc: Double,
    val sjl: Double,
    val cAlign: Double,
    val circadianPhaseP: Double,
    val validSriPairs: Int,
    val msfScUpdated: Boolean
)

/**
 * Module C (F04): Sleep Regularity Index (SRI), Chronotype (MSF_sc), Social Jetlag (SJL) & C_align.
 */
object CircadianRegularityEngine {
    const val MINUTES_PER_DAY: Int = 1440
    const val COLD_START_SRI_FALLBACK: Double = 85.0

    /** Rasterizes a single night's sleep onto a 1440-minute binary array (handles midnight wrap). */
    fun rasterizeSleepDay(tSleepHour: Double, tstHours: Double): BooleanArray {
        val arr = BooleanArray(MINUTES_PER_DAY)
        val startMin = CircularTime.hoursToMinutes(tSleepHour)
        val durMin = (NumericSafety.clip(tstHours, 0.0, 24.0) * 60.0).roundToInt().coerceIn(0, MINUTES_PER_DAY)
        for (offset in 0 until durMin) {
            arr[CircularTime.mod1440(startMin + offset)] = true
        }
        return arr
    }

    fun evaluate(
        entries: List<SleepDayEntry>,
        fallbackMsfSc: Double = 3.5
    ): CircadianRegularityResult {
        val sorted = entries.sortedBy { LocalDate.parse(it.dateIso) }
        val rasters = sorted.map { rasterizeSleepDay(it.tSleepHour, it.tstHours) }

        var validPairs = 0
        var totalMatches = 0L
        for (i in 0 until sorted.size - 1) {
            val d1 = LocalDate.parse(sorted[i].dateIso)
            val d2 = LocalDate.parse(sorted[i + 1].dateIso)
            if (d2 == d1.plusDays(1)) {
                validPairs++
                val r1 = rasters[i]
                val r2 = rasters[i + 1]
                for (m in 0 until MINUTES_PER_DAY) {
                    if (r1[m] == r2[m]) {
                        totalMatches++
                    }
                }
            }
        }

        val sri = if (validPairs == 0) {
            COLD_START_SRI_FALLBACK
        } else {
            val raw = -100.0 + (200.0 / (MINUTES_PER_DAY.toDouble() * validPairs.toDouble())) * totalMatches.toDouble()
            NumericSafety.clip(raw, -100.0, 100.0)
        }

        val workDays = sorted.filter { !it.isFreeDay }
        val freeDays = sorted.filter { it.isFreeDay }

        val msw: Double?
        val msf: Double?
        val msfSc: Double
        val sjl: Double
        val msfScUpdated: Boolean

        if (workDays.isNotEmpty() && freeDays.isNotEmpty()) {
            val soW = CircularTime.circularMeanHours(workDays.map { it.tSleepHour })
            val sdW = workDays.map { NumericSafety.clip(it.tstHours, 0.0, 24.0) }.average()
            val soF = CircularTime.circularMeanHours(freeDays.map { it.tSleepHour })
            val sdF = freeDays.map { NumericSafety.clip(it.tstHours, 0.0, 24.0) }.average()

            val totalCount = (workDays.size + freeDays.size).toDouble()
            val wd = 7.0 * (workDays.size.toDouble() / totalCount)
            val sdWeek = (sdW * wd + sdF * (7.0 - wd)) / 7.0

            val computedMsw = CircularTime.mod24(soW + sdW / 2.0)
            val computedMsf = CircularTime.mod24(soF + sdF / 2.0)
            val computedMsfSc = if (sdF <= sdW) {
                computedMsf
            } else {
                CircularTime.mod24(computedMsf - (sdF - sdWeek) / 2.0)
            }
            val computedSjl = CircularTime.dCirc(computedMsf, computedMsw)

            msw = computedMsw
            msf = computedMsf
            msfSc = computedMsfSc
            sjl = computedSjl
            msfScUpdated = true
        } else {
            msw = null
            msf = null
            msfSc = CircularTime.mod24(fallbackMsfSc)
            sjl = 0.0
            msfScUpdated = false
        }

        val sriClipped = NumericSafety.clip(sri, 0.0, 100.0)
        val sjlTerm = 100.0 * exp(-0.35 * max(0.0, sjl - 0.5).pow(1.5))
        val cAlign = NumericSafety.clip(min(sriClipped, sjlTerm), 0.0, 100.0)
        val phaseP = AlertnessAndDebtEngine.circadianPhaseP(msfSc)

        return CircadianRegularityResult(
            sri = sri,
            msw = msw,
            msf = msf,
            msfSc = msfSc,
            sjl = sjl,
            cAlign = cAlign,
            circadianPhaseP = phaseP,
            validSriPairs = validPairs,
            msfScUpdated = msfScUpdated
        )
    }
}
