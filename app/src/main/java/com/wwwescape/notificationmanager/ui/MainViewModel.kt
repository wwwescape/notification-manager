package com.wwwescape.notificationmanager.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wwwescape.notificationmanager.R
import com.wwwescape.notificationmanager.data.engine.BlockEngine
import com.wwwescape.notificationmanager.data.log.HeldLog
import com.wwwescape.notificationmanager.data.log.HeldNotification
import com.wwwescape.notificationmanager.data.rules.Rule
import com.wwwescape.notificationmanager.data.rules.RulesRepository
import com.wwwescape.notificationmanager.data.rules.SUGGESTED_WORK_PACKAGES
import com.wwwescape.notificationmanager.data.settings.AppSettings
import com.wwwescape.notificationmanager.data.settings.SettingsRepository
import com.wwwescape.notificationmanager.service.MuteListenerService
import com.wwwescape.notificationmanager.util.AppLabels
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Activity-scoped: the home screen, rule editor and log share the same rules and log. */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app get() = getApplication<Application>()

    val rules: StateFlow<List<Rule>> = RulesRepository.rules(application)
    val held: StateFlow<List<HeldNotification>> = HeldLog.entries(application)
    val settings: StateFlow<AppSettings> = SettingsRepository.settingsFlow(application)
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    init {
        // The app opening is a good moment to catch up: a delayed alarm, a listener Android killed.
        MuteListenerService.rebind(application)
        BlockEngine.reconcileAsync(application)
    }

    /** Switches a rule on (optionally until [endsAt]) or off. */
    fun setEnabled(id: String, enabled: Boolean, endsAt: Long? = null) = io {
        RulesRepository.setEnabled(app, id, enabled, endsAt)
    }

    fun save(rule: Rule) = io { RulesRepository.upsert(app, rule) }

    fun delete(id: String) = io { RulesRepository.delete(app, id) }

    fun removeHeld(id: Long) = viewModelScope.launch(Dispatchers.IO) { HeldLog.remove(app, id) }

    fun clearHeld() = viewModelScope.launch(Dispatchers.IO) { HeldLog.clear(app) }

    /** A starting rule with whichever well-known work apps are installed. Not saved yet. */
    suspend fun workAppsDraft(): Rule = withContext(Dispatchers.IO) {
        Rule(
            id = RulesRepository.newId(),
            name = app.getString(R.string.rule_default_work_name),
            packages = SUGGESTED_WORK_PACKAGES.filter { AppLabels.isInstalled(app, it) }.toSet(),
            enabled = true,
        )
    }

    private fun io(block: suspend () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            block()
            BlockEngine.reconcile(app)
        }
    }
}
