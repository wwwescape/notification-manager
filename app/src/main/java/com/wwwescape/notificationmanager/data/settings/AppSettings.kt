package com.wwwescape.notificationmanager.data.settings

enum class ThemeMode { LIGHT, DARK, SYSTEM }

/** [seedHue] is a 0-359 HSV hue driving [com.wwwescape.notificationmanager.ui.theme.generateColorScheme].
 * DEFAULT (null) keeps the app's own hand-authored static palette (see Color.kt) instead of a
 * generated one. Ignored entirely when dynamic color is on, which takes precedence. */
enum class ColorTheme(val seedHue: Float?) {
    DEFAULT(null),
    OCEAN(205f),
    FOREST(140f),
    SUNSET(25f),
    GRAPE(280f),
    ROSE(340f),
    SLATE(220f),
    GOLD(45f),
    TEAL(175f),
    PLUM(300f),
    MOSS(95f),
    CORAL(12f),
    INDIGO(245f),
    MUSTARD(55f),
    CRIMSON(355f),
    MINT(160f),
    PERIWINKLE(230f),
}

/** Only affects (or only makes sense for) dark theme. */
enum class ThemeContrast { STANDARD, MEDIUM, HIGH }

/** How long held notifications stay in the log. */
enum class Retention(val millis: Long) {
    ONE_DAY(24L * 60 * 60 * 1000),
    ONE_WEEK(7L * 24 * 60 * 60 * 1000),
    ONE_MONTH(30L * 24 * 60 * 60 * 1000),
    THREE_MONTHS(90L * 24 * 60 * 60 * 1000),
}

data class BlockingSettings(
    /** The rule the Quick Settings tile and the widget switch. Null: the first rule. */
    val quickRuleId: String? = null,
    /** Post one quiet summary when a block ends, if it held anything. */
    val summaryOnEnd: Boolean = true,
    /** Keep each held notification's title and text in the log, not just which app sent it. */
    val saveText: Boolean = true,
    /** Long enough by default to cover a few weeks of leave. */
    val retention: Retention = Retention.ONE_MONTH,
)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = true,
    val colorTheme: ColorTheme = ColorTheme.DEFAULT,
    val themeContrast: ThemeContrast = ThemeContrast.STANDARD,
    val pureDark: Boolean = false,
    val absoluteDark: Boolean = false,
    val blocking: BlockingSettings = BlockingSettings(),
)
