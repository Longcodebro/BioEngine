package com.bioengine.core.engine

import com.bioengine.core.math.CircularTime
import com.bioengine.core.math.NumericSafety
import com.bioengine.core.model.DailyOutput
import com.bioengine.core.model.FixedNotificationSlotType
import com.bioengine.core.model.JitaiDecision
import com.bioengine.core.model.JitaiTriggerType
import com.bioengine.core.model.SafetyFlag
import com.bioengine.core.model.ScheduleBlockType
import com.bioengine.core.model.ScheduledNotification
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * F08: Fixed 3-Slot Daily Notifications + Real-time JITAI Engine with Notification Fatigue X_t.
 */
object JitaiNotificationEngine {
    const val FATIGUE_DECAY: Double = 0.95
    const val FATIGUE_PAUSE_THRESHOLD: Double = 2.5
    const val MAX_JITAI_PER_DAY: Int = 2
    const val BEDTIME_ENCROACHMENT_DELAY_MIN: Int = 15
    const val BEDTIME_ENCROACHMENT_LEISURE_MIN: Int = 10
    const val SEDENTARY_SCREEN_ON_MIN: Int = 60

    /**
     * Builds the 3 fixed daily notification slots (exempt from JITAI daily cap and X_t).
     * Respects DATA_DETOX by hiding numeric DRS in the morning slot.
     */
    fun buildFixedSlots(
        output: DailyOutput,
        baseWakeHour: Double,
        targetBedHour: Double
    ): List<ScheduledNotification> {
        val wakeMin = CircularTime.hoursToMinutes(baseWakeHour)
        val night1BedHour = output.recoveryPlan.firstOrNull()?.targetBedHour ?: targetBedHour
        val night1BedMin = CircularTime.hoursToMinutes(night1BedHour)

        val peak1 = output.scheduleBlocks.firstOrNull { it.type == ScheduleBlockType.PEAK_1_ANALYTICAL }
        val peak1Range = if (peak1 != null) {
            "${CircularTime.formatHoursAsHm(peak1.startHour)}–${CircularTime.formatHoursAsHm(peak1.endHour)}"
        } else {
            "${CircularTime.formatHoursAsHm(baseWakeHour + 2.0)}–${CircularTime.formatHoursAsHm(baseWakeHour + 5.0)}"
        }
        val lDwMin = output.lDwMin.roundToInt()

        val isDetox = SafetyFlag.DATA_DETOX in output.safetyFlags
        val morningBody = if (isDetox) {
            "Khung tập trung sâu Peak 1 hôm nay: $peak1Range. Gợi ý làm theo khối ${lDwMin}p để bảo toàn năng lượng."
        } else {
            val drsRounded = output.drsScore.roundToInt()
            "Chỉ số sẵn sàng DRS: $drsRounded/100 • Peak 1: $peak1Range • Khối Deep Work: ${lDwMin}p."
        }

        val afternoonBody = if (output.napPlan != null) {
            val nap = output.napPlan
            val napWindow = "${CircularTime.formatHoursAsHm(nap.startHour)}–${CircularTime.formatHoursAsHm(nap.endHour)}"
            "Đi bộ nhẹ 10–15p sau ăn. Bạn đủ điều kiện chợp mắt ${nap.durationMin}p trong khung $napWindow để phục hồi tỉnh táo."
        } else {
            "Đi bộ nhẹ 10–15p sau ăn giúp ổn định đường huyết và giảm buồn ngủ đầu chiều."
        }

        val eveningBody = "Giờ lên giường mục tiêu tối nay: ${CircularTime.formatHoursAsHm(night1BedHour)}. " +
            "Hãy giảm độ sáng màn hình và bật lọc ánh sáng ấm để melatonin tiết tự nhiên."

        return listOf(
            ScheduledNotification(
                slotType = FixedNotificationSlotType.MORNING_SUMMARY,
                triggerMinuteOfDay = CircularTime.mod1440(wakeMin + 30),
                title = "Nhịp sinh học sáng nay",
                body = morningBody
            ),
            ScheduledNotification(
                slotType = FixedNotificationSlotType.AFTERNOON_WALK_NAP,
                triggerMinuteOfDay = CircularTime.mod1440(wakeMin + 360),
                title = "Nhịp hồi phục đầu chiều",
                body = afternoonBody
            ),
            ScheduledNotification(
                slotType = FixedNotificationSlotType.EVENING_WIND_DOWN,
                triggerMinuteOfDay = CircularTime.mod1440(night1BedMin - 90),
                title = "Chuẩn bị hạ nhiệt trước ngủ",
                body = eveningBody
            )
        )
    }

