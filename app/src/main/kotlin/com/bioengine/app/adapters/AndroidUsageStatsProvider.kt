package com.bioengine.app.adapters

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import com.bioengine.core.math.CircularTime
import com.bioengine.core.ports.DetectedSleepWindow
import com.bioengine.core.ports.PassivePhoneMetrics
import com.bioengine.core.ports.ScreenUsageProvider
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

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
            val leisureSet = leisurePackages.toSet()
            val nowMs = System.currentTimeMillis()
            val startMs = nowMs - 4 * 3_600_000L
            val events = usm.queryEvents(startMs, nowMs) ?: return null
            val ev = UsageEvents.Event()

            var unlocks = 0
            var switches = 0
            var lastPkg: String? = null
            var lastLeisureMin: Int? = null
            var reopenCnt = 0
            var leisureStartMs: Long? = null
            var continuousLeisureMs = 0L
            var screenOnStartMs: Long? = null
            var continuousScreenOnMs = 0L

            while (events.hasNextEvent()) {
                events.getNextEvent(ev)
                when (ev.eventType) {
                    UsageEvents.Event.KEYGUARD_HIDDEN -> unlocks++
                    UsageEvents.Event.SCREEN_INTERACTIVE -> {
                        if (screenOnStartMs == null) screenOnStartMs = ev.timeStamp
                    }
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                        screenOnStartMs?.let { s ->
                            continuousScreenOnMs = maxOf(continuousScreenOnMs, ev.timeStamp - s)
                        }
                        screenOnStartMs = null
                        leisureStartMs = null
                    }
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        val pkg = ev.packageName ?: continue
                        if (lastPkg != null && pkg != lastPkg) switches++
                        lastPkg = pkg

                        if (pkg in leisureSet) {
                            val zdt = Instant.ofEpochMilli(ev.timeStamp).atZone(zoneId)
                            val evMin = zdt.hour * 60 + zdt.minute
                            if (CircularTime.signedDeltaMinutes(evMin, targetBedMin) > 0) {
                                lastLeisureMin = evMin
                                reopenCnt++
                            }
                            if (leisureStartMs == null) leisureStartMs = ev.timeStamp
                        } else {
                            leisureStartMs?.let { ls ->
                                continuousLeisureMs = maxOf(continuousLeisureMs, ev.timeStamp - ls)
                            }
                            leisureStartMs = null
                        }
                    }
                }
            }
            screenOnStartMs?.let { s ->
                continuousScreenOnMs = maxOf(continuousScreenOnMs, nowMs - s)
            }
            leisureStartMs?.let { ls ->
                continuousLeisureMs = maxOf(continuousLeisureMs, nowMs - ls)
            }

            PassivePhoneMetrics(
                unlockCount = unlocks,
                switchCount = switches,
                continuousLeisureMin = (continuousLeisureMs / 60_000L).toInt(),
                continuousScreenOnMin = (continuousScreenOnMs / 60_000L).toInt(),
                lastLeisureMin = lastLeisureMin,
                reopenCount = reopenCnt
            )
        }.getOrNull()
    }
}
