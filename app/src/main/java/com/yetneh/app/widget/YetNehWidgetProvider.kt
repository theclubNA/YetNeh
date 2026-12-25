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
            updateWidget(context, appWidgetManager, id, isGhostMode = false, liveCount = 2, groupName = "Weekend Crew")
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
            views.setTextViewText(R.id.widget_title, "$groupName · የት ነህ?")
            views.setTextViewText(
                R.id.widget_subtitle,
                if (isGhostMode) "Ghost Mode ON" else "$liveCount live right now",
            )
            views.setTextViewText(
                R.id.widget_status_badge,
                if (isGhostMode) "ተደብቄ" else "አለሁ",
            )
            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
