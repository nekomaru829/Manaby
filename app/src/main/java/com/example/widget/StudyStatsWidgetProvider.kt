package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

object StudyWidgetStore {
    private const val PREFS_NAME = "manaby_widget_stats"
    private const val KEY_TODAY_MINUTES = "today_minutes"
    private const val KEY_GOAL_MINUTES = "goal_minutes"
    private const val KEY_STREAK_DAYS = "streak_days"
    private const val KEY_TOTAL_MINUTES = "total_minutes"
    private const val KEY_DISPLAY_NAME = "display_name"

    data class Snapshot(
        val todayMinutes: Long,
        val goalMinutes: Long,
        val streakDays: Long,
        val totalMinutes: Long,
        val displayName: String
    )

    fun saveAndRefresh(
        context: Context,
        todayMinutes: Long,
        goalMinutes: Long,
        streakDays: Long,
        totalMinutes: Long,
        displayName: String
    ) {
        val appContext = context.applicationContext
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_TODAY_MINUTES, todayMinutes.coerceAtLeast(0L))
            .putLong(KEY_GOAL_MINUTES, goalMinutes.coerceAtLeast(10L))
            .putLong(KEY_STREAK_DAYS, streakDays.coerceAtLeast(0L))
            .putLong(KEY_TOTAL_MINUTES, totalMinutes.coerceAtLeast(0L))
            .putString(KEY_DISPLAY_NAME, displayName.ifBlank { "Manaby" })
            .apply()
        StudyStatsWidgetProvider.refreshAllWidgets(appContext)
    }

    fun load(context: Context): Snapshot {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return Snapshot(
            todayMinutes = prefs.getLong(KEY_TODAY_MINUTES, 0L),
            goalMinutes = prefs.getLong(KEY_GOAL_MINUTES, 60L),
            streakDays = prefs.getLong(KEY_STREAK_DAYS, 0L),
            totalMinutes = prefs.getLong(KEY_TOTAL_MINUTES, 0L),
            displayName = prefs.getString(KEY_DISPLAY_NAME, "Manaby") ?: "Manaby"
        )
    }
}

class StudyStatsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val snapshot = StudyWidgetStore.load(context)
        appWidgetIds.forEach { widgetId ->
            val views = buildRemoteViews(context, snapshot)
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    companion object {
        fun refreshAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, StudyStatsWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            val snapshot = StudyWidgetStore.load(context)
            ids.forEach { id ->
                manager.updateAppWidget(id, buildRemoteViews(context, snapshot))
            }
        }

        fun requestPinWidget(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) return false
            val provider = ComponentName(context, StudyStatsWidgetProvider::class.java)
            return manager.requestPinAppWidget(provider, null, null)
        }

        private fun isDarkWidget(context: Context): Boolean {
            return when (com.example.util.ThemePreferences.loadThemeMode(context)) {
                com.example.util.AppThemeMode.DARK -> true
                com.example.util.AppThemeMode.LIGHT -> false
                com.example.util.AppThemeMode.SYSTEM -> {
                    val nightMask = context.resources.configuration.uiMode and
                        android.content.res.Configuration.UI_MODE_NIGHT_MASK
                    nightMask == android.content.res.Configuration.UI_MODE_NIGHT_YES
                }
            }
        }

        private fun buildRemoteViews(
            context: Context,
            snapshot: StudyWidgetStore.Snapshot
        ): RemoteViews {
            val layoutId = if (isDarkWidget(context)) {
                R.layout.widget_study_stats_dark
            } else {
                R.layout.widget_study_stats
            }
            val views = RemoteViews(context.packageName, layoutId)
            val progressPct = ((snapshot.todayMinutes.toFloat() / snapshot.goalMinutes.toFloat()) * 100f)
                .toInt()
                .coerceIn(0, 100)

            views.setTextViewText(R.id.widget_today_minutes, "${snapshot.todayMinutes}分")
            views.setTextViewText(R.id.widget_goal_caption, "目標 ${snapshot.goalMinutes}分（${progressPct}%）")
            views.setTextViewText(R.id.widget_streak_days, "${snapshot.streakDays}日連続")
            views.setTextViewText(R.id.widget_total_minutes, "累計 ${snapshot.totalMinutes}分")
            views.setProgressBar(R.id.widget_progress, 100, progressPct, false)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                1001,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            return views
        }
    }
}
