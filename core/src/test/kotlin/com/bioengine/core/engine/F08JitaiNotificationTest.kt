package com.bioengine.core.engine

import com.bioengine.core.model.DailyOutput
import com.bioengine.core.model.FixedNotificationSlotType
import com.bioengine.core.model.JitaiTriggerType
import com.bioengine.core.model.NapPlan
import com.bioengine.core.model.PillarScores
import com.bioengine.core.model.RecoveryNight
import com.bioengine.core.model.SafetyFlag
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class F08JitaiNotificationTest {

    private fun sampleOutput(flags: Set<SafetyFlag> = emptySet(), nap: NapPlan? = null): DailyOutput =
        DailyOutput(
            dateIso = "2026-12-11",
            drsScore = 78.4,
            pillarScores = PillarScores(80.0, 82.0, 75.0, 85.0),
            sri = 85.0,
            sjl = 0.5,
            debtEff = 2.0,
            lDwMin = 74.0,
            bDwMin = 18.0,
            rpeMax = 8.9,
            alertnessCurve = emptyList(),
            recoveryPlan = listOf(RecoveryNight(1, 0.5, 0.1, 22.5, 7.1, 1.5)),
            napPlan = nap,
            scheduleBlocks = emptyList(),
            safetyFlags = flags,
            isLearningCircadian = false
        )

    @Test
    fun `TC-F08-01 builds 3 fixed slots at exact times and masks DRS under DATA_DETOX`() {
        val nap = NapPlan(startHour = 13.5, endHour = 15.0, durationMin = 20, reason = "Test")
        val normalSlots = JitaiNotificationEngine.buildFixedSlots(
            output = sampleOutput(flags = emptySet(), nap = nap),
            baseWakeHour = 7.0,
            targetBedHour = 23.0
        )
        assertEquals(3, normalSlots.size)
        assertEquals(7 * 60 + 30, normalSlots[0].triggerMinuteOfDay) // T_wake + 30p
        assertEquals(13 * 60, normalSlots[1].triggerMinuteOfDay)     // T_wake + 6h
        assertEquals(21 * 60, normalSlots[2].triggerMinuteOfDay)     // bed_1 (22:30) - 90p = 21:00
        assertEquals(FixedNotificationSlotType.MORNING_SUMMARY, normalSlots[0].slotType)
        assertTrue(normalSlots[0].body.contains("78/100"))
        assertTrue(normalSlots[1].body.contains("20p"))

        // Under DATA_DETOX, numeric DRS must be omitted from morning notification
        val detoxSlots = JitaiNotificationEngine.buildFixedSlots(
            output = sampleOutput(flags = setOf(SafetyFlag.DATA_DETOX)),
            baseWakeHour = 7.0,
            targetBedHour = 23.0
        )
        assertFalse(detoxSlots[0].body.contains("78/100"))
        assertFalse(detoxSlots[0].body.contains("DRS"))
    }

    @Test
    fun `TC-F08-02 enforces max 2 JITAI per day and fatigue X_t pause threshold 2_5`() {
        // First trigger at X = 0.0 -> X becomes 1.0
        val d1 = JitaiNotificationEngine.evaluateJitai(
            prevFatigueX = 0.0,
            elapsedHoursSinceLastEval = 1.0,
            jitaiSentToday = 0,
            isInDeepWorkSession = false,
            currentMinuteOfDay = 15 * 60,
            targetBedMinuteOfDay = 23 * 60,
            continuousLeisureMin = 0,
            continuousScreenOnMin = 65
        )
        assertTrue(d1.shouldNotify)
        assertEquals(1.0, d1.updatedFatigueX, 1e-9)

        // Second trigger 1h later -> X = 0.95 * 1.0 + 1.0 = 1.95
        val d2 = JitaiNotificationEngine.evaluateJitai(
            prevFatigueX = d1.updatedFatigueX,
            elapsedHoursSinceLastEval = 1.0,
            jitaiSentToday = 1,
            isInDeepWorkSession = false,
            currentMinuteOfDay = 16 * 60,
            targetBedMinuteOfDay = 23 * 60,
            continuousLeisureMin = 0,
            continuousScreenOnMin = 65
        )
        assertTrue(d2.shouldNotify)
        assertEquals(1.95, d2.updatedFatigueX, 1e-9)

        // Third trigger same day -> blocked by daily cap
        val d3 = JitaiNotificationEngine.evaluateJitai(
            prevFatigueX = d2.updatedFatigueX,
            elapsedHoursSinceLastEval = 1.0,
            jitaiSentToday = 2,
            isInDeepWorkSession = false,
            currentMinuteOfDay = 17 * 60,
            targetBedMinuteOfDay = 23 * 60,
            continuousLeisureMin = 0,
            continuousScreenOnMin = 70
        )
        assertFalse(d3.shouldNotify)
        assertEquals("DAILY_CAP_REACHED", d3.suppressedReason)

        // Fatigue X > 2.5 pauses JITAI even if daily count is 0
        val paused = JitaiNotificationEngine.evaluateJitai(
            prevFatigueX = 3.0,
            elapsedHoursSinceLastEval = 1.0, // 0.95 * 3.0 = 2.85 > 2.5
            jitaiSentToday = 0,
            isInDeepWorkSession = false,
            currentMinuteOfDay = 15 * 60,
            targetBedMinuteOfDay = 23 * 60,
            continuousLeisureMin = 0,
            continuousScreenOnMin = 70
        )
        assertFalse(paused.shouldNotify)
        assertEquals("FATIGUE_THRESHOLD", paused.suppressedReason)
        assertEquals(2.85, paused.updatedFatigueX, 1e-9)
    }

    @Test
    fun `TC-F08-03 bedtime encroachment trigger handles midnight wrap cleanly`() {
        // targetBed = 23:50 (1430m), now = 00:10 (10m) -> +20m > 15m, leisure = 12m > 10m -> TRIGGER
        val fired = JitaiNotificationEngine.evaluateJitai(
            prevFatigueX = 0.0,
            elapsedHoursSinceLastEval = 1.0,
            jitaiSentToday = 0,
            isInDeepWorkSession = false,
            currentMinuteOfDay = 10,
            targetBedMinuteOfDay = 23 * 60 + 50,
            continuousLeisureMin = 12,
            continuousScreenOnMin = 20
        )
        assertTrue(fired.shouldNotify)
        assertEquals(JitaiTriggerType.BEDTIME_ENCROACHMENT, fired.triggerType)

        // leisure == 10m (strict > 10m) -> NO trigger
        val boundary = JitaiNotificationEngine.evaluateJitai(
            prevFatigueX = 0.0,
            elapsedHoursSinceLastEval = 1.0,
            jitaiSentToday = 0,
            isInDeepWorkSession = false,
            currentMinuteOfDay = 10,
            targetBedMinuteOfDay = 23 * 60 + 50,
            continuousLeisureMin = 10,
            continuousScreenOnMin = 20
        )
        assertFalse(boundary.shouldNotify)
    }

    @Test
    fun `TC-F08-04 sedentary trigger respects 60m boundary and Deep Work suppression`() {
        // 60m exact -> NOT triggered (strict > 60m)
        val at60 = JitaiNotificationEngine.evaluateJitai(
            0.0, 1.0, 0, isInDeepWorkSession = false, 14 * 60, 23 * 60, 0, continuousScreenOnMin = 60
        )
        assertFalse(at60.shouldNotify)

        // 61m outside Deep Work -> TRIGGERED
        val at61 = JitaiNotificationEngine.evaluateJitai(
            0.0, 1.0, 0, isInDeepWorkSession = false, 14 * 60, 23 * 60, 0, continuousScreenOnMin = 61
        )
        assertTrue(at61.shouldNotify)
        assertEquals(JitaiTriggerType.SEDENTARY_SCREEN, at61.triggerType)

        // 75m inside Deep Work -> SUPPRESSED
        val inDw = JitaiNotificationEngine.evaluateJitai(
            0.0, 1.0, 0, isInDeepWorkSession = true, 14 * 60, 23 * 60, 0, continuousScreenOnMin = 75
        )
        assertFalse(inDw.shouldNotify)
        assertEquals("DEEP_WORK_ACTIVE", inDw.suppressedReason)
    }
}
