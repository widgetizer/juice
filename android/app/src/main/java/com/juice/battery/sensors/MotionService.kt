package com.juice.battery.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

class MotionService(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val gravitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val linearAccelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)

    @Volatile var gravityX: Float = 0f; private set
    @Volatile var gravityY: Float = -1f; private set
    @Volatile var gravityZ: Float = 0f; private set

    @Volatile var userAccelX: Float = 0f; private set
    @Volatile var userAccelY: Float = 0f; private set

    private var isRunning = false
    private val usingFallbackAccel = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY) == null

    fun start() {
        if (isRunning) return
        isRunning = true
        gravitySensor?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        linearAccelSensor?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun stop() {
        if (!isRunning) return
        sensorManager?.unregisterListener(this)
        isRunning = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> {
                // Android accelerometer/gravity points opposite to downward pull
                val invG = 1f / SensorManager.GRAVITY_EARTH
                val gx = -event.values[0] * invG
                val gy = -event.values[1] * invG
                val gz = -event.values[2] * invG
                if (usingFallbackAccel) {
                    val alpha = 0.15f
                    gravityX += (gx - gravityX) * alpha
                    gravityY += (gy - gravityY) * alpha
                    gravityZ += (gz - gravityZ) * alpha
                } else {
                    gravityX = gx
                    gravityY = gy
                    gravityZ = gz
                }
            }
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                val invG = 1f / SensorManager.GRAVITY_EARTH
                userAccelX = event.values[0] * invG
                userAccelY = event.values[1] * invG
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
