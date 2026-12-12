package com.madhav.minimalsteps

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

class StepService : Service(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var stepSensor: Sensor? = null

    // Walking filter: ignores random hand movements under 8 continuous steps
    private var pendingBuffer = 0
    private var isActivelyWalking = false
    private var lastStepTimeMs = 0L

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(101, buildNotification(StepStorage.getTodaySteps(this)))

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        stepSensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        stepSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_STEP_COUNTER) {
            val totalSinceBoot = event.values[0].toLong()
            val rawDelta = StepStorage.consumeSensorDelta(this, totalSinceBoot)
            if (rawDelta <= 0) return

            val now = System.currentTimeMillis()
            // Reset walking state if paused for more than 4 seconds
            if (now - lastStepTimeMs > 4000L) {
                pendingBuffer = 0
                isActivelyWalking = false
            }
            lastStepTimeMs = now

            if (isActivelyWalking) {
                commitSteps(rawDelta)
            } else {
                pendingBuffer += rawDelta
                if (pendingBuffer >= 8) {
                    isActivelyWalking = true
                    val toAdd = pendingBuffer
                    pendingBuffer = 0
                    commitSteps(toAdd)
                }
            }
        }
    }

    private fun commitSteps(stepsToAdd: Int) {
        val todaySteps = StepStorage.addTodaySteps(this, stepsToAdd)
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(101, buildNotification(todaySteps))
        updateWidgets()
    }

    private fun updateWidgets() {
        val intent = Intent(this, StepWidgetProvider::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
        }
        val ids = AppWidgetManager.getInstance(application)
            .getAppWidgetIds(ComponentName(application, StepWidgetProvider::class.java))
        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        sendBroadcast(intent)
    }

    private fun buildNotification(steps: Int): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, "steps_channel")
            .setContentTitle("Steps: %,d".format(steps))
            .setContentText("Tracking activity locally")
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "steps_channel",
                "Step Counter Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onDestroy() {
        super.onDestroy()
        sensorManager.unregisterListener(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
