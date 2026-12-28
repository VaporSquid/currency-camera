package com.vaporsquid.currencycamera.ui.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Tracks how far the phone is rolled (turned in the screen's plane) from its natural upright
 * orientation, from the direction of gravity. Listens only while the observed lifecycle is resumed.
 *
 * Uses the gravity sensor, or a low-pass filtered accelerometer where there is none.
 *
 * @param context any context; only its application context is kept.
 */
class TiltSensor(context: Context) : SensorEventListener, DefaultLifecycleObserver {

    private val sensorManager =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val sensor: Sensor? = sensorManager?.let {
        it.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: it.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }
    private val filtered = sensor?.type == Sensor.TYPE_ACCELEROMETER

    /** Latest gravity reading (x, y, z) in device coordinates; written on the main thread. */
    private val gravity = FloatArray(3)

    @Volatile
    private var hasReading = false
    private var listening = false

    override fun onResume(owner: LifecycleOwner) = start()

    override fun onPause(owner: LifecycleOwner) = stop()

    /** Starts listening, if the device has a sensor and it isn't listening already. */
    fun start() {
        if (listening || sensor == null) return
        listening = sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI) == true
    }

    /** Stops listening. The last reading is dropped, since it goes stale. */
    fun stop() {
        if (!listening) return
        sensorManager?.unregisterListener(this)
        listening = false
        hasReading = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        synchronized(gravity) {
            if (filtered && hasReading) {
                for (i in 0..2) gravity[i] += LOW_PASS_ALPHA * (event.values[i] - gravity[i])
            } else {
                event.values.copyInto(gravity, endIndex = 3)
            }
        }
        hasReading = true
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    /**
     * The phone's roll from its natural (usually portrait) upright orientation.
     *
     * @return clockwise roll in degrees, in (-180, 180], as seen facing the screen; null if there is
     *   no reading yet, or the phone is held too close to flat (facing up or down) for the roll to
     *   mean anything.
     */
    fun rollDegrees(): Float? {
        if (!hasReading) return null
        val (x, y, z) = synchronized(gravity) { gravity.copyOf() }
        val inPlane = sqrt(x * x + y * y)
        val total = sqrt(inPlane * inPlane + z * z)
        if (total == 0f || inPlane / total < MIN_IN_PLANE_FRACTION) return null
        // Gravity's reaction points to world-up. Rolling the phone clockwise turns world-up
        // counterclockwise in device coordinates (x right, y towards the top): (-sin, cos).
        return Math.toDegrees(atan2(-x, y).toDouble()).toFloat()
    }

    private companion object {
        /** Smoothing for raw accelerometer readings, which include hand shake. */
        const val LOW_PASS_ALPHA = 0.2f

        /**
         * Smallest share of gravity that must lie in the screen's plane for the roll to be used:
         * about 24 degrees or more from flat.
         */
        const val MIN_IN_PLANE_FRACTION = 0.4f
    }
}
