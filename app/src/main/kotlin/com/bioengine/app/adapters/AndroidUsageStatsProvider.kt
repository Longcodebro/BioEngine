package com.bioengine.app.adapters

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.Process
import com.bioengine.core.math.CircularTime
import com.bioengine.core.ports.DetectedSleepWindow
import com.bioengine.core.ports.PassivePhoneMetrics
import com.bioengine.core.ports.ScreenUsageProvider
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

internal data class SimpleUsageEvent(
    val eventType: Int,
    val timeStamp: Long,
    val packageName: String?
)

/**
 * Passive UsageStatsManager adapter for auto-prefill & distraction telemetry.
 * Always degrades gracefully to null / manual fallback when PACKAGE_USAGE_STATS is not granted.
 */
class AndroidUsageStatsProvider(
    private val context: Context,
    private val zoneId: ZoneId = ZoneId.systemDefault()
) : ScreenUsageProvider {

    override fun hasPermission(): Boolean {
        return runCatching {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
    }

    override fun detectOvernightSleepWindow(dateIso: String): DetectedSleepWindow? {
        if (!hasPermission()) return null
        return runCatching {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return null
            val wakeDate = LocalDate.parse(dateIso)
            val startMs = ZonedDateTime.of(wakeDate.minusDays(1), java.time.LocalTime.of(20, 0), zoneId)
                .toInstant().toEpochMilli()
            val endMs = ZonedDateTime.of(wakeDate, java.time.LocalTime.of(12, 0), zoneId)
                .toInstant().toEpochMilli()

            val events = usm.queryEvents(startMs, endMs) ?: return null
            val ev = UsageEvents.Event()
            var lastOffMs: Long? = null
            var bestGapMs = 0L
            var bestBedMs: Long? = null
            var bestWakeMs: Long? = null

            while (events.hasNextEvent()) {
                events.getNextEvent(ev)
                when (ev.eventType) {
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                        lastOffMs = ev.timeStamp
                    }
                    UsageEvents.Event.SCREEN_INTERACTIVE,
                    UsageEvents.Event.KEYGUARD_HIDDEN -> {
                        val off = lastOffMs
                        if (off != null && ev.timeStamp > off) {
                            val gap = ev.timeStamp - off
                            // Consider overnight gap >= 3 hours
                            if (gap >= 3 * 3_600_000L && gap > bestGapMs) {
                                bestGapMs = gap
                                bestBedMs = off
                                bestWakeMs = ev.timeStamp
                            }
                            lastOffMs = null
                        }
                    }
                }
            }

            val bed = bestBedMs ?: return null
            val wake = bestWakeMs ?: return null
            val bedZdt = Instant.ofEpochMilli(bed).atZone(zoneId)
            val wakeZdt = Instant.ofEpochMilli(wake).atZone(zoneId)
            DetectedSleepWindow(
                lastScreenOffMin = bedZdt.hour * 60 + bedZdt.minute,
                firstUnlockMin = wakeZdt.hour * 60 + wakeZdt.minute
            )
        }.getOrNull()
    }

    override fun querySessionInterruptions(startEpochMs: Long, endEpochMs: Long): Pair<Int, Int>? {
        if (!hasPermission() || endEpochMs <= startEpochMs) return null
        return runCatching {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return null
            val events = usm.queryEvents(startEpochMs, endEpochMs) ?: return null
            val ev = UsageEvents.Event()
            var unlocks = 0
            var switches = 0
            var lastPkg: String? = null
            while (events.hasNextEvent()) {
                events.getNextEvent(ev)
                when (ev.eventType) {
                    UsageEvents.Event.KEYGUARD_HIDDEN -> unlocks++
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        val pkg = ev.packageName
                        if (pkg != null && pkg != context.packageName && pkg != lastPkg) {
                            if (lastPkg != null) switches++
                            lastPkg = pkg
                        }
                    }
                }
            }
            unlocks to switches
        }.getOrNull()
    }

    override fun queryEveningPhoneMetrics(
        dateIso: String,
        targetBedMin: Int,
        leisurePackages: List<String>
    ): PassivePhoneMetrics? {
        if (!hasPermission()) return null
        return runCatching {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return null
            val nowMs = System.currentTimeMillis()
            val startMs = nowMs - 4 * 3_600_000L
            val events = usm.queryEvents(startMs, nowMs) ?: return null
            val ev = UsageEvents.Event()
            val list = ArrayList<SimpleUsageEvent>()
            while (events.hasNextEvent()) {
                events.getNextEvent(ev)
                list.add(SimpleUsageEvent(ev.eventType, ev.timeStamp, ev.packageName))
            }
            val isInteractiveNow = runCatching {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                pm?.isInteractive ?: true
            }.getOrDefault(true)

            computeEveningPhoneMetrics(
                events = list,
                nowMs = nowMs,
                targetBedMin = targetBedMin,
                leisurePackages = leisurePackages.toSet(),
                isScreenCurrentlyInteractive = isInteractiveNow,
                zoneId = zoneId
            )
        }.getOrNull()
    }

    companion object {
        /**
         * Pure reducer computing ONLY the *currently ongoing* screen-on and leisure session
         * lengths ending at [nowMs], plus distinct post-bedtime leisure reopens.
         */
        internal fun computeEveningPhoneMetrics(
            events: List<SimpleUsageEvent>,
            nowMs: Long,
            targetBedMin: Int,
            leisurePackages: Set<String>,
            isScreenCurrentlyInteractive: Boolean,
            zoneId: ZoneId
        ): PassivePhoneMetrics {
            var unlocks = 0
            var switches = 0
            var lastPkg: String? = null
            var lastLeisureMin: Int? = null
            var reopenCnt = 0
            var leisureStartMs: Long? = null
            var screenOnStartMs: Long? = null
            var inLeisureSession = false

            for (ev in events) {
                when (ev.eventType) {
                    UsageEvents.Event.KEYGUARD_HIDDEN -> unlocks++
                    UsageEvents.Event.SCREEN_INTERACTIVE -> {
                        if (screenOnStartMs == null) screenOnStartMs = ev.timeStamp
                    }
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                        screenOnStartMs = null
                        leisureStartMs = null
                        inLeisureSession = false
                    }
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        val pkg = ev.packageName ?: continue
                        if (screenOnStartMs == null) screenOnStartMs = ev.timeStamp
                        if (lastPkg != null && pkg != lastPkg) switches++
                        lastPkg = pkg

                        if (pkg in leisurePackages) {
                            val zdt = Instant.ofEpochMilli(ev.timeStamp).atZone(zoneId)
                            val evMin = zdt.hour * 60 + zdt.minute
                            if (CircularTime.signedDeltaMinutes(evMin, targetBedMin) > 0) {
                                lastLeisureMin = evMin
                                if (!inLeisureSession) {
                                    reopenCnt++
                                }
                            }
                            if (leisureStartMs == null) leisureStartMs = ev.timeStamp
                            inLeisureSession = true
                        } else {
                            leisureStartMs = null
                            inLeisureSession = false
                        }
                    }
                }
            }

            val ongoingScreenOnMs = if (isScreenCurrentlyInteractive && screenOnStartMs != null) {
                (nowMs - screenOnStartMs).coerceAtLeast(0L)
            } else {
                0L
            }
            val ongoingLeisureMs = if (isScreenCurrentlyInteractive && leisureStartMs != null) {
                (nowMs - leisureStartMs).coerceAtLeast(0L)
            } else {
                0L
            }

            return PassivePhoneMetrics(
                unlockCount = unlocks,
                switchCount = switches,
                continuousLeisureMin = (ongoingLeisureMs / 60_000L).toInt(),
                continuousScreenOnMin = (ongoingScreenOnMs / 60_000L).toInt(),
                lastLeisureMin = lastLeisureMin,
                reopenCount = reopenCnt
            )
        }
    }
}
