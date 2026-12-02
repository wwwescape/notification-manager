package com.wwwescape.notificationmanager.util

import android.app.AlarmManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.UserManager
import android.provider.Settings
import com.wwwescape.notificationmanager.service.MuteListenerService

/** Shortcuts into Android's own settings screens, and opening other apps. */
object Access {

    /** Notification access for this app (Android 11+ opens its own page directly). */
    fun openNotificationAccess(context: Context) {
        val intents = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                        Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                        MuteListenerService.component(context).flattenToString(),
                    ),
                )
            }
            add(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        launchFirst(context, intents)
    }

    /** App info — where Android 13+ hides "Allow restricted settings" for sideloaded apps. */
    fun openAppInfo(context: Context) {
        launchFirst(
            context,
            listOf(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))),
        )
    }

    fun openAppNotificationSettings(context: Context) {
        launchFirst(
            context,
            listOf(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
            ),
        )
    }

    fun canScheduleExactAlarms(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        launchFirst(
            context,
            listOf(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
            ),
        )
    }

    /** Opens [packageName] — in the work profile if that's where it's installed. */
    fun openApp(context: Context, packageName: String): Boolean {
        context.packageManager.getLaunchIntentForPackage(packageName)?.let {
            return launchFirst(context, listOf(it))
        }
        val launcher = context.getSystemService(LauncherApps::class.java) ?: return false
        val profiles = context.getSystemService(UserManager::class.java)?.userProfiles.orEmpty()
        for (user in profiles) {
            if (user == Process.myUserHandle()) continue
            val activity = runCatching { launcher.getActivityList(packageName, user).firstOrNull() }.getOrNull() ?: continue
            return runCatching { launcher.startMainActivity(activity.componentName, user, null, null) }.isSuccess
        }
        return false
    }

    private fun launchFirst(context: Context, intents: List<Intent>): Boolean {
        for (intent in intents) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (_: ActivityNotFoundException) {
                // Try the next one.
            } catch (_: SecurityException) {
            }
        }
        return false
    }
}
