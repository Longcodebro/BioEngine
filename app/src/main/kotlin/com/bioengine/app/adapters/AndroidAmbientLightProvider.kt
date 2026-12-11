package com.bioengine.app.adapters

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.PowerManager
import android.provider.Settings
import com.bioengine.core.ports.AmbientLightProvider
import com.bioengine.core.ports.AmbientLightReading
import java.util.concurrent.atomic.AtomicReference

/**
 * Hardware light sensor + screen brightness reader with safe manual fallback.
 */
class AndroidAmbientLightProvider(
    private val context: Context
) : AmbientLightProvider {

    private val sensorManager: SensorManager? =
        runCatching { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }.getOrNull()
    private val lightSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
    private val latestLux = AtomicReference<Double?>(null)

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            val value = event?.values?.firstOrNull()?.toDouble() ?: return
            if (value.isFinite() && value >= 0.0) {
                latestLux.set(value)
                sensorManager?.unregisterListener(this)
            }
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun requestSingleSample() {
        val sensor = lightSensor ?: return
        runCatching {
            sensorManager?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    override fun hasLightSensor(): Boolean = lightSensor != null

    override fun readCurrentSnapshot(): AmbientLightReading? {
        requestSingleSample()
        val lux = latestLux.get()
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
