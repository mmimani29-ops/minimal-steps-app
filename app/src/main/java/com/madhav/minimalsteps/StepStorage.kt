package com.madhav.minimalsteps

import android.content.Context
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object StepStorage {
    private const val PREF_NAME = "minimal_steps_native"
    private const val KEY_STATE = "app_state_json"
    private const val KEY_LAST_SENSOR = "last_sensor_total"

    fun todayKey(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    fun getStateJson(context: Context): String {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_STATE, null)
        val today = todayKey()

        if (raw == null) {
            val initial = JSONObject().apply {
                put("goal", 8500)
                put("heightCm", 175)
                put("weightKg", 70)
                put("history", JSONObject().apply { put(today, 0) })
            }
            prefs.edit().putString(KEY_STATE, initial.toString()).apply()
            return initial.toString()
        }

        val obj = JSONObject(raw)
        val history = obj.optJSONObject("history") ?: JSONObject()
        if (!history.has(today)) {
            history.put(today, 0)
            obj.put("history", history)
            prefs.edit().putString(KEY_STATE, obj.toString()).apply()
        }
        return obj.toString()
    }

    fun saveStateJson(context: Context, jsonStr: String) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_STATE, jsonStr).apply()
        StepWidgetProvider.updateAllWidgets(context)
    }

    fun onSensorStepTotal(context: Context, currentSensorTotal: Int) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val lastSensor = prefs.getInt(KEY_LAST_SENSOR, -1)

        if (lastSensor == -1 || currentSensorTotal < lastSensor) {
            prefs.edit().putInt(KEY_LAST_SENSOR, currentSensorTotal).apply()
            return
        }

        val delta = currentSensorTotal - lastSensor
        if (delta <= 0) return

        prefs.edit().putInt(KEY_LAST_SENSOR, currentSensorTotal).apply()

        val obj = JSONObject(getStateJson(context))
        val history = obj.getJSONObject("history")
        val today = todayKey()
        val updatedSteps = history.optInt(today, 0) + delta
        history.put(today, updatedSteps)
        obj.put("history", history)

        saveStateJson(context, obj.toString())
    }

    fun addValidatedSteps(context: Context, validSteps: Int) {
        if (validSteps <= 0) return
        val obj = JSONObject(getStateJson(context))
        val history = obj.getJSONObject("history")
        val today = todayKey()
        val updatedSteps = history.optInt(today, 0) + validSteps
        history.put(today, updatedSteps)
        obj.put("history", history)

        saveStateJson(context, obj.toString())
    }
}
