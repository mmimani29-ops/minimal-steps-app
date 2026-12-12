package com.madhav.minimalsteps

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

class StepWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, StepWidgetProvider::class.java)
            )
            for (id in ids) {
                updateSingleWidget(context, manager, id)
            }
        }

        private fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int
        ) {
            val obj = JSONObject(StepStorage.getStateJson(context))
            val goal = obj.optInt("goal", 8500).coerceAtLeast(1)
            val heightCm = obj.optDouble("heightCm", 175.0)
            val weightKg = obj.optDouble("weightKg", 70.0)
            val history = obj.optJSONObject("history") ?: JSONObject()
            val steps = history.optInt(StepStorage.todayKey(), 0)

            val strideMeters = (heightCm * 0.415) / 100.0
            val km = (steps * strideMeters) / 1000.0
            val kcal = (km * weightKg * 0.55).roundToInt()
            val pct = min(100, ((steps.toDouble() / goal.toDouble()) * 100).roundToInt())

            val views = RemoteViews(context.packageName, R.layout.widget_steps)
            val formattedSteps = NumberFormat.getIntegerInstance(Locale.US).format(steps)
            views.setTextViewText(R.id.widget_steps, formattedSteps)
            views.setTextViewText(
                R.id.widget_meta,
                String.format(Locale.US, "%.2f KM · %d KCAL", km, kcal)
            )
            views.setProgressBar(R.id.widget_progress, 100, pct, false)

            val intent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            manager.updateAppWidget(widgetId, views)
        }
    }
}
