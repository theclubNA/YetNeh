package com.yetneh.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.yetneh.app.MainActivity
import com.yetneh.app.R

class YetNehWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id, isGhostMode = false, liveCount = 0, groupName = "YetNeh")
        }
    }

    companion object {
        fun updateAll(
            context: Context,
            isGhostMode: Boolean,
            liveCount: Int,
            groupName: String,
        ) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, YetNehWidgetProvider::class.java))
            ids.forEach { id ->
                updateWidget(context, manager, id, isGhostMode, liveCount, groupName)
            }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int,
            isGhostMode: Boolean,
            liveCount: Int,
            groupName: String,
        ) {
            val views = RemoteViews(context.packageName, R.layout.yet_neh_widget)
            val openIntent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            val title = if (groupName.isBlank()) "YetNeh" else groupName
            views.setTextViewText(R.id.widget_title, "$title • የት ነህ?")

            val subtitle = when {
                isGhostMode -> "Ghost Mode is ON — you are hidden"
                liveCount > 0 -> "$liveCount friend${if (liveCount == 1) "" else "s"} live now"
                else -> "No one is live right now"
            }
            views.setTextViewText(R.id.widget_subtitle, subtitle)

            val badge = when {
                isGhostMode -> "GHOST"
                liveCount > 0 -> "LIVE"
                else -> "IDLE"
            }
            views.setTextViewText(R.id.widget_status_badge, badge)

            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
