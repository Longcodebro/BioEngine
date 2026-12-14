package com.bioengine.core.engine

import com.bioengine.core.db.BioEngineRepository
import com.bioengine.core.db.SchemaV1
import com.bioengine.core.math.AlertnessAndDebtEngine
import com.bioengine.core.math.CircadianRegularityEngine
import com.bioengine.core.math.CircularTime
import com.bioengine.core.math.DigitalHygieneAndDrsEngine
import com.bioengine.core.math.NumericSafety
import com.bioengine.core.math.RecoverySleepOptimizer
import com.bioengine.core.math.ScheduleAndExerciseEngine
import com.bioengine.core.math.SleepDayEntry
import com.bioengine.core.math.SleepPreprocessingEngine
import com.bioengine.core.model.AppSettings
import com.bioengine.core.model.CaffeineLog
import com.bioengine.core.model.DailyLogRecord
import com.bioengine.core.model.DailyOutput
import com.bioengine.core.model.DeepWorkSession
import com.bioengine.core.model.DeepWorkType
import com.bioengine.core.model.EveningLightSample
import com.bioengine.core.model.ExerciseLog
import com.bioengine.core.model.JitaiDecision
import com.bioengine.core.model.MorningPrefill
import com.bioengine.core.model.NotificationEventRecord
import com.bioengine.core.model.PillarScores
import com.bioengine.core.model.SleepCheckInInput
import com.bioengine.core.model.UserState
import com.bioengine.core.ports.AmbientLightProvider
import com.bioengine.core.ports.Clock
import com.bioengine.core.ports.NoOpAmbientLightProvider
import com.bioengine.core.ports.NoOpNotificationScheduler
import com.bioengine.core.ports.NoOpScreenUsageProvider
import com.bioengine.core.ports.NotificationScheduler
import com.bioengine.core.ports.ScreenUsageProvider
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Serializable
data class BioEngineBackupPayload(
    val schemaVersion: Int = SchemaV1.VERSION,
    val exportedAtMs: Long,
    val demoShiftToToday: Boolean = false,
    val userState: UserState,
    val settings: AppSettings,
    val dailyLogs: List<DailyLogRecord>,
    val stateSnapshots: Map<String, UserState>,
    val exerciseLogs: List<ExerciseLog>,
    val caffeineLogs: List<CaffeineLog>,
    val deepWorkSessions: List<DeepWorkSession>,
    val eveningLightSamples: List<EveningLightSample>,
    val dailyOutputs: List<DailyOutput>,
    val notificationEvents: List<NotificationEventRecord>
)

/**
 * F10: End-to-end Daily/Weekly Pipeline Orchestrator, Morning Auto-Prefill,
 * ACID SQLite Persistence & Local JSON Backup.
 */
