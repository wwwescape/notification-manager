package com.wwwescape.notificationmanager.data.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/** Mirrors [ThemeMode] outside DataStore, which is Flow-only/async. [MainActivity] reads this
 * synchronously in `attachBaseContext`, before any Compose or DataStore code can run, so the
 * window's initial (pre-Compose) theme resolution honors the user's choice instead of always
 * following the raw system day/night setting. */
const val THEME_PREFS_NAME = "theme_prefs_sync"
const val THEME_MODE_PREF_KEY = "theme_mode"

object SettingsRepository {

    private val THEME_MODE_KEY = stringPreferencesKey("theme_mode")
    private val DYNAMIC_COLOR_KEY = booleanPreferencesKey("dynamic_color")
    private val COLOR_THEME_KEY = stringPreferencesKey("color_theme")
    private val THEME_CONTRAST_KEY = stringPreferencesKey("theme_contrast")
    private val PURE_DARK_KEY = booleanPreferencesKey("pure_dark")
    private val ABSOLUTE_DARK_KEY = booleanPreferencesKey("absolute_dark")
    private val QUICK_RULE_KEY = stringPreferencesKey("quick_rule_id")
    private val SUMMARY_ON_END_KEY = booleanPreferencesKey("summary_on_end")
    private val SAVE_TEXT_KEY = booleanPreferencesKey("save_text")
    private val RETENTION_KEY = stringPreferencesKey("retention")

    fun settingsFlow(context: Context): Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[THEME_MODE_KEY].toEnumOrDefault(ThemeMode.SYSTEM),
            useDynamicColor = prefs[DYNAMIC_COLOR_KEY] ?: true,
            colorTheme = prefs[COLOR_THEME_KEY].toEnumOrDefault(ColorTheme.DEFAULT),
            themeContrast = prefs[THEME_CONTRAST_KEY].toEnumOrDefault(ThemeContrast.STANDARD),
            pureDark = prefs[PURE_DARK_KEY] ?: false,
            absoluteDark = prefs[ABSOLUTE_DARK_KEY] ?: false,
            blocking = BlockingSettings(
                quickRuleId = prefs[QUICK_RULE_KEY],
                summaryOnEnd = prefs[SUMMARY_ON_END_KEY] ?: true,
                saveText = prefs[SAVE_TEXT_KEY] ?: true,
                retention = prefs[RETENTION_KEY].toEnumOrDefault(Retention.ONE_MONTH),
            ),
        )
    }

    suspend fun current(context: Context): AppSettings = settingsFlow(context).first()

    suspend fun setThemeMode(context: Context, mode: ThemeMode) {
        context.settingsDataStore.edit { it[THEME_MODE_KEY] = mode.name }
        context.getSharedPreferences(THEME_PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(THEME_MODE_PREF_KEY, mode.name).apply()
    }

    suspend fun setDynamicColor(context: Context, enabled: Boolean) = put(context, DYNAMIC_COLOR_KEY, enabled)
    suspend fun setColorTheme(context: Context, theme: ColorTheme) = put(context, COLOR_THEME_KEY, theme.name)
    suspend fun setThemeContrast(context: Context, contrast: ThemeContrast) = put(context, THEME_CONTRAST_KEY, contrast.name)
    suspend fun setPureDark(context: Context, enabled: Boolean) = put(context, PURE_DARK_KEY, enabled)
    suspend fun setAbsoluteDark(context: Context, enabled: Boolean) = put(context, ABSOLUTE_DARK_KEY, enabled)
    suspend fun setQuickRuleId(context: Context, id: String) = put(context, QUICK_RULE_KEY, id)
    suspend fun setSummaryOnEnd(context: Context, enabled: Boolean) = put(context, SUMMARY_ON_END_KEY, enabled)
    suspend fun setSaveText(context: Context, enabled: Boolean) = put(context, SAVE_TEXT_KEY, enabled)
    suspend fun setRetention(context: Context, retention: Retention) = put(context, RETENTION_KEY, retention.name)

    private suspend fun <T> put(context: Context, key: Preferences.Key<T>, value: T) {
        context.settingsDataStore.edit { it[key] = value }
    }

    private inline fun <reified T : Enum<T>> String?.toEnumOrDefault(default: T): T =
        this?.let { name -> runCatching { enumValueOf<T>(name) }.getOrNull() } ?: default
}
