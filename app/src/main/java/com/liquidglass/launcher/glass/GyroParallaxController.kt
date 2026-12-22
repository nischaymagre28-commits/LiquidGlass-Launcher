package com.liquidglass.launcher.glass

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.liquidglass.launcher.model.LauncherPrefs

/**
 * Low-pass filtered tilt controller using accelerometer (works on ALL Android phones,
 * even budget devices without a hardware gyroscope!). Drives parallax & specular glint.
 */
class GyroParallaxController(
    context: Context,
    private val onTilt: (nx: Float, ny: Float) -> Unit
) : SensorEventListener {

    private val ctx = context.applicationContext
    private val sensorManager = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val sensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var smoothX = 0f
    private var smoothY = 0f
    private var active = false

    fun start() {
        if (active || sensor == null || !LauncherPrefs.isGyroParallax(ctx)) return
        active = true
        // SENSOR_DELAY_UI gives silky 60Hz tilt with near-zero battery hit
        sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    fun stop() {
        if (!active) return
        active = false
        sensorManager?.unregisterListener(this)
        smoothX = 0f
        smoothY = 0f
        onTilt(0f, 0f)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || !active) return
        // Normalize tilt around typical hand-held phone angle (~45 deg pitch)
        val rawX = (event.values[0] / 5.5f).coerceIn(-1f, 1f)
        val rawY = ((event.values[1] - 5.2f) / 5.5f).coerceIn(-1f, 1f)

        val alpha = 0.14f
        smoothX += (rawX - smoothX) * alpha
        smoothY += (rawY - smoothY) * alpha
        onTilt(smoothX, smoothY)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
