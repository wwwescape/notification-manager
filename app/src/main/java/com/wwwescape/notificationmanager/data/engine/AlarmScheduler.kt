package com.wwwescape.notificationmanager.data.engine

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * One alarm at a time: the next moment any rule starts or stops muting. It wakes
 * [BlockReceiver], which runs [BlockEngine.reconcile] and arms the next one.
 *
 * Uses an exact alarm where Android allows it without asking (Android 11 and older, or when the
 * user granted "Alarms & reminders"), otherwise an inexact one that Doze may delay by a few
 * minutes. Only the summary and the tile/widget refresh can be late — the listener decides
 * every notification against the clock as it arrives.
 */
object AlarmScheduler {

    private const val REQUEST_CODE = 1

    fun arm(context: Context, atMillis: Long?) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, BlockReceiver::class.java).setAction(BlockReceiver.ACTION_TRANSITION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (atMillis == null) {
            alarms.cancel(intent)
            return
        }
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        // A second late, so the transition has definitely happened when the receiver checks.
        val at = atMillis + 1000
        if (canExact) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        }
    }
}
