package com.wwwescape.notificationmanager.widget

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.wwwescape.notificationmanager.MainActivity
import com.wwwescape.notificationmanager.R
import com.wwwescape.notificationmanager.data.engine.BlockEngine
import com.wwwescape.notificationmanager.data.engine.QuickRule
import com.wwwescape.notificationmanager.data.rules.Schedule
import com.wwwescape.notificationmanager.util.RuleText
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Quick Settings tile that switches the quick rule (Settings → Quick toggle). Lit while that
 * rule is muting. With no rules yet, tapping it opens the app.
 */
class QuickToggleTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        refresh()
    }

    override fun onClick() {
        scope.launch {
            val rule = withContext(Dispatchers.IO) { QuickRule.toggle(applicationContext) }
            if (rule == null) {
                openApp()
                return@launch
            }
            withContext(Dispatchers.IO) { BlockEngine.reconcile(applicationContext) }
            refresh()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun refresh() {
        scope.launch {
            val rule = withContext(Dispatchers.IO) { QuickRule.resolve(applicationContext) }
            val tile = qsTile ?: return@launch
            if (rule == null) {
                tile.state = Tile.STATE_INACTIVE
                tile.label = getString(R.string.tile_label)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = getString(R.string.tile_no_rules)
            } else {
                val muting = Schedule.isActive(rule, System.currentTimeMillis(), ZoneId.systemDefault())
                tile.state = if (rule.enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                tile.label = rule.name
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = if (muting || rule.enabled) RuleText.status(applicationContext, rule) else getString(R.string.status_off)
                }
            }
            tile.updateTile()
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        fun requestUpdate(context: Context) {
            runCatching { TileService.requestListeningState(context, ComponentName(context, QuickToggleTileService::class.java)) }
        }
    }
}
