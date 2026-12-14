package com.bioengine.core.engine

import com.bioengine.core.db.BioEngineRepository
import com.bioengine.core.db.JvmSqliteDatabase
import com.bioengine.core.db.SchemaV1
import com.bioengine.core.model.DeepWorkType
import com.bioengine.core.model.ScheduledNotification
import com.bioengine.core.model.SleepCheckInInput
import com.bioengine.core.ports.DetectedSleepWindow
import com.bioengine.core.ports.FixedClock
import com.bioengine.core.ports.NotificationScheduler
import com.bioengine.core.ports.PassivePhoneMetrics
import com.bioengine.core.ports.ScreenUsageProvider
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

class F10BioEngineCoordinatorTest {

    private fun createCoordinator(
        db: JvmSqliteDatabase,
        clock: FixedClock = FixedClock(1765411200000L),
        usageProvider: ScreenUsageProvider = com.bioengine.core.ports.NoOpScreenUsageProvider,
        notifScheduler: NotificationScheduler = com.bioengine.core.ports.NoOpNotificationScheduler
    ): BioEngineCoordinator {
        SchemaV1.initialize(db)
        return BioEngineCoordinator(
            repository = BioEngineRepository(db),
            clock = clock,
            screenUsageProvider = usageProvider,
            notificationScheduler = notifScheduler
        )
    }

    @Test
    fun `TC-F10-01 cold start Day 0 to Day 14 transitions isLearningCircadian cleanly on real SQLite`() {
        JvmSqliteDatabase().use { db ->
            val clock = FixedClock(0L)
            val scheduledBatches = mutableListOf<List<ScheduledNotification>>()
            val scheduler = object : NotificationScheduler {
                override fun hasNotificationPermission() = true
                override fun scheduleFixedSlots(dateIso: String, slots: List<ScheduledNotification>) {
                    scheduledBatches.add(slots)
                }
                override fun dispatchImmediateJitai(title: String, body: String) = Unit
                override fun cancelAllFixedSlots() = Unit
            }
            val coordinator = createCoordinator(db, clock, notifScheduler = scheduler)
            val start = LocalDate.parse("2026-12-01")

            for (day in 0 until 14) {
                val dateIso = start.plusDays(day.toLong()).toString()
                clock.setDateTime(dateIso, 7, 30)
                val out = coordinator.submitSleepCheckIn(
                    SleepCheckInInput(
                        dateIso = dateIso,
                        tBedRawMin = 23 * 60 + 20,
                        tWakeMin = 7 * 60 + 30,
                        solMin = 10,
                        kssMorning = 3,
                        isFreeDay = (day % 7) >= 5
                    )
                )
                assertEquals(day < 13, out.isLearningCircadian)
                assertEquals(96, out.alertnessCurve.size)
                assertEquals(7, out.recoveryPlan.size)
                assertEquals(6, out.scheduleBlocks.size)
                assertTrue(out.drsScore in 0.0..100.0 && out.drsScore.isFinite())
            }

            assertEquals(14, coordinator.repository.countLoggedDays())
            assertEquals(14, scheduledBatches.size)
            assertEquals(3, scheduledBatches.last().size)
        }
    }

    @Test
    fun `TC-F10-02 re-submitting same day check-in is strictly idempotent without double counting`() {
        JvmSqliteDatabase().use { db ->
            val clock = FixedClock(0L).apply { setDateTime("2026-12-11", 7, 15) }
            val coordinator = createCoordinator(db, clock)

            val first = coordinator.submitSleepCheckIn(
                SleepCheckInInput("2026-12-11", 23 * 60 + 45, 7 * 60 + 10, solMin = 25, kssMorning = 3, isFreeDay = true)
            )
            val stateAfterFirst = coordinator.repository.getUserState()
            assertEquals(1, stateAfterFirst.nCal)

            // Re-submit exact same day with edited SOL = 10 -> n_cal MUST stay 1, debt matches fresh run
            val edited = coordinator.submitSleepCheckIn(
                SleepCheckInInput("2026-12-11", 23 * 60 + 45, 7 * 60 + 10, solMin = 10, kssMorning = 3, isFreeDay = true)
            )
            val stateAfterEdit = coordinator.repository.getUserState()
            assertEquals(1, stateAfterEdit.nCal)
            assertTrue(edited.debtEff < first.debtEff)

            // Compare against a clean single-submission DB
            JvmSqliteDatabase().use { cleanDb ->
                val cleanCoord = createCoordinator(cleanDb, clock)
                val cleanOut = cleanCoord.submitSleepCheckIn(
                    SleepCheckInInput("2026-12-11", 23 * 60 + 45, 7 * 60 + 10, solMin = 10, kssMorning = 3, isFreeDay = true)
                )
                assertEquals(cleanOut.debtEff, edited.debtEff, 1e-9)
                assertEquals(cleanOut.drsScore, edited.drsScore, 1e-9)
                assertEquals(cleanCoord.repository.getUserState().umpS, stateAfterEdit.umpS, 1e-9)
            }
        }
    }

