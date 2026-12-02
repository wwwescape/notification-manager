package com.wwwescape.notificationmanager.ui.screens.settings

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wwwescape.notificationmanager.data.engine.BlockEngine
import com.wwwescape.notificationmanager.data.settings.AppSettings
import kotlinx.coroutines.Dispatchers
import com.wwwescape.notificationmanager.data.settings.ColorTheme
import com.wwwescape.notificationmanager.data.rules.Rule
import com.wwwescape.notificationmanager.data.rules.RulesRepository
import com.wwwescape.notificationmanager.data.settings.Retention
import com.wwwescape.notificationmanager.data.settings.SettingsRepository
import com.wwwescape.notificationmanager.data.settings.ThemeContrast
import com.wwwescape.notificationmanager.data.settings.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    val settings: StateFlow<AppSettings> = SettingsRepository.settingsFlow(application)
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private fun save(block: suspend (Context) -> Unit) {
        viewModelScope.launch { block(getApplication()) }
    }

    fun setThemeMode(mode: ThemeMode) = save { SettingsRepository.setThemeMode(it, mode) }
    fun setDynamicColor(enabled: Boolean) = save { SettingsRepository.setDynamicColor(it, enabled) }
    fun setColorTheme(theme: ColorTheme) = save { SettingsRepository.setColorTheme(it, theme) }
    fun setThemeContrast(contrast: ThemeContrast) = save { SettingsRepository.setThemeContrast(it, contrast) }
    fun setPureDark(enabled: Boolean) = save { SettingsRepository.setPureDark(it, enabled) }
    fun setAbsoluteDark(enabled: Boolean) = save { SettingsRepository.setAbsoluteDark(it, enabled) }
    val rules: StateFlow<List<Rule>> = RulesRepository.rules(application)

    fun setQuickRule(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            SettingsRepository.setQuickRuleId(getApplication(), id)
            BlockEngine.reconcile(getApplication())
        }
    }
    fun setSummaryOnEnd(enabled: Boolean) = save { SettingsRepository.setSummaryOnEnd(it, enabled) }
    fun setSaveText(enabled: Boolean) = save { SettingsRepository.setSaveText(it, enabled) }
    fun setRetention(retention: Retention) {
        viewModelScope.launch(Dispatchers.IO) {
            SettingsRepository.setRetention(getApplication(), retention)
            BlockEngine.reconcile(getApplication())
        }
    }
}
