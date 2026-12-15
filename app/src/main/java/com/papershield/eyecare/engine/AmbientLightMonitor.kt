package com.papershield.eyecare.engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/**
 * Reads TYPE_LIGHT ambient light sensor with exponential smoothing
 * so passing shadows don't cause jarring filter jumps.
 */
class AmbientLightMonitor(
    context: Context,
    private val onLuxChanged: (Float) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val lightSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)

    private var smoothedLux: Float? = null
    private var isListening = false

    fun start() {
        if (isListening || lightSensor == null) return
        sensorManager.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_NORMAL)
        isListening = true
    }

    fun stop() {
        if (!isListening) return
        sensorManager.unregisterListener(this)
        isListening = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val rawLux = event?.values?.firstOrNull() ?: return
        val prev = smoothedLux
        val next = if (prev == null) {
            rawLux
        } else {
            // Low-pass smoothing filter
            prev * 0.80f + rawLux * 0.20f
        }
        smoothedLux = next
        onLuxChanged(next)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
