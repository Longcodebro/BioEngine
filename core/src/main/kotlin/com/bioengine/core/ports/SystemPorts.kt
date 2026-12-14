package com.bioengine.core.ports

import com.bioengine.core.model.ScheduledNotification

data class DetectedSleepWindow(
    val lastScreenOffMin: Int,
    val firstUnlockMin: Int
)

data class PassivePhoneMetrics(
    val unlockCount: Int,
    val switchCount: Int,
    val continuousLeisureMin: Int,
    val continuousScreenOnMin: Int,
    val lastLeisureMin: Int?,
    val reopenCount: Int
)

data class AmbientLightReading(
    val ambientLux: Double,
    val screenBrightness: Double,
    val nightFilterEnabled: Boolean,
    val screenOn: Boolean,
    val fromHardwareSensor: Boolean
)

/** Abstraction for passive Android UsageStats / screen telemetry with graceful fallback. */
interface ScreenUsageProvider {
    fun hasPermission(): Boolean
    fun detectOvernightSleepWindow(dateIso: String): DetectedSleepWindow?
    fun querySessionInterruptions(startEpochMs: Long, endEpochMs: Long): Pair<Int, Int>?
    fun queryEveningPhoneMetrics(
        dateIso: String,
        targetBedMin: Int,
        leisurePackages: List<String>
    ): PassivePhoneMetrics?
}

/** Abstraction for ambient light sensor + screen brightness telemetry. */
interface AmbientLightProvider {
    fun hasLightSensor(): Boolean
    fun readCurrentSnapshot(): AmbientLightReading?
    suspend fun readCurrentSnapshotAsync(timeoutMs: Long = 1500L): AmbientLightReading? = readCurrentSnapshot()
}

/** Abstraction for local OS notification scheduling (3 Fixed Slots + real-time JITAI). */
interface NotificationScheduler {
    fun hasNotificationPermission(): Boolean
    fun scheduleFixedSlots(dateIso: String, slots: List<ScheduledNotification>)
    fun dispatchImmediateJitai(title: String, body: String)
    fun cancelAllFixedSlots()
}

object NoOpScreenUsageProvider : ScreenUsageProvider {
    override fun hasPermission(): Boolean = false
    override fun detectOvernightSleepWindow(dateIso: String): DetectedSleepWindow? = null
    override fun querySessionInterruptions(startEpochMs: Long, endEpochMs: Long): Pair<Int, Int>? = null
    override fun queryEveningPhoneMetrics(
        dateIso: String,
        targetBedMin: Int,
        leisurePackages: List<String>
    ): PassivePhoneMetrics? = null
}

object NoOpAmbientLightProvider : AmbientLightProvider {
    override fun hasLightSensor(): Boolean = false
    override fun readCurrentSnapshot(): AmbientLightReading? = null
}

object NoOpNotificationScheduler : NotificationScheduler {
    override fun hasNotificationPermission(): Boolean = false
    override fun scheduleFixedSlots(dateIso: String, slots: List<ScheduledNotification>) = Unit
    override fun dispatchImmediateJitai(title: String, body: String) = Unit
    override fun cancelAllFixedSlots() = Unit
}
