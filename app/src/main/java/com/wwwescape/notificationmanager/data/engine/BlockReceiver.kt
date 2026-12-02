package com.wwwescape.notificationmanager.data.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Wakes the engine at a rule transition (the alarm), after a reboot or app update, when the
 * clock or time zone changes, and when the widget is tapped.
 */
class BlockReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (intent.action == ACTION_TOGGLE_QUICK) QuickRule.toggle(app)
                BlockEngine.reconcile(app)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_TRANSITION = "com.wwwescape.notificationmanager.action.TRANSITION"
        const val ACTION_TOGGLE_QUICK = "com.wwwescape.notificationmanager.action.TOGGLE_QUICK"
    }
}
