package com.bioengine.core.engine

import com.bioengine.core.model.DailyLogRecord
import com.bioengine.core.model.SafetyFlag
import java.time.LocalDate

/**
 * F09: Safety Guardrails & Non-Diagnostic Clinical Hint Evaluator.
 * Never diagnoses medical conditions; surfaces behavioral guardrails and optional self-check references.
 */
object SafetyGuardrailEngine {
    const val DATA_DETOX_MIN_SCORE_VIEWS: Int = 6      // > 5 times/day
    const val DATA_DETOX_MIN_DAYS: Int = 15            // > 14 days
    const val HIGH_SOL_THRESHOLD_MIN: Int = 45

    const val CLINICAL_SOL_NIGHTS_PER_WEEK: Int = 3    // >= 3 nights/week
    const val CLINICAL_SOL_WEEKS: Int = 3              // for 3 consecutive weeks
    const val CLINICAL_HYPERSOMNIA_DAYS: Int = 14      // 14 consecutive days
    const val CLINICAL_MIN_TST_HOURS: Double = 7.5
    const val CLINICAL_MIN_KSS: Int = 7

    fun evaluate(
        todayIso: String,
        recentLogs: List<DailyLogRecord>,
        bifurcationActive: Boolean
    ): Set<SafetyFlag> {
        val flags = mutableSetOf<SafetyFlag>()
        if (bifurcationActive) {
            flags.add(SafetyFlag.BIFURCATION)
        }

        val byDate = recentLogs.associateBy { LocalDate.parse(it.dateIso) }
        val today = LocalDate.parse(todayIso)
        val todayLog = byDate[today]

        // 1. DATA_DETOX: scoreViewCount > 5 today AND sol_min >= 45 for > 14 days (>= 15 consecutive days)
        if (todayLog != null && todayLog.scoreViewCount >= DATA_DETOX_MIN_SCORE_VIEWS) {
            var streak = 0
            for (offset in 0 until DATA_DETOX_MIN_DAYS) {
                val log = byDate[today.minusDays(offset.toLong())]
                if (log != null && log.solMin >= HIGH_SOL_THRESHOLD_MIN) {
                    streak++
                } else {
                    break
                }
            }
            if (streak >= DATA_DETOX_MIN_DAYS) {
                flags.add(SafetyFlag.DATA_DETOX)
            }
        }

        // 2. CLINICAL_HINT Condition A: sol_min >= 45 on >= 3 nights/week across 3 consecutive weeks
        val weekCounts = IntArray(CLINICAL_SOL_WEEKS)
        for (weekIdx in 0 until CLINICAL_SOL_WEEKS) {
            var count = 0
            for (dayInWeek in 0 until 7) {
                val offset = (weekIdx * 7 + dayInWeek).toLong()
                val log = byDate[today.minusDays(offset)]
                if (log != null && log.solMin >= HIGH_SOL_THRESHOLD_MIN) {
                    count++
                }
            }
            weekCounts[weekIdx] = count
        }
        val persistentInsomniaPattern = weekCounts.all { it >= CLINICAL_SOL_NIGHTS_PER_WEEK }

        // 3. CLINICAL_HINT Condition B: TST >= 7.5h consistently for 14 days AND kss_morning >= 7 continuously
        var persistentSleepinessDays = 0
        for (offset in 0 until CLINICAL_HYPERSOMNIA_DAYS) {
            val log = byDate[today.minusDays(offset.toLong())]
            if (log != null &&
                log.tstHours >= CLINICAL_MIN_TST_HOURS &&
                log.kssMorning >= CLINICAL_MIN_KSS
            ) {
                persistentSleepinessDays++
            } else {
                break
            }
        }
        val persistentSleepinessPattern = persistentSleepinessDays >= CLINICAL_HYPERSOMNIA_DAYS

        if (persistentInsomniaPattern || persistentSleepinessPattern) {
            flags.add(SafetyFlag.CLINICAL_HINT)
        }

        return flags
    }
}