    @Test
    fun `TC-F10-03 missing 3-day gap stays finite and weekly recalibration updates MSF_sc and phase p`() {
        JvmSqliteDatabase().use { db ->
            val clock = FixedClock(0L)
            val coordinator = createCoordinator(db, clock)
            val start = LocalDate.parse("2026-12-01")

            // Log days 0..4, skip days 5..7 (3 missing days), log days 8..13 with later sleep onset (01:00 - 09:00)
            val activeDays = (0..4) + (8..13)
            for (d in activeDays) {
                val dateIso = start.plusDays(d.toLong()).toString()
                clock.setDateTime(dateIso, 9, 0)
                val isFree = (d % 7) >= 5
                val out = coordinator.submitSleepCheckIn(
                    SleepCheckInInput(
                        dateIso = dateIso,
                        tBedRawMin = 0 * 60 + 50,
                        tWakeMin = 9 * 60,
                        solMin = 10,
                        kssMorning = 3,
                        isFreeDay = isFree
                    )
                )
                assertTrue(out.drsScore.isFinite() && out.debtEff.isFinite() && out.sri.isFinite())
            }

            val finalDate = start.plusDays(13).toString()
            val recalState = coordinator.runWeeklyRecalibration(finalDate)
            // Sleep 01:00 - 09:00 => midpoint MSF_sc = 5.0h (was default 3.5h)
            assertEquals(5.0, recalState.msfSc, 0.05)
            assertEquals(18.3, recalState.circadianPhaseP, 0.05)
            assertEquals(finalDate, recalState.lastWeeklyRecalDate)
        }
    }

    @Test
    fun `TC-F10-04 auto-prefill uses UsageStats when permitted, falls back otherwise, and rolls back failed tx`() {
        JvmSqliteDatabase().use { db ->
            val clock = FixedClock(0L).apply { setDateTime("2026-12-11", 7, 30) }

            // Without permission -> HABITUAL_DEFAULT (T_bed = 23:30 = 1410, T_wake = 07:30 = 450)
            val noPermCoord = createCoordinator(db, clock)
            val fallbackPrefill = noPermCoord.getMorningPrefill("2026-12-11")
            assertEquals("HABITUAL_DEFAULT", fallbackPrefill.source)
            assertEquals(23 * 60 + 30, fallbackPrefill.suggestedBedRawMin)
            assertEquals(7 * 60 + 30, fallbackPrefill.suggestedWakeMin)

            // With permission -> USAGE_STATS
            val grantedProvider = object : ScreenUsageProvider {
                override fun hasPermission() = true
                override fun detectOvernightSleepWindow(dateIso: String) = DetectedSleepWindow(23 * 60 + 12, 6 * 60 + 55)
                override fun querySessionInterruptions(startEpochMs: Long, endEpochMs: Long) = null
                override fun queryEveningPhoneMetrics(dateIso: String, targetBedMin: Int, leisurePackages: List<String>): PassivePhoneMetrics? = null
            }
            val grantedCoord = BioEngineCoordinator(noPermCoord.repository, clock, screenUsageProvider = grantedProvider)
            val devicePrefill = grantedCoord.getMorningPrefill("2026-12-11")
            assertEquals("USAGE_STATS", devicePrefill.source)
            assertEquals(23 * 60 + 12, devicePrefill.suggestedBedRawMin)
            assertEquals(6 * 60 + 55, devicePrefill.suggestedWakeMin)

            // Transaction rollback safety check
            assertThrows(RuntimeException::class.java) {
                noPermCoord.repository.inTransaction {
                    noPermCoord.repository.saveUserState(noPermCoord.repository.getUserState().copy(debtEff = 9.9))
                    throw RuntimeException("Abort mid-tx")
                }
            }
            assertEquals(0.0, noPermCoord.repository.getUserState().debtEff, 1e-9)
        }
    }

