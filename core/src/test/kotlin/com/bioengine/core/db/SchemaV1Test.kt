package com.bioengine.core.db

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SchemaV1Test {

    @Test
    fun `TC-P0-01 initializes all 10 tables and seeds Day 0 user_state`() {
        JvmSqliteDatabase().use { db ->
            SchemaV1.initialize(db)

            val tables = db.query(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'"
            ) { it.getString(0) }.toSet()

            val expected = setOf(
                "user_state",
                "daily_logs",
                "exercise_logs",
                "caffeine_logs",
                "deep_work_sessions",
                "evening_light_samples",
                "daily_outputs",
                "notification_events",
                "app_settings",
                "daily_state_snapshots"
            )
            assertEquals(expected, tables)

            val seeded = db.queryOne(
                """
                SELECT s_base_mu, s_base_var, n_cal, msf_sc, circadian_phase_p,
                       tpm_s, ump_s, ump_l, debt_eff, ed50_mel, notif_fatigue_x
                FROM user_state WHERE id = 1
                """.trimIndent()
            ) { c ->
                listOf(
                    c.getDouble(0), c.getDouble(1), c.getInt(2).toDouble(),
                    c.getDouble(3), c.getDouble(4), c.getDouble(5),
                    c.getDouble(6), c.getDouble(7), c.getDouble(8),
                    c.getDouble(9), c.getDouble(10)
                )
            }
            assertNotNull(seeded)
            assertEquals(8.0, seeded!![0], 1e-9)
            assertEquals(0.5625, seeded[1], 1e-9)
            assertEquals(0.0, seeded[2], 1e-9)
            assertEquals(3.5, seeded[3], 1e-9)
            assertEquals(16.8, seeded[4], 1e-9)
            assertEquals(13.82, seeded[5], 1e-9)
            assertEquals(176.0, seeded[6], 1e-9)
            assertEquals(140.0, seeded[7], 1e-9)
            assertEquals(0.0, seeded[8], 1e-9)
            assertEquals(14.0, seeded[9], 1e-9)
            assertEquals(0.0, seeded[10], 1e-9)
        }
    }

    @Test
    fun `TC-P0-02 enforces PRAGMA foreign_keys ON and cascade delete`() {
        JvmSqliteDatabase().use { db ->
            SchemaV1.initialize(db)

            val fkEnabled = db.queryOne("PRAGMA foreign_keys") { it.getInt(0) }
            assertEquals(1, fkEnabled)

            // Inserting child without parent daily_log must fail
            assertThrows(Exception::class.java) {
                db.execute(
                    "INSERT INTO exercise_logs(date_iso, duration_min, end_time_min, rpe, created_at_ms) VALUES (?, ?, ?, ?, ?)",
                    listOf("2026-12-11", 45, 1080, 7, 1000L)
                )
            }

            // Inserting parent + child succeeds, and deleting parent cascades to child
            db.inTransaction {
                db.execute(
                    """
                    INSERT INTO daily_logs(
                        date_iso, t_bed_raw_min, t_wake_min, sol_min, kss_morning,
                        is_free_day, t_sleep_hour, tst_hours, created_at_ms, updated_at_ms
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                    listOf("2026-12-11", 1410, 420, 15, 3, 0, 23.75, 7.25, 1000L, 1000L)
                )
                val rowId = db.insertAndReturnRowId(
                    "INSERT INTO exercise_logs(date_iso, duration_min, end_time_min, rpe, created_at_ms) VALUES (?, ?, ?, ?, ?)",
                    listOf("2026-12-11", 45, 1080, 7, 1000L)
                )
                assertTrue(rowId > 0L)
            }

            db.execute("DELETE FROM daily_logs WHERE date_iso = ?", listOf("2026-12-11"))
            val remaining = db.queryOne("SELECT COUNT(*) FROM exercise_logs") { it.getInt(0) }
            assertEquals(0, remaining)
        }
    }

    @Test
    fun `TC-P0-03 BEGIN IMMEDIATE transaction commits cleanly and rolls back on failure`() {
        JvmSqliteDatabase().use { db ->
            SchemaV1.initialize(db)

            // Commit path
            db.inTransaction {
                db.execute("INSERT INTO app_settings(key, value) VALUES (?, ?)", listOf("k1", "v1"))
            }
            assertEquals("v1", db.queryOne("SELECT value FROM app_settings WHERE key = ?", listOf("k1")) { it.getString(0) })

            // Rollback path
            assertThrows(IllegalStateException::class.java) {
                db.inTransaction {
                    db.execute("INSERT INTO app_settings(key, value) VALUES (?, ?)", listOf("k2", "v2"))
                    throw IllegalStateException("Simulated mid-transaction crash")
                }
            }
            assertNull(db.queryOne("SELECT value FROM app_settings WHERE key = ?", listOf("k2")) { it.getString(0) })
            // Previously committed value remains intact
            assertEquals("v1", db.queryOne("SELECT value FROM app_settings WHERE key = ?", listOf("k1")) { it.getString(0) })
        }
    }
}
