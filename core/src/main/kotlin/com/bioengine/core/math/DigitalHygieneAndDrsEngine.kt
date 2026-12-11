package com.bioengine.core.math

import com.bioengine.core.model.DeepWorkSession
import com.bioengine.core.model.EveningLightSample
import com.bioengine.core.model.PillarScores
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

data class DeepWorkMetrics(
    val afiH: Double,
    val effectiveDwMin: Double
)

data class PhotobiologyResult(
    val eMel: Double,
    val mSupp: Double
)

data class DigitalHygieneResult(
    val meanAfiWork: Double,
    val meanMSupp3h: Double,
    val bpiD: Double,
    val dHyg: Double
)

data class DrsBreakdown(
    val muW: Double,
    val varW: Double,
    val wampiMinus: Double,
    val sleepGateG: Double,
    val drs: Double
)

/**
 * Module F (F07): 3-Channel Digital Hygiene (AFI, Evening Photobiology, BPI)
 * and Non-Compensatory Daily Readiness Score (DRS = WAMPI^- * G(x_sleep)).
 */
object DigitalHygieneAndDrsEngine {
    const val C_AMB: Double = 0.7
    const val K_CCT_FILTER_ON: Double = 0.25
    const val K_CCT_FILTER_OFF: Double = 1.0
    const val DEFAULT_ED50_MEL: Double = 14.0

    val WEIGHTS: DoubleArray = doubleArrayOf(0.35, 0.25, 0.20, 0.20)

    /** Channel 1: Attention Fragmentation Index (AFI_h) & Effective Deep Work (E_DW). */
    fun evaluateDeepWorkSession(
        durationMin: Double,
        unlockCnt: Int,
        switchCnt: Int,
        distMin: Double,
        interruptionDurationsMin: List<Double>
    ): DeepWorkMetrics {
        val tSess = NumericSafety.safeFinite(durationMin, 0.0)
        if (tSess <= 0.0) {
            return DeepWorkMetrics(afiH = 0.0, effectiveDwMin = 0.0)
        }
        val hours = tSess / 60.0
        val nUnlockH = unlockCnt.coerceAtLeast(0).toDouble() / hours
        val nSwitchH = switchCnt.coerceAtLeast(0).toDouble() / hours
        val afiH = NumericSafety.clip(
            100.0 * (1.0 - exp(-(0.18 * nUnlockH + 0.08 * nSwitchH))),
            0.0,
            100.0
        )
        val safeDist = NumericSafety.safeFinite(distMin, 0.0).coerceAtLeast(0.0)
        val interruptionPenalty = interruptionDurationsMin.sumOf { dt ->
            min(NumericSafety.safeFinite(dt, 0.0).coerceAtLeast(0.0), 15.0)
        }
        val eDw = max(0.0, tSess - safeDist - interruptionPenalty)
        return DeepWorkMetrics(afiH = afiH, effectiveDwMin = eDw)
    }

    /** Channel 2: Evening Photobiology (E_mel & Melatonin Suppression M_supp). */
    fun evaluatePhotobiology(
        ambientLux: Double,
        scrBrightness: Double,
        nightFilter: Boolean,
        screenOn: Boolean,
        ed50Mel: Double = DEFAULT_ED50_MEL
    ): PhotobiologyResult {
        val eAmb = NumericSafety.safeFinite(ambientLux, 0.0).coerceAtLeast(0.0)
        val bScr = NumericSafety.safeClip(scrBrightness, 0.0, 1.0, 0.0)
        val kCct = if (nightFilter) K_CCT_FILTER_ON else K_CCT_FILTER_OFF
        val scrTerm = if (screenOn) 45.0 * bScr * kCct else 0.0
        val eMel = C_AMB * eAmb + scrTerm
        val safeEd50 = NumericSafety.safeFinite(ed50Mel, DEFAULT_ED50_MEL).coerceAtLeast(1e-3)
        val ratio = safeEd50 / max(eMel, 1e-3)
        val mSupp = NumericSafety.clip(100.0 / (1.0 + ratio.pow(1.5)), 0.0, 100.0)
        return PhotobiologyResult(eMel = eMel, mSupp = mSupp)
    }

