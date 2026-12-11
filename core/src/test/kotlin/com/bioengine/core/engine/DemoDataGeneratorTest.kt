package com.bioengine.core.engine

import com.bioengine.core.db.BioEngineRepository
import com.bioengine.core.db.JvmSqliteDatabase
import com.bioengine.core.db.SchemaV1
import com.bioengine.core.model.DeepWorkType
import com.bioengine.core.model.SleepCheckInInput
import com.bioengine.core.ports.FixedClock
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.time.LocalDate

class DemoDataGeneratorTest {

    private data class DemoDaySpec(
        val bedMin: Int,
        val wakeMin: Int,
        val solMin: Int,
        val kss: Int,
        val freeDay: Boolean,
        val exDur: Int?,
        val exEndMin: Int?,
        val exRpe: Int?,
        val cafMg: Double?,
        val cafTimeMin: Int?,
        val dwMinutes: Int,
        val dwUnlocks: Int,
        val dwSwitches: Int,
        val lux: Double,
        val brightness: Double,
        val nightFilter: Boolean,
        val lastLeisureMin: Int?,
        val reopens: Int
    )

    @Test
    fun `generates and validates realistic 14-day phone demo dataset`() {
        val days = listOf(
            // Day 1 (Sat) - rested weekend baseline (~8.0h)
            DemoDaySpec(23 * 60 + 20, 7 * 60 + 35, 15, 2, true, 40, 17 * 60, 6, 100.0, 9 * 60 + 30, 60, 1, 1, 35.0, 0.45, true, null, 0),
            // Day 2 (Sun) - steady weekend (~8.0h)
            DemoDaySpec(23 * 60 + 30, 7 * 60 + 45, 15, 2, true, null, null, null, 60.0, 10 * 60, 45, 0, 1, 40.0, 0.50, true, null, 0),
            // Day 3 (Mon) - workweek slight crunch (~6.75h)
            DemoDaySpec(0 * 60 + 0, 7 * 60 + 0, 15, 5, false, 35, 18 * 60, 7, 150.0, 8 * 60 + 30, 75, 2, 3, 75.0, 0.65, false, 23 * 60 + 55, 1),
            // Day 4 (Tue) - short night (~6.33h)
            DemoDaySpec(0 * 60 + 15, 6 * 60 + 55, 20, 6, false, null, null, null, 200.0, 8 * 60 + 45, 60, 3, 4, 85.0, 0.70, false, 0 * 60 + 10, 2),
            // Day 5 (Wed) - late gym + recovery (~7.0h)
            DemoDaySpec(23 * 60 + 45, 7 * 60 + 0, 15, 5, false, 45, 20 * 60 + 30, 7, 100.0, 9 * 60, 65, 2, 2, 55.0, 0.55, false, 23 * 60 + 45, 1),
            // Day 6 (Thu) - improving (~7.5h)
            DemoDaySpec(23 * 60 + 25, 7 * 60 + 10, 15, 4, false, 40, 17 * 60 + 45, 6, 100.0, 9 * 60, 75, 1, 2, 35.0, 0.40, true, null, 0),
            // Day 7 (Fri) - good night (~7.67h)
            DemoDaySpec(23 * 60 + 20, 7 * 60 + 10, 10, 3, false, null, null, null, 100.0, 9 * 60 + 15, 80, 1, 1, 35.0, 0.40, true, null, 0),
            // Day 8 (Sat) - full weekend recovery (~8.25h)
            DemoDaySpec(23 * 60 + 15, 7 * 60 + 40, 10, 2, true, 50, 16 * 60 + 30, 7, 100.0, 9 * 60 + 30, 60, 0, 1, 25.0, 0.35, true, null, 0),
            // Day 9 (Sun) - steady weekend (~8.0h)
            DemoDaySpec(23 * 60 + 20, 7 * 60 + 30, 10, 2, true, 30, 17 * 60, 5, 60.0, 10 * 60, 50, 0, 0, 20.0, 0.30, true, null, 0),
            // Day 10 (Mon) - strong week start (~7.75h)
            DemoDaySpec(23 * 60 + 15, 7 * 60 + 10, 10, 2, false, 45, 17 * 60 + 30, 7, 100.0, 8 * 60 + 45, 85, 1, 1, 25.0, 0.35, true, null, 0),
            // Day 11 (Tue) - steady (~7.5h)
            DemoDaySpec(23 * 60 + 25, 7 * 60 + 5, 10, 3, false, null, null, null, 100.0, 9 * 60, 80, 1, 1, 30.0, 0.35, true, null, 0),
            // Day 12 (Wed) - steady (~7.33h)
            DemoDaySpec(23 * 60 + 30, 7 * 60 + 5, 15, 3, false, 45, 17 * 60 + 45, 7, 100.0, 9 * 60, 85, 1, 1, 25.0, 0.35, true, null, 0),
            // Day 13 (Thu) - late evening before today (~6.33h -> builds mild debt)
            DemoDaySpec(0 * 60 + 15, 6 * 60 + 55, 20, 5, false, 35, 18 * 60, 6, 100.0, 9 * 60 + 15, 75, 1, 2, 40.0, 0.45, true, 23 * 60 + 55, 1),
            // Day 14 (Today) - rich demo day (~6.83h -> debt >= 2.0h triggers Recovery + Nap 20p while keeping DRS healthy!)
            DemoDaySpec(23 * 60 + 45, 6 * 60 + 50, 15, 4, false, 45, 17 * 60 + 30, 7, 100.0, 9 * 60, 80, 1, 1, 30.0, 0.35, true, null, 0)
        )

        val endDate = LocalDate.parse("2026-12-11")
        val startDate = endDate.minusDays((days.size - 1).toLong())
        val demoJson: String

        JvmSqliteDatabase().use { db ->
            SchemaV1.initialize(db)
            val clock = FixedClock(0L)
            val coordinator = BioEngineCoordinator(BioEngineRepository(db), clock)

            days.forEachIndexed { idx, spec ->
                val dateIso = startDate.plusDays(idx.toLong()).toString()
                clock.setDateTime(dateIso, spec.wakeMin / 60, spec.wakeMin % 60)

                coordinator.submitSleepCheckIn(
                    SleepCheckInInput(
                        dateIso = dateIso,
                        tBedRawMin = spec.bedMin,
                        tWakeMin = spec.wakeMin,
                        solMin = spec.solMin,
                        kssMorning = spec.kss,
                        isFreeDay = spec.freeDay
                    )
                )

                if (spec.cafMg != null && spec.cafTimeMin != null) {
                    coordinator.logCaffeine(dateIso, spec.cafMg, spec.cafTimeMin)
                }

                coordinator.saveDeepWorkSession(
                    dateIso = dateIso,
                    startTimeMin = 9 * 60 + 30,
                    endTimeMin = 9 * 60 + 30 + spec.dwMinutes,
                    durationMin = spec.dwMinutes.toDouble(),
                    dwType = DeepWorkType.ANALYTICAL,
                    unlockCnt = spec.dwUnlocks,
                    switchCnt = spec.dwSwitches,
                    distMin = (spec.dwUnlocks + spec.dwSwitches) * 1.5,
                    interruptionDurationsMin = List(spec.dwUnlocks + spec.dwSwitches) { 2.0 }
                )

                // Add a second creative session on Day 14 so Today's Deep Work list shows both types
                if (idx == days.lastIndex) {
                    coordinator.saveDeepWorkSession(
                        dateIso = dateIso,
                        startTimeMin = 15 * 60,
                        endTimeMin = 15 * 60 + 45,
                        durationMin = 45.0,
                        dwType = DeepWorkType.CREATIVE,
                        unlockCnt = 0,
                        switchCnt = 1,
                        distMin = 1.5,
                        interruptionDurationsMin = listOf(1.5)
                    )
                }

                if (spec.exDur != null && spec.exEndMin != null && spec.exRpe != null) {
                    coordinator.logExercise(dateIso, spec.exDur, spec.exEndMin, spec.exRpe)
                }

                clock.setDateTime(dateIso, 21, 30)
                coordinator.recordEveningHygiene(
                    dateIso = dateIso,
                    ambientLux = spec.lux,
                    scrBrightness = spec.brightness,
                    nightFilter = spec.nightFilter,
                    screenOn = true,
                    lastLeisureMin = spec.lastLeisureMin,
                    reopenCnt = spec.reopens
                )

                // Weekly Sunday recalibration on Day 9 & Day 14
                if (idx == 8 || idx == days.lastIndex) {
                    coordinator.runWeeklyRecalibration(dateIso)
                }
            }

            val todayOut = coordinator.repository.getDailyOutput(endDate.toString())
            assertNotNull(todayOut)
            assertFalse(todayOut!!.isLearningCircadian)
            assertTrue(todayOut.drsScore in 50.0..95.0)
            assertTrue(todayOut.debtEff >= 2.0)
            assertNotNull(todayOut.napPlan)
            assertEquals(14, coordinator.repository.countLoggedDays())

            val raw = coordinator.exportBackupJson()
            val payload = coordinator.repository.json.decodeFromString<BioEngineBackupPayload>(raw)
                .copy(demoShiftToToday = true)
            demoJson = coordinator.repository.json.encodeToString(BioEngineBackupPayload.serializer(), payload)

            val exportPath = System.getProperty("bioengine.exportDemoPath")
            if (!exportPath.isNullOrBlank()) {
                File(exportPath).writeText(demoJson)
                println("DEMO_JSON_EXPORTED=$exportPath bytes=${demoJson.length}")
                println(
                    "TODAY_SUMMARY: DRS=%.1f, xSleep=%.1f, cAlign=%.1f, xExer=%.1f, dHyg=%.1f, debt=%.2fh, SRI=%.1f, SJL=%.2fh, nap=%dm, sBase=%.2fh, msf=%.2fh"
                        .format(
                            todayOut.drsScore,
                            todayOut.pillarScores.xSleep,
                            todayOut.pillarScores.cAlign,
                            todayOut.pillarScores.xExer,
                            todayOut.pillarScores.dHyg,
                            todayOut.debtEff,
                            todayOut.sri,
                            todayOut.sjl,
                            todayOut.napPlan?.durationMin ?: 0,
                            coordinator.repository.getUserState().sBaseClamped,
                            coordinator.repository.getUserState().msfSc
                        )
                )
            }
        }

        // Verify re-importing on a completely different real phone date shifts cleanly to that phone's TODAY
        JvmSqliteDatabase().use { freshDb ->
            SchemaV1.initialize(freshDb)
            val phoneClock = FixedClock(0L).apply { setDateTime("2026-04-15", 10, 0) }
            val freshCoord = BioEngineCoordinator(BioEngineRepository(freshDb), phoneClock)
            freshCoord.importBackupJson(demoJson)

            assertEquals(14, freshCoord.repository.countLoggedDays())
            val shiftedToday = freshCoord.repository.getDailyOutput("2026-04-15")
            assertNotNull(shiftedToday)
            assertNotNull(shiftedToday!!.napPlan)
            assertEquals(2, freshCoord.repository.getDeepWorkSessions("2026-04-15").size)
            assertEquals(1, freshCoord.repository.getExerciseLogs("2026-04-15").size)
            assertEquals(1, freshCoord.repository.getCaffeineLogs("2026-04-15").size)
        }
    }
}
