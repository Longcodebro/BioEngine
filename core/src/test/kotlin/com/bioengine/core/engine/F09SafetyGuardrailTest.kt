package com.bioengine.core.engine

import com.bioengine.core.model.DailyLogRecord
import com.bioengine.core.model.SafetyFlag
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

class F09SafetyGuardrailTest {

    private fun logOn(
        date: LocalDate,
        solMin: Int = 15,
        tstHours: Double = 7.5,
        kssMorning: Int = 3,
        scoreViews: Int = 1
    ): DailyLogRecord = DailyLogRecord(
        dateIso = date.toString(),
        tBedRawMin = 23 * 60,
        tWakeMin = 7 * 60,
        solMin = solMin,
        kssMorning = kssMorning,
        isFreeDay = false,
        tSleepHour = 23.25,
        tstHours = tstHours,
        scoreViewCount = scoreViews
    )

    @Test
    fun `TC-F09-01 DATA_DETOX triggers strictly at gt 5 score views and gt 14 days sol ge 45`() {
        val today = LocalDate.parse("2026-12-21")

        // 15 days sol >= 45 + 6 views -> ON
        val logs15 = (0 until 15).map { d ->
            logOn(today.minusDays(d.toLong()), solMin = 45, scoreViews = if (d == 0) 6 else 1)
        }
        assertTrue(SafetyFlag.DATA_DETOX in SafetyGuardrailEngine.evaluate(today.toString(), logs15, false))

        // Only 14 days sol >= 45 + 6 views -> OFF (needs > 14 days)
        val logs14 = (0 until 14).map { d ->
            logOn(today.minusDays(d.toLong()), solMin = 45, scoreViews = if (d == 0) 6 else 1)
        }
        assertFalse(SafetyFlag.DATA_DETOX in SafetyGuardrailEngine.evaluate(today.toString(), logs14, false))

        // 15 days sol >= 45 + only 5 views -> OFF (needs > 5 views)
        val logs5Views = (0 until 15).map { d ->
            logOn(today.minusDays(d.toLong()), solMin = 45, scoreViews = if (d == 0) 5 else 1)
        }
        assertFalse(SafetyFlag.DATA_DETOX in SafetyGuardrailEngine.evaluate(today.toString(), logs5Views, false))
    }

    @Test
    fun `TC-F09-02 CLINICAL_HINT condition 1 triggers on ge 3 high-SOL nights per week for 3 weeks`() {
        val today = LocalDate.parse("2026-12-21")

        // 3 nights/week in each of 3 consecutive weeks -> ON
        val logs3x3 = (0 until 21).map { d ->
            val highSol = (d % 7) in 0..2
            logOn(today.minusDays(d.toLong()), solMin = if (highSol) 45 else 15)
        }
        assertTrue(SafetyFlag.CLINICAL_HINT in SafetyGuardrailEngine.evaluate(today.toString(), logs3x3, false))

        // Middle week has only 2 nights -> OFF
        val logsWeakMiddle = (0 until 21).map { d ->
            val week = d / 7
            val dayInWeek = d % 7
            val highSol = if (week == 1) dayInWeek in 0..1 else dayInWeek in 0..2
            logOn(today.minusDays(d.toLong()), solMin = if (highSol) 45 else 15)
        }
        assertFalse(SafetyFlag.CLINICAL_HINT in SafetyGuardrailEngine.evaluate(today.toString(), logsWeakMiddle, false))
    }

    @Test
    fun `TC-F09-03 CLINICAL_HINT condition 2 triggers on 14d sufficient sleep with KSS ge 7`() {
        val today = LocalDate.parse("2026-12-21")

        val logs14 = (0 until 14).map { d ->
            logOn(today.minusDays(d.toLong()), solMin = 10, tstHours = 7.8, kssMorning = 7)
        }
        assertTrue(SafetyFlag.CLINICAL_HINT in SafetyGuardrailEngine.evaluate(today.toString(), logs14, false))

        // One day with KSS = 6 breaks continuous streak -> OFF
        val logsBrokenKss = logs14.mapIndexed { idx, rec ->
            if (idx == 5) rec.copy(kssMorning = 6) else rec
        }
        assertFalse(SafetyFlag.CLINICAL_HINT in SafetyGuardrailEngine.evaluate(today.toString(), logsBrokenKss, false))

        // One day with TST = 7.0 (< 7.5) -> OFF
        val logsShortTst = logs14.mapIndexed { idx, rec ->
            if (idx == 3) rec.copy(tstHours = 7.0) else rec
        }
        assertFalse(SafetyFlag.CLINICAL_HINT in SafetyGuardrailEngine.evaluate(today.toString(), logsShortTst, false))
    }

    @Test
    fun `TC-F09-04 reference screening tools score accurately with non-diagnostic disclaimer and cold start safety`() {
        val isi = ScreeningAssessments.scoreIsi(listOf(3, 3, 2, 3, 2, 2, 3))
        assertEquals(18, isi.totalScore)
        assertEquals(28, isi.maxScore)
        assertTrue(isi.nonDiagnosticNotice.contains("KHÔNG phải chẩn đoán y khoa"))

        val ess = ScreeningAssessments.scoreEss(listOf(2, 2, 1, 2, 3, 1, 2, 0))
        assertEquals(13, ess.totalScore)
        assertEquals(24, ess.maxScore)

        val stopBang = ScreeningAssessments.scoreStopBang(listOf(true, true, false, true, false, false, false, true))
        assertEquals(4, stopBang.totalScore)
        assertEquals(8, stopBang.maxScore)

        // Cold start: only 5 days of bad sleep should NOT trigger long-term guardrails
        val today = LocalDate.parse("2026-12-05")
        val fiveDays = (0 until 5).map { d ->
            logOn(today.minusDays(d.toLong()), solMin = 50, tstHours = 8.0, kssMorning = 8, scoreViews = 10)
        }
        val flags = SafetyGuardrailEngine.evaluate(today.toString(), fiveDays, bifurcationActive = false)
        assertTrue(flags.isEmpty())
    }
}
