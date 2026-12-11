package com.bioengine.core.math

import com.bioengine.core.model.ExerciseLog
import com.bioengine.core.model.ScheduleBlock
import com.bioengine.core.model.ScheduleBlockType
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

data class AnchorScheduleTimes(
    val tWakeHour: Double,
    val tBedHour: Double
)

data class LeotaPenaltyResult(
    val sNorm: Double,
    val bMinHours: Double,
    val deltaTHours: Double,
    val deltaSolMinutes: Double
)

data class ExerciseEvaluationResult(
    val totalLoad: Double,
    val xBase: Double,
    val maxDeltaSolMinutes: Double,
    val rpeMax: Double,
    val xExer: Double
)

/**
 * Module E (F06): 24h Circadian Scheduler, Deep Work Block Scaling & Exercise Session-RPE (Leota 2025).
 */
object ScheduleAndExerciseEngine {

    fun anchorTimes(msfSc: Double, sBase: Double): AnchorScheduleTimes {
        val msf = CircularTime.mod24(msfSc)
        val sb = NumericSafety.clip(sBase, SleepPreprocessingEngine.S_BASE_MIN, SleepPreprocessingEngine.S_BASE_MAX)
        return AnchorScheduleTimes(
            tWakeHour = CircularTime.mod24(msf + 0.5 * sb),
            tBedHour = CircularTime.mod24(msf - 0.5 * sb)
        )
    }

    /** Deep Work block length L_DW(D_t) in [35, 90] minutes. */
    fun deepWorkBlockMinutes(debtEffHours: Double): Double {
        val d = NumericSafety.clip(debtEffHours, 0.0, 15.0)
        return NumericSafety.clip(90.0 * exp(-0.10 * d), 35.0, 90.0)
    }

    /** Deep Work break length B_DW(D_t) in [15, 25] minutes. */
    fun deepWorkBreakMinutes(debtEffHours: Double): Double {
        val d = NumericSafety.clip(debtEffHours, 0.0, 15.0)
        return NumericSafety.clip(15.0 + 1.5 * d, 15.0, 25.0)
    }

    /** Maximum recommended exercise RPE cap RPE_max(D_t) in [5.0, 9.5]. */
    fun rpeMax(debtEffHours: Double): Double {
        val d = NumericSafety.clip(debtEffHours, 0.0, 15.0)
        return NumericSafety.clip(10.0 * (1.0 - 0.055 * d), 5.0, 9.5)
    }

    /** Maps Session-RPE (1..10) to normalized strain S_norm. */
    fun rpeToSNorm(rpe: Int): Double = when (rpe.coerceIn(1, 10)) {
        in 1..3 -> 0.25
        in 4..6 -> 0.50
        in 7..8 -> 0.75
        else -> 1.00
    }

    /** Minimum pre-sleep buffer B_min = 1.0 + 3.0 * S_norm^1.5 (hours). */
    fun minBufferBeforeBedHours(rpe: Int): Double {
        val sNorm = rpeToSNorm(rpe)
        return 1.0 + 3.0 * sNorm.pow(1.5)
    }

    /** Computes hours between exercise end and habitual bedtime, handling midnight wrap safely. */
    fun hoursBeforeBed(tBedHabHour: Double, tExEndHour: Double): Double {
        val rawDiff = CircularTime.mod24(tBedHabHour - tExEndHour)
        // If exercise ended within 4h AFTER habitual bedtime, rawDiff is in (20, 24) -> treat as 0h buffer
        return if (rawDiff > 20.0) 0.0 else rawDiff
    }

    /** Evaluates Leota (2025) late-evening exercise sleep onset latency penalty ΔSOL (minutes). */
    fun evaluateLeotaPenalty(rpe: Int, deltaTHours: Double): LeotaPenaltyResult {
        val sNorm = rpeToSNorm(rpe)
        val bMin = 1.0 + 3.0 * sNorm.pow(1.5)
        val dt = NumericSafety.requireFinite(deltaTHours, "deltaTHours").coerceAtLeast(0.0)
        val gap = max(0.0, 4.0 - dt)
        val deltaSol = 21.75 * sNorm.pow(1.5) * gap.pow(0.727)
        return LeotaPenaltyResult(
            sNorm = sNorm,
            bMinHours = bMin,
            deltaTHours = dt,
            deltaSolMinutes = deltaSol
        )
    }