    @Test
    fun `TC-F10-05 JSON export and import round-trip preserves 100 percent of local data`() {
        val exportedJson: String
        val originalDrs: Double
        val originalUserState: com.bioengine.core.model.UserState

        JvmSqliteDatabase().use { db1 ->
            val clock = FixedClock(0L).apply { setDateTime("2026-12-11", 8, 0) }
            val c1 = createCoordinator(db1, clock)
            c1.submitSleepCheckIn(SleepCheckInInput("2026-12-11", 23 * 60 + 30, 7 * 60 + 30, 15, 3, false))
            c1.logExercise("2026-12-11", durationMin = 45, endTimeMin = 17 * 60 + 30, rpe = 7)
            c1.logCaffeine("2026-12-11", amountMg = 120.0, intakeTimeMin = 9 * 60)
            c1.saveDeepWorkSession(
                dateIso = "2026-12-11",
                startTimeMin = 9 * 60 + 30,
                endTimeMin = 11 * 60,
                durationMin = 90.0,
                dwType = DeepWorkType.ANALYTICAL,
                unlockCnt = 1,
                switchCnt = 2,
                distMin = 3.0,
                interruptionDurationsMin = listOf(4.0)
            )
            val finalOut = c1.recordEveningHygiene(
                dateIso = "2026-12-11",
                ambientLux = 25.0,
                scrBrightness = 0.4,
                nightFilter = true,
                screenOn = true,
                lastLeisureMin = 23 * 60 + 45,
                reopenCnt = 1
            )
            originalDrs = finalOut.drsScore
            originalUserState = c1.repository.getUserState()
            exportedJson = c1.exportBackupJson()
        }

        // Import into completely fresh empty in-memory DB
        JvmSqliteDatabase().use { db2 ->
            val clock = FixedClock(0L).apply { setDateTime("2026-12-11", 21, 0) }
            val c2 = createCoordinator(db2, clock)
            c2.importBackupJson(exportedJson)

            assertEquals(originalUserState, c2.repository.getUserState())
            assertEquals(1, c2.repository.countLoggedDays())
            assertEquals(1, c2.repository.getExerciseLogs("2026-12-11").size)
            assertEquals(1, c2.repository.getCaffeineLogs("2026-12-11").size)
            assertEquals(1, c2.repository.getDeepWorkSessions("2026-12-11").size)
            assertEquals(1, c2.repository.getEveningLightSamples("2026-12-11").size)

            val restoredOut = c2.repository.getDailyOutput("2026-12-11")
            assertNotNull(restoredOut)
            assertEquals(originalDrs, restoredOut!!.drsScore, 1e-9)
        }
    }

    @Test
    fun `TC-F10-06 demoShiftToToday aligns backup dates to device todayIso cleanly`() {
        val shiftedDemoJson: String
        JvmSqliteDatabase().use { db1 ->
            val clock1 = FixedClock(0L).apply { setDateTime("2026-12-11", 8, 0) }
            val c1 = createCoordinator(db1, clock1)
            c1.submitSleepCheckIn(SleepCheckInInput("2026-12-10", 23 * 60 + 30, 7 * 60 + 15, 15, 3, false))
            c1.submitSleepCheckIn(SleepCheckInInput("2026-12-11", 23 * 60 + 20, 7 * 60 + 20, 10, 2, true))
            c1.logExercise("2026-12-11", 40, 17 * 60, 7)
            val raw = c1.exportBackupJson()
            val payload = c1.repository.json.decodeFromString<BioEngineBackupPayload>(raw).copy(demoShiftToToday = true)
            shiftedDemoJson = c1.repository.json.encodeToString(BioEngineBackupPayload.serializer(), payload)
        }

        // Import on a phone whose date is 2025-05-20
        JvmSqliteDatabase().use { db2 ->
            val phoneClock = FixedClock(0L).apply { setDateTime("2025-05-20", 9, 0) }
            val c2 = createCoordinator(db2, phoneClock)
            c2.importBackupJson(shiftedDemoJson)

            assertNotNull(c2.repository.getDailyOutput("2025-05-20"))
            assertNotNull(c2.repository.getDailyOutput("2025-05-19"))
            assertEquals(1, c2.repository.getExerciseLogs("2025-05-20").size)
            assertEquals("2025-05-20", c2.repository.getUserState().lastLogDate)
        }
    }

