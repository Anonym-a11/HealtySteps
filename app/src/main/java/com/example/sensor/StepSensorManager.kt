package com.example.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.example.data.SensorSourceType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Hardware step sensor wrapper supporting:
 * 1) Sensor.TYPE_STEP_COUNTER (preferred, low-power hardware cumulative counter)
 * 2) Sensor.TYPE_STEP_DETECTOR (hardware per-step trigger)
 * 3) Sensor.TYPE_ACCELEROMETER (filtered peak-detection fallback)
 */
class StepSensorManager(
    context: Context,
    private val onCumulativeReading: (Float) -> Unit,
    private val onSingleStep: () -> Unit,
) : SensorEventListener {

    private val sensorManager =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val stepCounterSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val stepDetectorSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
    private val accelerometerSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    val detectedSource: SensorSourceType = when {
        stepCounterSensor != null -> SensorSourceType.STEP_COUNTER
        stepDetectorSensor != null -> SensorSourceType.STEP_DETECTOR
        accelerometerSensor != null -> SensorSourceType.ACCELEROMETER
        else -> SensorSourceType.UNAVAILABLE
    }

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    // Accelerometer peak detection state
    private var gravityFiltered = SensorManager.GRAVITY_EARTH
    private var lastLinearAccel = 0f
    private var wasAboveThreshold = false
    private var lastStepTimestampMs = 0L

    fun start() {
        if (_isListening.value) return
        val sensor = when (detectedSource) {
            SensorSourceType.STEP_COUNTER -> stepCounterSensor
            SensorSourceType.STEP_DETECTOR -> stepDetectorSensor
            SensorSourceType.ACCELEROMETER -> accelerometerSensor
            SensorSourceType.UNAVAILABLE -> null
        } ?: return

        val samplingRate = when (detectedSource) {
            SensorSourceType.ACCELEROMETER -> SensorManager.SENSOR_DELAY_GAME
            else -> SensorManager.SENSOR_DELAY_UI
        }

        val registered = sensorManager.registerListener(this, sensor, samplingRate)
        _isListening.value = registered
    }

    fun stop() {
        if (!_isListening.value) return
        sensorManager.unregisterListener(this)
        _isListening.value = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        when (event.sensor.type) {
            Sensor.TYPE_STEP_COUNTER -> {
                val totalSinceBoot = event.values.firstOrNull() ?: return
                if (totalSinceBoot >= 0f) {
                    onCumulativeReading(totalSinceBoot)
                }
            }

            Sensor.TYPE_STEP_DETECTOR -> {
                if ((event.values.firstOrNull() ?: 0f) > 0f) {
                    onSingleStep()
                }
            }

            Sensor.TYPE_ACCELEROMETER -> {
                handleAccelerometerSample(event.values[0], event.values[1], event.values[2])
            }
        }
    }

    private fun handleAccelerometerSample(x: Float, y: Float, z: Float) {
        val magnitude = sqrt((x * x + y * y + z * z).toDouble()).toFloat()
        // Low-pass filter isolates gravity; high-pass residual captures walking bounce
        gravityFiltered = 0.85f * gravityFiltered + 0.15f * magnitude
        val linearAccel = magnitude - gravityFiltered
        val smoothedAccel = 0.6f * lastLinearAccel + 0.4f * linearAccel
        lastLinearAccel = smoothedAccel

        val threshold = 2.4f
        val now = System.currentTimeMillis()
        if (smoothedAccel > threshold && !wasAboveThreshold) {
            if (now - lastStepTimestampMs > 300L && abs(smoothedAccel) < 18f) {
                lastStepTimestampMs = now
                onSingleStep()
            }
            wasAboveThreshold = true
        } else if (smoothedAccel < 0.8f) {
            wasAboveThreshold = false
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Not required for step counting
    }
}
