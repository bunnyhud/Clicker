package com.bunnyhud.habitday

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GoalWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { updateWidget(context, manager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, GoalWidgetProvider::class.java))
            ids.forEach { updateWidget(context, manager, it) }
        }
    }

    private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val views = RemoteViews(context.packageName, R.layout.widget_goal)
        val openIntent = Intent(context, MainActivity::class.java)
        val openPendingIntent = PendingIntent.getActivity(\n            context, widgetId, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE\n        )
        views.setOnClickPendingIntent(R.id.widget_goal_title, openPendingIntent)
        views.setOnClickPendingIntent(R.id.widget_day_count, openPendingIntent)
        val prefs = context.getSharedPreferences("habits", Context.MODE_PRIVATE)
        val items = JSONArray(prefs.getString("items", "[]"))
        val widgetPrefs = context.getSharedPreferences("widget_goals", Context.MODE_PRIVATE)
        val selectedId = widgetPrefs.getLong(widgetId.toString(), -1L)
        var selected: org.json.JSONObject? = null

        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            if (selectedId != -1L && item.optLong("id") == selectedId) {
                selected = item
                break
            }
            if (selected == null || item.optLong("id") > selected!!.optLong("id")) {
                selected = item
            }
        }

        if (selected == null) {
            views.setTextViewText(R.id.widget_goal_title, "Добавь свою цель")
            views.setTextViewText(R.id.widget_day_count, "День —")
            views.setTextViewText(R.id.widget_goal_dates, "Твоя цель появится здесь")
            views.setProgressBar(R.id.widget_progress, 100, 0, false)
        } else {
            val now = System.currentTimeMillis()
            val start = selected!!.optLong("start")
            val end = selected!!.optLong("end")
            val elapsed = (now - start).coerceAtLeast(0L)
            val day = elapsed / 86_400_000L + 1L
            val progress = if (end > start) {
                ((elapsed.toDouble() / (end - start).toDouble()) * 100.0).toInt().coerceIn(0, 100)
            } else {
                0
            }
            val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())

            views.setTextViewText(R.id.widget_goal_title, selected!!.optString("title", "Моя цель"))
            views.setTextViewText(R.id.widget_day_count, "День " + day)
            views.setTextViewText(
                R.id.widget_goal_dates,
                progress.toString() + "% · до " + dateFormat.format(Date(end))
            )
            views.setProgressBar(R.id.widget_progress, 100, progress, false)
        }

        manager.updateAppWidget(widgetId, views)
    }

    companion object {
        const val ACTION_REFRESH = "com.bunnyhud.habitday.ACTION_REFRESH_GOAL_WIDGET"

        fun refresh(context: Context) {
            context.sendBroadcast(Intent(context, GoalWidgetProvider::class.java).setAction(ACTION_REFRESH))
        }
    }
}
