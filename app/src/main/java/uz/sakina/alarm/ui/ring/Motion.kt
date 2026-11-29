package uz.sakina.alarm.ui.ring

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/** The phone's motion, as the shake and steps tasks need it. */
interface Motion {
    /** False when the phone has no motion sensor, or won't start it. Samples come on the main thread. */
    fun listen(onSample: (x: Float, y: Float, z: Float, atMs: Long) -> Unit): Boolean
    fun stop()
}

class PhoneMotion(context: Context) : Motion {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private var listener: SensorEventListener? = null

    override fun listen(onSample: (Float, Float, Float, Long) -> Unit): Boolean {
        stop()
        val sensor = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return false
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) = onSample(e.values[0], e.values[1], e.values[2], e.timestamp / 1_000_000)
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        listener = l
        return sensors.registerListener(l, sensor, SensorManager.SENSOR_DELAY_GAME)
    }

    override fun stop() {
        listener?.let { sensors?.unregisterListener(it) }
        listener = null
    }
}
