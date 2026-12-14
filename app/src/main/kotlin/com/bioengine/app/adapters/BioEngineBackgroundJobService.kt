package com.bioengine.app.adapters

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.bioengine.app.BioEngineApplication
import com.bioengine.core.math.CircularTime
import com.bioengine.core.math.ScheduleAndExerciseEngine
import com.bioengine.core.math.SleepPreprocessingEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Native Android JobScheduler worker (no external library) executing every ~15 minutes:
 * 1. Real-time JITAI evaluation using UsageStats (suppressed during active Deep Work).
 * 2. Passive 3h pre-bedtime ambient light sampling when screen is interactive.
 * 3. Automatic Sunday-evening (>= 20:00) weekly circadian recalibration.
 */
class BioEngineBackgroundJobService : JobService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var runningJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        val app = applicationContext as? BioEngineApplication
        if (app == null) {
            jobFinished(params, false)
            return false
        }
        val coordinator = app.container.coordinator
        val repo = app.container.repository

        runningJob = scope.launch {
            try {
                val todayIso = coordinator.clock.todayIso()
                val nowMs = coordinator.clock.nowEpochMillis()
                val nowMin = coordinator.clock.currentMinuteOfDay()
                val settings = repo.getSettings()
                val state = repo.getUserState()
                val todayOutput = repo.getDailyOutput(todayIso)
                val todayLog = repo.getDailyLog(todayIso)

                val sBase = SleepPreprocessingEngine.clampedSBase(state)
                val anchors = ScheduleAndExerciseEngine.anchorTimes(state.msfSc, sBase)
                val night1BedHour = todayOutput?.recoveryPlan?.firstOrNull()?.targetBedHour ?: anchors.tBedHour
                val targetBedMin = CircularTime.hoursToMinutes(night1BedHour)

                val activeTimer = repo.getActiveDeepWorkTimer()
                val isInDeepWork = activeTimer != null &&
                    (nowMs - activeTimer.startEpochMs) in 0L..(4 * 3_600_000L)

                val metrics = if (coordinator.screenUsageProvider.hasPermission()) {
                    coordinator.screenUsageProvider.queryEveningPhoneMetrics(
                        dateIso = todayIso,
                        targetBedMin = targetBedMin,
                        leisurePackages = settings.leisurePackages
                    )
                } else {
                    null
                }

                // 1. Evaluate real-time JITAI triggers
                if (settings.jitaiNotificationsEnabled && metrics != null) {
                    coordinator.evaluateRealtimeJitai(
                        isInDeepWorkSession = isInDeepWork,
                        continuousLeisureMin = metrics.continuousLeisureMin,
                        continuousScreenOnMin = metrics.continuousScreenOnMin,
                        dateIso = todayIso
                    )
                }

                // 2. Passive 3h pre-bedtime light & BPI sampling (only if user has checked in today)
                val deltaToBed = CircularTime.signedDeltaMinutes(nowMin, targetBedMin)
                if (todayLog != null && deltaToBed in -180..90) {
                    val light = coordinator.ambientLightProvider.readCurrentSnapshotAsync(1200L)
                    if (light != null && light.screenOn) {
                        val mergedLastLeisure = metrics?.lastLeisureMin ?: todayLog.lastLeisureMin
                        val mergedReopen = maxOf(metrics?.reopenCount ?: 0, todayLog.reopenCnt)
                        coordinator.recordEveningHygiene(
                            dateIso = todayIso,
                            ambientLux = light.ambientLux,
                            scrBrightness = light.screenBrightness,
                            nightFilter = light.nightFilterEnabled,
                            screenOn = true,
                            lastLeisureMin = mergedLastLeisure,
                            reopenCnt = mergedReopen
                        )
                    }
                }

                // 3. Automatic Sunday evening (>= 20:00) weekly recalibration
                val date = runCatching { LocalDate.parse(todayIso) }.getOrNull()
                if (date?.dayOfWeek == DayOfWeek.SUNDAY &&
                    nowMin >= 20 * 60 &&
                    state.lastWeeklyRecalDate != todayIso &&
                    repo.countLoggedDays() > 0
                ) {
                    coordinator.runWeeklyRecalibration(todayIso)
                }
            } catch (_: Throwable) {
                // Keep background job resilient; never crash process
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        runningJob?.cancel()
        return true
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val JOB_ID = 4201
        private const val PERIOD_MS = 15 * 60_000L

        fun schedulePeriodic(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            if (scheduler.getPendingJob(JOB_ID) != null) return
            val info = JobInfo.Builder(
                JOB_ID,
                ComponentName(context, BioEngineBackgroundJobService::class.java)
            )
                .setPeriodic(PERIOD_MS)
                .setPersisted(true)
                .build()
            runCatching { scheduler.schedule(info) }
        }
    }
}
