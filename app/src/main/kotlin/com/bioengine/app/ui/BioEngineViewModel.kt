package com.bioengine.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.bioengine.app.di.AppContainer
import com.bioengine.core.engine.BioEngineCoordinator
import com.bioengine.core.model.AppSettings
import com.bioengine.core.model.CaffeineLog
import com.bioengine.core.model.DailyLogRecord
import com.bioengine.core.model.DailyOutput
import com.bioengine.core.model.DeepWorkSession
import com.bioengine.core.model.DeepWorkType
import com.bioengine.core.model.ExerciseLog
import com.bioengine.core.model.JitaiDecision
import com.bioengine.core.model.MorningPrefill
import com.bioengine.core.model.SleepCheckInInput
import com.bioengine.core.model.UserState
import com.bioengine.core.ports.AmbientLightReading
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ActiveDeepWorkState(
    val isRunning: Boolean = false,
    val dwType: DeepWorkType = DeepWorkType.ANALYTICAL,
    val targetMinutes: Int = 60,
    val startEpochMs: Long = 0L,
    val startMinuteOfDay: Int = 0,
    val elapsedSeconds: Long = 0L,
    val unlockCnt: Int = 0,
    val switchCnt: Int = 0,
    val distMin: Double = 0.0,
    val interruptionDurations: List<Double> = emptyList()
)

data class BioEngineUiState(
    val todayIso: String = "",
    val userState: UserState = UserState(),
    val morningPrefill: MorningPrefill? = null,
    val todayLog: DailyLogRecord? = null,
    val todayOutput: DailyOutput? = null,
    val todayExercises: List<ExerciseLog> = emptyList(),
    val todayCaffeine: List<CaffeineLog> = emptyList(),
    val todayDeepWorkSessions: List<DeepWorkSession> = emptyList(),
    val recentOutputs: List<DailyOutput> = emptyList(),
    val recentLogs: List<DailyLogRecord> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val hasUsageStatsPermission: Boolean = false,
    val hasNotificationPermission: Boolean = false,
    val hasLightSensor: Boolean = false,
    val latestLightReading: AmbientLightReading? = null,
    val latestJitaiDecision: JitaiDecision? = null,
    val activeDeepWork: ActiveDeepWorkState = ActiveDeepWorkState(),
    val exportedBackupJson: String? = null,
    val statusMessage: String? = null
)

/**
 * Thin ViewModel delegating 100% of mathematical & domain logic to :core [BioEngineCoordinator].
 */
