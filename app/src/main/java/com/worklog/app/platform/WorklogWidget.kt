package com.worklog.app.platform

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.worklog.app.MainActivity
import com.worklog.app.R

/** Static private entry points: no journal content, periodic update, live clock or database reads. */
class WorklogWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.worklog_widget)
            fun bind(view: Int, action: String, request: Int) {
                val intent = Intent(context, MainActivity::class.java).setAction(action)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                val pending = PendingIntent.getActivity(context, request, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                views.setOnClickPendingIntent(view, pending)
            }
            bind(R.id.widget_title, EntryActions.OPEN_ACTIVE_SESSION, 3100)
            bind(R.id.widget_capture, EntryActions.CAPTURE, 3101)
            bind(R.id.widget_timer, EntryActions.START_OR_RESUME_TIMER, 3102)
            bind(R.id.widget_attach, EntryActions.ATTACH, 3103)
            manager.updateAppWidget(id, views)
        }
    }
}
