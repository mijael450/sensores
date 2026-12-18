package com.example.sensores

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt

internal class DigitalLevel {
    data class Reading(val x: Double, val y: Double, val isLevel: Boolean)

    private var gravityX = 0.0
    private var gravityY = 0.0
    private var gravityZ = 1.0
    private var hasReference = false
    private var lastAcceleration = 0L
    private var lastRotation = 0L

    fun reset() {
        hasReference = false
        lastAcceleration = 0L
        lastRotation = 0L
    }

    fun updateAcceleration(values: FloatArray, timestamp: Long) {
        val x = values[0].toDouble()
        val y = values[1].toDouble()
        val z = values[2].toDouble()
        val magnitude = sqrt(x * x + y * y + z * z)
        val elapsed = secondsBetween(lastAcceleration, timestamp)
        lastAcceleration = timestamp
        if (abs(magnitude - 9.80665) > 0.8 || !magnitude.isFinite()) return

        // Use gravity as the initial reference and correct gyroscope drift gradually.
        val correction = if (hasReference) elapsed / (1.5 + elapsed) else 1.0
        setGravity(
            gravityX + correction * (x / magnitude - gravityX),
            gravityY + correction * (y / magnitude - gravityY),
            gravityZ + correction * (z / magnitude - gravityZ)
        )
        hasReference = true
    }

    fun updateRotation(values: FloatArray, timestamp: Long): Reading? {
        val elapsed = secondsBetween(lastRotation, timestamp)
        lastRotation = timestamp
        if (!hasReference) return null

        // Gravity rotates in the opposite direction relative to the phone's axes.
        val x = values[0] * elapsed
        val y = values[1] * elapsed
        val z = values[2] * elapsed
        setGravity(
            gravityX + gravityY * z - gravityZ * y,
            gravityY + gravityZ * x - gravityX * z,
            gravityZ + gravityX * y - gravityY * x
        )

        val xAngle = Math.toDegrees(atan2(gravityX, hypot(gravityY, gravityZ)))
        val yAngle = Math.toDegrees(atan2(gravityY, hypot(gravityX, gravityZ)))
        val tilt = Math.toDegrees(atan2(hypot(gravityX, gravityY), abs(gravityZ)))
        return Reading(xAngle, yAngle, tilt <= 2.0)
    }

    private fun setGravity(x: Double, y: Double, z: Double) {
        val magnitude = sqrt(x * x + y * y + z * z)
        if (!magnitude.isFinite() || magnitude < 1e-6) return
        gravityX = x / magnitude
        gravityY = y / magnitude
        gravityZ = z / magnitude
    }

    private fun secondsBetween(previous: Long, current: Long): Double {
        if (previous == 0L || current <= previous) return 0.0
        return ((current - previous) / 1_000_000_000.0).coerceAtMost(0.1)
    }
}
