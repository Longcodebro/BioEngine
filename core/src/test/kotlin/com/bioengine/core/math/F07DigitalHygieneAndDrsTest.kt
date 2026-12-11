package com.bioengine.core.math

import com.bioengine.core.model.PillarScores
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class F07DigitalHygieneAndDrsTest {

    @Test
    fun `TC-F07-01 UT-03 non-compensatory DRS gate matches spec within 0_2`() {
        val breakdown = DigitalHygieneAndDrsEngine.computeDrs(
            PillarScores(xSleep = 20.0, cAlign = 80.0, xExer = 90.0, dHyg = 95.0)
        )
        assertEquals(64.0, breakdown.muW, 0.01)
        assertEquals(47.3, breakdown.wampiMinus, 0.2)
        assertEquals(0.524, breakdown.sleepGateG, 0.005)
        assertEquals(24.8, breakdown.drs, 0.2)
    }

    @Test
    fun `TC-F07-02 AFI_h and E_DW handle clean focus, 15m interruption cap and 0 duration guard`() {
        val clean = DigitalHygieneAndDrsEngine.evaluateDeepWorkSession(
            durationMin = 60.0, unlockCnt = 0, switchCnt = 0, distMin = 0.0, interruptionDurationsMin = emptyList()
        )
        assertEquals(0.0, clean.afiH, 1e-9)
        assertEquals(60.0, clean.effectiveDwMin, 1e-9)

        // Interruption of 25 min capped at 15 min + 5 min interruption -> 20 min recovery penalty
        // 60 - 5 (dist) - (15 + 5) = 35 min
        val interrupted = DigitalHygieneAndDrsEngine.evaluateDeepWorkSession(
            durationMin = 60.0, unlockCnt = 2, switchCnt = 5, distMin = 5.0, interruptionDurationsMin = listOf(25.0, 5.0)
        )
        assertEquals(35.0, interrupted.effectiveDwMin, 1e-6)
        assertTrue(interrupted.afiH > 50.0 && interrupted.afiH < 100.0)

        // Zero duration does not divide by zero
        val zeroDur = DigitalHygieneAndDrsEngine.evaluateDeepWorkSession(
            durationMin = 0.0, unlockCnt = 3, switchCnt = 2, distMin = 1.0, interruptionDurationsMin = listOf(10.0)
        )
        assertEquals(0.0, zeroDur.afiH, 1e-9)
        assertEquals(0.0, zeroDur.effectiveDwMin, 1e-9)
    }

    @Test
    fun `TC-F07-03 evening photobiology guards dark room and shows night filter benefit`() {
        val dark = DigitalHygieneAndDrsEngine.evaluatePhotobiology(
            ambientLux = 0.0, scrBrightness = 0.0, nightFilter = true, screenOn = false
        )
        assertEquals(0.0, dark.eMel, 1e-9)
        assertTrue(dark.mSupp.isFinite() && dark.mSupp < 0.01)

        val filterOff = DigitalHygieneAndDrsEngine.evaluatePhotobiology(
            ambientLux = 20.0, scrBrightness = 0.8, nightFilter = false, screenOn = true
        )
        val filterOn = DigitalHygieneAndDrsEngine.evaluatePhotobiology(
            ambientLux = 20.0, scrBrightness = 0.8, nightFilter = true, screenOn = true
        )
        assertTrue(filterOn.eMel < filterOff.eMel)
        assertTrue(filterOn.mSupp < filterOff.mSupp)
    }

    @Test
    fun `TC-F07-04 BPI_d handles midnight wrap and pre-bedtime zero delay`() {
        // targetBed = 23:30 (1410m), lastLeisure = 00:15 (15m) -> +45 min, reopen = 2 -> 45 * 1.30 = 58.5
        val bpiLate = DigitalHygieneAndDrsEngine.computeBpi(
            lastLeisureMin = 15, targetBedMin = 23 * 60 + 30, reopenCnt = 2
        )
        assertEquals(58.5, bpiLate, 1e-6)

        // lastLeisure = 22:00 (1320m) before 23:30 -> 0.0
        val bpiEarly = DigitalHygieneAndDrsEngine.computeBpi(
            lastLeisureMin = 22 * 60, targetBedMin = 23 * 60 + 30, reopenCnt = 3
        )
        assertEquals(0.0, bpiEarly, 1e-9)
    }

    @Test
    fun `TC-F07-05 DRS extreme bounds 0 and 100 stay finite without divide by zero`() {
        val zeros = DigitalHygieneAndDrsEngine.computeDrs(PillarScores(0.0, 0.0, 0.0, 0.0))
        assertEquals(0.0, zeros.drs, 1e-9)
        assertTrue(zeros.wampiMinus.isFinite() && zeros.drs.isFinite())

        val perfect = DigitalHygieneAndDrsEngine.computeDrs(PillarScores(100.0, 100.0, 100.0, 100.0))
        assertTrue(perfect.drs in 99.9..100.0)
    }
}
