package com.bioengine.app.adapters

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import com.bioengine.core.ports.AmbientLightProvider
import com.bioengine.core.ports.AmbientLightReading
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume

/**
 * Hardware light sensor + screen brightness reader with safe async sampling and manual fallback.
 */
class AndroidAmbientLightProvider(
    private val context: Context
) : AmbientLightProvider {

    private val sensorManager: SensorManager? =
        runCatching { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }.getOrNull()
    private val lightSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
    private val latestLux = AtomicReference<Double?>(null)
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun hasLightSensor(): Boolean = lightSensor != null

    /**
     * Suspends up to [timeoutMs] waiting for a fresh hardware TYPE_LIGHT sample,
     * guaranteeing listener unregistration on result, timeout, or cancellation.
     */
    override suspend fun readCurrentSnapshotAsync(timeoutMs: Long): AmbientLightReading {
        val freshLux = sampleHardwareLuxOnce(timeoutMs)
        val resolvedLux = freshLux ?: latestLux.get()
        return buildReading(resolvedLux)
    }

    override fun readCurrentSnapshot(): AmbientLightReading {
        // Trigger a bounded background refresh (auto-unregisters after 1.5s) without leaking the sensor.
        triggerBoundedRefresh()
        return buildReading(latestLux.get())
    }

    private suspend fun sampleHardwareLuxOnce(timeoutMs: Long): Double? {
        val manager = sensorManager ?: return null
        val sensor = lightSensor ?: return null

        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                val finished = AtomicBoolean(false)
                val oneShotListener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent?) {
                        val value = event?.values?.firstOrNull()?.toDouble() ?: return
                        if (value.isFinite() && value >= 0.0 && finished.compareAndSet(false, true)) {
                            latestLux.set(value)
                            runCatching { manager.unregisterListener(this) }
                            if (cont.isActive) cont.resume(value)
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }

                cont.invokeOnCancellation {
                    if (finished.compareAndSet(false, true)) {
                        runCatching { manager.unregisterListener(oneShotListener) }
                    }
                }

                val registered = runCatching {
                    manager.registerListener(oneShotListener, sensor, SensorManager.SENSOR_DELAY_UI)
                }.getOrDefault(false)

                if (!registered && finished.compareAndSet(false, true)) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    private fun triggerBoundedRefresh() {
        val manager = sensorManager ?: return
        val sensor = lightSensor ?: return
        val done = AtomicBoolean(false)
        val oneShotListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val value = event?.values?.firstOrNull()?.toDouble() ?: return
                if (value.isFinite() && value >= 0.0 && done.compareAndSet(false, true)) {
                    latestLux.set(value)
                    runCatching { manager.unregisterListener(this) }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val registered = runCatching {
            manager.registerListener(oneShotListener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        }.getOrDefault(false)
        if (registered) {
            mainHandler.postDelayed({
                if (done.compareAndSet(false, true)) {
                    runCatching { manager.unregisterListener(oneShotListener) }
                }
            }, 1500L)
        }
    }

    private fun buildReading(lux: Double?): AmbientLightReading {
        val brightness = runCatching {
            val raw = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
            (raw.toDouble() / 255.0).coerceIn(0.0, 1.0)
        }.getOrDefault(0.5)

        val nightFilter = runCatching {
            Settings.Secure.getInt(context.contentResolver, "night_display_activated", 0) == 1
        }.getOrDefault(false)

        val screenOn = runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.isInteractive ?: true
        }.getOrDefault(true)

        return AmbientLightReading(
            ambientLux = lux ?: 25.0,
            screenBrightness = brightness,
            nightFilterEnabled = nightFilter,
            screenOn = screenOn,
            fromHardwareSensor = lux != null
        )
    }
}