    @Test
    fun `TC-F10-07 clearing lastLeisureMin resets BPI_d and weekly recalibration preserves notifFatigueX`() {
        JvmSqliteDatabase().use { db ->
            val clock = FixedClock(0L).apply { setDateTime("2026-12-11", 8, 0) }
            val c = createCoordinator(db, clock)
            c.submitSleepCheckIn(SleepCheckInInput("2026-12-11", 23 * 60 + 30, 7 * 60 + 30, 10, 3, true))

            val lateOut = c.recordEveningHygiene(
                dateIso = "2026-12-11",
                ambientLux = 25.0,
                scrBrightness = 0.4,
                nightFilter = true,
                screenOn = true,
                lastLeisureMin = 0 * 60 + 45,
                reopenCnt = 2
            )
            val clearedOut = c.recordEveningHygiene(
                dateIso = "2026-12-11",
                ambientLux = 25.0,
                scrBrightness = 0.4,
                nightFilter = true,
                screenOn = true,
                lastLeisureMin = null,
                reopenCnt = 0
            )
            assertEquals(null, c.repository.getDailyLog("2026-12-11")?.lastLeisureMin)
            assertEquals(0, c.repository.getDailyLog("2026-12-11")?.reopenCnt)
            assertTrue(clearedOut.pillarScores.dHyg > lateOut.pillarScores.dHyg)

            // Trigger JITAI to raise notifFatigueX = 1.0, then run weekly recalibration -> fatigue must remain 1.0
            c.evaluateRealtimeJitai(isInDeepWorkSession = false, continuousLeisureMin = 0, continuousScreenOnMin = 65)
            assertEquals(1.0, c.repository.getUserState().notifFatigueX, 1e-6)
            c.runWeeklyRecalibration("2026-12-11")
            assertEquals(1.0, c.repository.getUserState().notifFatigueX, 1e-6)
        }
    }

    @Test
    fun `TC-F10-08 backfilling yesterday replays forward cleanly and resetAllData restores Day 0`() {
        JvmSqliteDatabase().use { db ->
            val clock = FixedClock(0L).apply { setDateTime("2026-12-11", 8, 0) }
            val c = createCoordinator(db, clock)

            // User logs Today first (7.5h sleep), then remembers to backfill Yesterday (5.0h short sleep!)
            val todayInitial = c.submitSleepCheckIn(
                SleepCheckInInput("2026-12-11", 23 * 60 + 45, 7 * 60 + 30, 15, 3, false)
            )
            c.submitSleepCheckIn(
                SleepCheckInInput("2026-12-10", 1 * 60 + 30, 6 * 60 + 45, 15, 6, false)
            )

            // UserState.lastLogDate must STILL be Today (2026-12-11) and Today's debt must reflect yesterday's 5h sleep
            assertEquals("2026-12-11", c.repository.getUserState().lastLogDate)
            val todayReplayed = c.repository.getDailyOutput("2026-12-11")!!
            assertTrue(todayReplayed.debtEff > todayInitial.debtEff)

            // Reset all data -> clean Day 0
            c.resetAllData()
            assertEquals(0, c.repository.countLoggedDays())
            assertEquals(0.0, c.repository.getUserState().debtEff, 1e-9)
            assertEquals(0, c.repository.getUserState().nCal)
            assertEquals(8.0, c.repository.getUserState().sBaseMu, 1e-9)
        }
    }
}