    /**
     * Decays notification fatigue X_t = 0.95^(elapsedHours) * X_{t-1}.
     * At elapsedHours = 1.0, exact match to X_t = 0.95 * X_{t-1} + I_{E_t}.
     */
    fun decayFatigue(prevFatigueX: Double, elapsedHours: Double): Double {
        val xPrev = NumericSafety.safeFinite(prevFatigueX, 0.0).coerceAtLeast(0.0)
        val dt = NumericSafety.safeFinite(elapsedHours, 0.0).coerceAtLeast(0.0)
        return xPrev * FATIGUE_DECAY.pow(dt)
    }

    /**
     * Evaluates real-time JITAI triggers while enforcing:
     * - Deep Work suppression
     * - Max 2 JITAI alerts per day
     * - Fatigue pause when X_t > 2.5
     */
    fun evaluateJitai(
        prevFatigueX: Double,
        elapsedHoursSinceLastEval: Double,
        jitaiSentToday: Int,
        isInDeepWorkSession: Boolean,
        currentMinuteOfDay: Int,
        targetBedMinuteOfDay: Int,
        continuousLeisureMin: Int,
        continuousScreenOnMin: Int
    ): JitaiDecision {
        val decayedX = decayFatigue(prevFatigueX, elapsedHoursSinceLastEval)

        if (isInDeepWorkSession) {
            return JitaiDecision(
                shouldNotify = false,
                suppressedReason = "DEEP_WORK_ACTIVE",
                updatedFatigueX = decayedX
            )
        }
        if (jitaiSentToday >= MAX_JITAI_PER_DAY) {
            return JitaiDecision(
                shouldNotify = false,
                suppressedReason = "DAILY_CAP_REACHED",
                updatedFatigueX = decayedX
            )
        }
        if (decayedX > FATIGUE_PAUSE_THRESHOLD) {
            return JitaiDecision(
                shouldNotify = false,
                suppressedReason = "FATIGUE_THRESHOLD",
                updatedFatigueX = decayedX
            )
        }

        // Trigger 1: Bedtime encroachment (t > t_bed_target + 15m AND leisure > 10m)
        val minutesPastBed = CircularTime.signedDeltaMinutes(currentMinuteOfDay, targetBedMinuteOfDay)
        if (minutesPastBed > BEDTIME_ENCROACHMENT_DELAY_MIN &&
            continuousLeisureMin > BEDTIME_ENCROACHMENT_LEISURE_MIN
        ) {
            return JitaiDecision(
                shouldNotify = true,
                triggerType = JitaiTriggerType.BEDTIME_ENCROACHMENT,
                title = "Bảo vệ giấc ngủ sâu tối nay",
                body = "Thức muộn thêm 30 phút sẽ thu hẹp đỉnh tập trung sâu sáng mai. Hãy đặt máy xuống để cơ thể vào giấc dễ hơn.",
                updatedFatigueX = decayedX + 1.0
            )
        }

        // Trigger 2: Sedentary screen-on > 60m outside Deep Work
        if (continuousScreenOnMin > SEDENTARY_SCREEN_ON_MIN) {
            return JitaiDecision(
                shouldNotify = true,
                triggerType = JitaiTriggerType.SEDENTARY_SCREEN,
                title = "Tái tạo tuần hoàn & thị giác",
                body = "Màn hình đã bật liên tục hơn 60 phút. Đứng dậy đi lại 3–5 phút và nhìn xa giúp giảm mỏi mắt và duy trì tỉnh táo.",
                updatedFatigueX = decayedX + 1.0
            )
        }

        return JitaiDecision(
            shouldNotify = false,
            suppressedReason = "NO_TRIGGER",
            updatedFatigueX = decayedX
        )
    }
}
