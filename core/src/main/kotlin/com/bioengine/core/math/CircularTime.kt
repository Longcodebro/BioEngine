package com.bioengine.core.math

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

object CircularTime {
    const val HOURS_PER_DAY: Double = 24.0
    const val MINUTES_PER_DAY: Int = 1440

    /** Mathematical positive modulo into [0.0, 24.0), avoiding -0.0 and NaN. */
    fun mod24(hours: Double): Double {
        val safe = NumericSafety.requireFinite(hours, "hours")
        val r = ((safe % HOURS_PER_DAY) + HOURS_PER_DAY) % HOURS_PER_DAY
        return if (r == 0.0 || r >= HOURS_PER_DAY) 0.0 else r
    }

    /** Mathematical positive modulo into [0, 1440). */
    fun mod1440(minutes: Int): Int {
        return ((minutes % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
    }

    fun minutesToHours(minutes: Int): Double = mod1440(minutes) / 60.0

    fun hoursToMinutes(hours: Double): Int = mod1440((mod24(hours) * 60.0).roundToInt())

    /** Circular distance on 24h clock: min(|a - b|, 24 - |a - b|) in [0.0, 12.0]. */
    fun dCirc(aHours: Double, bHours: Double): Double {
        val a = mod24(aHours)
        val b = mod24(bHours)
        val diff = abs(a - b)
        return min(diff, HOURS_PER_DAY - diff)
    }

    /**
     * Signed shortest difference (t1 - t2) on the 24h circle in (-12.0, +12.0].
     * Example: signedDeltaHours(0.25, 23.5) == +0.75 (00:15 is 45 min after 23:30).
     */
    fun signedDeltaHours(t1Hours: Double, t2Hours: Double): Double {
        val delta = mod24(t1Hours - t2Hours)
        return if (delta > 12.0) delta - HOURS_PER_DAY else delta
    }

    /**
     * Signed shortest difference (m1 - m2) in minutes in (-720, +720].
     * Example: signedDeltaMinutes(15, 1410) == +45 (00:15 is 45 min after 23:30).
     */
    fun signedDeltaMinutes(m1: Int, m2: Int): Int {
        val delta = mod1440(m1 - m2)
        return if (delta > 720) delta - MINUTES_PER_DAY else delta
    }

    /**
     * Trigonometric circular mean on the 24h clock.
     * Prevents arithmetic wrap errors (e.g. mean(23:30, 00:30) == 00:00, not 12:00).
     */
    fun circularMeanHours(hoursList: List<Double>): Double {
        require(hoursList.isNotEmpty()) { "Cannot compute circular mean of an empty list." }
        var sumSin = 0.0
        var sumCos = 0.0
        val scale = (2.0 * PI) / HOURS_PER_DAY
        for (h in hoursList) {
            val angle = mod24(h) * scale
            sumSin += sin(angle)
            sumCos += cos(angle)
        }
        val meanAngle = atan2(sumSin, sumCos)
        return mod24((meanAngle * HOURS_PER_DAY) / (2.0 * PI))
    }

    fun formatMinutesAsHm(minutes: Int): String {
        val norm = mod1440(minutes)
        val h = norm / 60
        val m = norm % 60
        return "%02d:%02d".format(h, m)
    }

    fun formatHoursAsHm(hours: Double): String = formatMinutesAsHm(hoursToMinutes(hours))
}