class BioEngineCoordinator(
    val repository: BioEngineRepository,
    val clock: Clock,
    val screenUsageProvider: ScreenUsageProvider = NoOpScreenUsageProvider,
    val ambientLightProvider: AmbientLightProvider = NoOpAmbientLightProvider,
    val notificationScheduler: NotificationScheduler = NoOpNotificationScheduler
) {
    /**
     * Generates morning check-in prefill values (<20s UX):
     * Uses device UsageStats screen-off / first-unlock when permission is granted,
     * falling back cleanly to habitual circadian T_bed / T_wake.
     */
    fun getMorningPrefill(dateIso: String = clock.todayIso()): MorningPrefill {
        val date = LocalDate.parse(dateIso)
        val isWeekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY

        val existing = repository.getDailyLog(dateIso)
        if (existing != null) {
            return MorningPrefill(
                dateIso = dateIso,
                suggestedBedRawMin = existing.tBedRawMin,
                suggestedWakeMin = existing.tWakeMin,
                suggestedIsFreeDay = existing.isFreeDay,
                source = "EXISTING_LOG"
            )
        }

        if (screenUsageProvider.hasPermission()) {
            val detected = screenUsageProvider.detectOvernightSleepWindow(dateIso)
            if (detected != null) {
                return MorningPrefill(
                    dateIso = dateIso,
                    suggestedBedRawMin = CircularTime.mod1440(detected.lastScreenOffMin),
                    suggestedWakeMin = CircularTime.mod1440(detected.firstUnlockMin),
                    suggestedIsFreeDay = isWeekend,
                    source = "USAGE_STATS"
                )
            }
        }

        val state = repository.getUserState()
        val anchors = ScheduleAndExerciseEngine.anchorTimes(state.msfSc, state.sBaseClamped)
        return MorningPrefill(
            dateIso = dateIso,
            suggestedBedRawMin = CircularTime.hoursToMinutes(anchors.tBedHour),
            suggestedWakeMin = CircularTime.hoursToMinutes(anchors.tWakeHour),
            suggestedIsFreeDay = isWeekend,
            source = "HABITUAL_DEFAULT"
        )
    }

    /**
     * Atomically submits (or idempotently edits) a daily sleep check-in and executes
     * the complete F02 -> F09 computation pipeline inside a single BEGIN IMMEDIATE transaction.
     */
    fun submitSleepCheckIn(input: SleepCheckInInput): DailyOutput {
        val nowMs = clock.nowEpochMillis()
        val safeBed = CircularTime.mod1440(input.tBedRawMin)
        val safeWake = CircularTime.mod1440(input.tWakeMin)
        val safeSol = input.solMin.coerceIn(0, 360)
        val safeKss = input.kssMorning.coerceIn(1, 9)

        val preprocessed = SleepPreprocessingEngine.preprocess(safeBed, safeSol, safeWake)

        val (output, baseAnchors) = repository.inTransaction {
            val existingLog = repository.getDailyLog(input.dateIso)
            val record = DailyLogRecord(
                dateIso = input.dateIso,
                tBedRawMin = safeBed,
                tWakeMin = safeWake,
                solMin = safeSol,
                kssMorning = safeKss,
                isFreeDay = input.isFreeDay,
                tSleepHour = preprocessed.tSleepHour,
                tstHours = preprocessed.tstHours,
                continuousWakeHours = input.continuousWakeHours,
                lastLeisureMin = existingLog?.lastLeisureMin,
                reopenCnt = existingLog?.reopenCnt ?: 0,
                ambientLux = existingLog?.ambientLux,
                scrBrightness = existingLog?.scrBrightness,
                nightFilter = existingLog?.nightFilter ?: false,
                screenOnEvening = existingLog?.screenOnEvening ?: false,
                scoreViewCount = existingLog?.scoreViewCount ?: 0,
                createdAtMs = existingLog?.createdAtMs ?: nowMs,
                updatedAtMs = nowMs
            )

            repository.upsertDailyLog(record)
            replayFromDateInTransaction(input.dateIso, nowMs)
        }

        scheduleFixedSlotsIfEnabled(output, baseAnchors.first, baseAnchors.second)
        return output
    }

    /** Deletes an exercise log and cleanly recalculates the day without losing evening/other fields. */
    fun deleteExercise(id: Long, dateIso: String = clock.todayIso()): DailyOutput? {
        val nowMs = clock.nowEpochMillis()
        val result = repository.inTransaction {
            repository.deleteExerciseLog(id)
            if (repository.getDailyLog(dateIso) == null) return@inTransaction null
            replayFromDateInTransaction(dateIso, nowMs)
        }
        result?.let { (out, anchors) -> scheduleFixedSlotsIfEnabled(out, anchors.first, anchors.second) }
        return result?.first
    }

    /** Deletes a caffeine log and cleanly recalculates the day. */
    fun deleteCaffeine(id: Long, dateIso: String = clock.todayIso()): DailyOutput? {
        val nowMs = clock.nowEpochMillis()
        val result = repository.inTransaction {
            repository.deleteCaffeineLog(id)
            if (repository.getDailyLog(dateIso) == null) return@inTransaction null
            replayFromDateInTransaction(dateIso, nowMs)
        }
        result?.let { (out, anchors) -> scheduleFixedSlotsIfEnabled(out, anchors.first, anchors.second) }
        return result?.first
    }

    /** Logs an exercise session and immediately recalculates the day's output. */
    fun logExercise(
        dateIso: String = clock.todayIso(),
        durationMin: Int,
        endTimeMin: Int,
        rpe: Int
    ): DailyOutput {
        val nowMs = clock.nowEpochMillis()
        val (output, anchors) = repository.inTransaction {
            val (log, stateBefore) = ensureDailyLogAndSnapshot(dateIso, nowMs)
            repository.insertExerciseLog(
                ExerciseLog(
                    dateIso = dateIso,
                    durationMin = durationMin.coerceAtLeast(0),
                    endTimeMin = CircularTime.mod1440(endTimeMin),
                    rpe = rpe.coerceIn(1, 10),
                    createdAtMs = nowMs
                )
            )
            recomputeDayInTransaction(log, stateBefore, nowMs)
        }
        scheduleFixedSlotsIfEnabled(output, anchors.first, anchors.second)
        return output
    }

    /** Logs a caffeine intake and immediately recalculates the 96-point alertness curve. */
    fun logCaffeine(
        dateIso: String = clock.todayIso(),
        amountMg: Double,
        intakeTimeMin: Int
    ): DailyOutput {
        val nowMs = clock.nowEpochMillis()
        val (output, anchors) = repository.inTransaction {
            val (log, stateBefore) = ensureDailyLogAndSnapshot(dateIso, nowMs)
            repository.insertCaffeineLog(
                CaffeineLog(
                    dateIso = dateIso,
                    amountMg = NumericSafety.safeFinite(amountMg, 0.0).coerceAtLeast(0.0),
                    intakeTimeMin = CircularTime.mod1440(intakeTimeMin),
                    createdAtMs = nowMs
                )
            )
            recomputeDayInTransaction(log, stateBefore, nowMs)
        }
        scheduleFixedSlotsIfEnabled(output, anchors.first, anchors.second)
        return output
    }

    /** Saves a completed Deep Work session (computing AFI_h & E_DW) and recalculates D_hyg & DRS. */
    fun saveDeepWorkSession(
        dateIso: String = clock.todayIso(),
        startTimeMin: Int,
        endTimeMin: Int,
        durationMin: Double,
        dwType: DeepWorkType,
        unlockCnt: Int,
        switchCnt: Int,
        distMin: Double,
        interruptionDurationsMin: List<Double> = emptyList()
    ): DailyOutput {
        val nowMs = clock.nowEpochMillis()
        val metrics = DigitalHygieneAndDrsEngine.evaluateDeepWorkSession(
            durationMin = durationMin,
            unlockCnt = unlockCnt,
            switchCnt = switchCnt,
            distMin = distMin,
            interruptionDurationsMin = interruptionDurationsMin
        )
        val (output, anchors) = repository.inTransaction {
            val (log, stateBefore) = ensureDailyLogAndSnapshot(dateIso, nowMs)
            repository.insertDeepWorkSession(
                DeepWorkSession(
                    dateIso = dateIso,
                    startTimeMin = CircularTime.mod1440(startTimeMin),
                    endTimeMin = CircularTime.mod1440(endTimeMin),
                    durationMin = durationMin.coerceAtLeast(0.0),
                    dwType = dwType,
                    unlockCnt = unlockCnt.coerceAtLeast(0),
                    switchCnt = switchCnt.coerceAtLeast(0),
                    distMin = distMin.coerceAtLeast(0.0),
                    interruptionDurationsMin = interruptionDurationsMin,
                    afiScore = metrics.afiH,
                    effectiveDwMin = metrics.effectiveDwMin,
                    createdAtMs = nowMs
                )
            )
            recomputeDayInTransaction(log, stateBefore, nowMs)
        }
        scheduleFixedSlotsIfEnabled(output, anchors.first, anchors.second)
        return output
    }

    /** Records evening light sample + optional bedtime leisure info (manual or sensor) and recalculates DRS. */
    fun recordEveningHygiene(
        dateIso: String = clock.todayIso(),
        ambientLux: Double,
        scrBrightness: Double,
        nightFilter: Boolean,
        screenOn: Boolean,
        lastLeisureMin: Int? = null,
        reopenCnt: Int = 0
    ): DailyOutput {
        val nowMs = clock.nowEpochMillis()
        val sampleTime = clock.currentMinuteOfDay()
        val (output, anchors) = repository.inTransaction {
            val (existing, stateBefore) = ensureDailyLogAndSnapshot(dateIso, nowMs)
            val ed50 = stateBefore.ed50Mel
            val photo = DigitalHygieneAndDrsEngine.evaluatePhotobiology(
                ambientLux = ambientLux,
                scrBrightness = scrBrightness,
                nightFilter = nightFilter,
                screenOn = screenOn,
                ed50Mel = ed50
            )
            repository.insertEveningLightSample(
                EveningLightSample(
                    dateIso = dateIso,
                    sampleTimeMin = sampleTime,
                    ambientLux = ambientLux.coerceAtLeast(0.0),
                    scrBrightness = NumericSafety.safeClip(scrBrightness, 0.0, 1.0, 0.0),
                    nightFilter = nightFilter,
                    screenOn = screenOn,
                    eMel = photo.eMel,
                    mSupp = photo.mSupp
                )
            )
            val updatedLog = existing.copy(
                ambientLux = ambientLux.coerceAtLeast(0.0),
                scrBrightness = NumericSafety.safeClip(scrBrightness, 0.0, 1.0, 0.0),
                nightFilter = nightFilter,
                screenOnEvening = screenOn,
                lastLeisureMin = lastLeisureMin,
                reopenCnt = if (lastLeisureMin == null) 0 else reopenCnt.coerceAtLeast(0),
                updatedAtMs = nowMs
            )
            repository.upsertDailyLog(updatedLog)
            recomputeDayInTransaction(updatedLog, stateBefore, nowMs)
        }
        scheduleFixedSlotsIfEnabled(output, anchors.first, anchors.second)
        return output
    }

    /**
     * Lightweight increment of daily sleep-score view counter (for DATA_DETOX).
     * Re-evaluates safety flags in place without full UMP/TPM recomputation on every tab switch.
     */
    fun recordScoreScreenView(dateIso: String = clock.todayIso()): DailyOutput? {
        val nowMs = clock.nowEpochMillis()
        return repository.inTransaction {
            val existing = repository.getDailyLog(dateIso) ?: return@inTransaction null
            val updated = existing.copy(scoreViewCount = existing.scoreViewCount + 1, updatedAtMs = nowMs)
            repository.upsertDailyLog(updated)
            val currentOut = repository.getDailyOutput(dateIso)
            if (currentOut != null) {
                val recent21 = repository.getRecentDailyLogs(dateIso, 21)
                val newFlags = SafetyGuardrailEngine.evaluate(
                    todayIso = dateIso,
                    recentLogs = recent21,
                    bifurcationActive = com.bioengine.core.model.SafetyFlag.BIFURCATION in currentOut.safetyFlags
                )
                val patched = currentOut.copy(safetyFlags = newFlags)
                repository.upsertDailyOutput(patched)
                patched
            } else {
                val stateBefore = repository.getStateSnapshotBefore(dateIso) ?: repository.getUserState()
                recomputeDayInTransaction(updated, stateBefore, nowMs).first
            }
        }
    }

    /** Resets 100% of local user data back to clean Day 0 state while preserving device ThemeMode. */
    fun resetAllData() {
        repository.inTransaction {
            val currentTheme = repository.getSettings().themeMode
            repository.clearAllUserData()
            repository.saveUserState(UserState())
            repository.saveSettings(AppSettings(themeMode = currentTheme))
        }
        notificationScheduler.cancelAllFixedSlots()
    }

    /** Reschedules the 3 Fixed Notification Slots from the latest saved output (used on BOOT_COMPLETED). */
    fun rescheduleFixedSlotsForLatestDay() {
        val settings = repository.getSettings()
        if (!settings.fixedNotificationsEnabled) return
        val state = repository.getUserState()
        val latestOut = repository.getRecentDailyOutputs(1).lastOrNull() ?: return
        val sBase = SleepPreprocessingEngine.clampedSBase(state)
        val anchors = ScheduleAndExerciseEngine.anchorTimes(state.msfSc, sBase)
        scheduleFixedSlotsIfEnabled(latestOut, anchors.tWakeHour, anchors.tBedHour)
    }

    /**
     * Weekly Sunday-evening recalibration: recomputes MSF_sc, SJL and circadian phase p
     * over the latest 14-day window, persists updated UserState and refreshes today's output.
     */
    fun runWeeklyRecalibration(dateIso: String = clock.todayIso()): UserState {
        val nowMs = clock.nowEpochMillis()
        return repository.inTransaction {
            val state = repository.getUserState()
            val recent14 = repository.getRecentDailyLogs(dateIso, 14)
            val circ = CircadianRegularityEngine.evaluate(
                entries = recent14.map { SleepDayEntry(it.dateIso, it.tSleepHour, it.tstHours, it.isFreeDay) },
                fallbackMsfSc = state.msfSc
            )
            val updatedState = state.copy(
                msfSc = if (circ.msfScUpdated) circ.msfSc else state.msfSc,
                circadianPhaseP = AlertnessAndDebtEngine.circadianPhaseP(
                    if (circ.msfScUpdated) circ.msfSc else state.msfSc
                ),
                lastWeeklyRecalDate = dateIso,
                updatedAtMs = nowMs
            )
            repository.saveUserState(updatedState)

            // Refresh today's output if logged
            val todayLog = repository.getDailyLog(dateIso)
            if (todayLog != null) {
                val snap = (repository.getStateSnapshotBefore(dateIso) ?: state).copy(
                    msfSc = updatedState.msfSc,
                    circadianPhaseP = updatedState.circadianPhaseP,
                    lastWeeklyRecalDate = dateIso
                )
                recomputeDayInTransaction(todayLog, snap, nowMs)
            }
            updatedState
        }
    }

    /** Evaluates real-time JITAI triggers and persists fatigue X_t & notification event history. */
    fun evaluateRealtimeJitai(
        isInDeepWorkSession: Boolean,
        continuousLeisureMin: Int,
        continuousScreenOnMin: Int,
        dateIso: String = clock.todayIso()
    ): JitaiDecision {
        val nowMs = clock.nowEpochMillis()
        val nowMin = clock.currentMinuteOfDay()
        val settings = repository.getSettings()

        val decision = repository.inTransaction {
            val state = repository.getUserState()
            val todayOut = repository.getDailyOutput(dateIso)
            val anchors = ScheduleAndExerciseEngine.anchorTimes(state.msfSc, state.sBaseClamped)
            val targetBedHour = todayOut?.recoveryPlan?.firstOrNull()?.targetBedHour ?: anchors.tBedHour
            val targetBedMin = CircularTime.hoursToMinutes(targetBedHour)

            val elapsedHours = if (state.lastFatigueEvalMs > 0L && nowMs >= state.lastFatigueEvalMs) {
                (nowMs - state.lastFatigueEvalMs) / 3_600_000.0
            } else {
                1.0
            }
            val jitaiSentToday = repository.countJitaiSentOn(dateIso)

            val result = JitaiNotificationEngine.evaluateJitai(
                prevFatigueX = state.notifFatigueX,
                elapsedHoursSinceLastEval = elapsedHours,
                jitaiSentToday = jitaiSentToday,
                isInDeepWorkSession = isInDeepWorkSession,
                currentMinuteOfDay = nowMin,
                targetBedMinuteOfDay = targetBedMin,
                continuousLeisureMin = continuousLeisureMin,
                continuousScreenOnMin = continuousScreenOnMin
            )

            repository.saveUserState(
                state.copy(
                    notifFatigueX = result.updatedFatigueX,
                    lastFatigueEvalMs = nowMs,
                    updatedAtMs = nowMs
                )
            )

            if (result.shouldNotify && result.title != null && result.body != null) {
                repository.insertNotificationEvent(
                    NotificationEventRecord(
                        dateIso = dateIso,
                        slotType = result.triggerType?.name ?: "JITAI",
                        category = "JITAI",
                        title = result.title,
                        body = result.body,
                        triggeredAtMs = nowMs,
                        countedAsJitai = true,
                        fatigueXAfter = result.updatedFatigueX
                    )
                )
            }
            result
        }

        if (decision.shouldNotify && settings.jitaiNotificationsEnabled &&
            decision.title != null && decision.body != null
        ) {
            notificationScheduler.dispatchImmediateJitai(decision.title, decision.body)
        }
        return decision
    }

    /** Exports 100% of local user data as structured JSON for offline backup. */
    fun exportBackupJson(): String {
        val payload = BioEngineBackupPayload(
            exportedAtMs = clock.nowEpochMillis(),
            userState = repository.getUserState(),
            settings = repository.getSettings(),
            dailyLogs = repository.getAllDailyLogs(),
            stateSnapshots = repository.getAllStateSnapshots(),
            exerciseLogs = repository.getAllExerciseLogs(),
            caffeineLogs = repository.getAllCaffeineLogs(),
            deepWorkSessions = repository.getAllDeepWorkSessions(),
            eveningLightSamples = repository.getAllEveningLightSamples(),
            dailyOutputs = repository.getAllDailyOutputs(),
            notificationEvents = repository.getAllNotificationEvents()
        )
        return repository.json.encodeToString(payload)
    }

    /** Restores a JSON backup atomically inside a single SQLite transaction. */
    fun importBackupJson(rawJson: String) {
        val rawPayload = repository.json.decodeFromString<BioEngineBackupPayload>(rawJson)
        val payload = if (rawPayload.demoShiftToToday && rawPayload.dailyLogs.isNotEmpty()) {
            shiftPayloadToDate(rawPayload, clock.todayIso())
        } else {
            rawPayload
        }
        repository.inTransaction {
            val currentTheme = repository.getSettings().themeMode
            repository.clearAllUserData()
            repository.saveUserState(payload.userState)
            val restoredSettings = if (rawPayload.demoShiftToToday) {
                payload.settings.copy(themeMode = currentTheme)
            } else {
                payload.settings
            }
            repository.saveSettings(restoredSettings)
            payload.dailyLogs.forEach { repository.upsertDailyLog(it) }
            payload.stateSnapshots.forEach { (dateIso, state) ->
                repository.saveStateSnapshotBefore(dateIso, state)
            }
            payload.exerciseLogs.forEach { repository.insertExerciseLog(it) }
            payload.caffeineLogs.forEach { repository.insertCaffeineLog(it) }
            payload.deepWorkSessions.forEach { repository.insertDeepWorkSession(it) }
            payload.eveningLightSamples.forEach { repository.insertEveningLightSample(it) }
            payload.dailyOutputs.forEach { repository.upsertDailyOutput(it) }
            payload.notificationEvents.forEach { repository.insertNotificationEvent(it) }
        }
    }

    private fun shiftPayloadToDate(
        payload: BioEngineBackupPayload,
        targetLatestDateIso: String
    ): BioEngineBackupPayload {
        val latestDate = payload.dailyLogs.maxOf { LocalDate.parse(it.dateIso) }
        val targetDate = LocalDate.parse(targetLatestDateIso)
        val deltaDays = ChronoUnit.DAYS.between(latestDate, targetDate)
        if (deltaDays == 0L) return payload

        fun shiftIso(iso: String): String = LocalDate.parse(iso).plusDays(deltaDays).toString()
        fun shiftOpt(iso: String?): String? = iso?.let(::shiftIso)
        fun shiftState(st: UserState): UserState = st.copy(
            firstLogDate = shiftOpt(st.firstLogDate),
            lastLogDate = shiftOpt(st.lastLogDate),
            lastWeeklyRecalDate = shiftOpt(st.lastWeeklyRecalDate)
        )

        return payload.copy(
            userState = shiftState(payload.userState),
            dailyLogs = payload.dailyLogs.map { it.copy(dateIso = shiftIso(it.dateIso)) },
            stateSnapshots = payload.stateSnapshots.entries.associate { (k, v) -> shiftIso(k) to shiftState(v) },
            exerciseLogs = payload.exerciseLogs.map { it.copy(dateIso = shiftIso(it.dateIso)) },
            caffeineLogs = payload.caffeineLogs.map { it.copy(dateIso = shiftIso(it.dateIso)) },
            deepWorkSessions = payload.deepWorkSessions.map { it.copy(dateIso = shiftIso(it.dateIso)) },
            eveningLightSamples = payload.eveningLightSamples.map { it.copy(dateIso = shiftIso(it.dateIso)) },
            dailyOutputs = payload.dailyOutputs.map { it.copy(dateIso = shiftIso(it.dateIso)) },
            notificationEvents = payload.notificationEvents.map { it.copy(dateIso = shiftIso(it.dateIso)) }
        )
    }

    private fun ensureDailyLogAndSnapshot(dateIso: String, nowMs: Long): Pair<DailyLogRecord, UserState> {
        val existing = repository.getDailyLog(dateIso)
        if (existing != null) {
            val snap = repository.getStateSnapshotBefore(dateIso) ?: repository.getUserState()
            return existing to snap
        }
        val stateBefore = repository.getUserState()
        val prefill = getMorningPrefill(dateIso)
        val prep = SleepPreprocessingEngine.preprocess(prefill.suggestedBedRawMin, 10, prefill.suggestedWakeMin)
        // Neutral default (kss = 4, isFreeDay = false) so provisional log never pollutes Bayes S_base
        val provisional = DailyLogRecord(
            dateIso = dateIso,
            tBedRawMin = prefill.suggestedBedRawMin,
            tWakeMin = prefill.suggestedWakeMin,
            solMin = 10,
            kssMorning = 4,
            isFreeDay = false,
            tSleepHour = prep.tSleepHour,
            tstHours = prep.tstHours,
            createdAtMs = nowMs,
            updatedAtMs = nowMs
        )
        repository.upsertDailyLog(provisional)
        repository.saveStateSnapshotBefore(dateIso, stateBefore)
        return provisional to stateBefore
    }

    private fun recomputeDayInTransaction(
        log: DailyLogRecord,
        stateBefore: UserState,
        nowMs: Long
    ): Pair<DailyOutput, Pair<Double, Double>> {
        // Gap calculation for missing days
        val missingDays = if (stateBefore.lastLogDate != null) {
            val prev = LocalDate.parse(stateBefore.lastLogDate)
            val curr = LocalDate.parse(log.dateIso)
            val diff = ChronoUnit.DAYS.between(prev, curr).toInt()
            if (diff > 1) diff - 1 else 0
        } else {
            0
        }

        // F02: Bayesian S_base update
        val stateAfterBayes = SleepPreprocessingEngine.updateSBase(
            currentState = stateBefore,
            tstHours = log.tstHours,
            isFreeDay = log.isFreeDay,
            kssMorning = log.kssMorning
        )

        // F03: TPM, UMP, Caffeine, D_t, x_sleep, BIFURCATION
        val caffeineLogs = repository.getCaffeineLogs(log.dateIso)
        val wakeHour = CircularTime.minutesToHours(log.tWakeMin)
        val sleepDebtEval = AlertnessAndDebtEngine.evaluateDay(
            priorState = stateAfterBayes,
            tstHours = log.tstHours,
            tWakeHour = wakeHour,
            continuousWakeHours = log.continuousWakeHours,
            missingDaysBefore = missingDays,
            caffeineLogs = caffeineLogs
        )

        // F04: Rolling 14-day SRI / MSF_sc / SJL / C_align
        val recent14 = repository.getRecentDailyLogs(log.dateIso, 14)
        val circ = CircadianRegularityEngine.evaluate(
            entries = recent14.map { SleepDayEntry(it.dateIso, it.tSleepHour, it.tstHours, it.isFreeDay) },
            fallbackMsfSc = stateAfterBayes.msfSc
        )
        val totalLoggedDays = repository.countLoggedDays()
        val isLearningCircadian = totalLoggedDays < 14

        // F06: Anchor times, 6 schedule blocks, L_dw, B_dw, RPE_max, Exercise pillar
        val sBase = SleepPreprocessingEngine.clampedSBase(stateAfterBayes)
        val anchors = ScheduleAndExerciseEngine.anchorTimes(stateAfterBayes.msfSc, sBase)
        val lDw = ScheduleAndExerciseEngine.deepWorkBlockMinutes(sleepDebtEval.newDebtEff)
        val bDw = ScheduleAndExerciseEngine.deepWorkBreakMinutes(sleepDebtEval.newDebtEff)
        val exerciseLogs = repository.getExerciseLogs(log.dateIso)
        val exerEval = ScheduleAndExerciseEngine.evaluateExerciseDay(
            exerciseLogs = exerciseLogs,
            tBedHabHour = anchors.tBedHour,
            debtEffHours = sleepDebtEval.newDebtEff
        )
        val scheduleBlocks = ScheduleAndExerciseEngine.buildDailyScheduleBlocks(
            msfSc = stateAfterBayes.msfSc,
            sBase = sBase,
            debtEffHours = sleepDebtEval.newDebtEff
        )

        // F05: 7-night Recovery Plan + Strategic Nap Plan
        val recoveryPlan = RecoverySleepOptimizer.optimize7Nights(
            initialDebtHours = sleepDebtEval.newDebtEff,
            baseBedHour = anchors.tBedHour,
            baseWakeHour = anchors.tWakeHour
        )
        val kssAtPlus7 = RecoverySleepOptimizer.extractKssAtWakePlus7h(sleepDebtEval.alertnessCurve)
        val night1BedHour = recoveryPlan.firstOrNull()?.targetBedHour ?: anchors.tBedHour
        val napPlan = RecoverySleepOptimizer.planStrategicNap(
            debtEffHours = sleepDebtEval.newDebtEff,
            predictedKssAtWakePlus7h = kssAtPlus7,
            baseWakeHour = anchors.tWakeHour,
            night1BedHour = night1BedHour,
            isFreeDay = log.isFreeDay
        )

        // F07: 3-channel Digital Hygiene + Non-Compensatory DRS
        val dwSessions = repository.getDeepWorkSessions(log.dateIso)
        val lightSamples = repository.getEveningLightSamples(log.dateIso)
        val targetBedMin = CircularTime.hoursToMinutes(night1BedHour)
        val hygiene = DigitalHygieneAndDrsEngine.evaluateDigitalHygiene(
            deepWorkSessions = dwSessions,
            eveningSamples = lightSamples,
            fallbackAmbientLux = log.ambientLux,
            fallbackScrBrightness = log.scrBrightness,
            fallbackNightFilter = log.nightFilter,
            fallbackScreenOn = log.screenOnEvening,
            lastLeisureMin = log.lastLeisureMin,
            targetBedMin = targetBedMin,
            reopenCnt = log.reopenCnt,
            ed50Mel = stateAfterBayes.ed50Mel
        )

        val pillars = PillarScores(
            xSleep = sleepDebtEval.xSleep,
            cAlign = circ.cAlign,
            xExer = exerEval.xExer,
            dHyg = hygiene.dHyg
        )
        val drsBreakdown = DigitalHygieneAndDrsEngine.computeDrs(pillars)

        // F09: Safety Guardrails over rolling 21-day window
        val recent21 = repository.getRecentDailyLogs(log.dateIso, 21)
        val safetyFlags = SafetyGuardrailEngine.evaluate(
            todayIso = log.dateIso,
            recentLogs = recent21,
            bifurcationActive = sleepDebtEval.bifurcation
        )

        // Preserve live notification fatigue telemetry so editing/replaying sleep never resets X_t
        val liveState = repository.getUserState()
        val updatedState = stateAfterBayes.copy(
            tpmS = sleepDebtEval.newTpmSw,
            umpS = sleepDebtEval.newUmp.s,
            umpL = sleepDebtEval.newUmp.l,
            debtEff = sleepDebtEval.newDebtEff,
            notifFatigueX = liveState.notifFatigueX,
            lastFatigueEvalMs = liveState.lastFatigueEvalMs,
            lastWeeklyRecalDate = stateAfterBayes.lastWeeklyRecalDate ?: liveState.lastWeeklyRecalDate,
            firstLogDate = stateAfterBayes.firstLogDate ?: log.dateIso,
            lastLogDate = maxOfDateIso(stateAfterBayes.lastLogDate, log.dateIso),
            updatedAtMs = nowMs
        )
        repository.saveUserState(updatedState)

        val output = DailyOutput(
            dateIso = log.dateIso,
            drsScore = drsBreakdown.drs,
            pillarScores = pillars,
            sri = circ.sri,
            sjl = circ.sjl,
            debtEff = sleepDebtEval.newDebtEff,
            lDwMin = lDw,
            bDwMin = bDw,
            rpeMax = exerEval.rpeMax,
            alertnessCurve = sleepDebtEval.alertnessCurve,
            recoveryPlan = recoveryPlan,
            napPlan = napPlan,
            scheduleBlocks = scheduleBlocks,
            safetyFlags = safetyFlags,
            isLearningCircadian = isLearningCircadian,
            computedAtMs = nowMs
        )
        repository.upsertDailyOutput(output)

        return output to (anchors.tWakeHour to anchors.tBedHour)
    }

    /**
     * Chronologically replays all daily logs from [startDateIso] through the latest logged date,
     * ensuring editing or backfilling a past day keeps S_base, UMP, debt_eff, and snapshots 100% consistent.
     */
    private fun replayFromDateInTransaction(
        startDateIso: String,
        nowMs: Long
    ): Pair<DailyOutput, Pair<Double, Double>> {
        val allLogs = repository.getAllDailyLogs()
        val startIdx = allLogs.indexOfFirst { it.dateIso == startDateIso }
        require(startIdx >= 0) { "No daily_log found for $startDateIso" }

        // If we already have a snapshot for startDateIso and it's either the first log or has a known prior,
        // start from that snapshot; if inserting a brand-new historical date before existing logs,
        // replay from the nearest earlier snapshot (or Day 0 UserState if before all logs).
        val existingSnap = repository.getStateSnapshotBefore(startDateIso)
        val (replayStartIdx, initialState) = when {
            existingSnap != null -> startIdx to existingSnap
            startIdx == 0 -> 0 to UserState(
                msfSc = repository.getUserState().msfSc,
                circadianPhaseP = repository.getUserState().circadianPhaseP,
                ed50Mel = repository.getUserState().ed50Mel,
                notifFatigueX = repository.getUserState().notifFatigueX,
                lastFatigueEvalMs = repository.getUserState().lastFatigueEvalMs,
                lastWeeklyRecalDate = repository.getUserState().lastWeeklyRecalDate
            )
            startIdx == allLogs.lastIndex -> startIdx to repository.getUserState()
            else -> {
                // Inserted between earlier and later logs: replay from the day right before startIdx
                val prevDate = allLogs[startIdx - 1].dateIso
                val prevSnap = repository.getStateSnapshotBefore(prevDate) ?: UserState()
                (startIdx - 1) to prevSnap
            }
        }

        var runningState = initialState
        var targetResult: Pair<DailyOutput, Pair<Double, Double>>? = null
        var latestResult: Pair<DailyOutput, Pair<Double, Double>>? = null

        for (i in replayStartIdx until allLogs.size) {
            val dayLog = allLogs[i]
            repository.saveStateSnapshotBefore(dayLog.dateIso, runningState)
            val res = recomputeDayInTransaction(dayLog, runningState, nowMs)
            runningState = repository.getUserState()
            if (dayLog.dateIso == startDateIso) {
                targetResult = res
            }
            latestResult = res
        }

        // Return the output for the edited day while keeping UserState & latest day's fixed slots synced
        return targetResult ?: latestResult!!
    }

    private fun scheduleFixedSlotsIfEnabled(output: DailyOutput, baseWakeHour: Double, baseBedHour: Double) {
        val settings = repository.getSettings()
        if (settings.fixedNotificationsEnabled) {
            val slots = JitaiNotificationEngine.buildFixedSlots(output, baseWakeHour, baseBedHour)
            notificationScheduler.scheduleFixedSlots(output.dateIso, slots)
        }
    }

    private fun maxOfDateIso(a: String?, b: String): String {
        if (a == null) return b
        return if (LocalDate.parse(a).isAfter(LocalDate.parse(b))) a else b
    }
}
