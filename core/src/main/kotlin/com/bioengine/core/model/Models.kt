package com.bioengine.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class DeepWorkType {
    ANALYTICAL,
    CREATIVE
}

@Serializable
enum class SafetyFlag {
    BIFURCATION,
    DATA_DETOX,
    CLINICAL_HINT
}

@Serializable
enum class ScheduleBlockType {
    MORNING_LIGHT,
    PEAK_1_ANALYTICAL,
    CIRCADIAN_DIP,
    PHYSICAL_PEAK,
    OFF_PEAK_CREATIVE,
    WIND_DOWN
}

@Serializable
enum class FixedNotificationSlotType {
    MORNING_SUMMARY,
    AFTERNOON_WALK_NAP,
    EVENING_WIND_DOWN
}

@Serializable
enum class JitaiTriggerType {
    BEDTIME_ENCROACHMENT,
    SEDENTARY_SCREEN
}

@Serializable
data class UserState(
    val sBaseMu: Double = 8.0,
    val sBaseVar: Double = 0.5625,
    val nCal: Int = 0,
    val sumTstCal: Double = 0.0,
    val msfSc: Double = 3.5,
    val circadianPhaseP: Double = 16.8,
    val tpmS: Double = 13.82,
    val umpS: Double = 176.0,
    val umpL: Double = 140.0,
    val debtEff: Double = 0.0,
    val ed50Mel: Double = 14.0,
    val notifFatigueX: Double = 0.0,
    val lastFatigueEvalMs: Long = 0L,
    val firstLogDate: String? = null,
    val lastLogDate: String? = null,
    val lastWeeklyRecalDate: String? = null,
    val updatedAtMs: Long = 0L
) {
    val sBaseClamped: Double
        get() = sBaseMu.coerceIn(6.5, 9.5)
}

@Serializable
data class SleepCheckInInput(
    val dateIso: String,
    val tBedRawMin: Int,
    val tWakeMin: Int,
    val solMin: Int,
    val kssMorning: Int,
    val isFreeDay: Boolean,
    val continuousWakeHours: Double? = null
)

@Serializable
data class SleepPreprocessed(
    val tSleepHour: Double,
    val tstHours: Double
)

@Serializable
data class DailyLogRecord(
    val dateIso: String,
    val tBedRawMin: Int,
    val tWakeMin: Int,
    val solMin: Int,
    val kssMorning: Int,
    val isFreeDay: Boolean,
    val tSleepHour: Double,
    val tstHours: Double,
    val continuousWakeHours: Double? = null,
    val lastLeisureMin: Int? = null,
    val reopenCnt: Int = 0,
    val ambientLux: Double? = null,
    val scrBrightness: Double? = null,
    val nightFilter: Boolean = false,
    val screenOnEvening: Boolean = false,
    val scoreViewCount: Int = 0,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

@Serializable
data class ExerciseLog(
    val id: Long = 0L,
    val dateIso: String,
    val durationMin: Int,
    val endTimeMin: Int,
    val rpe: Int,
    val createdAtMs: Long = 0L
)

@Serializable
data class CaffeineLog(
    val id: Long = 0L,
    val dateIso: String,
    val amountMg: Double,
    val intakeTimeMin: Int,
    val createdAtMs: Long = 0L
)

@Serializable
data class DeepWorkSession(
    val id: Long = 0L,
    val dateIso: String,
    val startTimeMin: Int,
    val endTimeMin: Int,
    val durationMin: Double,
    val dwType: DeepWorkType,
    val unlockCnt: Int = 0,
    val switchCnt: Int = 0,
    val distMin: Double = 0.0,
    val interruptionDurationsMin: List<Double> = emptyList(),
    val afiScore: Double = 0.0,
    val effectiveDwMin: Double = 0.0,
    val createdAtMs: Long = 0L
)

@Serializable
data class EveningLightSample(
    val id: Long = 0L,
    val dateIso: String,
    val sampleTimeMin: Int,
    val ambientLux: Double,
    val scrBrightness: Double,
    val nightFilter: Boolean,
    val screenOn: Boolean,
    val eMel: Double = 0.0,
    val mSupp: Double = 0.0
)

@Serializable
data class AlertnessPoint(
    val minuteOfDay: Int,
    val hoursAwake: Double,
    val kssRaw: Double,
    val alertnessRaw: Double,
    val caffeineFactor: Double,
    val kssEffective: Double,
    val alertnessEffective: Double
)

@Serializable
data class RecoveryNight(
    val nightIndex: Int,
    val advanceBedHours: Double,
    val delayWakeHours: Double,
    val targetBedHour: Double,
    val targetWakeHour: Double,
    val projectedDebtHours: Double
)

@Serializable
data class NapPlan(
    val startHour: Double,
    val endHour: Double,
    val durationMin: Int,
    val reason: String
)

@Serializable
data class ScheduleBlock(
    val type: ScheduleBlockType,
    val title: String,
    val description: String,
    val startHour: Double,
    val endHour: Double
)

@Serializable
data class PillarScores(
    val xSleep: Double,
    val cAlign: Double,
    val xExer: Double,
    val dHyg: Double
)

@Serializable
data class DailyOutput(
    val dateIso: String,
    val drsScore: Double,
    val pillarScores: PillarScores,
    val sri: Double,
    val sjl: Double,
    val debtEff: Double,
    val lDwMin: Double,
    val bDwMin: Double,
    val rpeMax: Double,
    val alertnessCurve: List<AlertnessPoint>,
    val recoveryPlan: List<RecoveryNight>,
    val napPlan: NapPlan?,
    val scheduleBlocks: List<ScheduleBlock>,
    val safetyFlags: Set<SafetyFlag>,
    val isLearningCircadian: Boolean,
    val computedAtMs: Long = 0L
)

@Serializable
data class ScheduledNotification(
    val slotType: FixedNotificationSlotType,
    val triggerMinuteOfDay: Int,
    val title: String,
    val body: String
)

@Serializable
data class JitaiDecision(
    val shouldNotify: Boolean,
    val triggerType: JitaiTriggerType? = null,
    val title: String? = null,
    val body: String? = null,
    val suppressedReason: String? = null,
    val updatedFatigueX: Double
)

@Serializable
data class NotificationEventRecord(
    val id: Long = 0L,
    val dateIso: String,
    val slotType: String,
    val category: String,
    val title: String,
    val body: String,
    val triggeredAtMs: Long,
    val countedAsJitai: Boolean,
    val fatigueXAfter: Double
)

@Serializable
data class MorningPrefill(
    val dateIso: String,
    val suggestedBedRawMin: Int,
    val suggestedWakeMin: Int,
    val suggestedIsFreeDay: Boolean,
    val source: String
)

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Serializable
data class ActiveDeepWorkTimerRecord(
    val dwType: DeepWorkType,
    val targetMinutes: Int,
    val startEpochMs: Long,
    val startMinuteOfDay: Int,
    val unlockCnt: Int = 0,
    val switchCnt: Int = 0,
    val distMin: Double = 0.0,
    val interruptionDurationsMin: List<Double> = emptyList()
)

@Serializable
data class AppSettings(
    val fixedNotificationsEnabled: Boolean = true,
    val jitaiNotificationsEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val leisurePackages: List<String> = DEFAULT_LEISURE_PACKAGES
) {
    companion object {
        val DEFAULT_LEISURE_PACKAGES = listOf(
            "com.google.android.youtube",
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.facebook.katana",
            "com.instagram.android",
            "com.reddit.frontpage",
            "com.twitter.android",
            "com.netflix.mediaclient",
            "com.instagram.barcelona"
        )
    }
}
