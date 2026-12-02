package com.wwwescape.notificationmanager.ui.navigation

import com.wwwescape.notificationmanager.R

/** Every screen reachable from the app's own navigation. [Rule] takes a rule id, or "new"/"work". */
enum class Destination(val route: String, val titleRes: Int) {
    Home("home", R.string.app_name),
    Rule("rule/{rule}", R.string.title_edit_rule),
    Log("log", R.string.title_log),
    Settings("settings", R.string.title_settings),
    Licenses("licenses", R.string.section_open_source_licenses);

    companion object {
        const val RULE_ARG = "rule"

        fun fromRoute(route: String?): Destination = entries.find { it.route == route } ?: Home

        fun ruleRoute(id: String): String = "rule/$id"
    }
}
