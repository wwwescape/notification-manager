package com.wwwescape.notificationmanager.data.engine

import android.content.Context
import com.wwwescape.notificationmanager.data.rules.Rule
import com.wwwescape.notificationmanager.data.rules.RulesRepository
import com.wwwescape.notificationmanager.data.settings.SettingsRepository

/** The rule the Quick Settings tile and the widget switch: the one picked in Settings, else the first. */
object QuickRule {

    suspend fun resolve(context: Context): Rule? {
        val rules = RulesRepository.current(context)
        val chosen = SettingsRepository.current(context).blocking.quickRuleId
        return rules.find { it.id == chosen } ?: rules.firstOrNull()
    }

    /** Flips the quick rule's switch. Switched on from here, it has no end time. */
    suspend fun toggle(context: Context): Rule? {
        val rule = resolve(context) ?: return null
        RulesRepository.setEnabled(context, rule.id, !rule.enabled)
        return RulesRepository.find(context, rule.id)
    }
}