class BioEngineViewModel(
    private val coordinator: BioEngineCoordinator
) : ViewModel() {

    private val _uiState = MutableStateFlow(BioEngineUiState())
    val uiState: StateFlow<BioEngineUiState> = _uiState.asStateFlow()

    init {
        refreshAll()
    }

    fun refreshAll(message: String? = null) {
        val today = coordinator.clock.todayIso()
        val repo = coordinator.repository
        val state = repo.getUserState()
        val prefill = coordinator.getMorningPrefill(today)
        val todayLog = repo.getDailyLog(today)
        val todayOutput = repo.getDailyOutput(today)
        val exercises = repo.getExerciseLogs(today)
        val caffeine = repo.getCaffeineLogs(today)
        val dwSessions = repo.getDeepWorkSessions(today)
        val recentOutputs = repo.getRecentDailyOutputs(14)
        val recentLogs = repo.getRecentDailyLogs(today, 14)
        val settings = repo.getSettings()

        _uiState.update { prev ->
            prev.copy(
                todayIso = today,
                userState = state,
                morningPrefill = prefill,
                todayLog = todayLog,
                todayOutput = todayOutput,
                todayExercises = exercises,
                todayCaffeine = caffeine,
                todayDeepWorkSessions = dwSessions,
                recentOutputs = recentOutputs,
                recentLogs = recentLogs,
                settings = settings,
                hasUsageStatsPermission = coordinator.screenUsageProvider.hasPermission(),
                hasNotificationPermission = coordinator.notificationScheduler.hasNotificationPermission(),
                hasLightSensor = coordinator.ambientLightProvider.hasLightSensor(),
                statusMessage = message ?: prev.statusMessage
            )
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun recordDashboardScoreView() {
        val today = coordinator.clock.todayIso()
        if (coordinator.repository.getDailyLog(today) != null) {
            coordinator.recordScoreScreenView(today)
            refreshAll()
        }
    }

    fun submitMorningCheckIn(
        tBedRawMin: Int,
        tWakeMin: Int,
        solMin: Int,
        kssMorning: Int,
        isFreeDay: Boolean,
        continuousWakeHours: Double? = null
    ) {
        val today = coordinator.clock.todayIso()
        coordinator.submitSleepCheckIn(
            SleepCheckInInput(
                dateIso = today,
                tBedRawMin = tBedRawMin,
                tWakeMin = tWakeMin,
                solMin = solMin,
                kssMorning = kssMorning,
                isFreeDay = isFreeDay,
                continuousWakeHours = continuousWakeHours
            )
        )
        refreshAll("Đã lưu Check-in")
    }

    fun logExercise(durationMin: Int, endTimeMin: Int, rpe: Int) {
        coordinator.logExercise(
            dateIso = coordinator.clock.todayIso(),
            durationMin = durationMin,
            endTimeMin = endTimeMin,
            rpe = rpe
        )
        refreshAll("Đã thêm buổi tập ${durationMin}p")
    }

    fun deleteExercise(id: Long) {
        val today = coordinator.clock.todayIso()
        coordinator.repository.deleteExerciseLog(id)
        coordinator.repository.getDailyLog(today)?.let { log ->
            coordinator.submitSleepCheckIn(
                SleepCheckInInput(log.dateIso, log.tBedRawMin, log.tWakeMin, log.solMin, log.kssMorning, log.isFreeDay, log.continuousWakeHours)
            )
        }
        refreshAll("Đã xóa buổi tập")
    }

    fun logCaffeine(amountMg: Double, intakeTimeMin: Int) {
        coordinator.logCaffeine(
            dateIso = coordinator.clock.todayIso(),
            amountMg = amountMg,
            intakeTimeMin = intakeTimeMin
        )
        refreshAll("Đã thêm ${amountMg.toInt()}mg caffeine")
    }

    fun deleteCaffeine(id: Long) {
        val today = coordinator.clock.todayIso()
        coordinator.repository.deleteCaffeineLog(id)
        coordinator.repository.getDailyLog(today)?.let { log ->
            coordinator.submitSleepCheckIn(
                SleepCheckInInput(log.dateIso, log.tBedRawMin, log.tWakeMin, log.solMin, log.kssMorning, log.isFreeDay, log.continuousWakeHours)
            )
        }
        refreshAll("Đã xóa caffeine")
    }

    fun readAmbientLightSnapshot(): AmbientLightReading? {
        val reading = coordinator.ambientLightProvider.readCurrentSnapshot()
        _uiState.update { it.copy(latestLightReading = reading) }
        return reading
    }

    fun recordEveningHygiene(
        ambientLux: Double,
        scrBrightness: Double,
        nightFilter: Boolean,
        screenOn: Boolean,
        lastLeisureMin: Int?,
        reopenCnt: Int
    ) {
        coordinator.recordEveningHygiene(
            dateIso = coordinator.clock.todayIso(),
            ambientLux = ambientLux,
            scrBrightness = scrBrightness,
            nightFilter = nightFilter,
            screenOn = screenOn,
            lastLeisureMin = lastLeisureMin,
            reopenCnt = reopenCnt
        )
        refreshAll("Đã lưu buổi tối")
    }

    fun startDeepWorkTimer(dwType: DeepWorkType, targetMinutes: Int) {
        val nowMs = coordinator.clock.nowEpochMillis()
        val nowMin = coordinator.clock.currentMinuteOfDay()
        _uiState.update {
            it.copy(
                activeDeepWork = ActiveDeepWorkState(
                    isRunning = true,
                    dwType = dwType,
                    targetMinutes = targetMinutes.coerceIn(15, 180),
                    startEpochMs = nowMs,
                    startMinuteOfDay = nowMin,
                    elapsedSeconds = 0L
                ),
                statusMessage = "Bắt đầu tập trung ${targetMinutes}p"
            )
        }
    }

    fun tickDeepWorkTimer() {
        _uiState.update { state ->
            if (!state.activeDeepWork.isRunning) state
            else state.copy(
                activeDeepWork = state.activeDeepWork.copy(
                    elapsedSeconds = state.activeDeepWork.elapsedSeconds + 1L
                )
            )
        }
    }

    fun recordTimerDistraction(isUnlock: Boolean, interruptionDurationMin: Double = 2.0) {
        _uiState.update { state ->
            val cur = state.activeDeepWork
            if (!cur.isRunning) return@update state
            state.copy(
                activeDeepWork = cur.copy(
                    unlockCnt = if (isUnlock) cur.unlockCnt + 1 else cur.unlockCnt,
                    switchCnt = if (!isUnlock) cur.switchCnt + 1 else cur.switchCnt,
                    distMin = cur.distMin + interruptionDurationMin,
                    interruptionDurations = cur.interruptionDurations + interruptionDurationMin
                )
            )
        }
    }

    fun finishActiveDeepWorkTimer(overrideDurationMin: Double? = null) {
        val active = _uiState.value.activeDeepWork
        if (!active.isRunning) return
        val endMs = coordinator.clock.nowEpochMillis()
        val endMin = coordinator.clock.currentMinuteOfDay()
        val measuredMin = overrideDurationMin ?: maxOf(1.0, active.elapsedSeconds / 60.0)

        // Merge passive UsageStats interruption count if granted and higher than manual clicks
        val passive = coordinator.screenUsageProvider.querySessionInterruptions(active.startEpochMs, endMs)
        val unlocks = maxOf(active.unlockCnt, passive?.first ?: 0)
        val switches = maxOf(active.switchCnt, passive?.second ?: 0)

        coordinator.saveDeepWorkSession(
            dateIso = coordinator.clock.todayIso(),
            startTimeMin = active.startMinuteOfDay,
            endTimeMin = endMin,
            durationMin = measuredMin,
            dwType = active.dwType,
            unlockCnt = unlocks,
            switchCnt = switches,
            distMin = active.distMin,
            interruptionDurationsMin = active.interruptionDurations
        )
        _uiState.update { it.copy(activeDeepWork = ActiveDeepWorkState()) }
        refreshAll("Đã hoàn tất phiên ${measuredMin.toInt()}p")
    }

    fun saveManualDeepWorkSession(
        startTimeMin: Int,
        durationMin: Double,
        dwType: DeepWorkType,
        unlockCnt: Int,
        switchCnt: Int,
        distMin: Double
    ) {
        val endMin = (startTimeMin + durationMin.toInt()) % 1440
        val interruptions = if (unlockCnt + switchCnt > 0 && distMin > 0.0) {
            List(unlockCnt + switchCnt) { distMin / (unlockCnt + switchCnt) }
        } else {
            emptyList()
        }
        coordinator.saveDeepWorkSession(
            dateIso = coordinator.clock.todayIso(),
            startTimeMin = startTimeMin,
            endTimeMin = endMin,
            durationMin = durationMin,
            dwType = dwType,
            unlockCnt = unlockCnt,
            switchCnt = switchCnt,
            distMin = distMin,
            interruptionDurationsMin = interruptions
        )
        refreshAll("Đã lưu phiên ${durationMin.toInt()}p")
    }

    fun runWeeklyRecalibration() {
        coordinator.runWeeklyRecalibration(coordinator.clock.todayIso())
        refreshAll("Đã hiệu chuẩn tuần")
    }

    fun evaluateJitaiCheck(continuousLeisureMin: Int, continuousScreenOnMin: Int) {
        val decision = coordinator.evaluateRealtimeJitai(
            isInDeepWorkSession = _uiState.value.activeDeepWork.isRunning,
            continuousLeisureMin = continuousLeisureMin,
            continuousScreenOnMin = continuousScreenOnMin
        )
        _uiState.update { it.copy(latestJitaiDecision = decision) }
        refreshAll(
            if (decision.shouldNotify) "JITAI kích hoạt: ${decision.title}"
            else "JITAI giữ yên (${decision.suppressedReason})."
        )
    }

    fun updateSettings(fixedEnabled: Boolean, jitaiEnabled: Boolean) {
        val updated = _uiState.value.settings.copy(
            fixedNotificationsEnabled = fixedEnabled,
            jitaiNotificationsEnabled = jitaiEnabled
        )
        coordinator.repository.saveSettings(updated)
        if (!fixedEnabled) {
            coordinator.notificationScheduler.cancelAllFixedSlots()
        }
        refreshAll("Đã cập nhật cài đặt thông báo.")
    }

    fun exportBackupJson(): String {
        val exported = coordinator.exportBackupJson()
        _uiState.update {
            it.copy(
                exportedBackupJson = exported,
                statusMessage = "Đã tạo bản sao lưu JSON cục bộ (${exported.length} ký tự)."
            )
        }
        return exported
    }

    fun importBackupJson(rawJson: String): Boolean {
        return runCatching {
            coordinator.importBackupJson(rawJson)
            refreshAll("Đã khôi phục toàn bộ dữ liệu cục bộ từ JSON thành công.")
            true
        }.getOrElse { err ->
            _uiState.update { it.copy(statusMessage = "JSON không hợp lệ: ${err.message}") }
            false
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return BioEngineViewModel(container.coordinator) as T
                }
            }
    }
}