    /** Channel 3: Bedtime Procrastination Index (BPI_d, minutes past t_bed_target). */
    fun computeBpi(
        lastLeisureMin: Int?,
        targetBedMin: Int,
        reopenCnt: Int
    ): Double {
        if (lastLeisureMin == null) return 0.0
        val delayMin = max(0, CircularTime.signedDeltaMinutes(lastLeisureMin, targetBedMin))
        val safeReopen = reopenCnt.coerceAtLeast(0)
        return delayMin.toDouble() * (1.0 + 0.15 * safeReopen.toDouble())
    }

    /** Combines all 3 channels into Digital Hygiene pillar D_hyg in [0, 100]. */
    fun evaluateDigitalHygiene(
        deepWorkSessions: List<DeepWorkSession>,
        eveningSamples: List<EveningLightSample>,
        fallbackAmbientLux: Double? = null,
        fallbackScrBrightness: Double? = null,
        fallbackNightFilter: Boolean = false,
        fallbackScreenOn: Boolean = false,
        lastLeisureMin: Int? = null,
        targetBedMin: Int,
        reopenCnt: Int = 0,
        ed50Mel: Double = DEFAULT_ED50_MEL
    ): DigitalHygieneResult {
        val validSessions = deepWorkSessions.filter { it.durationMin > 0.0 }
        val meanAfiWork = if (validSessions.isEmpty()) {
            0.0
        } else {
            val totalDur = validSessions.sumOf { it.durationMin }
            validSessions.sumOf { s ->
                val afi = evaluateDeepWorkSession(
                    durationMin = s.durationMin,
                    unlockCnt = s.unlockCnt,
                    switchCnt = s.switchCnt,
                    distMin = s.distMin,
                    interruptionDurationsMin = s.interruptionDurationsMin
                ).afiH
                afi * s.durationMin
            } / totalDur
        }

        val meanMSupp3h = when {
            eveningSamples.isNotEmpty() -> eveningSamples.map { sample ->
                evaluatePhotobiology(
                    ambientLux = sample.ambientLux,
                    scrBrightness = sample.scrBrightness,
                    nightFilter = sample.nightFilter,
                    screenOn = sample.screenOn,
                    ed50Mel = ed50Mel
                ).mSupp
            }.average()

            fallbackAmbientLux != null || fallbackScrBrightness != null -> {
                evaluatePhotobiology(
                    ambientLux = fallbackAmbientLux ?: 0.0,
                    scrBrightness = fallbackScrBrightness ?: 0.0,
                    nightFilter = fallbackNightFilter,
                    screenOn = fallbackScreenOn,
                    ed50Mel = ed50Mel
                ).mSupp
            }

            else -> 0.0
        }

        val bpiD = computeBpi(lastLeisureMin, targetBedMin, reopenCnt)
        val penalty = NumericSafety.clip(
            0.35 * meanAfiWork + 0.35 * meanMSupp3h + 0.30 * min(100.0, 1.25 * bpiD),
            0.0,
            100.0
        )
        val dHyg = NumericSafety.clip(100.0 - penalty, 0.0, 100.0)
        return DigitalHygieneResult(
            meanAfiWork = meanAfiWork,
            meanMSupp3h = meanMSupp3h,
            bpiD = bpiD,
            dHyg = dHyg
        )
    }

    /** Non-Compensatory Daily Readiness Score (DRS = WAMPI^- * G(x_sleep)). */
    fun computeDrs(pillars: PillarScores): DrsBreakdown {
        val x = doubleArrayOf(
            NumericSafety.clip(pillars.xSleep, 0.0, 100.0),
            NumericSafety.clip(pillars.cAlign, 0.0, 100.0),
            NumericSafety.clip(pillars.xExer, 0.0, 100.0),
            NumericSafety.clip(pillars.dHyg, 0.0, 100.0)
        )
        var muW = 0.0
        for (j in 0..3) {
            muW += WEIGHTS[j] * x[j]
        }
        var varW = 0.0
        for (j in 0..3) {
            val diff = x[j] - muW
            varW += WEIGHTS[j] * diff * diff
        }
        val wampiMinus = max(0.0, muW - varW / max(muW, 1e-6))
        val sleepGateG = 0.50 + 0.50 / (1.0 + exp(-0.12 * (x[0] - 45.0)))
        val drs = NumericSafety.clip(wampiMinus * sleepGateG, 0.0, 100.0)
        return DrsBreakdown(
            muW = muW,
            varW = varW,
            wampiMinus = wampiMinus,
            sleepGateG = sleepGateG,
            drs = drs
        )
    }
}
