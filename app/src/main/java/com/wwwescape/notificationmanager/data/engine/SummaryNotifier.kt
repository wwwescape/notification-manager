package com.wwwescape.notificationmanager.data.engine

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.wwwescape.notificationmanager.MainActivity
import com.wwwescape.notificationmanager.R
import com.wwwescape.notificationmanager.data.log.HeldNotification

/** The one quiet notification posted when a block ends: how many it held, and from which apps. */
object SummaryNotifier {

    private const val CHANNEL_ID = "block_summaries"

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun post(context: Context, ruleId: String, ruleName: String, held: List<HeldNotification>) {
        if (!canNotify(context)) return
        ensureChannel(context)
        val byApp = held.groupingBy { it.appLabel }.eachCount().entries.sortedByDescending { it.value }
        val breakdown = byApp.joinToString(" · ") { (app, count) -> "$app $count" }
        val title = context.resources.getQuantityString(R.plurals.summary_title, held.size, ruleName, held.size)
        val open = PendingIntent.getActivity(
            context,
            ruleId.hashCode(),
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_LOG, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_mute)
            .setContentTitle(title)
            .setContentText(breakdown)
            .setStyle(NotificationCompat.BigTextStyle().bigText(breakdown))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(ruleId.hashCode(), notification)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the post.
        }
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.channel_summaries),
                NotificationManager.IMPORTANCE_LOW,
            ).apply { description = context.getString(R.string.channel_summaries_description) },
        )
    }
}