    /** Computes Exercise pillar x_exer in [0, 100] from zero, one, or multiple exercise logs. */
    fun evaluateExerciseDay(
        exerciseLogs: List<ExerciseLog>,
        tBedHabHour: Double,
        debtEffHours: Double
    ): ExerciseEvaluationResult {
        val d = NumericSafety.clip(debtEffHours, 0.0, 15.0)
        val capRpe = rpeMax(d)

        val validLogs = exerciseLogs.filter { it.durationMin > 0 }
        val totalLoad = validLogs.sumOf { it.durationMin.toDouble() * it.rpe.coerceIn(1, 10).toDouble() }

        val xBase = when {
            totalLoad >= 120.0 -> 85.0 + 15.0 * min(1.0, (totalLoad - 120.0) / 280.0)
            d >= 4.0 -> 80.0
            else -> 65.0
        }

        var maxDeltaSol = 0.0
        var maxRpe = 0.0
        for (log in validLogs) {
            val rpe = log.rpe.coerceIn(1, 10)
            val exEndHour = CircularTime.minutesToHours(log.endTimeMin)
            val dt = hoursBeforeBed(tBedHabHour, exEndHour)
            val leota = evaluateLeotaPenalty(rpe, dt)
            if (leota.deltaSolMinutes > maxDeltaSol) {
                maxDeltaSol = leota.deltaSolMinutes
            }
            if (rpe > maxRpe) {
                maxRpe = rpe.toDouble()
            }
        }

        val overRpePenalty = 12.0 * max(0.0, maxRpe - capRpe)
        val xExer = NumericSafety.clip(xBase - 0.8 * maxDeltaSol - overRpePenalty, 0.0, 100.0)

        return ExerciseEvaluationResult(
            totalLoad = totalLoad,
            xBase = xBase,
            maxDeltaSolMinutes = maxDeltaSol,
            rpeMax = capRpe,
            xExer = xExer
        )
    }

    /** Generates the 6 canonical circadian 24h schedule blocks anchored on MSF_sc and S_base. */
    fun buildDailyScheduleBlocks(
        msfSc: Double,
        sBase: Double,
        debtEffHours: Double,
        plannedExerciseRpe: Int? = null
    ): List<ScheduleBlock> {
        val anchors = anchorTimes(msfSc, sBase)
        val tWake = anchors.tWakeHour
        val tBed = anchors.tBedHour
        val wakeSpan = CircularTime.mod24(tBed - tWake) // 24 - S_base in [14.5, 17.5]

        val rpeRef = (plannedExerciseRpe ?: rpeMax(debtEffHours).roundToInt()).coerceIn(1, 10)
        val bMin = minBufferBeforeBedHours(rpeRef)
        val physEndRel = max(8.5, wakeSpan - bMin)
        val offPeakEndRel = max(9.0, wakeSpan - 2.0)

        val lDw = deepWorkBlockMinutes(debtEffHours).roundToInt()
        val bDw = deepWorkBreakMinutes(debtEffHours).roundToInt()
        val capRpe = rpeMax(debtEffHours)

        return listOf(
            ScheduleBlock(
                type = ScheduleBlockType.MORNING_LIGHT,
                title = "Khởi động & Ánh sáng tự nhiên",
                description = "Đón ánh sáng sớm để neo đồng hồ sinh học và xóa quán tính ngủ.",
                startHour = tWake,
                endHour = CircularTime.mod24(tWake + 1.5)
            ),
            ScheduleBlock(
                type = ScheduleBlockType.PEAK_1_ANALYTICAL,
                title = "Peak 1 — Deep Work Phân tích",
                description = "Khung tập trung sâu nhất: làm theo khối %dp, nghỉ %dp.".format(lDw, bDw),
                startHour = CircularTime.mod24(tWake + 2.0),
                endHour = CircularTime.mod24(tWake + 5.0)
            ),
            ScheduleBlock(
                type = ScheduleBlockType.CIRCADIAN_DIP,
                title = "Vùng trũng sinh học (Shallow Work / Nap)",
                description = "Ưu tiên việc hành chính nhẹ, đi bộ sau ăn hoặc chợp mắt nếu cần.",
                startHour = CircularTime.mod24(tWake + 6.5),
                endHour = CircularTime.mod24(tWake + 8.5)
            ),
            ScheduleBlock(
                type = ScheduleBlockType.PHYSICAL_PEAK,
                title = "Peak Thể chất — Vận động",
                description = "Sức mạnh cơ đạt đỉnh cuối chiều. Trần cường độ hôm nay: RPE ≤ %.1f (kết thúc trước giờ ngủ ≥ %.1fh).".format(capRpe, bMin),
                startHour = CircularTime.mod24(tWake + 8.5),
                endHour = CircularTime.mod24(tWake + physEndRel)
            ),
            ScheduleBlock(
                type = ScheduleBlockType.OFF_PEAK_CREATIVE,
                title = "Off-Peak — Sáng tạo & Ôn nhẹ",
                description = "Phù hợp tư duy mở, brainstorming, tổng hợp kiến thức nhẹ.",
                startHour = CircularTime.mod24(tWake + 9.0),
                endHour = CircularTime.mod24(tWake + offPeakEndRel)
            ),
            ScheduleBlock(
                type = ScheduleBlockType.WIND_DOWN,
                title = "Wind-down — Hạ nhiệt trước ngủ",
                description = "Giảm độ sáng màn hình, bật lọc ánh sáng ấm và tránh tác nhân kích thích.",
                startHour = CircularTime.mod24(tBed - 2.0),
                endHour = tBed
            )
        )
    }
}
