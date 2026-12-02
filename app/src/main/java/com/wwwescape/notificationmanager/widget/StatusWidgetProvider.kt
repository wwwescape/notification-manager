package com.wwwescape.notificationmanager.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.wwwescape.notificationmanager.MainActivity
import com.wwwescape.notificationmanager.R
import com.wwwescape.notificationmanager.data.engine.BlockEngine
import com.wwwescape.notificationmanager.data.engine.BlockReceiver
import com.wwwescape.notificationmanager.data.engine.QuickRule
import com.wwwescape.notificationmanager.data.rules.Schedule
import com.wwwescape.notificationmanager.util.RuleText
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * Home-screen widget: the quick rule's name and state. The round button switches it; the text
 * opens the app. Refreshed by [BlockEngine.reconcile] at every change.
 */
class StatusWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                render(context.applicationContext, manager, ids)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, StatusWidgetProvider::class.java))
            if (ids.isEmpty()) return
            runBlocking { render(context, manager, ids) }
        }

        private suspend fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val rule = QuickRule.resolve(context)
            val muting = rule != null && Schedule.isActive(rule, System.currentTimeMillis(), ZoneId.systemDefault())
            val views = RemoteViews(context.packageName, R.layout.widget_status).apply {
                setTextViewText(R.id.widget_title, rule?.name ?: context.getString(R.string.app_name))
                setTextViewText(
                    R.id.widget_status,
                    if (rule == null) context.getString(R.string.tile_no_rules) else RuleText.status(context, rule),
                )
                setImageViewResource(
                    R.id.widget_toggle,
                    if (muting) R.drawable.ic_widget_muted else R.drawable.ic_widget_unmuted,
                )
                setInt(
                    R.id.widget_toggle,
                    "setBackgroundResource",
                    if (rule?.enabled == true) R.drawable.widget_toggle_on else R.drawable.widget_toggle_off,
                )
                setContentDescription(
                    R.id.widget_toggle,
                    context.getString(if (rule?.enabled == true) R.string.widget_turn_off else R.string.widget_turn_on),
                )
                val toggle = if (rule == null) {
                    openApp(context)
                } else {
                    PendingIntent.getBroadcast(
                        context,
                        0,
                        Intent(context, BlockReceiver::class.java).setAction(BlockReceiver.ACTION_TOGGLE_QUICK),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                }
                setOnClickPendingIntent(R.id.widget_toggle, toggle)
                setOnClickPendingIntent(R.id.widget_text, openApp(context))
            }
            manager.updateAppWidget(ids, views)
        }

        private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            1,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
