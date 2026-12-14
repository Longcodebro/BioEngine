package com.bioengine.core.db

import com.bioengine.core.model.ActiveDeepWorkTimerRecord
import com.bioengine.core.model.AlertnessPoint
import com.bioengine.core.model.AppSettings
import com.bioengine.core.model.CaffeineLog
import com.bioengine.core.model.DailyLogRecord
import com.bioengine.core.model.DailyOutput
import com.bioengine.core.model.DeepWorkSession
import com.bioengine.core.model.DeepWorkType
import com.bioengine.core.model.EveningLightSample
import com.bioengine.core.model.ExerciseLog
import com.bioengine.core.model.NapPlan
import com.bioengine.core.model.NotificationEventRecord
import com.bioengine.core.model.PillarScores
import com.bioengine.core.model.RecoveryNight
import com.bioengine.core.model.SafetyFlag
import com.bioengine.core.model.ScheduleBlock
import com.bioengine.core.model.UserState
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class BioEngineRepository(
    private val db: SqlDatabase
) {
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun <T> inTransaction(block: () -> T): T = db.inTransaction(block)

    fun getUserState(): UserState {
        return db.queryOne(
            """
            SELECT s_base_mu, s_base_var, n_cal, sum_tst_cal, msf_sc, circadian_phase_p,
                   tpm_s, ump_s, ump_l, debt_eff, ed50_mel, notif_fatigue_x,
                   last_fatigue_eval_ms, first_log_date, last_log_date,
                   last_weekly_recal_date, updated_at_ms
            FROM user_state WHERE id = 1
            """.trimIndent()
        ) { c ->
            UserState(
                sBaseMu = c.getDouble(0),
                sBaseVar = c.getDouble(1),
                nCal = c.getInt(2),
                sumTstCal = c.getDouble(3),
                msfSc = c.getDouble(4),
                circadianPhaseP = c.getDouble(5),
                tpmS = c.getDouble(6),
                umpS = c.getDouble(7),
                umpL = c.getDouble(8),
                debtEff = c.getDouble(9),
                ed50Mel = c.getDouble(10),
                notifFatigueX = c.getDouble(11),
                lastFatigueEvalMs = c.getLong(12),
                firstLogDate = c.getStringOrNull(13),
                lastLogDate = c.getStringOrNull(14),
                lastWeeklyRecalDate = c.getStringOrNull(15),
                updatedAtMs = c.getLong(16)
            )
        } ?: UserState()
    }

    fun saveUserState(state: UserState) {
        db.execute(
            """
            INSERT INTO user_state (
                id, s_base_mu, s_base_var, n_cal, sum_tst_cal, msf_sc, circadian_phase_p,
                tpm_s, ump_s, ump_l, debt_eff, ed50_mel, notif_fatigue_x,
                last_fatigue_eval_ms, first_log_date, last_log_date,
                last_weekly_recal_date, updated_at_ms
            ) VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                s_base_mu = excluded.s_base_mu,
                s_base_var = excluded.s_base_var,
                n_cal = excluded.n_cal,
                sum_tst_cal = excluded.sum_tst_cal,
                msf_sc = excluded.msf_sc,
                circadian_phase_p = excluded.circadian_phase_p,
                tpm_s = excluded.tpm_s,
                ump_s = excluded.ump_s,
                ump_l = excluded.ump_l,
                debt_eff = excluded.debt_eff,
                ed50_mel = excluded.ed50_mel,
                notif_fatigue_x = excluded.notif_fatigue_x,
                last_fatigue_eval_ms = excluded.last_fatigue_eval_ms,
                first_log_date = excluded.first_log_date,
                last_log_date = excluded.last_log_date,
                last_weekly_recal_date = excluded.last_weekly_recal_date,
                updated_at_ms = excluded.updated_at_ms
            """.trimIndent(),
            listOf(
                state.sBaseMu,
                state.sBaseVar,
                state.nCal,
                state.sumTstCal,
                state.msfSc,
                state.circadianPhaseP,
                state.tpmS,
                state.umpS,
                state.umpL,
                state.debtEff,
                state.ed50Mel,
                state.notifFatigueX,
                state.lastFatigueEvalMs,
                state.firstLogDate,
                state.lastLogDate,
                state.lastWeeklyRecalDate,
                state.updatedAtMs
            )
        )
    }

    fun getDailyLog(dateIso: String): DailyLogRecord? {
        return db.queryOne(
            """
            SELECT date_iso, t_bed_raw_min, t_wake_min, sol_min, kss_morning, is_free_day,
                   t_sleep_hour, tst_hours, continuous_wake_hours, last_leisure_min, reopen_cnt,
                   ambient_lux, scr_brightness, night_filter, screen_on_evening, score_view_count,
                   created_at_ms, updated_at_ms
            FROM daily_logs WHERE date_iso = ?
            """.trimIndent(),
            listOf(dateIso),
            ::mapDailyLog
        )
    }

    fun getRecentDailyLogs(upToDateIso: String, limit: Int): List<DailyLogRecord> {
        return db.query(
            """
            SELECT date_iso, t_bed_raw_min, t_wake_min, sol_min, kss_morning, is_free_day,
                   t_sleep_hour, tst_hours, continuous_wake_hours, last_leisure_min, reopen_cnt,
                   ambient_lux, scr_brightness, night_filter, screen_on_evening, score_view_count,
                   created_at_ms, updated_at_ms
            FROM daily_logs
            WHERE date_iso <= ?
            ORDER BY date_iso DESC
            LIMIT ?
            """.trimIndent(),
            listOf(upToDateIso, limit),
            ::mapDailyLog
        ).reversed()
    }

    fun getDailyLogsFrom(fromDateIso: String): List<DailyLogRecord> {
        return db.query(
            """
            SELECT date_iso, t_bed_raw_min, t_wake_min, sol_min, kss_morning, is_free_day,
                   t_sleep_hour, tst_hours, continuous_wake_hours, last_leisure_min, reopen_cnt,
                   ambient_lux, scr_brightness, night_filter, screen_on_evening, score_view_count,
                   created_at_ms, updated_at_ms
            FROM daily_logs
            WHERE date_iso >= ?
            ORDER BY date_iso ASC
            """.trimIndent(),
            listOf(fromDateIso),
            ::mapDailyLog
        )
    }

    fun getAllDailyLogs(): List<DailyLogRecord> {
        return db.query(
            """
            SELECT date_iso, t_bed_raw_min, t_wake_min, sol_min, kss_morning, is_free_day,
                   t_sleep_hour, tst_hours, continuous_wake_hours, last_leisure_min, reopen_cnt,
                   ambient_lux, scr_brightness, night_filter, screen_on_evening, score_view_count,
                   created_at_ms, updated_at_ms
            FROM daily_logs ORDER BY date_iso ASC
            """.trimIndent(),
            mapper = ::mapDailyLog
        )
    }

    fun countLoggedDays(): Int =
        db.queryOne("SELECT COUNT(*) FROM daily_logs") { it.getInt(0) } ?: 0

    fun upsertDailyLog(log: DailyLogRecord) {
        db.execute(
            """
            INSERT INTO daily_logs (
                date_iso, t_bed_raw_min, t_wake_min, sol_min, kss_morning, is_free_day,
                t_sleep_hour, tst_hours, continuous_wake_hours, last_leisure_min, reopen_cnt,
                ambient_lux, scr_brightness, night_filter, screen_on_evening, score_view_count,
                created_at_ms, updated_at_ms
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(date_iso) DO UPDATE SET
                t_bed_raw_min = excluded.t_bed_raw_min,
                t_wake_min = excluded.t_wake_min,
                sol_min = excluded.sol_min,
                kss_morning = excluded.kss_morning,
                is_free_day = excluded.is_free_day,
                t_sleep_hour = excluded.t_sleep_hour,
                tst_hours = excluded.tst_hours,
                continuous_wake_hours = excluded.continuous_wake_hours,
                last_leisure_min = excluded.last_leisure_min,
                reopen_cnt = excluded.reopen_cnt,
                ambient_lux = excluded.ambient_lux,
                scr_brightness = excluded.scr_brightness,
                night_filter = excluded.night_filter,
                screen_on_evening = excluded.screen_on_evening,
                score_view_count = excluded.score_view_count,
                updated_at_ms = excluded.updated_at_ms
            """.trimIndent(),
            listOf(
                log.dateIso,
                log.tBedRawMin,
                log.tWakeMin,
                log.solMin,
                log.kssMorning,
                log.isFreeDay,
                log.tSleepHour,
                log.tstHours,
                log.continuousWakeHours,
                log.lastLeisureMin,
                log.reopenCnt,
                log.ambientLux,
                log.scrBrightness,
                log.nightFilter,
                log.screenOnEvening,
                log.scoreViewCount,
                log.createdAtMs,
                log.updatedAtMs
            )
        )
    }

    fun getStateSnapshotBefore(dateIso: String): UserState? {
        val raw = db.queryOne(
            "SELECT state_before_json FROM daily_state_snapshots WHERE date_iso = ?",
            listOf(dateIso)
        ) { it.getString(0) } ?: return null
        return json.decodeFromString<UserState>(raw)
    }

    fun saveStateSnapshotBefore(dateIso: String, stateBefore: UserState) {
        db.execute(
            """
            INSERT INTO daily_state_snapshots (date_iso, state_before_json)
            VALUES (?, ?)
            ON CONFLICT(date_iso) DO UPDATE SET state_before_json = excluded.state_before_json
            """.trimIndent(),
            listOf(dateIso, json.encodeToString(stateBefore))
        )
    }

    fun getActiveDeepWorkTimer(): ActiveDeepWorkTimerRecord? {
        val raw = db.queryOne("SELECT value FROM app_settings WHERE key = ?", listOf(KEY_ACTIVE_DW_TIMER)) {
            it.getString(0)
        } ?: return null
        return runCatching { json.decodeFromString<ActiveDeepWorkTimerRecord>(raw) }.getOrNull()
    }

    fun saveActiveDeepWorkTimer(record: ActiveDeepWorkTimerRecord) {
        db.execute(
            """
            INSERT INTO app_settings (key, value) VALUES (?, ?)
            ON CONFLICT(key) DO UPDATE SET value = excluded.value
            """.trimIndent(),
            listOf(KEY_ACTIVE_DW_TIMER, json.encodeToString(record))
        )
    }

    fun clearActiveDeepWorkTimer() {
        db.execute("DELETE FROM app_settings WHERE key = ?", listOf(KEY_ACTIVE_DW_TIMER))
    }

    fun getAllStateSnapshots(): Map<String, UserState> {
        return db.query("SELECT date_iso, state_before_json FROM daily_state_snapshots") { c ->
            c.getString(0) to json.decodeFromString<UserState>(c.getString(1))
        }.toMap()
    }

    fun getExerciseLogs(dateIso: String): List<ExerciseLog> {
        return db.query(
            "SELECT id, date_iso, duration_min, end_time_min, rpe, created_at_ms FROM exercise_logs WHERE date_iso = ? ORDER BY id ASC",
            listOf(dateIso)
        ) { c ->
            ExerciseLog(c.getLong(0), c.getString(1), c.getInt(2), c.getInt(3), c.getInt(4), c.getLong(5))
        }
    }

    fun getAllExerciseLogs(): List<ExerciseLog> {
        return db.query(
            "SELECT id, date_iso, duration_min, end_time_min, rpe, created_at_ms FROM exercise_logs ORDER BY date_iso ASC, id ASC"
        ) { c ->
            ExerciseLog(c.getLong(0), c.getString(1), c.getInt(2), c.getInt(3), c.getInt(4), c.getLong(5))
        }
    }

    fun insertExerciseLog(log: ExerciseLog): Long {
        return db.insertAndReturnRowId(
            "INSERT INTO exercise_logs (date_iso, duration_min, end_time_min, rpe, created_at_ms) VALUES (?, ?, ?, ?, ?)",
            listOf(log.dateIso, log.durationMin, log.endTimeMin, log.rpe, log.createdAtMs)
        )
    }

    fun deleteExerciseLog(id: Long) {
        db.execute("DELETE FROM exercise_logs WHERE id = ?", listOf(id))
    }

    fun getCaffeineLogs(dateIso: String): List<CaffeineLog> {
        return db.query(
            "SELECT id, date_iso, amount_mg, intake_time_min, created_at_ms FROM caffeine_logs WHERE date_iso = ? ORDER BY id ASC",
            listOf(dateIso)
        ) { c ->
            CaffeineLog(c.getLong(0), c.getString(1), c.getDouble(2), c.getInt(3), c.getLong(4))
        }
    }

    fun getAllCaffeineLogs(): List<CaffeineLog> {
        return db.query(
            "SELECT id, date_iso, amount_mg, intake_time_min, created_at_ms FROM caffeine_logs ORDER BY date_iso ASC, id ASC"
        ) { c ->
            CaffeineLog(c.getLong(0), c.getString(1), c.getDouble(2), c.getInt(3), c.getLong(4))
        }
    }

    fun insertCaffeineLog(log: CaffeineLog): Long {
        return db.insertAndReturnRowId(
            "INSERT INTO caffeine_logs (date_iso, amount_mg, intake_time_min, created_at_ms) VALUES (?, ?, ?, ?)",
            listOf(log.dateIso, log.amountMg, log.intakeTimeMin, log.createdAtMs)
        )
    }

    fun deleteCaffeineLog(id: Long) {
        db.execute("DELETE FROM caffeine_logs WHERE id = ?", listOf(id))
    }

    fun getDeepWorkSessions(dateIso: String): List<DeepWorkSession> {
        return db.query(
            """
            SELECT id, date_iso, start_time_min, end_time_min, duration_min, dw_type,
                   unlock_cnt, switch_cnt, dist_min, interruption_durations_json,
                   afi_score, effective_dw_min, created_at_ms
            FROM deep_work_sessions WHERE date_iso = ? ORDER BY id ASC
            """.trimIndent(),
            listOf(dateIso),
            ::mapDeepWorkSession
        )
    }

    fun getAllDeepWorkSessions(): List<DeepWorkSession> {
        return db.query(
            """
            SELECT id, date_iso, start_time_min, end_time_min, duration_min, dw_type,
                   unlock_cnt, switch_cnt, dist_min, interruption_durations_json,
                   afi_score, effective_dw_min, created_at_ms
            FROM deep_work_sessions ORDER BY date_iso ASC, id ASC
            """.trimIndent(),
            mapper = ::mapDeepWorkSession
        )
    }

    fun insertDeepWorkSession(session: DeepWorkSession): Long {
        return db.insertAndReturnRowId(
            """
            INSERT INTO deep_work_sessions (
                date_iso, start_time_min, end_time_min, duration_min, dw_type,
                unlock_cnt, switch_cnt, dist_min, interruption_durations_json,
                afi_score, effective_dw_min, created_at_ms
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            listOf(
                session.dateIso,
                session.startTimeMin,
                session.endTimeMin,
                session.durationMin,
                session.dwType.name,
                session.unlockCnt,
                session.switchCnt,
                session.distMin,
                json.encodeToString(session.interruptionDurationsMin),
                session.afiScore,
                session.effectiveDwMin,
                session.createdAtMs
            )
        )
    }

    fun getEveningLightSamples(dateIso: String): List<EveningLightSample> {
        return db.query(
            """
            SELECT id, date_iso, sample_time_min, ambient_lux, scr_brightness,
                   night_filter, screen_on, e_mel, m_supp
            FROM evening_light_samples WHERE date_iso = ? ORDER BY id ASC
            """.trimIndent(),
            listOf(dateIso)
        ) { c ->
            EveningLightSample(
                id = c.getLong(0),
                dateIso = c.getString(1),
                sampleTimeMin = c.getInt(2),
                ambientLux = c.getDouble(3),
                scrBrightness = c.getDouble(4),
                nightFilter = c.getInt(5) != 0,
                screenOn = c.getInt(6) != 0,
                eMel = c.getDouble(7),
                mSupp = c.getDouble(8)
            )
        }
    }

    fun getAllEveningLightSamples(): List<EveningLightSample> {
        return db.query(
            """
            SELECT id, date_iso, sample_time_min, ambient_lux, scr_brightness,
                   night_filter, screen_on, e_mel, m_supp
            FROM evening_light_samples ORDER BY date_iso ASC, id ASC
            """.trimIndent()
        ) { c ->
            EveningLightSample(
                id = c.getLong(0),
                dateIso = c.getString(1),
                sampleTimeMin = c.getInt(2),
                ambientLux = c.getDouble(3),
                scrBrightness = c.getDouble(4),
                nightFilter = c.getInt(5) != 0,
                screenOn = c.getInt(6) != 0,
                eMel = c.getDouble(7),
                mSupp = c.getDouble(8)
            )
        }
    }

    fun insertEveningLightSample(sample: EveningLightSample): Long {
        return db.insertAndReturnRowId(
            """
            INSERT INTO evening_light_samples (
                date_iso, sample_time_min, ambient_lux, scr_brightness,
                night_filter, screen_on, e_mel, m_supp
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            listOf(
                sample.dateIso,
                sample.sampleTimeMin,
                sample.ambientLux,
                sample.scrBrightness,
                sample.nightFilter,
                sample.screenOn,
                sample.eMel,
                sample.mSupp
            )
        )
    }

    fun getDailyOutput(dateIso: String): DailyOutput? {
        return db.queryOne(
            """
            SELECT date_iso, drs_score, x_sleep, c_align, x_exer, d_hyg, sri, sjl,
                   debt_eff, l_dw_min, b_dw_min, rpe_max, alertness_curve_json,
                   recovery_plan_json, nap_plan_json, schedule_blocks_json,
                   safety_flags_json, is_learning_circadian, computed_at_ms
            FROM daily_outputs WHERE date_iso = ?
            """.trimIndent(),
            listOf(dateIso),
            ::mapDailyOutput
        )
    }

    fun getRecentDailyOutputs(limit: Int): List<DailyOutput> {
        return db.query(
            """
            SELECT date_iso, drs_score, x_sleep, c_align, x_exer, d_hyg, sri, sjl,
                   debt_eff, l_dw_min, b_dw_min, rpe_max, alertness_curve_json,
                   recovery_plan_json, nap_plan_json, schedule_blocks_json,
                   safety_flags_json, is_learning_circadian, computed_at_ms
            FROM daily_outputs ORDER BY date_iso DESC LIMIT ?
            """.trimIndent(),
            listOf(limit),
            ::mapDailyOutput
        ).reversed()
    }

    fun getAllDailyOutputs(): List<DailyOutput> {
        return db.query(
            """
            SELECT date_iso, drs_score, x_sleep, c_align, x_exer, d_hyg, sri, sjl,
                   debt_eff, l_dw_min, b_dw_min, rpe_max, alertness_curve_json,
                   recovery_plan_json, nap_plan_json, schedule_blocks_json,
                   safety_flags_json, is_learning_circadian, computed_at_ms
            FROM daily_outputs ORDER BY date_iso ASC
            """.trimIndent(),
            mapper = ::mapDailyOutput
        )
    }

    fun upsertDailyOutput(output: DailyOutput) {
        db.execute(
            """
            INSERT INTO daily_outputs (
                date_iso, drs_score, x_sleep, c_align, x_exer, d_hyg, sri, sjl,
                debt_eff, l_dw_min, b_dw_min, rpe_max, alertness_curve_json,
                recovery_plan_json, nap_plan_json, schedule_blocks_json,
                safety_flags_json, is_learning_circadian, computed_at_ms
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(date_iso) DO UPDATE SET
                drs_score = excluded.drs_score,
                x_sleep = excluded.x_sleep,
                c_align = excluded.c_align,
                x_exer = excluded.x_exer,
                d_hyg = excluded.d_hyg,
                sri = excluded.sri,
                sjl = excluded.sjl,
                debt_eff = excluded.debt_eff,
                l_dw_min = excluded.l_dw_min,
                b_dw_min = excluded.b_dw_min,
                rpe_max = excluded.rpe_max,
                alertness_curve_json = excluded.alertness_curve_json,
                recovery_plan_json = excluded.recovery_plan_json,
                nap_plan_json = excluded.nap_plan_json,
                schedule_blocks_json = excluded.schedule_blocks_json,
                safety_flags_json = excluded.safety_flags_json,
                is_learning_circadian = excluded.is_learning_circadian,
                computed_at_ms = excluded.computed_at_ms
            """.trimIndent(),
            listOf(
                output.dateIso,
                output.drsScore,
                output.pillarScores.xSleep,
                output.pillarScores.cAlign,
                output.pillarScores.xExer,
                output.pillarScores.dHyg,
                output.sri,
                output.sjl,
                output.debtEff,
                output.lDwMin,
                output.bDwMin,
                output.rpeMax,
                json.encodeToString(output.alertnessCurve),
                json.encodeToString(output.recoveryPlan),
                output.napPlan?.let { json.encodeToString(it) },
                json.encodeToString(output.scheduleBlocks),
                json.encodeToString(output.safetyFlags.toList()),
                output.isLearningCircadian,
                output.computedAtMs
            )
        )
    }

    fun insertNotificationEvent(event: NotificationEventRecord): Long {
        return db.insertAndReturnRowId(
            """
            INSERT INTO notification_events (
                date_iso, slot_type, category, title, body,
                triggered_at_ms, counted_as_jitai, fatigue_x_after
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            listOf(
                event.dateIso,
                event.slotType,
                event.category,
                event.title,
                event.body,
                event.triggeredAtMs,
                event.countedAsJitai,
                event.fatigueXAfter
            )
        )
    }

    fun countJitaiSentOn(dateIso: String): Int =
        db.queryOne(
            "SELECT COUNT(*) FROM notification_events WHERE date_iso = ? AND counted_as_jitai = 1",
            listOf(dateIso)
        ) { it.getInt(0) } ?: 0

    fun getAllNotificationEvents(): List<NotificationEventRecord> {
        return db.query(
            """
            SELECT id, date_iso, slot_type, category, title, body,
                   triggered_at_ms, counted_as_jitai, fatigue_x_after
            FROM notification_events ORDER BY id ASC
            """.trimIndent()
        ) { c ->
            NotificationEventRecord(
                id = c.getLong(0),
                dateIso = c.getString(1),
                slotType = c.getString(2),
                category = c.getString(3),
                title = c.getString(4),
                body = c.getString(5),
                triggeredAtMs = c.getLong(6),
                countedAsJitai = c.getInt(7) != 0,
                fatigueXAfter = c.getDouble(8)
            )
        }
    }

    fun getSettings(): AppSettings {
        val raw = db.queryOne("SELECT value FROM app_settings WHERE key = ?", listOf(KEY_APP_SETTINGS)) {
            it.getString(0)
        } ?: return AppSettings()
        return runCatching { json.decodeFromString<AppSettings>(raw) }.getOrDefault(AppSettings())
    }

    fun saveSettings(settings: AppSettings) {
        db.execute(
            """
            INSERT INTO app_settings (key, value) VALUES (?, ?)
            ON CONFLICT(key) DO UPDATE SET value = excluded.value
            """.trimIndent(),
            listOf(KEY_APP_SETTINGS, json.encodeToString(settings))
        )
    }

    fun clearAllUserData() {
        db.execute("DELETE FROM notification_events")
        db.execute("DELETE FROM daily_outputs")
        db.execute("DELETE FROM evening_light_samples")
        db.execute("DELETE FROM deep_work_sessions")
        db.execute("DELETE FROM caffeine_logs")
        db.execute("DELETE FROM exercise_logs")
        db.execute("DELETE FROM daily_state_snapshots")
        db.execute("DELETE FROM daily_logs")
        db.execute("DELETE FROM app_settings")
    }

    private fun mapDailyLog(c: SqlCursor): DailyLogRecord = DailyLogRecord(
        dateIso = c.getString(0),
        tBedRawMin = c.getInt(1),
        tWakeMin = c.getInt(2),
        solMin = c.getInt(3),
        kssMorning = c.getInt(4),
        isFreeDay = c.getInt(5) != 0,
        tSleepHour = c.getDouble(6),
        tstHours = c.getDouble(7),
        continuousWakeHours = c.getDoubleOrNull(8),
        lastLeisureMin = c.getIntOrNull(9),
        reopenCnt = c.getInt(10),
        ambientLux = c.getDoubleOrNull(11),
        scrBrightness = c.getDoubleOrNull(12),
        nightFilter = c.getInt(13) != 0,
        screenOnEvening = c.getInt(14) != 0,
        scoreViewCount = c.getInt(15),
        createdAtMs = c.getLong(16),
        updatedAtMs = c.getLong(17)
    )

    private fun mapDeepWorkSession(c: SqlCursor): DeepWorkSession = DeepWorkSession(
        id = c.getLong(0),
        dateIso = c.getString(1),
        startTimeMin = c.getInt(2),
        endTimeMin = c.getInt(3),
        durationMin = c.getDouble(4),
        dwType = runCatching { DeepWorkType.valueOf(c.getString(5)) }.getOrDefault(DeepWorkType.ANALYTICAL),
        unlockCnt = c.getInt(6),
        switchCnt = c.getInt(7),
        distMin = c.getDouble(8),
        interruptionDurationsMin = runCatching {
            json.decodeFromString<List<Double>>(c.getString(9))
        }.getOrDefault(emptyList()),
        afiScore = c.getDouble(10),
        effectiveDwMin = c.getDouble(11),
        createdAtMs = c.getLong(12)
    )

    private fun mapDailyOutput(c: SqlCursor): DailyOutput {
        val napRaw = c.getStringOrNull(14)
        return DailyOutput(
            dateIso = c.getString(0),
            drsScore = c.getDouble(1),
            pillarScores = PillarScores(
                xSleep = c.getDouble(2),
                cAlign = c.getDouble(3),
                xExer = c.getDouble(4),
                dHyg = c.getDouble(5)
            ),
            sri = c.getDouble(6),
            sjl = c.getDouble(7),
            debtEff = c.getDouble(8),
            lDwMin = c.getDouble(9),
            bDwMin = c.getDouble(10),
            rpeMax = c.getDouble(11),
            alertnessCurve = json.decodeFromString<List<AlertnessPoint>>(c.getString(12)),
            recoveryPlan = json.decodeFromString<List<RecoveryNight>>(c.getString(13)),
            napPlan = napRaw?.let { json.decodeFromString<NapPlan>(it) },
            scheduleBlocks = json.decodeFromString<List<ScheduleBlock>>(c.getString(15)),
            safetyFlags = json.decodeFromString<List<SafetyFlag>>(c.getString(16)).toSet(),
            isLearningCircadian = c.getInt(17) != 0,
            computedAtMs = c.getLong(18)
        )
    }

    companion object {
        private const val KEY_APP_SETTINGS = "app_settings_json"
        private const val KEY_ACTIVE_DW_TIMER = "active_deep_work_timer_json"
    }
}
