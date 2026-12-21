package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.MascotMotivations
import com.example.data.StepMetricsCalculator

/**
 * Zero-permission Android Home Screen widget showing the interactive Adım Sayar mascot.
 * - Tap mascot: shows a motivational speech bubble for ~5 seconds.
 * - Tap step badge: opens the Adım Sayar app.
 * - Long-press on home screen: launcher provides the standard "Remove" ("Kaldır") action.
 */
class MascotWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val steps = prefs.getInt(KEY_TODAY_STEPS, 0)
        val goal = prefs.getInt(KEY_DAILY_GOAL, 10_000)
        val showBubble = prefs.getBoolean(KEY_BUBBLE_VISIBLE, false)
        val bubbleText = prefs.getString(KEY_BUBBLE_TEXT, "").orEmpty()

        for (widgetId in appWidgetIds) {
            updateWidgetView(
                context = context,
                appWidgetManager = appWidgetManager,
                widgetId = widgetId,
                steps = steps,
                goal = goal,
                showBubble = showBubble,
                bubbleText = bubbleText,
            )
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        when (action) {
            ACTION_SHOW_MOTIVATION -> {
                val steps = prefs.getInt(KEY_TODAY_STEPS, 0)
                val goal = prefs.getInt(KEY_DAILY_GOAL, 10_000)
                val previous = prefs.getString(KEY_BUBBLE_TEXT, null)
                val quote = MascotMotivations.contextualQuote(steps, goal, previous)

                prefs.edit()
                    .putBoolean(KEY_BUBBLE_VISIBLE, true)
                    .putString(KEY_BUBBLE_TEXT, quote)
                    .apply()

                refreshAllWidgets(context)
                scheduleHideBubble(context)
            }

            ACTION_HIDE_BUBBLE -> {
                prefs.edit()
                    .putBoolean(KEY_BUBBLE_VISIBLE, false)
                    .apply()
                refreshAllWidgets(context)
            }

            AppWidgetManager.ACTION_APPWIDGET_UPDATE -> {
                // Periodic update: briefly show a fresh motivational bubble
                val steps = prefs.getInt(KEY_TODAY_STEPS, 0)
                val goal = prefs.getInt(KEY_DAILY_GOAL, 10_000)
                val quote = MascotMotivations.contextualQuote(steps, goal, null)
                prefs.edit()
                    .putBoolean(KEY_BUBBLE_VISIBLE, true)
                    .putString(KEY_BUBBLE_TEXT, quote)
                    .apply()
                refreshAllWidgets(context)
                scheduleHideBubble(context)
            }
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(hideBubblePendingIntent(context))
    }

    companion object {
        private const val PREFS_NAME = "mascot_widget_prefs"
        private const val KEY_TODAY_STEPS = "today_steps"
        private const val KEY_DAILY_GOAL = "daily_goal"
        private const val KEY_BUBBLE_VISIBLE = "bubble_visible"
        private const val KEY_BUBBLE_TEXT = "bubble_text"

        const val ACTION_SHOW_MOTIVATION = "com.example.widget.ACTION_SHOW_MOTIVATION"
        const val ACTION_HIDE_BUBBLE = "com.example.widget.ACTION_HIDE_BUBBLE"
        private const val BUBBLE_DURATION_MS = 5_000L

        fun syncStats(context: Context, steps: Int, goal: Int) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val prevSteps = prefs.getInt(KEY_TODAY_STEPS, -1)
            val prevGoal = prefs.getInt(KEY_DAILY_GOAL, -1)
            if (prevSteps == steps && prevGoal == goal) return

            prefs.edit()
                .putInt(KEY_TODAY_STEPS, steps)
                .putInt(KEY_DAILY_GOAL, goal)
                .apply()

            refreshAllWidgets(context.applicationContext)
        }

        fun refreshAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, MascotWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val steps = prefs.getInt(KEY_TODAY_STEPS, 0)
            val goal = prefs.getInt(KEY_DAILY_GOAL, 10_000)
            val showBubble = prefs.getBoolean(KEY_BUBBLE_VISIBLE, false)
            val bubbleText = prefs.getString(KEY_BUBBLE_TEXT, "").orEmpty()

            for (id in ids) {
                updateWidgetView(context, manager, id, steps, goal, showBubble, bubbleText)
            }
        }

        fun requestPinWidget(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) return false
            val provider = ComponentName(context, MascotWidgetProvider::class.java)
            return manager.requestPinAppWidget(provider, null, null)
        }

        private fun updateWidgetView(
            context: Context,
            appWidgetManager: AppWidgetManager,
            widgetId: Int,
            steps: Int,
            goal: Int,
            showBubble: Boolean,
            bubbleText: String,
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_mascot)

            val formattedSteps = StepMetricsCalculator.formatStepCount(steps)
            views.setTextViewText(
                R.id.widget_steps_badge,
                context.getString(R.string.widget_steps_format, formattedSteps),
            )

            if (showBubble && bubbleText.isNotBlank()) {
                views.setViewVisibility(R.id.widget_bubble_container, View.VISIBLE)
                views.setTextViewText(R.id.widget_bubble_text, bubbleText)
            } else {
                views.setViewVisibility(R.id.widget_bubble_container, View.GONE)
            }

            // Tapping mascot shows a motivational bubble for 5 seconds
            val motivateIntent = Intent(context, MascotWidgetProvider::class.java).apply {
                action = ACTION_SHOW_MOTIVATION
            }
            val motivatePending = PendingIntent.getBroadcast(
                context,
                101,
                motivateIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_mascot_image, motivatePending)
            views.setOnClickPendingIntent(R.id.widget_bubble_container, motivatePending)

            // Tapping step badge opens the main app
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPending = PendingIntent.getActivity(
                context,
                102,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_steps_badge, openAppPending)

            // Also ensure contextual content description matches live steps/goal
            views.setContentDescription(
                R.id.widget_mascot_image,
                "$formattedSteps / ${StepMetricsCalculator.formatStepCount(goal)}",
            )

            appWidgetManager.updateAppWidget(widgetId, views)
        }

        private fun scheduleHideBubble(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pending = hideBubblePendingIntent(context)
            alarmManager.cancel(pending)
            // Non-exact alarm: zero extra permissions required on Android 12+
            alarmManager.set(
                AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + BUBBLE_DURATION_MS,
                pending,
            )
        }

        private fun hideBubblePendingIntent(context: Context): PendingIntent {
            val hideIntent = Intent(context, MascotWidgetProvider::class.java).apply {
                action = ACTION_HIDE_BUBBLE
            }
            return PendingIntent.getBroadcast(
                context,
                103,
                hideIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
