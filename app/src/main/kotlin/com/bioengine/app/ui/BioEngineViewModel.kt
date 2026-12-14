package com.bioengine.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.bioengine.app.di.AppContainer
import com.bioengine.core.engine.BioEngineCoordinator
import com.bioengine.core.model.ActiveDeepWorkTimerRecord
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
import com.bioengine.core.model.ThemeMode
import com.bioengine.core.model.UserState
import com.bioengine.core.ports.AmbientLightReading
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val selectedCheckInDateIso: String = "",
    val selectedCheckInLog: DailyLogRecord? = null,
    val selectedCheckInPrefill: MorningPrefill? = null,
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
    val isSamplingLight: Boolean = false,
    val latestLightReading: AmbientLightReading? = null,
    val latestJitaiDecision: JitaiDecision? = null,
    val activeDeepWork: ActiveDeepWorkState = ActiveDeepWorkState(),
    val exportedBackupJson: String? = null,
    val statusMessage: String? = null
)

/**
 * Thin ViewModel delegating 100% of mathematical & domain logic to :core [BioEngineCoordinator]
 * and offloading SQLite / JSON / sensor work onto [ioDispatcher].
 */
class BioEngineViewModel(
    private val coordinator: BioEngineCoordinator,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val _uiState = MutableStateFlow(BioEngineUiState())
    val uiState: StateFlow<BioEngineUiState> = _uiState.asStateFlow()

    private var lastScoreViewMs: Long = -1L

    init {
        refreshAll()
    }

    fun refreshAll(message: String? = null) {
        viewModelScope.launch(ioDispatcher) {
            refreshAllInternal(message)
        }
    }

    private fun refreshAllInternal(message: String? = null, overrideCheckInDateIso: String? = null) {
        val today = coordinator.clock.todayIso()
        val nowMs = coordinator.clock.nowEpochMillis()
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
        val persistedTimer = repo.getActiveDeepWorkTimer()

        val targetCheckInDate = overrideCheckInDateIso
            ?: _uiState.value.selectedCheckInDateIso.takeIf { it.isNotBlank() }
            ?: today
        val checkInLog = if (targetCheckInDate == today) todayLog else repo.getDailyLog(targetCheckInDate)
        val checkInPrefill = if (targetCheckInDate == today) prefill else coordinator.getMorningPrefill(targetCheckInDate)

        val restoredTimer = if (persistedTimer != null) {
            val wallElapsedSec = ((nowMs - persistedTimer.startEpochMs) / 1000L).coerceAtLeast(0L)
            ActiveDeepWorkState(
                isRunning = true,
                dwType = persistedTimer.dwType,
                targetMinutes = persistedTimer.targetMinutes,
                startEpochMs = persistedTimer.startEpochMs,
                startMinuteOfDay = persistedTimer.startMinuteOfDay,
                elapsedSeconds = wallElapsedSec,
                unlockCnt = persistedTimer.unlockCnt,
                switchCnt = persistedTimer.switchCnt,
                distMin = persistedTimer.distMin,
                interruptionDurations = persistedTimer.interruptionDurationsMin
            )
        } else {
            ActiveDeepWorkState()
        }

        _uiState.update { prev ->
            prev.copy(
                todayIso = today,
                selectedCheckInDateIso = targetCheckInDate,
                selectedCheckInLog = checkInLog,
                selectedCheckInPrefill = checkInPrefill,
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
                activeDeepWork = restoredTimer,
                statusMessage = message ?: prev.statusMessage
            )
        }
    }

    fun selectCheckInDate(dateIso: String) {
        viewModelScope.launch(ioDispatcher) {
            val repo = coordinator.repository
            val log = repo.getDailyLog(dateIso)
            val prefill = coordinator.getMorningPrefill(dateIso)
            _uiState.update {
                it.copy(
                    selectedCheckInDateIso = dateIso,
                    selectedCheckInLog = log,
                    selectedCheckInPrefill = prefill
                )
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun recordDashboardScoreView() {
        val nowMs = coordinator.clock.nowEpochMillis()
        if (lastScoreViewMs >= 0L && nowMs > lastScoreViewMs && (nowMs - lastScoreViewMs) < 3_000L) {
            return
        }
        lastScoreViewMs = nowMs
        viewModelScope.launch(ioDispatcher) {
            val today = coordinator.clock.todayIso()
            if (coordinator.repository.getDailyLog(today) != null) {
                coordinator.recordScoreScreenView(today)
                refreshAllInternal()
            }
        }
    }

    fun submitMorningCheckIn(
        tBedRawMin: Int,
        tWakeMin: Int,
        solMin: Int,
        kssMorning: Int,
        isFreeDay: Boolean,
        continuousWakeHours: Double? = null,
        dateIso: String? = null
    ) {
        viewModelScope.launch(ioDispatcher) {
            val today = coordinator.clock.todayIso()
            val targetDate = dateIso?.takeIf { it.isNotBlank() } ?: today
            coordinator.submitSleepCheckIn(
                SleepCheckInInput(
                    dateIso = targetDate,
                    tBedRawMin = tBedRawMin,
                    tWakeMin = tWakeMin,
                    solMin = solMin,
                    kssMorning = kssMorning,
                    isFreeDay = isFreeDay,
                    continuousWakeHours = continuousWakeHours
                )
            )
            val shortDate = runCatching {
                val d = java.time.LocalDate.parse(targetDate)
                "%02d/%02d".format(d.dayOfMonth, d.monthValue)
            }.getOrDefault(targetDate)
            val msg = if (targetDate == today) "Đã lưu Check-in" else "Đã bổ sung đêm $shortDate"
            refreshAllInternal(message = msg, overrideCheckInDateIso = today)
        }
    }

    fun logExercise(durationMin: Int, endTimeMin: Int, rpe: Int) {
        viewModelScope.launch(ioDispatcher) {
            coordinator.logExercise(
                dateIso = coordinator.clock.todayIso(),
                durationMin = durationMin,
                endTimeMin = endTimeMin,
                rpe = rpe
            )
            refreshAllInternal("Đã thêm buổi tập ${durationMin}p")
        }
    }

    fun deleteExercise(id: Long) {
        viewModelScope.launch(ioDispatcher) {
            coordinator.deleteExercise(id, coordinator.clock.todayIso())
            refreshAllInternal("Đã xóa buổi tập")
        }
    }

    fun logCaffeine(amountMg: Double, intakeTimeMin: Int) {
        viewModelScope.launch(ioDispatcher) {
            coordinator.logCaffeine(
                dateIso = coordinator.clock.todayIso(),
                amountMg = amountMg,
                intakeTimeMin = intakeTimeMin
            )
            refreshAllInternal("Đã thêm ${amountMg.toInt()}mg caffeine")
        }
    }

    fun deleteCaffeine(id: Long) {
        viewModelScope.launch(ioDispatcher) {
            coordinator.deleteCaffeine(id, coordinator.clock.todayIso())
            refreshAllInternal("Đã xóa caffeine")
        }
    }

    fun readAmbientLightSnapshotAsync(onResult: (AmbientLightReading?) -> Unit) {
        viewModelScope.launch(ioDispatcher) {
            _uiState.update { it.copy(isSamplingLight = true) }
            val reading = runCatching {
                coordinator.ambientLightProvider.readCurrentSnapshotAsync(1500L)
            }.getOrNull()
            val msg = when {
                reading == null -> "Chưa đọc được cảm biến ánh sáng"
                reading.fromHardwareSensor -> "Đã đo cảm biến: ${reading.ambientLux.toInt()} lx"
                else -> "Thiết bị không trả lux — giữ mức mặc định"
            }
            _uiState.update {
                it.copy(
                    isSamplingLight = false,
                    latestLightReading = reading,
                    statusMessage = msg
                )
            }
            withContext(Dispatchers.Main.immediate) {
                onResult(reading)
            }
        }
    }

    fun recordEveningHygiene(
        ambientLux: Double,
        scrBrightness: Double,
        nightFilter: Boolean,
        screenOn: Boolean,
        lastLeisureMin: Int?,
        reopenCnt: Int
    ) {
        viewModelScope.launch(ioDispatcher) {
            coordinator.recordEveningHygiene(
                dateIso = coordinator.clock.todayIso(),
                ambientLux = ambientLux,
                scrBrightness = scrBrightness,
                nightFilter = nightFilter,
                screenOn = screenOn,
                lastLeisureMin = lastLeisureMin,
                reopenCnt = reopenCnt
            )
            refreshAllInternal("Đã lưu buổi tối")
        }
    }

    fun startDeepWorkTimer(dwType: DeepWorkType, targetMinutes: Int) {
        viewModelScope.launch(ioDispatcher) {
            val nowMs = coordinator.clock.nowEpochMillis()
            val nowMin = coordinator.clock.currentMinuteOfDay()
            val clampedTarget = targetMinutes.coerceIn(15, 180)
            val record = ActiveDeepWorkTimerRecord(
                dwType = dwType,
                targetMinutes = clampedTarget,
                startEpochMs = nowMs,
                startMinuteOfDay = nowMin
            )
            coordinator.repository.saveActiveDeepWorkTimer(record)
            _uiState.update {
                it.copy(
                    activeDeepWork = ActiveDeepWorkState(
                        isRunning = true,
                        dwType = dwType,
                        targetMinutes = clampedTarget,
                        startEpochMs = nowMs,
                        startMinuteOfDay = nowMin,
                        elapsedSeconds = 0L
                    ),
                    statusMessage = "Bắt đầu tập trung ${clampedTarget}p"
                )
            }
        }
    }

    fun tickDeepWorkTimer() {
        val nowMs = coordinator.clock.nowEpochMillis()
        _uiState.update { state ->
            val cur = state.activeDeepWork
            if (!cur.isRunning) state
            else {
                val wallElapsed = ((nowMs - cur.startEpochMs) / 1000L).coerceAtLeast(0L)
                state.copy(
                    activeDeepWork = cur.copy(
                        elapsedSeconds = maxOf(wallElapsed, cur.elapsedSeconds)
                    )
                )
            }
        }
    }

    fun recordTimerDistraction(isUnlock: Boolean, interruptionDurationMin: Double = 2.0) {
        viewModelScope.launch(ioDispatcher) {
            val cur = _uiState.value.activeDeepWork
            if (!cur.isRunning) return@launch
            val updated = cur.copy(
                unlockCnt = if (isUnlock) cur.unlockCnt + 1 else cur.unlockCnt,
                switchCnt = if (!isUnlock) cur.switchCnt + 1 else cur.switchCnt,
                distMin = cur.distMin + interruptionDurationMin,
                interruptionDurations = cur.interruptionDurations + interruptionDurationMin
            )
            coordinator.repository.saveActiveDeepWorkTimer(
                ActiveDeepWorkTimerRecord(
                    dwType = updated.dwType,
                    targetMinutes = updated.targetMinutes,
                    startEpochMs = updated.startEpochMs,
                    startMinuteOfDay = updated.startMinuteOfDay,
                    unlockCnt = updated.unlockCnt,
                    switchCnt = updated.switchCnt,
                    distMin = updated.distMin,
                    interruptionDurationsMin = updated.interruptionDurations
                )
            )
            _uiState.update { it.copy(activeDeepWork = updated) }
        }
    }

    fun cancelActiveDeepWorkTimer() {
        viewModelScope.launch(ioDispatcher) {
            coordinator.repository.clearActiveDeepWorkTimer()
            _uiState.update {
                it.copy(
                    activeDeepWork = ActiveDeepWorkState(),
                    statusMessage = "Đã hủy phiên đang chạy"
                )
            }
        }
    }

    fun finishActiveDeepWorkTimer(overrideDurationMin: Double? = null) {
        val active = _uiState.value.activeDeepWork
        if (!active.isRunning) return
        viewModelScope.launch(ioDispatcher) {
            val endMs = coordinator.clock.nowEpochMillis()
            val endMin = coordinator.clock.currentMinuteOfDay()
            val wallMin = ((endMs - active.startEpochMs) / 60_000.0).coerceAtLeast(0.0)
            val measuredMin = overrideDurationMin ?: maxOf(1.0, wallMin, active.elapsedSeconds / 60.0)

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
            coordinator.repository.clearActiveDeepWorkTimer()
            _uiState.update { it.copy(activeDeepWork = ActiveDeepWorkState()) }
            refreshAllInternal("Đã hoàn tất phiên ${measuredMin.toInt()}p")
        }
    }

    fun saveManualDeepWorkSession(
        startTimeMin: Int,
        durationMin: Double,
        dwType: DeepWorkType,
        unlockCnt: Int,
        switchCnt: Int,
        distMin: Double
    ) {
        viewModelScope.launch(ioDispatcher) {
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
            refreshAllInternal("Đã lưu phiên ${durationMin.toInt()}p")
        }
    }

    fun runWeeklyRecalibration() {
        viewModelScope.launch(ioDispatcher) {
            coordinator.runWeeklyRecalibration(coordinator.clock.todayIso())
            refreshAllInternal("Đã hiệu chuẩn tuần")
        }
    }

    fun evaluateJitaiCheck(continuousLeisureMin: Int, continuousScreenOnMin: Int) {
        viewModelScope.launch(ioDispatcher) {
            val decision = coordinator.evaluateRealtimeJitai(
                isInDeepWorkSession = _uiState.value.activeDeepWork.isRunning,
                continuousLeisureMin = continuousLeisureMin,
                continuousScreenOnMin = continuousScreenOnMin
            )
            _uiState.update { it.copy(latestJitaiDecision = decision) }
            refreshAllInternal(
                if (decision.shouldNotify) "JITAI kích hoạt: ${decision.title}"
                else "JITAI giữ yên (${decision.suppressedReason})."
            )
        }
    }

    fun updateSettings(fixedEnabled: Boolean, jitaiEnabled: Boolean) {
        viewModelScope.launch(ioDispatcher) {
            val updated = _uiState.value.settings.copy(
                fixedNotificationsEnabled = fixedEnabled,
                jitaiNotificationsEnabled = jitaiEnabled
            )
            coordinator.repository.saveSettings(updated)
            if (!fixedEnabled) {
                coordinator.notificationScheduler.cancelAllFixedSlots()
            } else {
                coordinator.rescheduleFixedSlotsForLatestDay()
            }
            refreshAllInternal("Đã cập nhật cài đặt thông báo.")
        }
    }

    fun updateThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch(ioDispatcher) {
            val updated = _uiState.value.settings.copy(themeMode = themeMode)
            coordinator.repository.saveSettings(updated)
            refreshAllInternal()
        }
    }

    fun resetAllData() {
        viewModelScope.launch(ioDispatcher) {
            coordinator.resetAllData()
            lastScoreViewMs = -1L
            _uiState.update { it.copy(exportedBackupJson = null, latestJitaiDecision = null) }
            refreshAllInternal(message = "Đã đặt lại toàn bộ dữ liệu về Ngày 0", overrideCheckInDateIso = coordinator.clock.todayIso())
        }
    }

    fun exportBackupJson(onReady: ((String) -> Unit)? = null) {
        viewModelScope.launch(ioDispatcher) {
            val exported = coordinator.exportBackupJson()
            _uiState.update {
                it.copy(
                    exportedBackupJson = exported,
                    statusMessage = "Đã tạo bản sao lưu JSON cục bộ (${exported.length} ký tự)."
                )
            }
            if (onReady != null) {
                withContext(Dispatchers.Main.immediate) {
                    onReady(exported)
                }
            }
        }
    }

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch(ioDispatcher) {
            runCatching {
                coordinator.importBackupJson(rawJson)
                refreshAllInternal(
                    message = "Đã khôi phục toàn bộ dữ liệu cục bộ từ JSON thành công.",
                    overrideCheckInDateIso = coordinator.clock.todayIso()
                )
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = "JSON không hợp lệ: ${err.message}") }
            }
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
