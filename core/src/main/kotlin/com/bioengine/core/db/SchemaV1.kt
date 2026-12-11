package com.bioengine.core.db

object SchemaV1 {
    const val VERSION: Int = 1

    val ddlStatements: List<String> = listOf(
        """
        CREATE TABLE IF NOT EXISTS user_state (
            id INTEGER PRIMARY KEY CHECK (id = 1),
            s_base_mu REAL NOT NULL DEFAULT 8.0,
            s_base_var REAL NOT NULL DEFAULT 0.5625,
            n_cal INTEGER NOT NULL DEFAULT 0,
            sum_tst_cal REAL NOT NULL DEFAULT 0.0,
            msf_sc REAL NOT NULL DEFAULT 3.5,
            circadian_phase_p REAL NOT NULL DEFAULT 16.8,
            tpm_s REAL NOT NULL DEFAULT 13.82,
            ump_s REAL NOT NULL DEFAULT 176.0,
            ump_l REAL NOT NULL DEFAULT 140.0,
            debt_eff REAL NOT NULL DEFAULT 0.0,
            ed50_mel REAL NOT NULL DEFAULT 14.0,
            notif_fatigue_x REAL NOT NULL DEFAULT 0.0,
            last_fatigue_eval_ms INTEGER NOT NULL DEFAULT 0,
            first_log_date TEXT,
            last_log_date TEXT,
            last_weekly_recal_date TEXT,
            updated_at_ms INTEGER NOT NULL DEFAULT 0
        )
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS daily_logs (
            date_iso TEXT PRIMARY KEY,
            t_bed_raw_min INTEGER NOT NULL,
            t_wake_min INTEGER NOT NULL,
            sol_min INTEGER NOT NULL,
            kss_morning INTEGER NOT NULL,
            is_free_day INTEGER NOT NULL,
            t_sleep_hour REAL NOT NULL,
            tst_hours REAL NOT NULL,
            continuous_wake_hours REAL,
            last_leisure_min INTEGER,
            reopen_cnt INTEGER NOT NULL DEFAULT 0,
            ambient_lux REAL,
            scr_brightness REAL,
            night_filter INTEGER NOT NULL DEFAULT 0,
            screen_on_evening INTEGER NOT NULL DEFAULT 0,
            score_view_count INTEGER NOT NULL DEFAULT 0,
            created_at_ms INTEGER NOT NULL,
            updated_at_ms INTEGER NOT NULL
        )
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS exercise_logs (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            date_iso TEXT NOT NULL,
            duration_min INTEGER NOT NULL,
            end_time_min INTEGER NOT NULL,
            rpe INTEGER NOT NULL,
            created_at_ms INTEGER NOT NULL,
            FOREIGN KEY (date_iso) REFERENCES daily_logs(date_iso) ON DELETE CASCADE
        )
        """.trimIndent(),
        "CREATE INDEX IF NOT EXISTS idx_exercise_logs_date ON exercise_logs(date_iso)",
        """
        CREATE TABLE IF NOT EXISTS caffeine_logs (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            date_iso TEXT NOT NULL,
            amount_mg REAL NOT NULL,
            intake_time_min INTEGER NOT NULL,
            created_at_ms INTEGER NOT NULL,
            FOREIGN KEY (date_iso) REFERENCES daily_logs(date_iso) ON DELETE CASCADE
        )
        """.trimIndent(),
        "CREATE INDEX IF NOT EXISTS idx_caffeine_logs_date ON caffeine_logs(date_iso)",
        """
        CREATE TABLE IF NOT EXISTS deep_work_sessions (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            date_iso TEXT NOT NULL,
            start_time_min INTEGER NOT NULL,
            end_time_min INTEGER NOT NULL,
            duration_min REAL NOT NULL,
            dw_type TEXT NOT NULL,
            unlock_cnt INTEGER NOT NULL DEFAULT 0,
            switch_cnt INTEGER NOT NULL DEFAULT 0,
            dist_min REAL NOT NULL DEFAULT 0.0,
            interruption_durations_json TEXT NOT NULL DEFAULT '[]',
            afi_score REAL NOT NULL DEFAULT 0.0,
            effective_dw_min REAL NOT NULL DEFAULT 0.0,
            created_at_ms INTEGER NOT NULL,
            FOREIGN KEY (date_iso) REFERENCES daily_logs(date_iso) ON DELETE CASCADE
        )
        """.trimIndent(),
        "CREATE INDEX IF NOT EXISTS idx_dw_sessions_date ON deep_work_sessions(date_iso)",
        """
        CREATE TABLE IF NOT EXISTS evening_light_samples (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            date_iso TEXT NOT NULL,
            sample_time_min INTEGER NOT NULL,
            ambient_lux REAL NOT NULL,
            scr_brightness REAL NOT NULL,
            night_filter INTEGER NOT NULL,
            screen_on INTEGER NOT NULL,
            e_mel REAL NOT NULL,
            m_supp REAL NOT NULL,
            FOREIGN KEY (date_iso) REFERENCES daily_logs(date_iso) ON DELETE CASCADE
        )
        """.trimIndent(),
        "CREATE INDEX IF NOT EXISTS idx_evening_light_date ON evening_light_samples(date_iso)",
        """
        CREATE TABLE IF NOT EXISTS daily_outputs (
            date_iso TEXT PRIMARY KEY,
            drs_score REAL NOT NULL,
            x_sleep REAL NOT NULL,
            c_align REAL NOT NULL,
            x_exer REAL NOT NULL,
            d_hyg REAL NOT NULL,
            sri REAL NOT NULL,
            sjl REAL NOT NULL,
            debt_eff REAL NOT NULL,
            l_dw_min REAL NOT NULL,
            b_dw_min REAL NOT NULL,
            rpe_max REAL NOT NULL,
            alertness_curve_json TEXT NOT NULL,
            recovery_plan_json TEXT NOT NULL,
            nap_plan_json TEXT,
            schedule_blocks_json TEXT NOT NULL,
            safety_flags_json TEXT NOT NULL,
            is_learning_circadian INTEGER NOT NULL,
            computed_at_ms INTEGER NOT NULL,
            FOREIGN KEY (date_iso) REFERENCES daily_logs(date_iso) ON DELETE CASCADE
        )
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS notification_events (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            date_iso TEXT NOT NULL,
            slot_type TEXT NOT NULL,
            category TEXT NOT NULL,
            title TEXT NOT NULL,
            body TEXT NOT NULL,
            triggered_at_ms INTEGER NOT NULL,
            counted_as_jitai INTEGER NOT NULL DEFAULT 0,
            fatigue_x_after REAL NOT NULL DEFAULT 0.0
        )
        """.trimIndent(),
        "CREATE INDEX IF NOT EXISTS idx_notif_events_date ON notification_events(date_iso)",
        """
        CREATE TABLE IF NOT EXISTS app_settings (
            key TEXT PRIMARY KEY,
            value TEXT NOT NULL
        )
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS daily_state_snapshots (
            date_iso TEXT PRIMARY KEY,
            state_before_json TEXT NOT NULL,
            FOREIGN KEY (date_iso) REFERENCES daily_logs(date_iso) ON DELETE CASCADE
        )
        """.trimIndent()
    )

    val seedUserStateSql: String = """
        INSERT OR IGNORE INTO user_state (
            id, s_base_mu, s_base_var, n_cal, sum_tst_cal,
            msf_sc, circadian_phase_p, tpm_s, ump_s, ump_l,
            debt_eff, ed50_mel, notif_fatigue_x, last_fatigue_eval_ms, updated_at_ms
        ) VALUES (
            1, 8.0, 0.5625, 0, 0.0,
            3.5, 16.8, 13.82, 176.0, 140.0,
            0.0, 14.0, 0.0, 0, 0
        )
    """.trimIndent()

    fun initialize(db: SqlDatabase) {
        db.inTransaction {
            ddlStatements.forEach { sql -> db.execute(sql) }
            db.execute(seedUserStateSql)
        }
    }
}
