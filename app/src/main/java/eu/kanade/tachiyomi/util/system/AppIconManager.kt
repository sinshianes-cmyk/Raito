package eu.kanade.tachiyomi.util.system

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import eu.kanade.domain.ui.model.AppIcon
import eu.kanade.domain.ui.model.AppTheme

/**
 * Switches the launcher icon by enabling exactly one of the manifest's `eu.kanade.tachiyomi.icon.*`
 * activity-aliases. Only touches the package manager when the wanted alias is not already the enabled
 * one, so calling it on every start costs a few reads.
 */
object AppIconManager {

    private const val PREFIX = "eu.kanade.tachiyomi.icon."

    private val themeAliases = mapOf(
        AppTheme.DEFAULT to "THEME_TOTORO",
        AppTheme.DS_TOTORO to "THEME_TOTORO",
        AppTheme.DS_ASUKA to "THEME_ASUKA",
        AppTheme.DS_ITSUKA to "THEME_ITSUKA",
        AppTheme.DS_KANADE to "THEME_KANADE",
        AppTheme.DS_MAMIMI to "THEME_MAMIMI",
        AppTheme.DS_MIKU to "THEME_MIKU",
        AppTheme.DS_MION to "THEME_MION",
        AppTheme.DS_RIKKA to "THEME_RIKKA",
        AppTheme.DS_SAKURA to "THEME_SAKURA",
        AppTheme.DS_SHANA to "THEME_SHANA",
        AppTheme.DS_LIME to "THEME_LIME",
        AppTheme.DS_AMBER to "THEME_AMBER",
        AppTheme.DS_SKY to "THEME_SKY",
        AppTheme.DS_ERZA to "THEME_ERZA",
    )

    private val allAliases = listOf("DEFAULT", "MONO_DARK", "MONO_LIGHT") + themeAliases.values.distinct()

    fun apply(context: Context, icon: AppIcon, theme: AppTheme) {
        val wanted = when (icon) {
            AppIcon.DEFAULT -> "DEFAULT"
            AppIcon.MONO_DARK -> "MONO_DARK"
            AppIcon.MONO_LIGHT -> "MONO_LIGHT"
            // A theme without its own icon (Monet follows the wallpaper) keeps the default one.
            AppIcon.THEME -> themeAliases[theme] ?: "DEFAULT"
        }
        val pm = context.packageManager
        fun component(alias: String) = ComponentName(context.packageName, PREFIX + alias)
        fun enabled(alias: String): Boolean = when (pm.getComponentEnabledSetting(component(alias))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
            // DEFAULT: whatever the manifest says, and only the default alias ships enabled.
            else -> alias == "DEFAULT"
        }
        if (enabled(wanted) && allAliases.none { it != wanted && enabled(it) }) return
        // The new entry goes on first, so there is never a moment without a launcher icon.
        pm.setComponentEnabledSetting(
            component(wanted),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        allAliases.filter { it != wanted }.forEach {
            pm.setComponentEnabledSetting(
                component(it),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
