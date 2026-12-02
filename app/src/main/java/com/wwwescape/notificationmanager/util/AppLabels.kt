package com.wwwescape.notificationmanager.util

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.util.concurrent.ConcurrentHashMap

/** An app that can be muted. [inWorkProfile] is true when it's only installed in a work profile. */
data class AppEntry(
    val packageName: String,
    val label: String,
    val inWorkProfile: Boolean,
)

/**
 * Names and icons of installed apps, across the personal profile and any work profile — work
 * apps like Teams and Outlook often live in the work profile, and their notifications reach this
 * app's listener too (unless the organisation blocks that).
 */
object AppLabels {

    private val labels = ConcurrentHashMap<String, String>()
    private val icons = ConcurrentHashMap<String, ImageBitmap>()

    /** Every launchable app on every profile of this user, one entry per package, sorted by name. */
    fun launchableApps(context: Context): List<AppEntry> {
        val launcher = context.getSystemService(LauncherApps::class.java) ?: return emptyList()
        val me = Process.myUserHandle()
        val byPackage = LinkedHashMap<String, AppEntry>()
        profiles(context).sortedBy { if (it == me) 0 else 1 }.forEach { user ->
            runCatching { launcher.getActivityList(null, user) }.getOrDefault(emptyList()).forEach { activity ->
                val pkg = activity.applicationInfo.packageName
                if (pkg == context.packageName || pkg in byPackage) return@forEach
                val label = activity.label?.toString() ?: pkg
                labels[pkg] = label
                byPackage[pkg] = AppEntry(pkg, label, inWorkProfile = user != me)
            }
        }
        return byPackage.values.sortedBy { it.label.lowercase() }
    }

    /** The app's name, or its package name if it can't be found. */
    fun label(context: Context, packageName: String, user: UserHandle? = null): String {
        labels[packageName]?.let { return it }
        val pm = context.packageManager
        val label = runCatching { pm.getApplicationInfo(packageName, 0).loadLabel(pm).toString() }.getOrNull()
            ?: user?.let { u ->
                runCatching {
                    context.getSystemService(LauncherApps::class.java)
                        ?.getApplicationInfo(packageName, 0, u)?.loadLabel(pm)?.toString()
                }.getOrNull()
            }
            ?: otherProfileLabel(context, packageName)
            ?: return packageName
        labels[packageName] = label
        return label
    }

    /** The app's icon (with the work badge for work-profile apps), cached. */
    fun icon(context: Context, packageName: String, sizePx: Int = 96): ImageBitmap? {
        icons[packageName]?.let { return it }
        val launcher = context.getSystemService(LauncherApps::class.java)
        val drawable = runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()
            ?: profiles(context).firstNotNullOfOrNull { user ->
                runCatching { launcher?.getActivityList(packageName, user)?.firstOrNull()?.getBadgedIcon(0) }.getOrNull()
            }
            ?: return null
        return drawable.toBitmap(sizePx).asImageBitmap().also { icons[packageName] = it }
    }

    fun isInstalled(context: Context, packageName: String): Boolean =
        runCatching { context.packageManager.getApplicationInfo(packageName, 0) }.isSuccess ||
            otherProfileLabel(context, packageName) != null

    private fun otherProfileLabel(context: Context, packageName: String): String? {
        val launcher = context.getSystemService(LauncherApps::class.java) ?: return null
        return profiles(context).firstNotNullOfOrNull { user ->
            runCatching { launcher.getActivityList(packageName, user).firstOrNull()?.label?.toString() }.getOrNull()
        }
    }

    private fun profiles(context: Context): List<UserHandle> =
        context.getSystemService(UserManager::class.java)?.userProfiles ?: listOf(Process.myUserHandle())

    private fun Drawable.toBitmap(size: Int): Bitmap {
        if (this is BitmapDrawable && bitmap != null) return Bitmap.createScaledBitmap(bitmap, size, size, true)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        setBounds(0, 0, size, size)
        draw(canvas)
        return bitmap
    }
}
