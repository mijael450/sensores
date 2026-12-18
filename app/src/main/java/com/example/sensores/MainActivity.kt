package com.example.sensores

import android.app.Activity
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.widget.TextView
import kotlin.math.abs

class MainActivity : Activity(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private lateinit var readings: List<TextView>
    private lateinit var status: TextView
    private lateinit var accelerationChart: AccelerationChart
    private lateinit var proximityStatus: TextView
    private lateinit var proximityDistance: TextView
    private lateinit var levelStatus: TextView
    private lateinit var levelAngles: TextView
    private lateinit var bubbleLevel: BubbleLevelView
    private val level = DigitalLevel()
    private var levelActive = false
    private var lastLevelRender = 0L
    private val axes = listOf("X", "Y", "Z")
    private val gravity = FloatArray(3)
    private var previousSample = 0L
    private var lastMovement = 0L
    private var activeAxes = ""
    private var displayedStatus: Pair<Int, String>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        if (Build.VERSION.SDK_INT >= 35) {
            findViewById<View>(R.id.screen).setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }

        readings = listOf(findViewById(R.id.value_x), findViewById(R.id.value_y), findViewById(R.id.value_z))
        status = findViewById(R.id.motion_status)
        accelerationChart = findViewById(R.id.acceleration_chart)
        proximityStatus = findViewById(R.id.proximity_status)
        proximityDistance = findViewById(R.id.proximity_distance)
        levelStatus = findViewById(R.id.level_status)
        levelAngles = findViewById(R.id.level_angles)
        bubbleLevel = findViewById(R.id.bubble_level)
        sensorManager = getSystemService(SensorManager::class.java)
    }

    override fun onResume() {
        super.onResume()
        previousSample = 0L
        lastMovement = 0L
        activeAxes = ""
        readings.forEach { it.setText(R.string.empty_reading) }
        proximityDistance.setText(R.string.empty_reading)
        levelAngles.setText(R.string.empty_reading)
        accelerationChart.clear()
        bubbleLevel.update(null)
        level.reset()
        lastLevelRender = 0L

        val acceleration = startSensor(Sensor.TYPE_ACCELEROMETER, SensorManager.SENSOR_DELAY_UI, R.string.sensor_missing)
        showStatus(acceleration)
        val proximity = startSensor(Sensor.TYPE_PROXIMITY, SensorManager.SENSOR_DELAY_NORMAL, R.string.proximity_missing)
        showSensorStatus(proximityStatus, proximity)
        val gyroscope = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        val levelMessage = when {
            gyroscope == null -> R.string.gyroscope_missing
            acceleration != R.string.waiting -> R.string.level_needs_acceleration
            sensorManager.registerListener(this, gyroscope, SensorManager.SENSOR_DELAY_GAME) -> R.string.level_waiting
            else -> R.string.start_error
        }
        levelActive = levelMessage == R.string.level_waiting
        showSensorStatus(levelStatus, levelMessage)
    }

    private fun startSensor(type: Int, delay: Int, missingMessage: Int): Int {
        val sensor = sensorManager.getDefaultSensor(type) ?: return missingMessage
        return if (sensorManager.registerListener(this, sensor, delay)) R.string.waiting else R.string.start_error
    }

    override fun onPause() {
        sensorManager.unregisterListener(this)
        super.onPause()
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                updateMovement(event)
                if (levelActive) level.updateAcceleration(event.values, event.timestamp)
            }
            Sensor.TYPE_PROXIMITY -> {
                val distance = event.values[0]
                val near = distance < event.sensor.maximumRange
                showSensorStatus(proximityStatus, if (near) R.string.proximity_near else R.string.proximity_far, near)
                proximityDistance.text = getString(R.string.proximity_distance, distance)
            }
            Sensor.TYPE_GYROSCOPE -> {
                val reading = level.updateRotation(event.values, event.timestamp) ?: return
                if (event.timestamp - lastLevelRender < 60_000_000L) return
                lastLevelRender = event.timestamp
                showSensorStatus(levelStatus, if (reading.isLevel) R.string.level_ok else R.string.level_inclined, reading.isLevel)
                levelAngles.text = getString(R.string.level_angles, reading.x, reading.y)
                bubbleLevel.update(reading)
            }
        }
    }

    private fun updateMovement(event: SensorEvent) {
        val timestamp = event.timestamp
        val values = event.values
        accelerationChart.addSample(timestamp, values)
        readings.forEachIndexed { index, reading ->
            reading.text = getString(R.string.acceleration_value, values[index])
        }

        if (previousSample == 0L) {
            values.copyInto(gravity, endIndex = gravity.size)
        } else {
            // Estimate gravity with a low-pass filter that adapts to the sample interval.
            val elapsedSeconds = (timestamp - previousSample).coerceAtLeast(0L) / 1_000_000_000f
            val weight = elapsedSeconds / (GRAVITY_TIME_CONSTANT + elapsedSeconds)
            val movingAxes = axes.filterIndexed { index, _ ->
                gravity[index] += weight * (values[index] - gravity[index])
                abs(values[index] - gravity[index]) >= MOTION_THRESHOLD
            }
            if (movingAxes.isNotEmpty()) {
                lastMovement = timestamp
                activeAxes = movingAxes.joinToString(", ")
            }
        }
        previousSample = timestamp

        if (lastMovement > 0L && timestamp - lastMovement < MOTION_HOLD_NANOS) {
            showStatus(R.string.moving, activeAxes)
        } else {
            showStatus(R.string.still)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun showStatus(message: Int, detectedAxes: String = "") {
        val nextStatus = message to detectedAxes
        if (displayedStatus == nextStatus) return
        displayedStatus = nextStatus
        status.text = getString(message, detectedAxes)
        val color = when (message) {
            R.string.moving -> R.color.accent
            R.string.sensor_missing, R.string.start_error -> R.color.warning
            else -> R.color.text_primary
        }
        status.setTextColor(getColor(color))
    }

    private fun showSensorStatus(view: TextView, message: Int, highlighted: Boolean = false) {
        val label = getText(message)
        if (view.text == label) return
        view.text = label
        view.setTextColor(getColor(if (highlighted) R.color.accent else R.color.text_primary))
    }

    private companion object {
        const val GRAVITY_TIME_CONSTANT = 0.35f
        const val MOTION_THRESHOLD = 1.0f
        const val MOTION_HOLD_NANOS = 650_000_000L
    }
}
