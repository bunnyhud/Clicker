package com.bunnyhud.habitday

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import org.json.JSONArray

class GoalWidgetConfigActivity : Activity() {
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private val goals = mutableListOf<Pair<Long, String>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)

        widgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val data = JSONArray(getSharedPreferences("habits", MODE_PRIVATE).getString("items", "[]"))
        for (index in 0 until data.length()) {
            val item = data.optJSONObject(index) ?: continue
            goals.add(item.optLong("id") to item.optString("title", "Моя цель"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
            gravity = Gravity.CENTER_VERTICAL
        }
        root.addView(TextView(this).apply {
            text = "Выбери цель для виджета"
            textSize = 20f
        })

        val spinner = Spinner(this)
        val labels = if (goals.isEmpty()) listOf("Сначала добавь цель в приложении")
            else goals.map { it.second }
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
        root.addView(spinner)

        root.addView(Button(this).apply {
            text = "Добавить виджет"
            isEnabled = goals.isNotEmpty()
            setOnClickListener {
                val selected = goals.getOrNull(spinner.selectedItemPosition) ?: return@setOnClickListener
                getSharedPreferences("widget_goals", MODE_PRIVATE)
                    .edit()
                    .putLong(widgetId.toString(), selected.first)
                    .apply()

                val manager = AppWidgetManager.getInstance(this@GoalWidgetConfigActivity)
                val provider = GoalWidgetProvider::class.java
                GoalWidgetProvider.refresh(this@GoalWidgetConfigActivity)
                manager.updateAppWidget(widgetId, android.widget.RemoteViews(
                    packageName,
                    R.layout.widget_goal
                ))

                setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                finish()
            }
        })
        setContentView(root)
    }
}
